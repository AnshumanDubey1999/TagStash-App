# Specification: 040-video-seek-back-10s

**Status**: IN_PROGRESS

---

## 📌 Background & Context
- Feature from [BACKLOG.md](../BACKLOG.md): Add a **back 10 seconds** button in the video player bottom controls, mirroring the existing forward 10 seconds button.
- Currently `MediaPlayerBottomControls.kt` renders `[Mute]  [Play/Pause]  [FastForward]  [Loop]` with no rewind control.

---

## 📋 Q&A & Assumptions
- **Q**: Which icon and placement should the rewind button use?
  - **A**: Confirmed — use `Icons.Default.FastRewind` (mirroring `Icons.Default.FastForward`) placed symmetrically to the left of Play/Pause: `[Mute]  [FastRewind]  [Play/Pause]  [FastForward]  [Loop]`.
- **Q**: How should bounds be clamped?
  - **A**: Clamp rewind to `>= 0L` (never negative) and guard fast-forward against unknown/unset duration (`duration <= 0L` so `C.TIME_UNSET` cannot clamp to a negative number).
- **Q**: Should seeking update the persisted position?
  - **A**: Update `currentPosition` and call `exoPlayer.seekTo(newPos)` immediately; `VideoPositionDatabaseHelper` persists it automatically via periodic tick, `ON_PAUSE`, file switch, and `onDispose` (no extra change needed, or optional immediate save if desired).
- **Q**: Should the existing `MainScreenTest.testVideoPlayerScreenWithControls` Roborazzi screenshot be checked/updated?
  - **A**: Verify via `./gradlew test` (and check whether the existing test compares screenshots against baselines).

---

## 🎯 Feature Requirements
- **Shared Seek Helper** (`MediaPlayerBottomControls.kt` or small helper):
  - `SEEK_STEP_MS = 10_000L`
  - `computeSeekPosition(currentMs: Long, deltaMs: Long, durationMs: Long): Long`:
    - Computes `target = (currentMs + deltaMs).coerceAtLeast(0L)`.
    - If `durationMs > 0L`, returns `target.coerceAtMost(durationMs)`; otherwise returns `target`.
- **`MediaPlayerBottomControls.kt`**:
  - Add `onRewind: () -> Unit` parameter (default `{}` or required alongside `onFastForward` — updating the single call site in `MediaPlayerScreen.kt`).
  - Place `IconButton(onClick = onRewind)` with `Icons.Default.FastRewind`, `contentDescription = "Rewind 10s"`, `tint = Color.White` between Mute and Play/Pause.
- **`MediaPlayerScreen.kt`**:
  - Pass `onRewind` using `computeSeekPosition(exoPlayer.currentPosition, -SEEK_STEP_MS, exoPlayer.duration)`.
  - Reuse `computeSeekPosition(exoPlayer.currentPosition, SEEK_STEP_MS, exoPlayer.duration)` for `onFastForward` as well (fixes the `C.TIME_UNSET` clamping edge case for free).

### UI / UX Changes
- Bottom controls row becomes symmetric: `[Mute]  [FastRewind]  [Play/Pause]  [FastForward]  [Loop]`.

### Data / Backend Changes
- None (no SQLite schema changes).

### Android-Specific Requirements
- None.

---

## ⚠️ Edge Cases & Testing Strategy
- **Rewinding near start** (e.g. at `4s`): Clamps cleanly to `0s`.
- **Rewinding at `0s`**: Stays at `0s`.
- **Fast-forwarding near end**: Clamps cleanly to `duration`.
- **Unknown duration (`duration <= 0L` / `C.TIME_UNSET`)**: Does not clamp to a negative value.
- **Unit tests**: Add tests for `computeSeekPosition` (rewind mid-video, rewind past `0`, rewind at `0`, forward mid-video, forward past end, unknown duration).
- **UI/Verification**:
  - `./gradlew checkFileLength`
  - `./gradlew detekt`
  - `./gradlew assembleDebug`
  - `./gradlew test`

---

## 📂 Target Files & Planned Changes
1. `app/src/main/java/com/anshuman/tagstash/ui/components/MediaPlayerBottomControls.kt`:
   - Add `SEEK_STEP_MS`, `computeSeekPosition(...)`, `onRewind`, and `Icons.Default.FastRewind` button.
2. `app/src/main/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreen.kt`:
   - Wire `onRewind` and `onFastForward` through `computeSeekPosition`.
3. `app/src/test/java/com/anshuman/tagstash/ui/screens/MediaPlayerScreenTest.kt`:
   - Add unit tests for `computeSeekPosition`.
4. `.ai/BACKLOG.md`:
   - Remove the completed Video seek back 10s feature once verified/done.
