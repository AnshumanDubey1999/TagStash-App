# Specification: 038-r8-app-optimization

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- TagStash's `release` build type in `app/build.gradle.kts` currently sets `isMinifyEnabled = false` and leaves `app/proguard-rules.pro` completely commented out.
- Because the app includes `androidx.compose.material:material-icons-extended`, unshrunk release APKs ship thousands of unused icon classes and unoptimized bytecode.
- Enabling R8 (`isMinifyEnabled = true`) + resource shrinking (`isShrinkResources = true`) in `release` (using AGP's bundled R8 in `8.13.2` and `proguard-android-optimize.txt`) reduces APK size and improves startup and runtime performance.

---

## 📋 Q&A & Assumptions
- **Q**: Should R8 be enabled for `debug` builds?
  - **A**: No — keep `debug` unoptimized for fast incremental builds and easy debugging. Enable R8 only for `release`.
- **Q**: Should `isShrinkResources = true` be enabled alongside `isMinifyEnabled = true`?
  - **A**: Yes (*assumption* — confirm during review).
- **Q**: Should we preserve readable stack traces and R8 mapping files for release builds?
  - **A**: Yes — enable `-keepattributes SourceFile,LineNumberTable` (and `-renamesourcefileattribute SourceFile`) in `proguard-rules.pro`, and attach/upload `app/build/outputs/mapping/release/mapping.txt` in `.github/workflows/release.yml` as a workflow artifact (not attached to the public GitHub Release asset list unless desired).
- **Q**: Which TagStash-specific areas need defensive rules or explicit release smoke-testing?
  - **A**:
    1. **SQLite-persisted enums**: `AuditLogDatabaseHelper.kt` calls `AuditActionType.valueOf(...)` and `AuditItemOutcome.valueOf(...)` on strings stored in SQLite; keep those enum constants explicitly so persisted audit history can never break.
    2. **`io.github.awxkee:avif-coder:2.2.0` (NDK/JNI)**: Native code invokes Java/Kotlin classes via JNI; verify consumer rules are sufficient on a real release build and add keep rules only if needed.
    3. **Media3 / ExoPlayer & Coil**: Rely on shipped consumer ProGuard rules and smoke-test video/image/GIF playback on release.
- **Q**: How should CI verify R8 if release signing secrets aren't available on PRs?
  - **A**: Keep `.github/workflows/ci.yml` debug-only; R8 runs in `.github/workflows/release.yml` and is verified locally with a temporary throwaway keystore in `/tmp/` (never committed).

---

## 🎯 Feature Requirements
- **Enable R8 & Resource Shrinking in `app/build.gradle.kts`**:
  - In `buildTypes.release`:
    - Set `isMinifyEnabled = true`
    - Set `isShrinkResources = true`
    - Keep `getDefaultProguardFile("proguard-android-optimize.txt")` and `"proguard-rules.pro"`
    - Keep `signingConfig = signingConfigs.getByName("release")`
- **Update `app/proguard-rules.pro`**:
  - Uncomment `-keepattributes SourceFile,LineNumberTable` and `-renamesourcefileattribute SourceFile` for de-obfuscatable crash stack traces.
  - Add explicit keep rules for SQLite-persisted enums used via `valueOf(...)`:
    - `com.anshuman.tagstash.data.model.AuditActionType`
    - `com.anshuman.tagstash.data.model.AuditItemOutcome`
  - Add minimal keep rule(s) for `com.radzivon.bartoshyk.avif.coder.**` **only** if release testing reveals missing consumer rules.
- **Preserve Mapping File in `.github/workflows/release.yml`**:
  - Upload `app/build/outputs/mapping/release/mapping.txt` via `actions/upload-artifact@v4` (retention e.g. 90 days) so any release crash can be retraced.
- **Document Decision**:
  - Add a brief entry in `.ai/DECISIONS.md` once verified and approved.

### UI / UX Changes
- None (no visual or behavioral changes intended).

### Data / Backend Changes
- No schema changes. SQLite enum names remain preserved under R8.

### Android-Specific Requirements
- Release APK must remain installable with the existing release keystore signing config.
- `AndroidManifest.xml` (`MANAGE_EXTERNAL_STORAGE`, `FileProvider`), `player_view_texture.xml`, and `file_paths.xml` must continue working after resource shrinking.

---

## ⚠️ Edge Cases & Testing Strategy
- **APK Size Comparison**: Record `assembleRelease` APK size before and after enabling R8 (using a temporary local test keystore or the user's release keystore).
- **Release Smoke-Test Checklist (on real device / emulator)**:
  - App launch & `MANAGE_EXTERNAL_STORAGE` permission prompt.
  - Directory browsing, pull-to-refresh, icons, and search (including opening media from search results).
  - Image viewing (JPG/PNG/WEBP/GIF) and **high-res AVIF decoding** (`AvifCoderDecoder` JNI).
  - Video playback (`TextureView` layout), audio/mute, loop, fast-forward, pinch-to-zoom & pan.
  - Cut/Copy/Paste, Rename, Delete → Recycle Bin → Restore, and **Past Actions audit log** (reading persisted `AuditActionType` / `AuditItemOutcome` values).
  - File properties dialog (EXIF extraction) and `FileProvider` "Open with".
- **R8 Warning / Missing-Rule Inspection**:
  - Review build output for any `R8: Missing class` warnings and check `app/build/outputs/mapping/release/missing_rules.txt` if generated.
- **Verification Commands**:
  - `./gradlew checkFileLength`
  - `./gradlew detekt`
  - `./gradlew assembleDebug`
  - `./gradlew test`
  - `./gradlew assembleRelease` (with local keystore env vars / props — never committed)

---

## 📂 Target Files & Planned Changes
1. `app/build.gradle.kts`:
   - Set `isMinifyEnabled = true` and `isShrinkResources = true` in `buildTypes.release`.
2. `app/proguard-rules.pro`:
   - Enable `SourceFile,LineNumberTable` + `-renamesourcefileattribute SourceFile` and add defensive keep rules for `AuditActionType` and `AuditItemOutcome` (plus `avif-coder` only if required).
3. `.github/workflows/release.yml`:
   - Upload `app/build/outputs/mapping/release/mapping.txt` as a workflow artifact.
4. `.ai/DECISIONS.md`:
   - Record R8 optimization decision once verified.
