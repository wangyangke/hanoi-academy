<!-- pico-cli:plugin-context:pico-spatial-agentic-tools:start -->
## Plugin Context

Also read `./PICO-SPATIAL-AGENTIC-TOOLS.AGENTS.md` for PICO Spatial plugin guidance.
<!-- pico-cli:plugin-context:pico-spatial-agentic-tools:end -->

<!-- pico-cli:plugin-context:pico-general-agentic-tools:start -->
## Plugin Context

Also read `./PICO-GENERAL-AGENTIC-TOOLS.AGENTS.md` for PICO Spatial plugin guidance.
<!-- pico-cli:plugin-context:pico-general-agentic-tools:end -->

## Project navigation

- Keep the children's Hanoi rules and saved rounds in `core` and `GameStore`; all store events run on the UI thread.
- `BoardWindowLifecycle` is mounted only by the main board. Hidden/stopped boards pause teaching and replay and cancel dragging. Auxiliary-window focus changes preserve playback; returning preserves position and requires a player action to resume.
- `BoardVolume` owns scene resources. `DiskHover` controls SDK aim feedback on selectable top rings; `DropTarget` shares preview and release decisions. Preserve these separate feedback stages.
- `core/RingMotion` owns render-only release/return interpolation. Center above the rod before descending; new grabs interrupt their own landing, and reset/undo/replay discard stale flights. Keep move commits and scoring in `GameStore`; the native frame clock runs only while a ring is settling.
- `RingDragSession` adapts SDK drag callbacks. SDK cancellation preserves a token-invalidated interrupted pose in `GameStore`; regrab resumes it, existing station/cancel actions resolve it. Only deliberate release/placement commits a move. Lifecycle/reset/replay cancellation still discards the grab. Keep stalled-grab guidance suppressed and do not mistake interruption for a rule/placement failure.
- `WorkspaceWindows` declares the linked support windows and keeps replay timing owned by the board.
- `core/StallGuidance` judges idle time and typed failures without judging legal detours. `GameStore` owns gentle voice requests and a single-speaker claim; `GentleGuidancePlayback` is mounted only by the Hanoi board. Suppress reminders during busy/hidden/muted states and other games; ordinary encouragement never calls `showHint` or changes independent rewards.
- Build with `./gradlew :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`. Select a compatible PICO target explicitly for Android instrumentation; `pico-cli shell` has a short timeout, so use Gradle connected tests for full audio lessons.
- Tests use isolated preferences. Keep normal player saves intact. Semantic clicks, SDK component checks and PixelCopy control previews do not prove physical gaze/pinch accuracy or XR compositor visibility.
- For release evidence and pending headset checks, read `docs/verification.md`. For tooling setup and SDK decisions, read `docs/pico-official-guide-review.md`; local plugin installation and current-session MCP activation are distinct checks.
