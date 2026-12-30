# TagStash Specs Summary

Central index of all specifications in [`specs/`](specs/), their current status, and a one-line summary.

> Keep this file updated whenever a spec is created or transitions between `TODO`, `IN_PROGRESS`, and `DONE` (see [AGENTS.md](AGENTS.md)).

## Status Overview

| Status | Count |
|---|---|
| `TODO` | 0 |
| `IN_PROGRESS` | 1 |
| `DONE` | 40 |
| **Total** | **41** |

## All Specifications

| # | Spec | Status | Summary |
|---|---|---|---|
| 001 | [001-file-explorer.md](specs/001-file-explorer.md) | `DONE` | Core file explorer with `MANAGE_EXTERNAL_STORAGE` permission handling, starting at `/storage/emulated/0` and listing files/subdirectories. |
| 002 | [002-visual-ui-testing.md](specs/002-visual-ui-testing.md) | `DONE` | Visual/screenshot testing framework for Compose layouts and interaction flows (permission screen, directory explorer). |
| 003 | [003-image-viewer.md](specs/003-image-viewer.md) | `DONE` | Dedicated full-screen in-app image viewer for PNG, JPG, JPEG, WEBP, GIF, and BMP files. |
| 004 | [004-video-player.md](specs/004-video-player.md) | `DONE` | Extends the in-app media player with video playback (MP4, MKV, etc.) and unified left/right sibling navigation. |
| 005 | [005-rotation-support.md](specs/005-rotation-support.md) | `DONE` | Preserves active directory path and media player state across screen rotations and configuration changes. |
| 006 | [006-app-metadata.md](specs/006-app-metadata.md) | `DONE` | Configures density-specific launcher icons, app versioning, and README metadata. |
| 007 | [007-ci-pipeline.md](specs/007-ci-pipeline.md) | `DONE` | Upgrades compilation target to Java 17 and sets up GitHub Actions CI workflow. |
| 008 | [008-release-pipeline.md](specs/008-release-pipeline.md) | `DONE` | Adds manual `workflow_dispatch` GitHub Actions release pipeline and initial release APK signing config. |
| 009 | [009-video-playback-fixes.md](specs/009-video-playback-fixes.md) | `DONE` | Fixes video autoplay state sync bugs in `MediaPlayerScreen` when binding listeners and loading new videos. |
| 010 | [010-image-rendering-and-zoom.md](specs/010-image-rendering-and-zoom.md) | `DONE` | Fit-to-screen image rendering (`ContentScale.Fit`) and pinch/pan zoom support (`1.0f`–`5.0f`). |
| 011 | [011-video-zoom-support.md](specs/011-video-zoom-support.md) | `DONE` | Switches video player to `TextureView` (`player_view_texture.xml`) to enable zoom support matching images (`1.0f`–`5.0f`). |
| 012 | [012-keep-screen-awake.md](specs/012-keep-screen-awake.md) | `DONE` | Keeps screen awake while video is actively playing and pauses playback when backgrounded. |
| 013 | [013-flexible-filename-display.md](specs/013-flexible-filename-display.md) | `DONE` | Improves filename text layout in `FileRowItem` for flexible, readable display. |
| 014 | [014-pull-to-refresh.md](specs/014-pull-to-refresh.md) | `DONE` | Adds Material 3 `PullToRefreshBox` to refresh directory contents below the breadcrumbs bar. |
| 015 | [015-avif-support.md](specs/015-avif-support.md) | `DONE` | Recognizes `.avif` files as images with emerald/green image icons in file explorer listings. |
| 016 | [016-media-preloading.md](specs/016-media-preloading.md) | `DONE` | Caches image dimensions and preloads neighboring media items in `MediaPlayerScreen`. |
| 017 | [017-high-res-avif-support.md](specs/017-high-res-avif-support.md) | `DONE` | Integrates `io.github.awxkee:avif-coder:2.2.0` into Coil for decoding high-resolution AVIF images. |
| 018 | [018-file-properties-dialog.md](specs/018-file-properties-dialog.md) | `DONE` | Adds long-press context menu and `FileMetadataHelper` to display detailed file properties and EXIF/extended metadata. |
| 019 | [019-top-app-bar-menu.md](specs/019-top-app-bar-menu.md) | `DONE` | Adds 3-dot overflow menu (`MoreVert`) to the explorer top bar (`BreadcrumbsBar`/`MainScreen`) and `MediaPlayerScreen`. |
| 020 | [020-file-selection-mode.md](specs/020-file-selection-mode.md) | `DONE` | Adds multi-file selection mode triggered from the 3-dot menu or item long-press menu. |
| 021 | [021-cut-copy-paste-clipboard.md](specs/021-cut-copy-paste-clipboard.md) | `DONE` | Introduces in-memory `ClipboardManager` with Cut, Copy, and Clipboard menu actions in `MediaPlayerScreen`. |
| 022 | [022-expanded-cut-copy-paste-fab.md](specs/022-expanded-cut-copy-paste-fab.md) | `DONE` | Extends Cut/Copy/Paste support to file rows (`FileRowItem`) and adds expanded clipboard FAB actions. |
| 023 | [023-settings-and-past-actions-audit-log.md](specs/023-settings-and-past-actions-audit-log.md) | `DONE` | Adds Settings screen and SQLite-backed `audit_logs` table (`AuditLogDatabaseHelper`) for tracking past file actions. |
| 024 | [024-release-keystore-signing.md](specs/024-release-keystore-signing.md) | `DONE` | Configures release keystore signing in `app/build.gradle.kts` via environment variables or Gradle properties. |
| 025 | [025-file-deletion-and-recycle-bin.md](specs/025-file-deletion-and-recycle-bin.md) | `DONE` | Adds file deletion with Recycle Bin backing and related audit log models/entry points. |
| 026 | [026-recycle-bin-management-and-auto-cleanup.md](specs/026-recycle-bin-management-and-auto-cleanup.md) | `DONE` | Adds Recycle Bin screen under Settings with item count, management actions, and auto-cleanup. |
| 027 | [027-media-player-delete-navigation.md](specs/027-media-player-delete-navigation.md) | `DONE` | Automatically advances to the next/neighboring media item when deleting a file inside `MediaPlayerScreen`. |
| 028 | [028-file-rename.md](specs/028-file-rename.md) | `DONE` | Adds file/folder rename support with audit log integration and explorer context menu entry points. |
| 029 | [029-recycle-bin-auto-purge-audit-logging.md](specs/029-recycle-bin-auto-purge-audit-logging.md) | `DONE` | Automatically purges expired Recycle Bin items (after 1-hour retention) and logs auto-purge events to the audit log. |
| 030 | [030-file-operation-progress-indicator.md](specs/030-file-operation-progress-indicator.md) | `DONE` | Adds `OperationProgressDialog` showing progress bar, counters, percentage, and current filename during paste/file operations. |
| 031 | [031-ci-test-report-artifacts.md](specs/031-ci-test-report-artifacts.md) | `DONE` | Uploads unit test reports, XML results, and Roborazzi screenshots with `if: always()` in CI. |
| 032 | [032-branch-workflow-and-ci.md](specs/032-branch-workflow-and-ci.md) | `DONE` | Establishes branch-and-PR workflow rules, CI concurrency cancellation, and `.github/pull_request_template.md`. |
| 033 | [033-folder-search-filter.md](specs/033-folder-search-filter.md) | `DONE` | Adds Search dialog from the overflow menu with recursive scanning, progress loader, and relative-path results view. |
| 034 | [034-linting-and-quality-rules.md](specs/034-linting-and-quality-rules.md) | `DONE` | Integrates Detekt linting with a 500-line file length limit (excluding tests), Kotlin/Compose rules, and CI enforcement. |
| 035 | [035-search-results-media-playback.md](specs/035-search-results-media-playback.md) | `DONE` | Makes search results interactive with full-screen `MediaPlayerScreen` playlist navigation and synchronized file operations. |
| 036 | [036-fix-media-preloading.md](specs/036-fix-media-preloading.md) | `DONE` | Restores media preloading, adds singleton `MediaImageLoader` (`AvifCoderDecoder` ordered first), shares request builder for cache hits, and preloads while viewing videos. |
| 037 | [037-fix-zoom-and-pan.md](specs/037-fix-zoom-and-pan.md) | `DONE` | Fixes stale `pointerInput` closures for image/video zoom & pan, adds pinch-centroid zooming via shared `MediaZoomGesture`, and reads video dimensions from ExoPlayer `onVideoSizeChanged`. |
| 038 | [038-r8-app-optimization.md](specs/038-r8-app-optimization.md) | `DONE` | Enables R8 code shrinking/optimization and `isShrinkResources` for release builds, adds defensive ProGuard rules, and archives `mapping.txt` in release CI. |
| 039 | [039-state-management-fixes.md](specs/039-state-management-fixes.md) | `DONE` | Persists video playback positions across rotation, exit/reopen, and app kills via `VideoPositionDatabaseHelper` (SQLite), preserves `isMuted`, and keeps explorer/search scroll position on file open/close. |
| 040 | [040-video-seek-back-10s.md](specs/040-video-seek-back-10s.md) | `DONE` | Adds a symmetric back 10s rewind button (`Icons.Default.FastRewind`) to video player bottom controls with safe `computeSeekPosition` clamping. |
| 041 | [041-media-viewer-boundary-warning.md](specs/041-media-viewer-boundary-warning.md) | `IN_PROGRESS` | Shows a themed auto-dismissing slate card + directional indigo edge glow (`Already at the first item` / `Already at the last item` / `Only item in this list`) when tapping past media viewer boundaries instead of toggling overlays. |
