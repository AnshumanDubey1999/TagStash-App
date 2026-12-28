# Specification: 039-state-management-fixes

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- Two state management issues from [BACKLOG.md](../BACKLOG.md):
  1. **Video playback resets on orientation change or exit/return**: `currentPosition`, `isPlaying`, and `isMuted` in `MediaPlayerScreen.kt` use `remember` (not `rememberSaveable`), and nothing persists `exoPlayer.currentPosition` on `ON_PAUSE`, file switch, or `onDispose`.
  2. **File explorer scroll position resets after opening and closing a file**:
     - `MainScreen.kt` unconditionally increments `refreshTrigger++` in `onCloseMediaPlayer` and `onNavigateToMedia` (even when nothing changed).
     - `LaunchedEffect(..., refreshTrigger)` sets `isLoading = true` (and `isSearching = true`), causing `MainScreenFileListView.kt` and `SearchResultsView.kt` to unmount the `LazyColumn` and show a spinner — destroying its internal scroll state.
     - Neither `LazyColumn` hoists a `LazyListState` or sets `key = { it.path }` on `items(...)`.

---

## 📋 Q&A & Assumptions
- **Q**: Should these be one spec or split into two?
  - **A**: Single spec (`039-state-management-fixes`).
- **Q**: Should video playback positions survive full app kills (process death) or only in-memory session state?
  - **A**: Persist across full app kills using a lightweight `SQLiteOpenHelper` database (`VideoPositionDatabaseHelper` / `tagstash_video_positions.db`), matching `AuditLogDatabaseHelper` and `RecycleBinDatabaseHelper`.
- **Q**: What should happen when a video finishes or is nearly finished?
  - **A**: Clear its saved position when `STATE_ENDED` fires or when remaining duration is `<= 1000ms` so reopening starts cleanly at `0:00`. Preserve `isMuted` across rotation with `rememberSaveable`, and auto-resume playback on rotation/reopen (matching existing behavior).
- **Q**: Should closing/navigating in the media player still trigger a folder/search reload?
  - **A**: **Option 1** — skip unnecessary `refreshTrigger++` on plain `onCloseMediaPlayer`, `onNavigateToMedia`, and `onMediaPlayerSettingsClick`. Rely on the explicit `refreshTrigger++` already fired by `onDeleteMedia`, `onRenameMedia`, paste, delete, rename, Recycle Bin return, and pull-to-refresh.
- **Q**: Keep the list visible during legitimate same-directory refreshes (delete, rename, paste)?
  - **A**: Yes — hoist `LazyListState` (for both folder list and search results), add `key = { it.path }`, and only show the full-screen spinner when loading a brand-new directory / fresh search query with nothing currently displayed.

---

## 🎯 Feature Requirements

### 1. Persistent Video Playback Positions (`VideoPositionDatabaseHelper.kt`)
- New singleton `SQLiteOpenHelper` at `data/database/VideoPositionDatabaseHelper.kt` (`tagstash_video_positions.db`, version `1`):
  - Table `video_positions`:
    - `file_path TEXT PRIMARY KEY`
    - `position_ms INTEGER NOT NULL`
    - `last_modified INTEGER NOT NULL`
    - `updated_at INTEGER NOT NULL`
  - Keep a small synchronized in-memory `HashMap<String, VideoPositionRecord>` mirror (`MAX_ENTRIES = 200`) for fast lookup while persisting asynchronously on `Dispatchers.IO`.
  - Helper constants & pure logic:
    - `END_THRESHOLD_MS = 1000L`
    - `MAX_ENTRIES = 200`
    - `shouldSavePosition(positionMs: Long, durationMs: Long): Boolean` — returns `true` when `positionMs > 0L` and either `durationMs <= 0L` or `(durationMs - positionMs) > END_THRESHOLD_MS`.
  - Operations:
    - `getPosition(file: File): Long` — checks in-memory cache first, then SQLite; returns `0L` if missing or if `lastModified` no longer matches `file.lastModified()` (clearing stale row).
    - `savePosition(file: File, positionMs: Long, durationMs: Long)` — if `!shouldSavePosition(...)`, delegates to `clearPosition(file)`; otherwise upserts record and prunes oldest rows beyond `MAX_ENTRIES` by `updated_at`.
    - `clearPosition(file: File)` — removes from memory cache and SQLite.
    - `onFileRenamed(oldFile: File, newFile: File)` — migrates saved position row to the new path/lastModified (if present).
- Integrate in `MediaPlayerScreen.kt` (staying well under the 500-line `checkFileLength` limit):
  - Persist `isMuted` with `rememberSaveable { mutableStateOf(false) }`.
  - Track `hasRestoredPosition` per `file` and `lastLoadedVideoFile` so playback position is captured **before** switching `exoPlayer` to a new file.
  - When preparing a video in `LaunchedEffect(file)`:
    - Look up saved position on `Dispatchers.IO` via `VideoPositionDatabaseHelper.getInstance(context).getPosition(file)`.
    - Pass `startPositionMs` into `exoPlayer.setMediaItem(mediaItem, savedPos)` (so ExoPlayer starts directly at the saved position without flashing frame 0!).
    - Set `currentPosition = savedPos` and `exoPlayer.playWhenReady = true`.
  - Save current position on:
    - Periodic playback tick (`delay(500)` loop while playing — also flush to SQLite periodically or on pause/dispose so abrupt process kills don't lose progress; writing every ~2s on `Dispatchers.IO` keeps DB I/O minimal while surviving force-stops!).
    - `Lifecycle.Event.ON_PAUSE` (fires before rotation destroys the Activity and on backgrounding).
    - `Player.STATE_ENDED` → `clearPosition(file)`.
    - `onDispose` (handles exiting the player cleanly).
    - Before switching from one video file to another in `MediaPlayerScreen`.
    - On video delete → `clearPosition(file)`.
    - On video rename → `onFileRenamed(file, targetFile)`.
  - Apply saved `isMuted` volume (`exoPlayer.volume = if (isMuted) 0f else 1f`) when `exoPlayer` is initialized/updated so mute survives rotation.

### 2. Preserve File Explorer & Search Scroll Position
- **Hoisted `LazyListState` in `MainScreen.kt`**:
  - Create `val fileListState = rememberLazyListState()` and `val searchListState = rememberLazyListState()` in `MainScreen.kt` (both use `rememberSaveable` internally in Compose!).
  - Reset `fileListState.scrollToItem(0)` **only** when `currentDirectory.absolutePath` changes to a different directory (not on open/close media player, Settings round-trip, rename, delete, paste, or refresh).
  - Reset `searchListState.scrollToItem(0)` **only** when `activeSearchQuery` or `searchIncludeSubfolders` or `currentDirectory` changes (not on refresh or opening/closing a search result).
- **Skip unnecessary reloads on plain close/navigate (`MainScreen.kt`)**:
  - In `onCloseMediaPlayer`: only `activeMediaPlayerFile = null` (drop `refreshTrigger++`).
  - In `onNavigateToMedia`: only `activeMediaPlayerFile = it` (drop `refreshTrigger++`).
  - In `onMediaPlayerSettingsClick`: `activeMediaPlayerFile = null; currentScreenView = "SETTINGS"` (drop `refreshTrigger++`).
  - Keep existing `refreshTrigger++` in `onDeleteMedia`, `onRenameMedia`, paste, delete, rename, Recycle Bin return, and pull-to-refresh.
- **Avoid unmounting `LazyColumn` during same-directory refreshes (`MainScreen.kt`, `MainScreenFileListView.kt`, `SearchResultsView.kt`)**:
  - In `MainScreen.kt`, only set `isLoading = true` when loading a directory different from the last loaded directory (or when `filesList.isEmpty()`). Same-directory refreshes update `filesList` silently in place.
  - Same for search: only show the full-screen `isSearching` spinner when starting a new query/scope (not when `refreshTrigger` re-runs the search after rename/delete inside the player).
  - Pass `listState: LazyListState` into `MainScreenFileListView` and `SearchResultsView`, and add `key = { it.path }` to `items(...)` in both lists so Compose preserves exact scroll anchor even after deleting/renaming a sibling item.

### UI / UX Changes
- Videos resume where the user left off across screen rotations, sibling switching, closing/reopening the player, and full app restarts.
- Videos that finished playing (`STATE_ENDED` or within 1s of the end) restart at `0:00`.
- Mute state persists across screen rotations.
- Closing a file (from a folder or search results) returns to the exact previous scroll position with no spinner flash.

### Data / Backend Changes
- New SQLite database: `tagstash_video_positions.db` (`VideoPositionDatabaseHelper`), storing `(file_path, position_ms, last_modified, updated_at)` capped at 200 most recently updated entries.
- No changes to existing `tagstash_audit_logs.db` or `tagstash_recycle_bin.db`.

### Android-Specific Requirements
- None (no new permissions or manifest changes). Database uses `context.applicationContext`.

---

## ⚠️ Edge Cases & Testing Strategy
- **Rotation during playback**: `ON_PAUSE` saves exact position before Activity teardown; new `MediaPlayerScreen` reads saved position and calls `exoPlayer.setMediaItem(mediaItem, savedPos)`.
- **Exit and reopen / full app kill**: SQLite row persists across process death; periodic save (~2s) minimizes loss even on force-stop.
- **Video ended / near end (`<= 1s` left)**: `clearPosition` removes row so next open starts at `0:00`.
- **Video file replaced at same path**: `last_modified` mismatch invalidates stale saved position and resets to `0:00`.
- **Video renamed or deleted**: Migrates position on rename; clears position on delete.
- **Database cap / pruning**: Exceeding `MAX_ENTRIES = 200` evicts oldest `updated_at` rows cleanly.
- **Empty / single-frame / unknown duration (`durationMs <= 0`)**: Still saves valid `positionMs > 0`.
- **Folder scroll across open/close, rotate, Settings round-trip, and in-place rename/delete**: Hoisted `LazyListState` + `key = { it.path }` + no `LazyColumn` unmount.
- **Navigating to a different folder**: Resets `fileListState` scroll to `0`.
- **R8 safety**: No reflection or enum `valueOf` in `VideoPositionDatabaseHelper`; standard SQLite calls only.
- **Unit tests**:
  - New `VideoPositionDatabaseHelperTest.kt` (Robolectric, matching `AuditLogDatabaseHelperTest`):
    - Save/read/update position.
    - `shouldSavePosition` boundaries (`0ms`, mid-video, within `1000ms` of end, exact end, unknown duration `<= 0`).
    - `clearPosition` and `STATE_ENDED` clearing behavior.
    - `last_modified` mismatch returns `0L` and deletes stale row.
    - `onFileRenamed` migrates position to new path.
    - LRU pruning keeps at most `MAX_ENTRIES` most recent entries.
- **Verification**:
  - `./gradlew checkFileLength`
  - `./gradlew detekt`
  - `./gradlew assembleDebug`
  - `./gradlew test`

---

## 📂 Target Files & Planned Changes
1. `app/src/main/java/com/anshuman/tagstash/data/database/VideoPositionDatabaseHelper.kt` (new):
   - `SQLiteOpenHelper` singleton + synchronized in-memory cache + `shouldSavePosition`, `getPosition`, `savePosition`, `clearPosition`, `onFileRenamed`, and pruning.
2. `app/src/main/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreen.kt`:
   - Wire `VideoPositionDatabaseHelper` (`setMediaItem(mediaItem, savedPos)`, save on `ON_PAUSE`/periodic/`onDispose`/file switch, clear on `STATE_ENDED`/delete, migrate on rename).
   - Change `isMuted` to `rememberSaveable` and apply volume on `ExoPlayer`.
   - Keep file under the 500-line `checkFileLength` limit.
3. `app/src/main/java/com/anshuman/tagstash/ui/screens/MainScreen.kt`:
   - Hoist `fileListState` and `searchListState`; reset only on directory / query scope changes.
   - Remove redundant `refreshTrigger++` from `onCloseMediaPlayer`, `onNavigateToMedia`, and `onMediaPlayerSettingsClick`.
   - Avoid setting `isLoading = true` / `isSearching = true` on same-directory / same-query refreshes.
4. `app/src/main/java/com/anshuman/tagstash/ui/components/MainScreenContent.kt` (pass through `fileListState` & `searchListState`).
5. `app/src/main/java/com/anshuman/tagstash/ui/components/MainScreenFileListView.kt`:
   - Accept `listState: LazyListState` and pass `key = { it.path }` to `items(...)`.
6. `app/src/main/java/com/anshuman/tagstash/ui/components/SearchResultsView.kt`:
   - Accept `listState: LazyListState` and pass `key = { it.path }` to `items(...)`.
7. `app/src/test/java/com/anshuman/tagstash/VideoPositionDatabaseHelperTest.kt` (new):
   - Comprehensive Robolectric unit tests for SQLite persistence, boundary rules, rename migration, stale invalidation, and pruning.
8. `.ai/BACKLOG.md`:
   - Remove resolved State management issues once verified/done.
