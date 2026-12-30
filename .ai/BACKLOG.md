# TagStash Backlog

Parking lot for rough ideas before discussing requirements and promoting them to numbered specs in [`.ai/specs/`](specs/) (tracked in [SPECS_SUMMARY.md](SPECS_SUMMARY.md)).

## Features
- **Media viewer boundary warning**: Show a warning popup when trying to navigate past the last item or before the first item in the media viewer.
- **Media strip scrubber**: Show a horizontal scrollable strip just above the media player controls to jump directly between media items.
- **Tagging**:
  - Add a way to attach tags to a file; store tags both in memory and in file metadata.
  - Update search to match against tags.
  - Support adding tags to multiple files at once.

## Issues
- *(None currently — add bugs or regressions here.)*

## Suggested Hygiene Items
- Clean up stale absolute paths (`file:///Users/personal/...`) in older spec files if ever revisited.
