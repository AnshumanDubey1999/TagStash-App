# Specification: 036-fix-media-preloading

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- Issue from [BACKLOG.md](../BACKLOG.md): Media preloading (Spec `016`) is not working — images still take ~1 second to load when navigating between siblings.
- Root-cause findings:
  - Commit `a7b60c7` (Spec `034` modularization) accidentally removed `dimensionCache`, the preloading `LaunchedEffect`, and the dimension cache fast-path from `MediaPlayerScreen.kt`.
  - The existing test in `FileHelperTest.kt` (`testPreloadIndicesCalculation`) only exercises an inline local lambda, so CI never detected the regression.
  - Even in the original Spec `016` implementation (`23cca3d`), the preload `ImageRequest` did not match the active `ImageRequest` (`size`, `precision`, `allowHardware`), risking Coil memory-cache misses.
  - `dimensionCache` and preloading were previously scoped inside `if (isImage(file.name))`, so navigating from a video disposed the cache and skipped preloading upcoming images.
  - In `MediaPlayerScreen.kt`, `ImageDecoderDecoder.Factory()` is currently registered **before** `AvifCoderDecoder.Factory()` (reversed from Spec `017` commit `a970fdc`), allowing Android's built-in decoder to claim `.avif` files first, and AVIF viewport-sized downsampling (`size` + `Precision.INEXACT`) was dropped.
  - `MediaPlayerScreen.kt` is currently 474 lines (cap: 500 per `checkFileLength`), so preloading/cache logic should live in a dedicated helper file.

---

## 📋 Q&A & Assumptions
- **Q**: What preload range and priority order should be used?
  - **A**: Keep Spec `016`'s `[currentIndex + 1, currentIndex - 1, currentIndex + 2]` order (1st next, 1st prev, 2nd next), filtered to valid bounds.
- **Q**: Should adjacent images preload when the currently displayed item is a video?
  - **A**: Yes — hoist `dimensionCache` and the preloading `LaunchedEffect` above the `if (isImage) ... else if (isVideo)` branch.
- **Q**: How should `ImageLoader` be scoped?
  - **A**: Use a lightweight app-level singleton (`MediaImageLoader`) so Coil's LRU memory cache survives rotations and exiting/re-entering `MediaPlayerScreen`.
- **Q**: How should `allowHardware` and AVIF decoding be handled?
  - **A**: Keep `allowHardware(!isAvif)` inside a single shared `ImageRequest` builder used by both active display and preload requests so cache keys/configs always match. Register `AvifCoderDecoder.Factory()` **before** `ImageDecoderDecoder.Factory()` in the singleton `ImageLoader`, and restore viewport-sized `size(screenWidthPx, screenHeightPx)` + `Precision.INEXACT` for AVIF.
- **Q**: How should tests prevent another silent regression?
  - **A**: Extract `computePreloadIndices`, `pruneDimensionCache`, and the shared request builder into a helper module and test those real production functions directly (replacing the inline lambda in `FileHelperTest.kt`).
- **Q**: What happens to the uncommitted `.ai/BACKLOG.md` edit on `docs/ai-workspace-setup`?
  - **A**: Include it as part of this spec's branch/work (update backlog entry when complete).

---

## 🎯 Feature Requirements
- **App-Level Singleton `ImageLoader` (`MediaImageLoader`)**:
  - Thread-safe lazy singleton using `context.applicationContext` (avoiding Activity leaks).
  - Register `AvifCoderDecoder.Factory()` **before** `ImageDecoderDecoder.Factory()` (for SDK >= 28).
  - Rely on Coil's default LRU memory cache (sized proportionally to app memory).
- **Shared Request Builder & Preload Helper (`MediaPreloader.kt`)**:
  - `computePreloadIndices(currentIndex: Int, size: Int): List<Int>` returning valid indices in `[+1, -1, +2]` order.
  - `pruneDimensionCache(cache: MutableMap<File, ImageDimensions>, activeFile: File, siblingMedia: List<File>, targetIndices: List<Int>)` retaining only the active file and target siblings.
  - `buildMediaImageRequest(context: Context, file: File, viewportWidthPx: Int, viewportHeightPx: Int): ImageRequest`:
    - Sets `.data(file)` and deterministic `.memoryCacheKey("${file.absolutePath}:${file.lastModified()}")` so renamed/replaced files don't serve stale pixels.
    - Sets `.allowHardware(!isAvif)` consistently for both active display and preload.
    - When `viewportWidthPx > 0 && viewportHeightPx > 0`, applies `.size(viewportWidthPx, viewportHeightPx)` with `Precision.INEXACT` (for AVIF) or `Precision.EXACT` (for non-AVIF) identically on both active and preload requests.
  - `preloadAdjacentImages(...)` suspend function that sequentially:
    - Computes target indices via `computePreloadIndices`.
    - For each image sibling, executes `imageLoader.execute(buildMediaImageRequest(...))` and populates `dimensionCache` on `Dispatchers.IO` if missing.
    - Rethrows `CancellationException` for cooperative cancellation on rapid navigation; logs and suppresses other exceptions so one corrupt file doesn't stop remaining preloads.
    - Calls `pruneDimensionCache` after the loop.
- **Integrate in `MediaPlayerScreen.kt`**:
  - Use `MediaImageLoader.getInstance(context)` instead of `remember { ImageLoader.Builder(context)...build() }`.
  - Hoist `dimensionCache` (`mutableStateMapOf<File, ImageDimensions>()`) above the `if (isImage) ... else if (isVideo)` branch.
  - Use `BoxWithConstraints` at the top level of the player content (or reuse viewport size state) so both active `ImageRequest` and preload `ImageRequest` share the exact same `viewportWidthPx` / `viewportHeightPx`.
  - Wait to kick off preloading until viewport dimensions are known (`> 0`) so preloaded requests match the rendered view size.
  - Use `dimensionCache[file]` as the initial/fast-path value for `imageDimensions` and cache freshly decoded dimensions back into `dimensionCache`.
  - Keep `MediaPlayerScreen.kt` well under the 500-line limit.

### UI / UX Changes
- Near-instant image transitions when navigating to preloaded siblings (no spinner flash).
- No layout jump/snap on cached images since `imageDimensions` is already populated.
- No visual redesign; existing loading spinner and broken-image error state remain for uncached/failed files.

### Data / Backend Changes
- No SQLite schema changes.
- In-memory Coil cache promoted from per-screen to application singleton (`MediaImageLoader`).
- `dimensionCache` remains scoped to `MediaPlayerScreen` and pruned to active + 3 adjacent siblings.

### Android-Specific Requirements
- None (no new manifest entries or permissions). Use `context.applicationContext` inside `MediaImageLoader` to avoid leaking an `Activity` context.

---

## ⚠️ Edge Cases & Testing Strategy
- **Index bounds**: First item (`[1, 2]`), last item (`[n-2]`), single item (`[]`), empty list (`[]`), near end (`[n-1, n-3]`).
- **Mixed media playlists**: Video currently active still preloads adjacent images; video siblings are skipped by `imageLoader.execute(...)`.
- **Rapid navigation**: `LaunchedEffect` cancels in-flight `imageLoader.execute(...)` cooperatively (`CancellationException` rethrown).
- **Corrupt/missing image**: Non-cancellation errors caught and logged; remaining target indices still preload.
- **Viewport not yet measured (`0x0`)**: Guarded so preload waits until valid dimensions exist, preventing mismatched `0x0` vs screen-size cache keys.
- **File replaced/modified at same path**: Cache key includes `absolutePath` + `lastModified()` so updated files aren't served stale.
- **Unit tests**:
  - Replace inline lambda in `FileHelperTest.kt` (or move to a new `MediaPreloaderTest.kt` under `app/src/test/java/com/anshuman/tagstash/`) testing:
    - `computePreloadIndices` across start, middle, near-end, end, single, empty lists.
    - `pruneDimensionCache` retains only active + target siblings and evicts stale entries.
    - `buildMediaImageRequest` produces identical `memoryCacheKey`, `allowHardware`, `size`, and `precision` for active vs. preload calls (both AVIF and non-AVIF).
- **Verification**:
  - `./gradlew checkFileLength`
  - `./gradlew detekt`
  - `./gradlew assembleDebug`
  - `./gradlew test`

---

## 📂 Target Files & Planned Changes
1. `app/src/main/java/com/anshuman/tagstash/data/utils/MediaImageLoader.kt` (new):
   - Thread-safe app-level singleton `ImageLoader` with `AvifCoderDecoder.Factory()` registered before `ImageDecoderDecoder.Factory()`.
2. `app/src/main/java/com/anshuman/tagstash/data/utils/MediaPreloader.kt` (new):
   - `computePreloadIndices`, `pruneDimensionCache`, `buildMediaImageRequest`, and `preloadAdjacentImages`.
3. `app/src/main/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreen.kt`:
   - Switch to `MediaImageLoader.getInstance(context)`.
   - Hoist `dimensionCache`, viewport measurement, and preloading `LaunchedEffect` above `if (isImage) ... else if (isVideo)`.
   - Use `buildMediaImageRequest` for active display so it matches preload requests identically.
4. `app/src/test/java/com/anshuman/tagstash/MediaPreloaderTest.kt` (new) & `app/src/test/java/com/anshuman/tagstash/FileHelperTest.kt`:
   - Test the real extracted production functions instead of an inline lambda.
5. `.ai/BACKLOG.md`:
   - Remove the resolved Spec `016` media preloading issue once complete.
