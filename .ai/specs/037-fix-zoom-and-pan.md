# Specification: 037-fix-zoom-and-pan

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- Issue from [BACKLOG.md](../BACKLOG.md): Pinch-to-zoom (in/out) and dragging while zoomed are not working in the media viewer.
- Root-cause findings:
  1. **Stale `scale` / `offset` closures inside `pointerInput`**:
     - Both `ZoomableImageView.kt` and the video gesture overlay in `MediaPlayerScreen.kt` run `detectTapGestures` and `detectTransformGestures` keyed on `(file, dims, screenWidthPx, screenHeightPx)` without `rememberUpdatedState`.
     - Every gesture frame reads initial `scale = 1.0f` and `offset = Offset.Zero`, causing pinch deltas to snap back, drag-while-zoomed to reset immediately to `1.0x`, double-tap zoom-out to fail, and edge-tap navigation to fire while zoomed.
  2. **Invalid video (and potentially AVIF) dimensions locking pan**:
     - `MediaPlayerScreen.kt` calls `getImageDimensions(file)` (`BitmapFactory.decodeFile(..., inJustDecodeBounds = true)`) for videos, which returns `(-1, -1)`.
     - `clampOffset` returns `Offset.Zero` whenever `dims == null` or `<= 0`, completely preventing panning on videos (and any image format where `BitmapFactory` cannot decode bounds).
  3. **Duplicated gesture handling & 500-line cap**:
     - `MediaPlayerScreen.kt` is already near the 500-line `checkFileLength` limit, and image/video viewers currently duplicate nearly identical tap/transform gesture logic.

---

## 📋 Q&A & Assumptions
- **Q**: Fix both images and videos?
  - **A**: Yes — share a clean gesture modifier / math helper across `ZoomableImageView.kt` and the video overlay in `MediaPlayerScreen.kt`.
- **Q**: How should video dimensions be obtained?
  - **A**: From ExoPlayer's `Player.Listener.onVideoSizeChanged(videoSize)` (accounting for `pixelWidthHeightRatio` when non-1), resetting when switching files.
- **Q**: What should happen when image dimensions are unavailable/invalid (`null` or `<= 0`)?
  - **A**: Fall back to the viewport/screen dimensions (`screenWidth x screenHeight`) at the clamp step so zoomed images (e.g., AVIF if `BitmapFactory` fails) can still be panned within screen bounds. Keep `clampOffset`'s existing `null -> Offset.Zero` behavior or update cleanly via a dedicated `resolveMediaDimensions` helper / fallback parameter so behavior is explicit and tested.
- **Q**: Should pinch-to-zoom stay centered or zoom toward the pinch centroid?
  - **A**: Zoom toward the pinch centroid, using the actual clamped `zoomChange = newScale / oldScale` so the image never drifts when hitting the `1.0f` or `5.0f` limits.
- **Q**: Keep `1.0f..5.0f` scale range and double-tap `2.0f` center toggle?
  - **A**: Yes.

---

## 🎯 Feature Requirements
- **Shared Zoom/Pan Math & Gesture Modifier (`MediaZoomGesture.kt` in `ui/components/`)**:
  - Constants: `MIN_ZOOM_SCALE = 1.0f`, `MAX_ZOOM_SCALE = 5.0f`, `DOUBLE_TAP_ZOOM_SCALE = 2.0f`.
  - Pure function `calculateTransformUpdate(currentScale, currentOffset, centroid, pan, zoom, dims, screenWidth, screenHeight): Pair<Float, Offset>`:
    - Computes `newScale = (currentScale * zoom).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)`.
    - If `newScale <= MIN_ZOOM_SCALE`, returns `MIN_ZOOM_SCALE to Offset.Zero`.
    - Computes `zoomChange = newScale / currentScale`.
    - Computes `center = Offset(screenWidth / 2f, screenHeight / 2f)`.
    - Computes `rawOffset = currentOffset + pan + (centroid - center - currentOffset) * (1f - zoomChange)`.
    - Returns `newScale to clampOffsetWithFallback(rawOffset, newScale, dims, screenWidth, screenHeight)`.
  - Pure function `clampOffset(...)` (keeping its existing `null -> Offset.Zero` contract intact for `MediaPlayerScreenTest`), while `calculateTransformUpdate` resolves `effectiveDims = dims?.takeIf { it.width > 0 && it.height > 0 } ?: ImageDimensions(screenWidth.toInt(), screenHeight.toInt())` so panning still works within screen bounds when bounds decoding fails.
  - Reusable `Modifier.mediaViewerGestures(...)` using `rememberUpdatedState` for:
    - `scale`, `offset`, `dims`, `currentIndex`, `siblingMedia`
    - `onScaleChange`, `onOffsetChange`, `onToggleOverlays`, `onNavigateToMedia`
    - Keys `pointerInput` strictly on `(file, screenWidthPx, screenHeightPx)` so active gestures are never cancelled mid-drag/pinch and never read stale state.
    - `detectTapGestures`:
      - Single tap: only navigates prev/next edges when `currentScale == 1.0f`; otherwise toggles overlays (or stays ignored on edges per existing behavior — wait: keeping existing `if (currentScale == 1.0f)` edge-nav behavior prevents accidental navigation while zoomed).
      - Double tap: zooms to `2.0f` on center tap when `1.0f`, or resets to `1.0f / Offset.Zero` when zoomed (`> 1.0f`).
    - `detectTransformGestures`:
      - Delegates to `calculateTransformUpdate(...)` and updates scale/offset cleanly.
- **Image Viewer (`ZoomableImageView.kt`)**:
  - Replace duplicated `pointerInput` blocks with `Modifier.mediaViewerGestures(...)`.
  - Keep `clampOffset` clean and reusable.
- **Video Viewer (`MediaPlayerScreen.kt`)**:
  - Remove `getImageDimensions(file)` call for videos.
  - Capture `videoDimensions` via `Player.Listener.onVideoSizeChanged(videoSize)` (computing display width from `videoSize.width * videoSize.pixelWidthHeightRatio` when `width > 0 && height > 0`), resetting `videoDimensions = null` on file change.
  - Replace duplicated video overlay `pointerInput` blocks with `Modifier.mediaViewerGestures(...)`.
  - Net result: shrinks `MediaPlayerScreen.kt` further below the 500-line limit.

### UI / UX Changes
- Smooth pinch-in / pinch-out zooming anchored at the user's pinch centroid (`1.0x`–`5.0x`).
- Smooth panning while zoomed for both images and videos (without snapping back to `1.0x`).
- Double-tap zooms to `2.0x` and reliably zooms back out to `1.0x` on a second double-tap.
- Left/right edge taps no longer navigate away while zoomed in.

### Data / Backend Changes
- None (no database or file system changes).

### Android-Specific Requirements
- None (no new manifest entries or permissions).

---

## ⚠️ Edge Cases & Testing Strategy
- **Rapid / continuous pinch across multiple frames**: `rememberUpdatedState` + `zoomChange = newScale / oldScale` ensures smooth accumulation with no snap-back.
- **Hitting `1.0f` or `5.0f` zoom bounds**: Using clamped `zoomChange` prevents unwanted pan drift at min/max zoom.
- **Zooming to `2.0f` via double-tap, then dragging**: Reads updated `scale = 2.0f` and pans normally.
- **Double-tapping again while zoomed**: Reads updated `scale > 1.0f` and resets to `1.0f` / `Offset.Zero`.
- **Videos with non-square PAR (`pixelWidthHeightRatio != 1f`)**: `onVideoSizeChanged` adjusts effective width accordingly.
- **Unknown/invalid image dimensions (`null` or `<= 0`)**: `calculateTransformUpdate` falls back to viewport size so zoomed media can still be panned within screen bounds.
- **File switch**: Resets `scale = 1.0f`, `offset = Offset.Zero`, and `videoDimensions = null`.
- **Unit tests**:
  - Keep existing `MediaPlayerScreenTest` assertions for `clampOffset`.
  - Add `MediaZoomGestureTest.kt` covering:
    - Pinch zoom accumulation across multiple sequential frames (no snap-back).
    - Centroid-anchored zooming (point under pinch centroid remains stationary).
    - Zoom clamping at `1.0f` (resets offset to `Zero`) and `5.0f` (no drift when clamped).
    - Dragging while zoomed (`2.0f`) updates offset and clamps to image/video bounds.
    - Fallback to viewport bounds when `dims` is `null` or `(-1, -1)`.
- **Verification**:
  - `./gradlew checkFileLength`
  - `./gradlew detekt`
  - `./gradlew assembleDebug`
  - `./gradlew test`

---

## 📂 Target Files & Planned Changes
1. `app/src/main/java/com/anshuman/tagstash/ui/components/MediaZoomGesture.kt` (new):
   - Pure zoom/pan math (`calculateTransformUpdate`, zoom constants) + shared `Modifier.mediaViewerGestures(...)` using `rememberUpdatedState`.
2. `app/src/main/java/com/anshuman/tagstash/ui/components/ZoomableImageView.kt`:
   - Replace inline `pointerInput` blocks with `Modifier.mediaViewerGestures(...)`.
3. `app/src/main/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreen.kt`:
   - Replace inline video overlay `pointerInput` blocks with `Modifier.mediaViewerGestures(...)`.
   - Use ExoPlayer `onVideoSizeChanged` for `videoDimensions` instead of `getImageDimensions`.
4. `app/src/test/java/com/anshuman/tagstash/ui/components/MediaZoomGestureTest.kt` (new):
   - Unit tests for multi-frame pinch accumulation, centroid anchoring, clamping, and invalid-dims fallback.
5. `.ai/BACKLOG.md`:
   - Remove the resolved Zoom & pan issue once verified/done.
