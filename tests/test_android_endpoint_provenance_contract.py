"""Regression contract for path-scoped persisted endpoint challenge admission.

This complements Robolectric store tests: a historical Outbox endpoint must not
reach the directed-challenge dispatch unless its durable peer proof matches the
current Path, Listener Generation, Service Instance and unexpired lease.
"""
from pathlib import Path
import unittest


class AndroidEndpointProvenanceContractTest(unittest.TestCase):
    def test_queued_challenge_revalidates_exact_snapshot_and_durable_lease_before_tx(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        start = service.index("private void transmitLocalUdpMessageInternal(")
        end = service.index("private void sendLanUdpPacket(", start)
        send = service[start:end]

        queue_start = send.index("lanChatProbeExecutor.execute(")
        queue_end = send.index("if (!challengeDispatched) return;", queue_start)
        queued_probe = send[queue_start:queue_end]
        dispatch_gate = queued_probe.index("() -> {")
        tx_call = queued_probe.index("sendDirectedPeerChallenge(socketDispatchContext, socket,")
        self.assertIn("socketDispatchContext.isCurrent()", queued_probe[dispatch_gate:tx_call])
        self.assertIn("store.hasFreshVerifiedPeerRoute(challengePeerId", queued_probe[dispatch_gate:tx_call])
        self.assertIn("socketDispatchContext.pathFingerprint", queued_probe[dispatch_gate:tx_call])
        self.assertIn("socketDispatchContext.listenerGeneration", queued_probe[dispatch_gate:tx_call])
        self.assertIn("serviceInstanceId", queued_probe[dispatch_gate:tx_call])
        self.assertLess(dispatch_gate, tx_call)

    def test_one_event_path_set_is_shared_across_chat_and_transfer_reconciliation(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )

        def body(signature):
            start = service.index(signature)
            brace = service.index("{", start)
            depth = 0
            for index in range(brace, len(service)):
                if service[index] == "{":
                    depth += 1
                elif service[index] == "}":
                    depth -= 1
                    if depth == 0:
                        return service[brace + 1:index]
            raise AssertionError(f"unterminated method: {signature}")

        wifi_refresh = body("private boolean refreshWifiLanTransport(String reason)")
        self.assertEqual(1, wifi_refresh.count("captureLanPathSetForRefresh(cm)"))
        capture_seam = body("LanTransferPathSet captureLanPathSetForRefresh(ConnectivityManager cm)")
        self.assertEqual(1, capture_seam.count("currentLanTransferPathSet(cm)"))
        self.assertIn("refreshLanChatListenerPathPlan(cm, reason, paths, false)", wifi_refresh)
        self.assertIn("refreshLanTransferTcpListener(reason, cm, paths)", wifi_refresh)

        transfer = body(
            "private void refreshLanTransferTcpListener(String reason, ConnectivityManager cm,"
        )
        self.assertNotIn("currentLanTransferPathSet(", transfer)
        self.assertIn("refreshLanTransferPairingControlHost(reason, paths)", transfer)
        self.assertIn("refreshLanTransferDiscovery(reason, paths)", transfer)

        for signature in (
            "private void refreshLanChatListenerPathPlan(ConnectivityManager cm, String reason,\n            LanTransferPathSet paths, boolean allowPrimaryListenerStart)",
            "private void refreshLanTransferPairingControlHost(String reason, LanTransferPathSet paths)",
            "private void refreshLanTransferDiscovery(String reason, LanTransferPathSet paths)",
        ):
            self.assertNotIn("currentLanTransferPathSet(", body(signature))

        self.assertNotIn("logLocalLanInterfaceCandidates(", service)

    def test_saved_endpoint_challenge_is_gated_by_current_path_provenance(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        store = (root / "app/src/main/java/com/example/devicefinder/LanChatStore.java").read_text(
            encoding="utf-8"
        )

        start = service.index("private void transmitLocalUdpMessageInternal(")
        end = service.index("private void sendLanUdpPacket(", start)
        send = service[start:end]

        provenance_gate = send.index("store.hasFreshVerifiedPeerRoute(target.peerId")
        challenge_admission = send.index("pendingPeerChallengeDispatches.putIfAbsent(", provenance_gate)
        challenge_dispatch = send.index("lanChatProbeExecutor.execute(", challenge_admission)
        self.assertLess(provenance_gate, challenge_admission)
        self.assertLess(challenge_admission, challenge_dispatch)
        self.assertIn("socketDispatchContext.pathFingerprint", send[provenance_gate:challenge_admission])
        self.assertIn("socketDispatchContext.listenerGeneration", send[provenance_gate:challenge_admission])
        self.assertIn("serviceInstanceId", send[provenance_gate:challenge_admission])
        self.assertIn("target.endpointIp", send)
        self.assertIn("target.endpointPort", send)
        self.assertIn("sendDirectedPeerChallenge(socketDispatchContext, socket,", send)

        helper_start = store.index("public boolean hasFreshVerifiedPeerRoute(")
        helper_end = store.index("\n    }", helper_start)
        helper = store[helper_start:helper_end]
        for required_proof in (
            "lease_expires_at>?",
            "verified_path_fingerprint=?",
            "verified_listener_generation=?",
            "verified_listener_instance_id=?",
            "verified_route_admitted=1",
        ):
            self.assertIn(required_proof, helper)


    def test_chat_ack_ingress_receipt_and_durable_persistence_are_observable(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        ack_start = service.index('if ("chat.ack".equals(type))')
        ack_end = service.index('if ("chat.fragment.ack".equals(type))', ack_start)
        ingress = service[ack_start:ack_end]
        capture = ingress.index("captureLanChatAckIngressReceipt(")
        rx_log = ingress.index("P2P chat.ack RX")
        enqueue = ingress.index("lanChatAckExecutor.execute(")
        self.assertLess(capture, rx_log)
        self.assertLess(rx_log, enqueue)
        self.assertIn("receiptCaptured=", ingress)
        self.assertIn("listenerGeneration=", ingress)

        process_start = service.index("private void processAuthenticatedLanChatAck(")
        process_end = service.index("private boolean sendAuthenticatedChatAck(", process_start)
        process = service[process_start:process_end]
        mutation = process.index("store.acknowledge(messageId, senderId)")
        persisted_log = process.index("P2P chat.ack persisted")
        self.assertLess(mutation, persisted_log)
        self.assertIn("receiptAdmitted=", process[persisted_log:])
        self.assertIn("routeMatch=", process[persisted_log:])
        self.assertIn("resourceLeaseId=", process[persisted_log:])

        send_start = service.index("private boolean sendAuthenticatedChatAck(")
        send_end = service.index("private boolean sendAuthenticatedChatFragmentAck(", send_start)
        send = service[send_start:send_end]
        packet_send = send.index('sendLanUdpPacket(dispatchContext, response, "CHAT_ACK_V2")')
        tx_log = send.index("P2P chat.ack TX")
        self.assertLess(packet_send, tx_log)
        self.assertIn("listenerGeneration=", send[tx_log:])


    def test_primary_listener_defers_until_fingerprint_and_starts_after_plan_publication(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )

        def body(signature):
            start = service.index(signature)
            brace = service.index("{", start)
            depth = 0
            for index in range(brace, len(service)):
                if service[index] == "{":
                    depth += 1
                elif service[index] == "}":
                    depth -= 1
                    if depth == 0:
                        return service[brace + 1:index]
            raise AssertionError(f"unterminated method: {signature}")

        start_listener = body("private void startRescueListener()")
        fingerprint_guard = start_listener.index("if (listenerPathFingerprint == null")
        listener_construction = start_listener.index("new LanChatListenerInstance(")
        self.assertLess(fingerprint_guard, listener_construction)
        self.assertIn("Listener start deferred", start_listener[fingerprint_guard:listener_construction])

        wrapper = body(
            "private void refreshLanChatListenerPathPlan(ConnectivityManager cm, String reason,\n            LanTransferPathSet paths, boolean allowPrimaryListenerStart)"
        )
        self.assertNotIn('"UNAVAILABLE".equals(paths.primaryWifiRouteFingerprint())', wrapper)
        self.assertIn("Primary route metadata and the LAN path inventory are separate facts", wrapper)
        self.assertIn("preferredWifiNetwork = paths.primaryWifiNetwork()", wrapper)
        self.assertNotIn("selectWifiLanNetwork(cm)", wrapper)
        self.assertIn("refreshLanChatListenerPathPlan(reason, paths, preferredWifiNetwork, allowPrimaryListenerStart)", wrapper)

        path_snapshot = body("private LanTransferPathSet currentLanTransferPathSet(")
        self.assertEqual(path_snapshot.count("cm.getAllNetworks()"), 1)
        self.assertIn("buildLanTransferPathSet(new LanNetworkSnapshotReader()", path_snapshot)
        self.assertNotIn("enumerateUnrepresentedLanCandidates(cm)", path_snapshot)

        snapshot_builder = body("static LanTransferPathSet buildLanTransferPathSet(")
        self.assertEqual(snapshot_builder.count("reader.getAllNetworks()"), 1)
        self.assertEqual(snapshot_builder.count("reader.getNetworkCapabilities(network)"), 1)
        self.assertEqual(snapshot_builder.count("reader.getLinkProperties(network)"), 2)
        self.assertIn("wifiLinksByNetwork.get(primaryWifi)", snapshot_builder)
        self.assertIn("if (incomplete)", snapshot_builder)

        wifi_refresh = body("private boolean refreshWifiLanTransport(String reason)")
        self.assertIn("current = paths.primaryWifiRouteFingerprint()", wifi_refresh)
        self.assertNotIn("buildWifiLanFingerprint(cm)", wifi_refresh)
        self.assertIn('"UNAVAILABLE".equals(current) && paths.size() > 0', wifi_refresh)
        self.assertIn("triggerRescueListener()", wifi_refresh)

        refresh = body(
            "private void refreshLanChatListenerPathPlan(String reason, LanTransferPathSet paths,\n            Network preferredWifiNetwork, boolean allowPrimaryListenerStart)"
        )
        secondary_reconcile = refresh.index("reconcileLanChatSecondaryListeners(nextPlan);")
        primary_start = refresh.index("triggerRescueListener();", secondary_reconcile)
        self.assertLess(secondary_reconcile, primary_start)
        self.assertIn("allowPrimaryListenerStart && !listenerRunning && activePrimary == null", refresh[secondary_reconcile:primary_start])


    def test_primary_role_handoff_rebinds_listener_and_reconciles_former_primary_as_secondary(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )

        def body(signature):
            start = service.index(signature)
            brace = service.index("{", start)
            depth = 0
            for index in range(brace, len(service)):
                if service[index] == "{":
                    depth += 1
                elif service[index] == "}":
                    depth -= 1
                    if depth == 0:
                        return service[brace + 1:index]
            raise AssertionError(f"unterminated method: {signature}")

        reconcile = body(
            "private void refreshLanChatListenerPathPlan(String reason, LanTransferPathSet paths,\n"
            "            Network preferredWifiNetwork, boolean allowPrimaryListenerStart)"
        )
        self.assertIn(
            "LanChatListenerPathPlan.primaryListenerPathDiffersFromPlan(",
            reconcile,
        )
        self.assertIn("activePrimary, nextPlan)", reconcile)
        self.assertIn("activePrimaryPlanMismatch", reconcile)
        self.assertIn('"primary-path-preference-changed: "', reconcile)
        self.assertIn("requestRescueListenerRestart(restartReason", reconcile)

        restart = body("private void requestRescueListenerRestart(String reason, String nextWifiFingerprint)")
        self.assertIn("retireActivePrimaryListenerForRestart(true, null)", restart)
        self.assertIn("reconcileLanChatSecondaryListeners(lanChatListenerPathPlan)", restart)
        self.assertIn("oldSocket.close()", restart)

        primary = body("private void startRescueListener()")
        old_owner_cleanup = primary.index("lanChatListenerRuntime.removeInstance(listenerInstance);")
        cleanup_hook = primary.index(
            "onPrimaryListenerAfterCleanupBeforeRetry(listenerInstance)", old_owner_cleanup
        )
        secondary_reconcile = primary.index(
            "reconcileLanChatSecondaryListeners(lanChatListenerPathPlan)", cleanup_hook
        )
        handoff = primary.index(
            "if (rescueListenerThread == null && !serviceDestroyed && networkGenerationChanged)",
            secondary_reconcile,
        )
        self.assertLess(old_owner_cleanup, cleanup_hook)
        self.assertLess(cleanup_hook, secondary_reconcile)
        self.assertLess(secondary_reconcile, handoff)


    def test_listener_retry_budgets_are_finite_and_path_scoped(self):
        root = Path(__file__).resolve().parents[1]
        service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        backoff = (root / "app/src/main/java/com/example/devicefinder/LanChatListenerRetryBackoff.java").read_text(
            encoding="utf-8"
        )
        self.assertIn("MAX_CONSECUTIVE_FAILURES = 5", backoff)
        self.assertIn("synchronized boolean shouldRetry()", backoff)
        self.assertIn("if (!shouldRetry()) return NO_RETRY", backoff)
        self.assertIn("secondaryRetryDelayMs(int failureAttempt)", backoff)

        ap_retry = service[service.index("private void scheduleApBroadcastIngressRetry("):
                           service.index("private void scheduleSecondaryLanChatListenerRetry(")]
        secondary_retry = service[service.index("private void scheduleSecondaryLanChatListenerRetry("):
                                  service.index("private boolean isSecondaryPathStillPlanned(")]
        self.assertIn("secondaryRetryDelayMs(attempt)", ap_retry)
        self.assertIn("secondaryRetryDelayMs(attempt)", secondary_retry)
        self.assertIn("retry budget exhausted", ap_retry)
        self.assertIn("retry budget exhausted", secondary_retry)

        reconcile = service[service.index("private void reconcileLanChatSecondaryListeners("):
                            service.index("private void stopSecondaryLanChatListener(")]
        self.assertIn("desiredSecondaryRetryPaths", reconcile)
        self.assertIn("secondaryListenerRetryAttempts.remove(retryKey)", reconcile)
        self.assertIn("lanChatListenerRetryBackoff.resetForPathChange()", service[
            service.index("private void requestRescueListenerRestart(String reason, String nextWifiFingerprint)"):
            service.index("private void refreshLanChatListenerPathPlan(ConnectivityManager cm, String reason)")
        ])
        primary_start = service[service.index("private void startRescueListener()"):
                                service.index("private void scheduleLanChatListenerRetry(")]
        self.assertIn("if (!lanChatListenerRetryBackoff.shouldRetry())", primary_start)
        secondary_start = service[service.index("private void startSecondaryLanChatListener("):
                                  service.index("private boolean isPathUnicastListenerReady(")]
        self.assertIn("retryState.get() >= LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES",
                      secondary_start)
        secondary_ready = secondary_start.index("if (!instance.markIngressReady())")
        secondary_reset = secondary_start.index(
            "secondaryListenerRetryAttempts.remove(fingerprint, retryState)"
        )
        secondary_receive_loop = secondary_start.index(
            "while (isCurrentSecondaryLanChatListener(instance, socket, lease))"
        )
        self.assertLess(secondary_ready, secondary_reset)
        self.assertLess(secondary_reset, secondary_receive_loop)
        self.assertIn("secondaryIngressContext.isCurrent()", secondary_start)
        self.assertNotIn("secondaryListenerRetryAttempts.remove(fingerprint);", secondary_start)
        ap_start = service[service.index("private void startSecondaryLanChatBroadcastIngressListener("):
                           service.index("private boolean isApBroadcastIngressStillPlanned(")]
        ap_ready = ap_start.index("if (!instance.markIngressReady())")
        ap_reset = ap_start.index(
            'secondaryListenerRetryAttempts.remove(\n                            fingerprint + "#BROADCAST_INGRESS", retryState)'
        )
        self.assertLess(ap_ready, ap_reset)
        self.assertIn("ingressContext.isCurrent()", ap_start)
        self.assertIn("retryState.get() >= LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES",
                      ap_start)
        pre_m_change = service[service.index("if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M)"):
                                service.index("private void invalidatePeerRouteTrust(")]
        self.assertIn("lanChatListenerRetryBackoff.resetForPathChange()", pre_m_change)
        user_refresh = service[service.index("private void refreshLanTransferDiscoveryNow()"):
                               service.index("private void publishPendingLanPairingSessions()")]
        self.assertNotIn("lanChatListenerRetryBackoff.resetForPathChange()", user_refresh)


if __name__ == "__main__":
    unittest.main()
