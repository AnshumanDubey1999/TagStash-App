# TagStash Backlog

Parking lot for rough ideas before discussing requirements and promoting them to numbered specs in [`.ai/specs/`](specs/) (tracked in [SPECS_SUMMARY.md](SPECS_SUMMARY.md)).

## Features
- **Video seek back 10s**: Add a back 10 seconds button similar to the forward 10 seconds button.
- **Media viewer boundary warning**: Show a warning popup when trying to navigate past the last item or before the first item in the media viewer.
- **Tagging**:
  - Add a way to attach tags to a file; store tags both in memory and in file metadata.
  - Update search to match against tags.
  - Support adding tags to multiple files at once.

## Issues
- **Zoom & pan**: Pinch-to-zoom (in/out) is not working, and dragging while zoomed is also not working.
- **State management**:
  - Videos reset when screen orientation changes or when exiting and returning to the video.
  - File explorer scroll position resets to the top when opening a file and closing it, instead of returning to the previous position.

## Suggested Hygiene Items
- Clean up stale absolute paths (`file:///Users/personal/...`) in older spec files if ever revisited.
