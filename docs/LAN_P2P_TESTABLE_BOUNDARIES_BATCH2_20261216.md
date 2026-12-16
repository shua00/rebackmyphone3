# LAN P2P testable boundaries — Batch 2 (2026-12-16)

## Scope and branch boundary

- Work branch: `test/lan-p2p-log3776-recovery-20261215`
- Tested code commit: `8d3a512f80bb924d1da67aef686568169f3bd98c`
- CI: Build APK Run #3959, `49753151273`, completed successfully (10/10 jobs).
- No production branch changes, no runtime behavior change intended in this batch, and no server2/rescue2 changes.
- PR #10 remains draft/open and unmerged. Its current base is `test/lan-multipath-unified-repair-20261213`; this batch did not change PR targeting or merge state.

## What was made testable

### 1. Selective-repeat fragment window arithmetic

Added `LanChatFragmentWindowPolicy` and routed `TrackingService.advanceLanChatFragmentWindow()` through it.

The extracted policy covers:
- first missing ACK bit;
- whether the missing bit is at an 8-fragment window boundary;
- clamped end of the next window;
- whether a fragment index is missing.

Tests cover an interior hole at index 6, boundary index 8, the final partial window at 517 fragments, and the all-ACKed bitmap.

This is a behavior-preserving extraction only. It does **not** solve retransmission of an interior hole: index 6 still does not advance the next window. The production retry planner's ability to resend that hole remains for the next implementation batch.

### 2. Receiver full-session read instrumentation

Added a `FragmentSessionLoader` seam to `LanChatFragmentReceiveCoordinator`.
- The production overload delegates directly to `store::loadIncomingFragments`.
- Tests can wrap that exact SQLite read without subclassing the final `LanChatStore`.
- No read scheduling or assembly behavior was changed.

The 517-fragment characterization test drives every fragment through the production coordinator and records:
- full-session reads: **517**
- cumulative rows returned: **133,903** (1 + 2 + ... + 517)
- Inbox commits: **1**
- final `chat.ack`: **1**

This quantitatively confirms the current repeated full-session read pattern. It is not a performance benchmark and does not yet include wall-clock/SQLite query timing. Receiver optimization remains outstanding.

### 3. Outbox eligible-selection boundary

Added `LanChatOutboxEligibilityPolicy.selectEligibleMessageIds()` and unit tests proving that deferred/offline rows do not consume the bounded batch slots ahead of an eligible message.

Important boundary: this policy is currently a pure selection seam and is **not yet wired into** `retryPendingLanChatMessages()`. Therefore it does not claim to fix the observed Outbox scan burst or prove production batch fairness. Runtime integration and end-to-end scheduling tests remain outstanding.

## CI evidence

Run #3959: https://github.com/shua00/rebackmyphone3/actions/runs/49753151273

- All 10 jobs completed successfully.
- Android `testDebugUnitTest`, `assembleDebug`, and slim `assembleRelease -PincludeDiagnostics=false` succeeded.
- Python suite: 737 tests, 2 skipped.
- Windows/Linux three-node simulator, Windows Socket Binding, Windows Server2 lifecycle, Windows/Ubuntu Rescue2 simulator, and Armbian minimal package all passed.
- Android artifact: `app-diagnostic-and-slim-apks`, artifact ID `16978337344`, 916,128 bytes.
- Armbian artifact: `server2-armbian-minimal-candidate`, artifact ID `16978110363`, 123,281 bytes.

Intermediate CI runs failed while this batch was being assembled: the Python source contract still asserted the old inline fragment-window expression and coordinator overload, and an initial query-counter test attempted to subclass final `LanChatStore`. The source contract was updated to follow the extracted policy/loader boundary, and the counter now wraps the loader. Run #3959 is the final full CI result on the tested code SHA.

## Remaining work (not accepted as complete)

1. Prove an authenticated ACK with an interior missing fragment causes that exact fragment to be retransmitted without resending ACKed fragments or consuming the wrong retry budget.
2. Optimize receiver assembly so partial arrivals do not repeatedly materialize the complete fragment session; retain duplicate/final-ACK recovery and Inbox-before-final-ACK ordering.
3. Integrate per-message/per-target eligibility into the real Outbox scheduler, including fairness beyond the first nine selected rows, while preserving fixed recipient snapshots and authenticated recovery semantics.
4. Re-run full CI, then verify on ZTE/Note8/Redmi 4X. CI success is not real-device acceptance.

## Acceptance statement

Batch 2 establishes testable boundaries and a quantified receiver read-amplification baseline. It does not claim that long-message delivery, missing-fragment recovery, receiver efficiency, or Outbox fairness has been fixed. Production Stage 0 remains not passed.
