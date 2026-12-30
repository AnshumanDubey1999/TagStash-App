# Specification: 041-media-viewer-boundary-warning

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- Feature from [BACKLOG.md](../BACKLOG.md): Show a warning popup when trying to navigate past the last item or before the first item in the media viewer.
- Currently, `handleSingleTap` in `MediaZoomGesture.kt` silently falls back to `onToggleOverlays()` when tapping the left edge (`< 30%`) on the first item or the right edge (`> 70%`) on the last item.

---

## 📋 Q&A & Assumptions
- **Q**: What popup style should be used?
  - **A**: A lightweight, non-blocking, auto-dismissing Compose overlay pill (~1.5s duration, fade in/out).
- **Q**: Should a boundary edge tap still toggle the top/bottom overlays?
  - **A**: No — only show the warning pill so the tap behaves consistently as a navigation attempt.
- **Q**: What should happen in a single-item folder/playlist (`size == 1`)?
  - **A**: Show `"Only item in this list"` on either left or right edge tap.
- **Q**: What wording should be used for start and end boundaries?
  - **A**: `"Already at the first item"` for the start boundary and `"Already at the last item"` for the end boundary (minimal, without item index).
- **Q**: Where does this apply?
  - **A**: Both images and videos (shared `mediaViewerGestures`) and both folder browsing and search-result playlists.
- **Q**: Should the uncommitted removal of **Video seek back 10s** and the rewritten new backlog item be included?
  - **A**: Yes — include in `.ai/BACKLOG.md`.

---

## 🎯 Feature Requirements
- **Boundary classification** (`MediaZoomGesture.kt`):
  - Add `internal enum class MediaBoundary { FIRST_ITEM, LAST_ITEM, ONLY_ITEM }`.
  - Add pure helper `internal fun resolveBoundaryOnEdgeTap(isLeftEdge: Boolean, currentIndex: Int, itemCount: Int): MediaBoundary?`:
    - `itemCount <= 1` → `MediaBoundary.ONLY_ITEM`
    - `isLeftEdge && currentIndex <= 0` → `MediaBoundary.FIRST_ITEM`
    - `!isLeftEdge && currentIndex >= itemCount - 1` → `MediaBoundary.LAST_ITEM`
    - Otherwise → `null` (navigate normally).
  - Add `onBoundaryHit: (MediaBoundary) -> Unit = {}` to `TransformSnapshot`, `Modifier.mediaViewerGestures`, and `ZoomableImageView`.
  - In `handleSingleTap`, call `snapshot.onBoundaryHit(boundary)` instead of `snapshot.onToggleOverlays()` when a boundary is hit.
- **Overlay pill component** (`MediaBoundaryWarningPill.kt`):
  - Standalone composable (keeps `MediaPlayerScreen.kt` under `checkFileLength`'s 500-line cap).
  - Helper `internal fun boundaryWarningMessage(boundary: MediaBoundary): String`:
    - `FIRST_ITEM` → `"Already at the first item"`
    - `LAST_ITEM` → `"Already at the last item"`
    - `ONLY_ITEM` → `"Only item in this list"`
  - **Style (Option 5 — Slate Card + Edge Glow)**: Uses `MaterialTheme.colorScheme` tokens (`surface` at 92% alpha, `1.dp` `primary` border at 45% alpha, `RoundedCornerShape(14.dp)`, `onSurface` text, leading `primary` icon: `FirstPage` / `LastPage` / `Info`), paired with a subtle directional `primary` horizontal gradient glow along the tapped edge (left for first, right for last, both for single item). All fade in/out via `AnimatedVisibility`.
- **Display & auto-dismiss** (`MediaPlayerScreen.kt`):
  - Track `boundaryWarning: MediaBoundary?` and an incrementing `boundaryTrigger` (`mutableIntStateOf(0)`).
  - `LaunchedEffect(boundaryTrigger)` delays `BOUNDARY_WARNING_DURATION_MS = 1500L` and resets `boundaryWarning = null` (repeated taps cleanly restart the timer).
  - Clear `boundaryWarning = null` on `file` change.
  - Pass `onBoundaryHit` to both `ZoomableImageView` (images) and the video `mediaViewerGestures` box.
  - Render `MediaBoundaryWarningPill` aligned `Alignment.BottomCenter` with `navigationBarsPadding()` and bottom spacing above the video controls when overlays are visible.

### UI / UX Changes
- New `MediaBoundaryWarningPill` overlay appears briefly (~1.5s) when tapping past the first or last media item, or either edge on a single-item list.
- Edge taps at boundaries no longer toggle top/bottom overlays.

### Data / Backend Changes
- None (no SQLite schema or file system changes).

### Android-Specific Requirements
- None.

---

## ⚠️ Edge Cases & Testing Strategy
- **Single-item folder/playlist**: Both left and right edge taps show `"Only item in this list"`.
- **Repeated boundary taps**: Trigger counter restarts the 1.5s auto-dismiss timer without flickering or getting stuck visible.
- **Zoomed-in state (`scale > 1.0f`)**: Existing `if (snapshot.scale == MIN_ZOOM_SCALE)` guard prevents false boundary warnings while panning/tapping zoomed media.
- **Overlays visible vs. hidden**: Pill stays legible and does not toggle overlays on boundary tap.
- **Unit tests**:
  - `MediaZoomGestureTest.kt`: Test `resolveBoundaryOnEdgeTap` (single/empty item, first item left/right, last item left/right, middle item left/right).
  - `MainScreenTest.kt`: Verify Compose UI shows `"Already at the first item"`, `"Already at the last item"`, and `"Only item in this list"` on boundary taps without toggling overlays.
- **Verification**:
  - `./gradlew checkFileLength detekt assembleDebug test`

---

## 📂 Target Files & Planned Changes
1. `app/src/main/java/com/anshuman/tagstash/ui/components/MediaZoomGesture.kt`:
   - Add `MediaBoundary`, `resolveBoundaryOnEdgeTap`, `onBoundaryHit`, and update `handleSingleTap`.
2. `app/src/main/java/com/anshuman/tagstash/ui/components/MediaBoundaryWarningPill.kt` *(new)*:
   - Add `BOUNDARY_WARNING_DURATION_MS`, `boundaryWarningMessage`, and `MediaBoundaryWarningPill`.
3. `app/src/main/java/com/anshuman/tagstash/ui/components/ZoomableImageView.kt`:
   - Thread `onBoundaryHit: (MediaBoundary) -> Unit = {}` into `mediaViewerGestures`.
4. `app/src/main/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreen.kt`:
   - Manage `boundaryWarning` + `boundaryTrigger` auto-dismiss state, pass `onBoundaryHit` to image/video viewers, and render `MediaBoundaryWarningPill`.
5. `app/src/test/java/com/anshuman/tagstash/ui/components/MediaZoomGestureTest.kt`:
   - Add unit tests for `resolveBoundaryOnEdgeTap` and `boundaryWarningMessage`.
6. `app/src/test/java/com/anshuman/tagstash/ui/screens/MainScreenTest.kt`:
   - Add UI test coverage for boundary warning pills on edge taps.
