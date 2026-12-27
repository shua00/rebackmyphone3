# Peer×Path Recovery Authorization — Production governance cross-map

Date: 2026-12-27

**Purpose:** This Production-branch file is a governance pointer and promotion-status record, not a duplicate implementation specification. The detailed BC-06 technical contract is maintained on the Integration branch at:

[Canonical Integration contract](https://github.com/shua00/rebackmyphone3/blob/integration/device-finder-mainline/docs/repair-reviews/DEVICE_FINDER_PEER_PATH_RECOVERY_ARCHITECTURE_20261227.md)

## Architecture relationship

BC-06A–F makes the existing project architecture concrete; it does not replace the overall Network Awareness / Adaptive Routing design or create a parallel route manager. The overall architecture remains `docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`. Android Service lifecycle and orchestration remain governed by `docs/TRACKING_SERVICE_OWNERSHIP_AND_LIFECYCLE.md` and the G0/G1 audit.

Core contract summary:
- Peer Identity is distinct from Path Identity, Endpoint, Listener/Socket and RouteBinding.
- Peer×Path RouteBinding is the only trusted route authorization; OS ingress Path metadata is local/non-wire evidence.
- RecoverySnapshot is a candidate snapshot; final dispatch revalidates exact Route/Path/Lease/target/Outbox/ACK state.
- ACK ingress, attempt provenance and successful-egress provenance remain separate.
- Android publication/revoke and final send use the existing Path Write/Read Gates; Python fixed-target sends consume the route token and use path-bound egress.
- Path A→Path B fallback must follow the real Path A send-failure chain and independently validate Path B.
- TrackingService remains lifecycle/orchestration owner; future extraction is incremental by audited seam, not whole-class decomposition or a second route authority.

## Promotion and evidence state

| Area | Current status |
|---|---|
| BC-06A–F | COMPLETE on Integration; exact tested SHA `0eb79f960a584c5a3b7b9048c848d745f92f14e0`, Run #52087552403, 14/14 SUCCESS |
| Production runtime | Not synchronized or promoted; PR #17/#19 remain Draft/Open/Unmerged |
| U01 ART API30/API35 | Run #52090413360 FAILED; remains OPEN |
| OEM STA/AP/VPN/roaming and three-device matrix | Not field-verified |
| ZTE→Rescue2 final ACK | UNVERIFIED |
| Idle energy / wakeups / burst CPU | Not measured; no near-zero-energy claim |

This pointer must not be read as Production implementation approval. The Production runtime remains unchanged. CI/AVD evidence does not substitute for OEM device or field evidence.