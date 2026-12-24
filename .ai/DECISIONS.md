# Architectural Decisions (ADRs)

Short record of *why* non-obvious technical choices exist in TagStash, so future sessions don't accidentally reverse them.

| Decision | Context / Why | Reference |
|---|---|---|
| **`MANAGE_EXTERNAL_STORAGE` over scoped storage / `READ_MEDIA_*`** | TagStash is a general local file explorer requiring directory browsing, rename, move, copy, and delete across arbitrary paths under `/storage/emulated/0`. | Spec `001`, `AndroidManifest.xml` |
| **Direct `SQLiteOpenHelper` instead of Room** | Audit logs and Recycle Bin are small, self-contained single-table stores; `SQLiteOpenHelper` avoids Room/KSP setup overhead and keeps builds fast. | Specs `023`, `025`, `data/database/` |
| **`TextureView` instead of `SurfaceView` for video** | Required so ExoPlayer video surfaces support Compose zoom/pan transforms (`1.0f`–`5.0f`) consistently with images. | Spec `011`, `player_view_texture.xml` |
| **`io.github.awxkee:avif-coder:2.2.0` NDK decoder** | Default Coil/Android decoding struggled with high-resolution `.avif` files; custom `AvifCoderDecoder` provides reliable high-res AVIF support. | Specs `015`, `017` |
| **500-line production file cap + Detekt (`maxIssues: 0`)** | Prevents monolithic Compose screens/helpers and enforces decomposition into `ui/components/` and `*Dialogs.kt` files. Enforced by `checkFileLength` and CI. | Spec `034`, `app/build.gradle.kts`, `config/detekt/detekt.yml` |
| **1-hour Recycle Bin retention with auto-purge audit logs** | Balances accidental-delete recovery against local storage consumption, while keeping an audit trail when items expire. | Specs `025`, `026`, `029` |
| **Java 17 bytecode target, JDK 21 on CI** | Targets Java 17 (natively supported by `minSdk 33`) while CI runs on Temurin JDK 21. | Spec `007`, `.github/workflows/ci.yml` |
| **`ReleaseUnitTest` disabled** | Prevents redundant test execution across release variants; unit and Roborazzi tests run on debug. | `app/build.gradle.kts` |
| **Pinned `kotlin-stdlib:2.0.21` + `-Xskip-metadata-version-check`** | Resolves transitive Kotlin stdlib/metadata mismatches across current Compose/decoder/test dependencies. Do not remove without full build + test verification. | `app/build.gradle.kts` |
| **Branch-and-PR workflow (never commit to `main`)** | Agents work on `<spec-num>-<short-description>` branches with `[NNN]` commit prefixes; user owns pushing, PR creation, review, and merge. | Spec `032`, `AGENTS.md` |
| **R8 + resource shrinking enabled on `release` only** | Shrinks unused code/resources (notably `material-icons-extended`) and optimizes release bytecode while keeping `debug` builds and PR CI fast. Archives `mapping.txt` in release CI and keeps SQLite-persisted audit enums explicitly. | Spec `038`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `.github/workflows/release.yml` |
