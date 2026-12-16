# LAN P2P long-message and Outbox regression batch 1

Date: 2026-12-16  
Branch: `test/lan-p2p-log3776-recovery-20261215`  
Scope: test-only characterization and regression coverage. No runtime source, protocol, schema, recipient snapshot, or production branch changes.

## Automated coverage added

1. **517-fragment receive completion** — `LanChatFragmentReceiveCoordinatorTest.maximumScale517FragmentMessageCommitsOnlyAfterEveryPartAndAcksOnce`
   - Uses the reported 517-fragment scale.
   - Persists all but an interior fragment through the durable fragment store, then delivers the missing part through the production receive coordinator.
   - Asserts no Inbox commit and no final `chat.ack` before the hole is filled.
   - Keeps the test bounded: it does not repeatedly invoke the known full-session read on all 517 arrivals.
   - Asserts exactly one Inbox commit and final ACK after completion.
   - Replays a completion probe and verifies final ACK recovery without a second Inbox commit.

2. **517-fragment selective ACK ledger** — `LanChatRecoveryConcurrencyIntegrationTest.fragmentAckBitmapPersists517PartInteriorHoleAndDuplicateOutOfOrderAcks`
   - Persists ACKs on both sides of missing index 6.
   - Verifies later out-of-order ACKs and duplicate ACK idempotence.
   - Verifies the interior hole remains unacknowledged and does not imply whole-target delivery.
   - Reopens SQLite and verifies the 517-bit ACK bitmap is unchanged.

## Audited behavior retained as constraints

- Final `chat.ack` remains gated on durable Inbox commit.
- Fragment ACK bitmap remains per fixed recipient and survives store restart.
- An interior missing fragment must remain distinguishable from later ACKed fragments.
- Completion probes must recover a lost final ACK without recreating a partial fragment session.
- The frozen recipient snapshot and target-level ACK state must not be widened or rewritten by retries.

## Explicit gaps carried to the next test-harness step

These are not claimed as passed by the two tests above:

1. **Sender window orchestration:** no current test invokes the production ACK ingress → `scheduleLanChatFragmentWindowAdvance` → `advanceLanChatFragmentWindow` path and observes selective resend of the missing index 6/7. The store bitmap test validates durable state only; it does not prove sender advancement or retransmission.
2. **Receiver query-cost assertion:** the current coordinator calls `loadIncomingFragments` during each receive. A deterministic query-count test needs an injectable store/read seam or a narrow instrumentation hook. No runtime instrumentation was added in this test-only batch.
3. **Outbox target eligibility and fairness:** current tests cover retry timing/backoff policy, but do not execute the global pending-row selection loop with mixed reachable/offline messages and a queue larger than the 9-message per-wake processing cap. A testable pure selector or service-level seam is required before claiming starvation prevention.
4. **Full Android/Python/Windows/Linux/Armbian regression:** CI must complete on the resulting commit before this batch is accepted.

## Acceptance boundary

This batch adds large-message receiver and durable fragment-ACK ledger coverage only. It does not fix the observed 517-fragment stall, reduce packet prebuild cost, optimize receiver reads, or change Outbox scheduling. Those require separate, test-driven implementation after the missing production-path test seams are made explicit.
