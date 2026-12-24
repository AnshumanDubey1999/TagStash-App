# Workspace Rules & Instructions: TagStash

This file defines the project-scoped rules, constraints, and development guidelines for **TagStash**, an Android application designed for local file exploration, media viewing/playback, and tag-based organization.

See also:
* [SPECS_SUMMARY.md](SPECS_SUMMARY.md) — Status overview and index of all specifications.
* [ARCHITECTURE.md](ARCHITECTURE.md) — Codebase layout, layers, and key runtime flows.
* [GIT_WORKFLOW.md](GIT_WORKFLOW.md) — Branch naming, commit format, safety guardrails, and PR hand-off rules.
* [SPEC_TEMPLATE.md](SPEC_TEMPLATE.md) — Standard template for new specifications.
* [DECISIONS.md](DECISIONS.md) — Architectural decisions and rationale (ADRs).
* [BACKLOG.md](BACKLOG.md) — Parking lot for ideas not yet promoted to specs.

---

## 🛠️ Technology Stack
1. **Platform & Language**: Android (Min SDK 33, Target/Compile SDK 36), Kotlin (JVM target 17; `kotlin-stdlib` pinned to `2.0.21` with `-Xskip-metadata-version-check`)
2. **UI Framework**: Jetpack Compose (Material Design 3, `material-icons-extended`, Compose state management)
3. **Database & Storage**: Direct Android `SQLiteOpenHelper` databases (no Room):
   * `AuditLogDatabaseHelper` (`tagstash_audit_logs.db`) for past file operations
   * `RecycleBinDatabaseHelper` (`tagstash_recycle_bin.db`) for soft-deleted items (1-hour retention)
4. **Media Handling**:
   * **Images**: Coil (`coil-compose`, `coil-gif`) + `io.github.awxkee:avif-coder:2.2.0` NDK decoder for high-res AVIF (`AvifCoderDecoder.kt`)
   * **Metadata**: `androidx.exifinterface` via `FileMetadataHelper`
   * **Audio & Video**: Jetpack Media3 (ExoPlayer + `media3-ui` using `TextureView` for zoom support)
5. **Concurrency & Reactivity**: Kotlin Coroutines & Flow / Compose state
6. **Testing & Quality**:
   * **Unit & UI/Screenshot Tests**: JUnit 4, Robolectric, Compose UI Test, **Roborazzi** (`ReleaseUnitTest` is disabled)
   * **Static Analysis**: **Detekt** (`config/detekt/detekt.yml`, `maxIssues: 0`)
   * **File Size Guardrail**: Custom Gradle task `checkFileLength` enforcing a 500-line cap (non-empty, non-comment) on production Kotlin files in `app/src/main/java/`

---

## ⚙️ Environment & Commands
* **Build System**: Gradle (Kotlin DSL)
* **CI Runtime**: JDK 21 on GitHub Actions (`.github/workflows/ci.yml`); compiles targeting Java 17
* **Common Commands**:
  * **Compile Debug**:
    ```bash
    ./gradlew compileDebugKotlin
    ```
  * **File Length Check (500-line limit)**:
    ```bash
    ./gradlew checkFileLength
    ```
  * **Static Analysis (Detekt)**:
    ```bash
    ./gradlew detekt
    ```
  * **Run Unit & Screenshot Tests**:
    ```bash
    ./gradlew test
    ```
  * **Build Debug APK**:
    ```bash
    ./gradlew assembleDebug
    ```
  * **Full Quality Check (includes `checkFileLength` & `detekt`)**:
    ```bash
    ./gradlew check
    ```

---

## 🎨 Design System & Aesthetics
* **Theme**: Modern, elegant Dark Mode by default using Material Design 3 tokens. Deep Slate/Charcoal background (`#121212` / `#1E1E1E`), Indigo/Violet accent colors, and Glassmorphic/Semi-transparent overlays for media player controls.
* **Typography**: Clean, modern system fonts.
* **Layouts**:
  * Adaptive Grid and List views for file browsing.
  * Rich media preview cards with thumbnail generation.
  * Immersive full-screen viewer/player with overlay controls for video/audio.
* **Icons**: Standard Material Icons for file types (Folder, Image, Video, Audio, Generic File, Tag). Clear visual differentiation between folders and files.
* **Interactions**: Smooth touch transitions, state-driven animations, quick filter/search actions, and pull-to-refresh.

---

## 🚀 Development Principles
1. **Android Permission Management**:
   * TagStash is a full local file explorer and uses **`android.permission.MANAGE_EXTERNAL_STORAGE`** (All Files Access) declared in `AndroidManifest.xml`.
   * Redirect users to System Settings to grant All Files Access when missing, and provide a clear explanation UI (`PermissionRequestView.kt`).
   * Share file URIs safely using `FileProvider` (`com.anshuman.tagstash.fileprovider`).
2. **Robustness & Edge Cases**:
   * Handle permission denial gracefully with `PermissionRequestView.kt` or empty/error states.
   * Address file exploration edge cases: missing directories, restricted system directories, zero-byte/broken media files, file names with special characters, name conflicts (`ConflictResolutionDialog`), and large directories.
3. **Concurrency & Performance**:
   * Offload disk I/O, recursive search, metadata extraction, and SQLite operations to background threads via `Dispatchers.IO`.
   * Keep production Kotlin files under 500 lines (`checkFileLength`) by decomposing screens into focused components and `*Dialogs.kt` files.
4. **Testing**:
   * Write JUnit/Robolectric unit tests for file operations, metadata helpers, clipboard, and SQLite helpers.
   * Write Compose UI / Roborazzi screenshot tests for screens and key interaction flows (test fixtures live under `app/src/test/resources/testData/`).
5. **Git Commits & Branching**:
   * **Never commit or push directly to `main`**; pushing, PRs, reviews, and merges are user-only.
   * Follow [GIT_WORKFLOW.md](GIT_WORKFLOW.md) for branch naming, commit prefixes (`[NNN]` / `[DOCS]` / `[CHORE]` / `[CI]`), staging hygiene, and safety guardrails.

---

## 📋 Spec-Driven Development Workflow
When implementing new features or making significant changes:
1. **Spec Creation**:
   * Before creating the specification file in `.ai/specs/`, raise questions and explicitly flag assumptions. Discuss and resolve these with the user.
   * **File Naming**: Use three-digit prefix numbering (e.g., `.ai/specs/036-feature-name.md`).
   * **Template**: Follow [SPEC_TEMPLATE.md](SPEC_TEMPLATE.md) for consistent structure and status formatting.
   * **Preserve Comments & Questions**: Ensure all specification-related Q&A remains documented in the spec file to preserve context.
   * Add the new spec to [SPECS_SUMMARY.md](SPECS_SUMMARY.md) with status `TODO`.
2. **Spec State & Transitions**:
   * Track spec status at the top: `TODO`, `IN_PROGRESS`, or `DONE`.
   * **CRITICAL**: The state of a spec file must never be changed without explicit user permission.
   * **CRITICAL**: Code changes should only be done when a spec is in `IN_PROGRESS` state.
   * **Keep Summary Synchronized**: Whenever a spec file is created or changes state (`TODO`, `IN_PROGRESS`, `DONE`), update `.ai/SPECS_SUMMARY.md` to reflect the new status, summary, and status overview counts.
3. **Spec Style & Content**:
   * Write using short, bulleted pointers instead of long, dense text blocks.
   * Clearly list: Feature requirements, UI/UX changes, Database/Backend changes, Android-specific requirements (permissions/manifest).
   * **Edge Cases & Tests**: Detail possible failure modes, permission scenarios, and testing strategies.
   * **Expected Code Changes**: List target files to modify and a brief outline of the changes.
4. **Spec Splitting Rule**:
   * If a spec represents a change that is too large for a single implementation action, plan to split it into a separate spec focusing on the simplest possible next step first.
   * **CRITICAL**: You must ask the user for explicit permission before creating a new/split spec file.
5. **Review & Approval**: Ask the user to review the spec and provide feedback. Refine the spec file based on this feedback until the user explicitly approves it.
6. **Branch Setup & Implementation**:
   * Once approved and transitioned to `IN_PROGRESS`:
     * Update `.ai/SPECS_SUMMARY.md` with the spec's `IN_PROGRESS` status and updated overview counts.
     * Ensure `main` is updated and create/switch to the feature branch `<spec-num>-<short-description>`.
     * Implement changes incrementally, making small, focused commits on the feature branch.
7. **Post-Implementation Verification & Hand-Off**:
   * Once implementation work is finished:
     * Verify `./gradlew checkFileLength`, `./gradlew detekt`, `./gradlew assembleDebug`, and `./gradlew test` pass locally (matching CI).
     * Ensure all code changes are committed to the feature branch.
     * Request user permission to mark the spec state as `DONE` (and update `.ai/SPECS_SUMMARY.md` alongside the spec state change).
     * Provide a ready-to-use **Pull Request summary** formatted according to `../.github/pull_request_template.md` for the user to copy/paste into GitHub.
