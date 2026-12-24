# E4 Gate 1 Run 20 Forensic Review — 2026-12-24

## Verdict

Run 20 completed with failure. Build, both cold-boot AVDs, Gate 0 direct UDP echo on both guests, receiver readiness, and diagnostic upload succeeded. Gate 1 production long-message delivery did not.

- Run: https://github.com/shua00/rebackmyphone3/actions/runs/51529734769
- Run ID: `51529734769`; job ID: `159252947729`
- Branch: `integration/device-finder-mainline`
- Tested commit: `8b2417821f479136b833327b0a545b8ba58bb768`
- Artifact ID: `17745811511`, 45,932 bytes
- Artifact SHA-256: `1e4d7ec1f06576ae8486dc9b340e4c8da3dda8a2002bf73d6fee195f05361e16`

## Confirmed evidence

1. Gate 0 direct guest-to-guest UDP echo passed on sender and receiver.
2. Sender production ACK ingress socket remained present, bound, open, and current on Wi-Fi Network 100 at `:::8887`.
3. Receiver production listener remained present, bound, open, and current on Wi-Fi Network 101 at `:::8888`.
4. Receiver logs explicitly record receiving production `peer.hello` from sender `10.0.2.17:8887`, then transmitting `peer.ack` to that endpoint. Thus at least production discovery/control UDP reaches the receiver and the receiver's response path executes.
5. Sender Outbox assertion failed:
   - target status `sent`; attempts 6
   - last attempted and last sent endpoint `10.0.2.16:8888`
   - ACK bitmap `000000000`, expected `111111111`
   - ACK ingress failure empty; socket/path/resource owner/route binding all current.
6. Receiver did not commit the target message to its own SQLite Inbox.

## Route-admission timing signal

Sender's captured recent logs show alternating Outbox attempts with different route-admission snapshots:
- At 06:51:28, fixed target 1, route candidate 1, build-admitted 0, verified route 0, and one target excluded from this ACK-wait round.
- At 06:51:48, route candidate 1, build-admitted 1, verified route 1.
- At 06:52:28, the same zero-admission / zero-verified state appears again.

This is a significant scheduling/state-consistency lead: the message's delivery attempt and the peer route's build admission/verified state are not consistently aligned in the sampled dispatch rounds. It is not yet proof of the root cause. The current diagnostic does not establish whether fragment datagrams were emitted during each admitted round, or what exact receiver ingress decision followed.

## Packet-counter instrumentation defect

The first counter implementation inserted exact-tuple rules with terminal target `ACCEPT` at the head of the guest INPUT/OUTPUT chains. This was not a neutral observer: while present, it could bypass later Android firewall rules for the matched tuple. In addition, the baseline file shows the four rules at zero before sender instrumentation, but the final network snapshots no longer contain those rules. Therefore this run provides no valid per-tuple traffic delta.

The next diagnostic revision must:
- remove the terminal ACCEPT rules;
- use a dedicated user-defined counter chain whose only target is `RETURN`, so matching packets continue through the original firewall rules;
- sample the counter chain while the sender instrumentation is actively running, not only before and after;
- record when/if Android or app networking code flushes the diagnostic chain.

Do not interpret Run 20 as proving fragment packets did or did not reach the receiver kernel.

## Next investigation

Keep all changes on `integration/device-finder-mainline`; do not touch production runtime or the authoritative production branch.

1. Correct the debug workflow's packet-counter rules to be non-verdict-changing and sample them during the sender window.
2. Add a compact debug-only per-dispatch record for each fragment: message ID, fragment index/count, selected peer endpoint, selected path generation, whether route build admission succeeded, and whether the production send call returned.
3. Preserve receiver ingress diagnostics around the existing production socket; do not bind a competing listener to UDP/8888 and do not replace the production receive path.
4. Compare the exact sender fragment-dispatch evidence with receiver-kernel ingress deltas and receiver production ingress logs before proposing any production runtime change.

## Governance

Gate 0 and Gate 1 remain separate. Gate 1 remains blocked until both messages meet the complete Outbox, nine-fragment durable ACK bitmap, exact receiver SQLite Inbox body, fragment-cache cleanup, and final authenticated `chat.ack status=stored` assertions.
