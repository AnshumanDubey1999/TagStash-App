# TagStash Architecture

Quick map of the codebase under `app/src/main/java/com/anshuman/tagstash/` so new sessions can orient quickly without re-scanning every file.

## Layer Overview

```text
app/src/main/java/com/anshuman/tagstash/
├── MainActivity.kt               # Single-activity Compose entry point
├── data/
│   ├── clipboard/
│   │   └── ClipboardManager.kt   # In-memory Cut/Copy clipboard state
│   ├── database/
│   │   ├── AuditLogDatabaseHelper.kt     # SQLiteOpenHelper (tagstash_audit_logs.db)
│   │   └── RecycleBinDatabaseHelper.kt   # SQLiteOpenHelper (tagstash_recycle_bin.db, 1h retention)
│   ├── model/
│   │   ├── AuditLogModels.kt     # AuditActionType, AuditItemOutcome, AuditLogEntry, details
│   │   ├── FileItem.kt           # File/directory row representation
│   │   ├── FilePropertiesModels.kt
│   │   └── RecycleBinModels.kt
│   └── utils/
│       ├── AvifCoderDecoder.kt   # Coil decoder backed by avif-coder NDK library
│       ├── FileHelper.kt         # Directory listing, media type checks, formatting
│       ├── FileMetadataHelper.kt # Async EXIF & file properties extraction
│       ├── FileOperationHelper.kt# Copy, move, rename, delete, conflict handling
│       └── MainScreenActionHelper.kt # Orchestrates explorer actions with dialogs/audit logs
└── ui/
    ├── screens/
    │   ├── MainScreen.kt         # Primary file explorer screen
    │   ├── MediaPlayerScreen.kt  # Full-screen image/video viewer & playlist navigation
    │   ├── PastActionsScreen.kt  # Audit log viewer
    │   ├── RecycleBinScreen.kt   # Trashed items management & restore/delete
    │   └── SettingsScreen.kt     # Entry point to Recycle Bin & Past Actions
    ├── components/               # Reusable rows, headers, bars, views, and *Dialogs.kt bundles
    └── theme/
        └── Theme.kt              # Dark Mode Material 3 theme tokens
```

## Key Patterns & Conventions

- **500-line file limit**: Enforced by `./gradlew checkFileLength` and Detekt `LargeClass`. Large screens delegate UI slices and modals to dedicated files in `ui/components/` (e.g., `MainScreenContent.kt`, `MainScreenDialogs.kt`, `MainScreenFileListView.kt`, `MediaPlayerTopBar.kt`, `MediaPlayerBottomControls.kt`, `MediaPlayerDialogs.kt`, `RecycleBinDialogs.kt`).
- **Database pattern**: Singleton `SQLiteOpenHelper` classes with `getInstance(context)` and `Dispatchers.IO` suspend helpers (`withContext(Dispatchers.IO)`). No Room / annotation processors are used.
- **File operations & audit logging**: Copy/Cut/Paste, Rename, Delete, Restore, and Recycle Bin auto-purge record structured entries in `AuditLogDatabaseHelper` (with JSON-serialized per-item outcomes in `items_json`).
- **Recycle Bin**: Soft-deleted items are stored in `tagstash_recycle_bin.db` with `RETENTION_DURATION_MS = 3600_000L` (1 hour). Expired items are purged automatically and logged.
- **Media Player**: Supports images (Coil + GIF + `AvifCoderDecoder`) and videos (Media3 ExoPlayer with `app/src/main/res/layout/player_view_texture.xml` `TextureView` for pinch/pan zoom). Accepts a playlist of sibling media files (from either a directory listing or search results) and propagates Rename/Delete/Cut/Copy updates back to the caller.
- **Search flow**: `SearchDialog` → recursive scan with progress → `SearchHeaderBar` + `SearchResultsView` (`SearchResultItem`). Media results open directly into `MediaPlayerScreen` using the filtered search matches as the playlist.

## Configuration & Tests

- **Manifest**: `app/src/main/AndroidManifest.xml` — declares `MANAGE_EXTERNAL_STORAGE` and `FileProvider` (`com.anshuman.tagstash.fileprovider`).
- **Linting**: `config/detekt/detekt.yml` (`build.maxIssues: 0`).
- **CI/Release**: `.github/workflows/ci.yml` (`checkFileLength`, `detekt`, `assembleDebug`, `test`, uploads reports & Roborazzi artifacts with `if: always()`) and `.github/workflows/release.yml` (keystore-signed release builds).
- **Tests** (`app/src/test/java/com/anshuman/tagstash/`):
  - Unit / Robolectric: `AuditLogDatabaseHelperTest`, `ClipboardManagerTest`, `FileHelperTest`, `FileMetadataHelperTest`, `FileOperationHelperTest`, `RecycleBinDatabaseHelperTest`.
  - Compose / Roborazzi UI: `ui/screens/MainScreenTest`, `ui/screens/MediaPlayerScreenTest`.
  - Fixtures: `app/src/test/resources/testData/` (images including `.avif`/`.gif`/`.webp`/`.png`/`.jpg`, and `.mp4` videos).
