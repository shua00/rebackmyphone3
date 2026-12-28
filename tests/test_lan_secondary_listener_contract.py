"""Static contract for path-scoped secondary LAN chat ingress.

The contract guards architecture boundaries; it cannot prove OEM AP bindability,
broadcast delivery, NAT behavior, or end-to-end multi-device reachability.
"""
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[1]
SERVICE = ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java"


class LanSecondaryListenerContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = SERVICE.read_text(encoding="utf-8")

    def _method(self, signature, next_signature):
        start = self.source.index(signature)
        end = self.source.index(next_signature, start)
        return self.source[start:end]

    def test_only_validated_path_plan_entries_become_secondary(self):
        reconcile = self._method(
            "private void reconcileLanChatSecondaryListeners(",
            "private void stopSecondaryLanChatListener(",
        )
        self.assertIn("desired.put(fingerprint, path)", reconcile)
        self.assertIn("desiredListeners.contains(instance.listenerKey)", reconcile)
        self.assertIn("activeTetherInterfaces", reconcile)
        self.assertIn("LanChatBroadcastIngressPolicy.canOpenWildcardIngress", reconcile)
        self.assertIn("instance.pathVersion != null", reconcile)
        self.assertIn("lanPathLifecycle.isCurrent(instance.pathVersion)", reconcile)
        self.assertIn("LanChatListenerPathPlan.from(paths, snapshot.preferredWifiNetwork())", self.source)
        self.assertIn("lanPathLifecycle.versionFor(path.identity())", reconcile)
        self.assertIn("startSecondaryLanChatListener(path, version, LanChatListenerKey.Role.UNICAST)", reconcile)

    def test_secondary_listener_uses_network_scoped_broadcast_binding_and_path_snapshot(self):
        start = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("LanSocketBinding.bindDatagramBroadcastListenerSocket(path, socket, 8888)", start)
        self.assertIn("isDatagramFromLanPath(path, packet)", start)
        self.assertIn("new LanPathResourceOwner(pathVersion, lanPathLifecycle)", start)
        self.assertIn("lanChatListenerRuntime.register(", start)
        self.assertIn("pathVersion, instance.resourceOwner)", start)
        self.assertNotIn(
            "lanChatListenerRuntime.register(fingerprint, socket, pathVersion)",
            start,
        )
        self.assertIn("LanChatDispatchContext.capture(lanChatListenerRuntime, socket,", start)
        self.assertIn(
            "handleSecondaryLanRealtimePacket(socket, packet, receivedAt, secondaryIngressContext)",
            start,
        )
        self.assertIn("lanPathLifecycle.isCurrent(pathVersion)", start)
        current = self._method(
            "private boolean isCurrentSecondaryLanChatListener(",
            "private void startSecondaryLanChatListener(",
        )
        self.assertIn("lanPathLifecycle.isCurrent(instance.pathVersion)", current)
        self.assertIn("lease.pathVersion.equals(instance.pathVersion)", current)
        self.assertNotIn("new InetSocketAddress(8888)", start)
        self.assertNotIn("socket.bind(new InetSocketAddress(8888))", start)
        self.assertNotIn("setSoTimeout", start)
        self.assertNotIn("new String(packet.getData()", start)
        self.assertNotIn('message.startsWith("FIND_ME_', start)

    def test_broadcast_ingress_is_active_tether_fenced_and_receive_only(self):
        reconcile = self._method(
            "private void reconcileLanChatSecondaryListeners(",
            "private void stopSecondaryLanChatListener(",
        )
        self.assertIn("activeTetherInterfaces", reconcile)
        self.assertIn("LanChatBroadcastIngressPolicy.canOpenWildcardIngress", reconcile)
        self.assertIn("LanChatListenerKey.Role.BROADCAST_INGRESS", reconcile)

        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("LanSocketBinding.bindDatagramApBroadcastIngressSocket(", secondary)
        self.assertIn("LanChatBroadcastIngressPolicy.acceptsSource(path, packet.getAddress())", secondary)
        self.assertIn("LanChatListenerRuntime.Lease unicastLease", secondary)
        self.assertIn("pathVersion.equals(unicastLease.pathVersion)", secondary)
        self.assertIn("if (role == LanChatListenerKey.Role.UNICAST)", secondary)
        self.assertIn("LanChatBroadcastIngressPolicy.allowsFrameType(type)", self.source)
        self.assertIn("captureUnicastReplyContext(", self.source)

    def test_ap_only_primary_uses_exact_bind_and_rebinds_on_address_change(self):
        start = self._method(
            "private void startRescueListener()",
            "private void parseResponse(",
        )
        self.assertIn("primaryIsLocalCandidate", start)
        self.assertIn("LanSocketBinding.bindDatagramBroadcastListenerSocket(", start)
        self.assertIn("plannedPrimaryPath, rescueSocket, 8888", start)
        self.assertIn("if (!rescueSocket.isBound() && !primaryIsLocalCandidate)", start)
        self.assertIn("needsLocalPrimaryListenerRebind(nextPlan)", self.source)
        self.assertIn("needsLocalPrimaryListenerRebind(null)", self.source)
        self.assertIn("requestRescueListenerRestart(activePrimaryPathMissing", self.source)
        self.assertIn('"local-primary-path-change: " + reason', self.source)

    def test_secondary_hello_uses_candidate_broadcast_and_bounded_nonce(self):
        hello = self._method(
            "private void sendSecondaryPathPeerHello(",
            "private void refreshWifiLanTransport(",
        )
        self.assertIn("path.broadcastAddress", hello)
        self.assertIn("pendingPeerChallenges.put(nonce, latch)", hello)
        self.assertIn("LAN_PEER_CHALLENGE_TIMEOUT_MS", hello)
        self.assertIn('"secondary-peer-discovery-timeout-" + nonce', hello)
        self.assertIn("SECONDARY_PEER_HELLO_", hello)

    def test_path_reconciliation_and_teardown_retire_secondary_owners(self):
        self.assertIn("reconcileLanChatSecondaryListeners(nextPlan)", self.source)
        self.assertIn("reconcileLanChatSecondaryListeners(null)", self.source)
        self.assertIn("stopSecondaryLanChatListener(instance)", self.source)
        self.assertIn("lanChatListenerRuntime.removeInstance(instance)", self.source)
        self.assertIn("instance.requestStop()", self.source)
        self.assertIn("socket.close()", self.source)
        self.assertIn("worker.interrupt()", self.source)


    def test_secondary_to_primary_role_promotion_retires_old_owner_before_primary_claim(self):
        reconcile = self._method(
            "private void reconcileLanChatSecondaryListeners(",
            "private void stopSecondaryLanChatListener(",
        )
        self.assertLess(
            reconcile.index("stopSecondaryLanChatListener(instance)"),
            reconcile.index("startSecondaryLanChatListener(path, version, LanChatListenerKey.Role.UNICAST)"),
        )
        self.assertIn("!desiredListeners.contains(instance.listenerKey)", reconcile)

        primary = self._method(
            "private void startRescueListener()",
            "private void parseResponse(",
        )
        self.assertIn("lanChatListenerRuntime.installInstance(listenerInstance)", primary)
        self.assertIn("同一路径已有 receive-loop owner", primary)
        self.assertIn("listenerGeneration != lanSocketGeneration.get()", primary)

        stop = self._method(
            "private void stopSecondaryLanChatListener(",
            "private boolean isCurrentSecondaryLanChatListener(",
        )
        self.assertLess(
            stop.index("socket.close()"),
            stop.index("lanChatListenerRuntime.removeInstance(instance)"),
        )
        self.assertIn("secondaryListenerRetryAttempts.remove(instance.listenerKey.toString())", stop)

    def test_service_destroy_closes_ingress_and_retires_secondary_start_races(self):
        destroy = self._method(
            "public void onDestroy()",
            "// ★ 补丁3：无痕极速复活",
        )
        self.assertLess(
            destroy.index("serviceDestroyed = true;"),
            destroy.index("closeLanChatIngressSocket();"),
        )

        close = self._method(
            "private void closeLanChatIngressSocket()",
            "private void closeLanChatStoreAfterExecutors(",
        )
        self.assertIn("lanChatListenerRuntime.instanceSnapshot()", close)
        self.assertIn("stopSecondaryLanChatListener(instance)", close)

        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("instance.attachThread(worker)", secondary)
        self.assertIn("if (serviceDestroyed || !lanPathLifecycle.isCurrent(pathVersion)", secondary)
        self.assertLess(
            secondary.index("if (serviceDestroyed || !lanPathLifecycle.isCurrent(pathVersion)"),
            secondary.index("worker.start()"),
        )
        self.assertIn("instance.isStopRequested()", secondary)

    def test_primary_and_secondary_listeners_use_independent_path_versions(self):
        primary = self._method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("lanPathLifecycle.versionFor(plannedPrimaryPath.identity())", primary)
        self.assertIn("new LanChatListenerInstance(listenerPathFingerprint, listenerPathVersion", primary)
        self.assertIn("lanChatListenerRuntime.register(listenerPathFingerprint", primary)
        self.assertIn("publishedSocket, listenerPathVersion", primary)
        self.assertIn("listenerIngressGeneration", primary)
        self.assertIn("lanPathLifecycle.versionFor(plannedPrimaryPath.identity())", primary)

        startup_start = self.source.index("// Seed the initial plan once;")
        startup_end = self.source.index("startLocationUpdates();", startup_start)
        startup = self.source[startup_start:startup_end]
        self.assertLess(
            startup.index("reconcileLanPathSnapshot(initial, \"service startup\")"),
            startup.index("triggerRescueListener();"),
        )

        restart = self._method(
            "private void requestRescueListenerRestart(",
            "private boolean reconcileLanPathSnapshot(",
        )
        self.assertNotIn("stopSecondaryLanChatListener(instance)", restart)

        finally_block = primary[primary.index("} finally {"):]
        revoke = finally_block.index("revokeLanChatListenerResource(listenerInstance)")
        close_socket = finally_block.index("rescueSocket.close()")
        owner = finally_block.index("if (ownsListener)")
        self.assertLess(revoke, close_socket)
        self.assertLess(revoke, owner)
        self.assertNotIn("retireLanChatPathVersion(listenerInstance)", finally_block)

    def test_cached_sqlite_endpoint_cannot_authorize_payload_without_route_binding(self):
        route_resolution = self._method(
            "private LanChatTargetRouteSnapshot resolveLanChatTargetRoutes(",
            "private boolean hasFreshLanChatPeerRoute(",
        )
        self.assertIn("LanAdaptiveRouteSelector.selectPrimaryBinding(", route_resolution)
        self.assertIn("target.endpointIp", route_resolution)
        self.assertIn("directed-challenge candidate by default", route_resolution)
        self.assertIn("dispatchBindings.put(target.peerId, liveBinding)", route_resolution)
        self.assertNotIn("hasFreshVerifiedPeerRoute", route_resolution)
        self.assertNotIn("cachedPathGeneration", route_resolution)
        self.assertNotIn("LanChatCachedRoutePolicy.isEligible", route_resolution)
        target = self._method(
            "private boolean isCurrentLanChatTargetBinding(",
            "private void scheduleLanChatFragmentWindowAdvance(",
        )
        self.assertIn("binding != null", target)
        self.assertIn("peerId.equals(binding.route.peerId)", target)
        self.assertIn("endpoint.equals(binding.route.endpoint)", target)
        self.assertIn("isDispatchEligible(", target)
        self.assertNotIn("isCurrentLanChatSocket(socket, generation)", target)


    def test_path_generation_changes_only_when_a_complete_plan_removes_identity(self):
        refresh = self._method(
            "private boolean reconcileLanPathSnapshot(",
            "private boolean needsLocalPrimaryListenerRebind(",
        )
        self.assertIn("synchronized (lanPathReconcileLock)", refresh)
        self.assertIn("if (paths.size() == 0)", refresh)
        self.assertIn("lanPathLifecycle.reconcileCompletePlan(paths.paths())", refresh)
        self.assertIn("withPathWrites(affected", refresh)
        self.assertIn("update[0].retiredVersions", refresh)
        self.assertIn("revokeRetiredLanPathOwnerTokens(update[0].retiredVersions)", refresh)
        self.assertIn("lanChatListenerPathPlan = nextPlan", refresh)
        self.assertIn("!lanPathLifecycle.isCurrent(activePrimary.pathVersion)", refresh)

        restart = self._method(
            "private void requestRescueListenerRestart(",
            "private boolean reconcileLanPathSnapshot(",
        )
        self.assertIn("retireActivePrimaryListenerForRestart(true, null)", restart)
        retirement = self._method(
            "private DatagramSocket retireActivePrimaryListenerForRestart(",
            "private void requestRescueListenerRestart(",
        )
        self.assertIn("revokeLanChatListenerResource(observed)", retirement)
        self.assertNotIn("retireLanChatPathVersion", restart)

        lifecycle = (ROOT / "app/src/main/java/com/example/devicefinder/LanPathLifecycle.java").read_text(encoding="utf-8")
        self.assertIn("generations.retire(identity)", lifecycle)

    def test_service_destroy_closes_service_gate_before_resource_cleanup(self):
        destroy = self._method("public void onDestroy()", "public void onTaskRemoved(")
        self.assertIn("lanDispatchGate.closeService(() -> {", destroy)
        self.assertIn("serviceDestroyed = true;", destroy)
        self.assertIn("revokeAllLanPathResourceOwnersForService();", destroy)
        self.assertLess(
            destroy.index("lanDispatchGate.closeService"),
            destroy.index("closeLanTransferResources()"),
        )

    def test_secondary_failure_reuses_path_generation_and_releases_exact_owner(self):
        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        finally_block = secondary[secondary.index("} finally {"):]
        self.assertNotIn("generations.retire(", finally_block)
        self.assertIn("lanPathLifecycle.isCurrent(pathVersion)", finally_block)
        self.assertIn("lanChatListenerRuntime.getInstance(fingerprint, role) == instance", finally_block)
        self.assertIn("scheduleSecondaryLanChatListenerRetry(path, fingerprint, pathVersion, role)", finally_block)

    def test_primary_listener_start_failure_and_pre_start_handoff_recovery_contract(self):
        primary = self._method(
            "private void startRescueListener()",
            "private void parseResponse(",
        )
        self.assertIn("classifyPrimaryListenerStartRecovery(", primary)
        attach = primary[primary.index("if (!attachLanChatListenerThread(listenerInstance, listenerThread))"):
                        primary.index("boolean startAllowed;")]
        self.assertIn("PrimaryListenerStartRecovery.HANDOFF", attach)
        self.assertIn("requestLanChatListenerHandoff();", attach)
        start_gate = primary[primary.index("if (!startAllowed)"):
                             primary.index("try {\n            startLanChatListenerThread")]
        self.assertIn("PrimaryListenerStartRecovery.HANDOFF", start_gate)
        self.assertIn("requestLanChatListenerHandoff();", start_gate)
        failure_start = primary.index("} catch (RuntimeException startFailure)")
        failure_end = primary.index("\n    }", failure_start)
        failure = primary[failure_start:failure_end]
        self.assertIn("PrimaryListenerStartRecovery.BACKOFF_RETRY", failure)
        self.assertIn("lanChatListenerRetryBackoff.recordFailure()", failure)
        self.assertIn("scheduleLanChatListenerRetry(", failure)
        self.assertNotIn("throw startFailure", failure)
        self.assertIn("releaseLanMulticastLock(listenerInstance)", primary)

    def test_primary_failure_accounting_uses_pre_cleanup_stop_snapshot_and_current_owner(self):
        primary = self._method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        finally_block = primary[primary.index("} finally {"):]
        self.assertLess(
            finally_block.index("capturePrimaryListenerStopIntent(listenerInstance)"),
            finally_block.index("revokeLanChatListenerResource(listenerInstance)"),
        )
        self.assertIn("shouldRecordPrimaryListenerFailure(", finally_block)
        self.assertIn("ownsListener", finally_block)
        self.assertIn("recordedFailureCount = shouldRecordPrimaryListenerFailure(", finally_block)
        helper = self._method(
            "static boolean shouldRecordPrimaryListenerFailure(",
            "void startLanChatListenerThread(",
        )
        self.assertIn("listenerFailed && !serviceDestroyed", helper)
        self.assertIn("!networkGenerationChanged", helper)
        self.assertIn("!stopRequestedBeforeCleanup", helper)
        self.assertIn("&& ownsListener", helper)

    def test_primary_retry_is_single_replaceable_and_cancels_on_admission_and_destroy(self):
        self.assertIn("private final Object lanChatListenerRetryLock", self.source)
        self.assertIn("private Runnable pendingLanChatListenerRetry", self.source)
        retry = self._method(
            "void scheduleLanChatListenerRetry(",
            "private void startRescueListener(",
        )
        self.assertIn("pendingLanChatListenerRetry != this", retry)
        self.assertIn("handler.removeCallbacks(previous)", retry)
        self.assertIn("postLanChatListenerRetry(retry, Math.max(0L, delayMs))", retry)
        self.assertIn("pendingLanChatListenerRetry == retry", retry)
        primary = self._method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("cancelLanChatListenerRetry();", primary)
        admission = primary.index("if (!admissionGateOpen || !admitted.get())")
        publication_cancel = primary.index("cancelLanChatListenerRetry();", admission)
        self.assertLess(publication_cancel, primary.index("Thread listenerThread =", admission))
        destroy = self._method("public void onDestroy()", "public void onTaskRemoved(")
        self.assertIn("cancelLanChatListenerRetry();", destroy)

    def test_primary_listener_rechecks_destroy_state_before_thread_start_and_socket_bind(self):
        primary = self._method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        self.assertIn("if (serviceDestroyed) return;", primary)
        self.assertIn("listenerInstance.requestStop();", primary)
        self.assertIn("lanDispatchGate.withPathWrites", primary)
        self.assertIn("if (serviceDestroyed || Thread.currentThread().isInterrupted()) return;", primary)
        self.assertIn("if (serviceDestroyed || listenerInstance.isStopRequested()", primary)
        self.assertIn("if (!startAllowed)", primary)
        self.assertLess(
            primary.index("if (!startAllowed)"),
            primary.index("startLanChatListenerThread(listenerThread)"),
        )
        service_source = (ROOT / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(encoding="utf-8")
        self.assertIn("void startLanChatListenerThread(Thread listenerThread)", service_source)
        self.assertIn("listenerThread.start();", service_source)


    def test_former_primary_path_is_reconciled_after_its_socket_and_owner_are_released(self):
        primary = self._method(
            "private void startRescueListener()",
            "private void releaseLanMulticastLock()",
        )
        finally_block = primary[primary.index("} finally {"):]
        close_index = finally_block.index("rescueSocket.close()")
        owner_index = finally_block.index("lanChatListenerRuntime.removeInstance(listenerInstance)")
        reconcile_index = finally_block.index(
            "reconcileLanChatSecondaryListeners(lanChatListenerPathPlan)"
        )
        self.assertLess(close_index, owner_index)
        self.assertLess(owner_index, reconcile_index)
        self.assertIn("if (!serviceDestroyed)", finally_block)
        self.assertIn("former primary path may now be a desired secondary path", finally_block)
        self.assertNotIn("postDelayed", finally_block[reconcile_index:reconcile_index + 300])


    def test_secondary_failure_recovery_is_independent_per_path_and_generation(self):
        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>", self.source)
        self.assertIn("secondaryListenerRetryAttempts.computeIfAbsent(", secondary)
        self.assertIn("lanPathLifecycle.isCurrent(pathVersion)", secondary)
        self.assertIn("isSecondaryPathStillPlanned(fingerprint)", secondary)
        self.assertIn("lanChatListenerRuntime.getInstance(fingerprint, role) == null", secondary)
        self.assertIn("startSecondaryLanChatListener(path, pathVersion, role)", secondary)
        self.assertNotIn("peerDiscoveryInFlight", secondary)
        self.assertNotIn("activeLanChatListenerInstance", secondary)

    def test_secondary_listener_unexpected_failure_uses_path_scoped_bounded_backoff(self):
        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("secondaryListenerRetryAttempts.remove(instance.listenerKey.toString())", secondary)
        self.assertLess(
            secondary.index("socket.receive(packet)"),
            secondary.index("secondaryListenerRetryAttempts.remove(instance.listenerKey.toString())"),
        )
        self.assertIn("if (!instance.isStopRequested()", secondary)
        self.assertNotIn("generations.retire(", secondary)
        self.assertIn("scheduleSecondaryLanChatListenerRetry(path, fingerprint, pathVersion, role)", secondary)
        self.assertIn("lanPathLifecycle.isCurrent(pathVersion)", secondary)
        self.assertIn("isSecondaryPathStillPlanned(fingerprint)", secondary)
        self.assertIn("attempts.incrementAndGet()", secondary)
        self.assertIn("300_000L, 5_000L * Math.pow(3", secondary)
        self.assertIn('"secondary-listener-retry-" + retryKey', secondary)
        self.assertIn("lanChatListenerRuntime.getInstance(fingerprint, role) == null", secondary)
        self.assertIn("startSecondaryLanChatListener(path, pathVersion, role)", secondary)
        self.assertNotIn("postDelayed", secondary)

        source = self.source
        self.assertIn("single-listener fast path never allocates retry tasks", source)

    def test_thread_start_failure_schedules_the_same_bounded_path_retry(self):
        secondary = self._method(
            "private void startSecondaryLanChatListener(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        start_failure = secondary[secondary.index("} catch (RuntimeException startFailure) {"):]
        self.assertIn("revokeLanChatListenerResource(instance)", start_failure)
        self.assertIn("lanChatListenerRuntime.removeInstance(instance)", start_failure)
        self.assertIn("scheduleSecondaryLanChatListenerRetry(path, fingerprint, pathVersion, role)", start_failure)
        retry = self._method(
            "private void scheduleSecondaryLanChatListenerRetry(",
            "private boolean isSecondaryPathStillPlanned(",
        )
        self.assertIn("serviceDestroyed", retry)
        self.assertIn("!lanPathLifecycle.isCurrent(pathVersion)", retry)
        self.assertIn("isSecondaryPathStillPlanned(fingerprint)", retry)
        self.assertIn("attempts.incrementAndGet()", retry)
        self.assertIn("300_000L, 5_000L * Math.pow(3", retry)
        self.assertIn("lanChatListenerRuntime.getInstance(fingerprint, role) == null", retry)

    def test_pre_m_network_change_keeps_single_listener_and_no_secondary_workers(self):
        reconcile = self._method(
            "private void reconcileLanChatSecondaryListeners(",
            "private void stopSecondaryLanChatListener(",
        )
        self.assertIn("Build.VERSION.SDK_INT >= Build.VERSION_CODES.M", reconcile)
        refresh = self._method(
            "private boolean refreshPeerRoutesForNetworkChange(",
            "private void invalidateVerifiedChatPeers(",
        )
        self.assertIn("Build.VERSION.SDK_INT < Build.VERSION_CODES.M", refresh)
        self.assertIn("reconcileLanChatSecondaryListeners(lanChatListenerPathPlan)", refresh)
        self.assertNotIn("stopSecondaryLanChatListener(instance)", refresh)
        restart = self._method(
            "private void requestRescueListenerRestart(",
            "private boolean reconcileLanPathSnapshot(",
        )
        self.assertNotIn("stopSecondaryLanChatListener(instance)", restart)


    def test_chat_and_transfer_consume_one_transport_neutral_snapshot(self):
        snapshot = (ROOT / "app/src/main/java/com/example/devicefinder/LanPathReconcileSnapshot.java").read_text(encoding="utf-8")
        path_set = (ROOT / "app/src/main/java/com/example/devicefinder/LanPathSet.java").read_text(encoding="utf-8")
        chat_plan = (ROOT / "app/src/main/java/com/example/devicefinder/LanChatListenerPathPlan.java").read_text(encoding="utf-8")
        transfer_set = (ROOT / "app/src/main/java/com/example/devicefinder/LanTransferPathSet.java").read_text(encoding="utf-8")
        self.assertIn("Network[] allNetworks()", snapshot)
        self.assertIn("LanPathSet.select(", snapshot)
        self.assertNotIn("LanTransferPathSet", chat_plan)
        self.assertNotIn("LanTransfer", path_set)
        self.assertIn("LanPathSet delegate", transfer_set)
        self.assertIn("return delegate.paths()", transfer_set)

    def test_ambiguous_wifi_does_not_force_chat_primary_selection(self):
        projection = self._method(
            "private LanChatListenerPathPlan projectLanChatListenerPathPlan(",
            "private boolean reconcileLanPathSnapshot(",
        )
        self.assertIn("snapshot.hasAmbiguousWifiSelection()", projection)
        self.assertIn("paths.containsIdentity(previousPlan.primary().identity())", projection)
        self.assertIn("LanChatListenerPathPlan.from(paths, previousPlan.primary().identity())", projection)

    def test_shared_lifecycle_publication_is_not_vetoed_by_chat_projection(self):
        reconcile = self._method(
            "private boolean reconcileLanPathSnapshot(",
            "private void reconcileLanChatListenerResources(",
        )
        publication = reconcile.index("lanPathLifecycle.reconcileCompletePlan(paths.paths())")
        projection = reconcile.index("projectLanChatListenerPathPlan(snapshot, paths)")
        transfer = reconcile.index("refreshLanTransferResources(snapshot, reason)")
        self.assertLess(publication, projection)
        self.assertLess(projection, transfer)
        self.assertIn("catch (Exception invalidProjection)", reconcile)
        self.assertIn("lanChatListenerPathPlan = nextPlan", reconcile)

if __name__ == "__main__":
    unittest.main()
