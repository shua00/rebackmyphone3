package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.net.ConnectivityManager;
import android.net.IpPrefix;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Service-level coverage for the shared cross-callback LAN Path Set coordinator. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceCrossCallbackReconciliationTest {

    public static class TestTrackingService extends TrackingService {
        final AtomicInteger pathSetCaptures = new AtomicInteger();
        final ArrayBlockingQueue<Integer> captureEvents = new ArrayBlockingQueue<>(8);
        volatile long networkGeneration = 10L;
        volatile boolean failPathSetCapture;
        volatile LanTransferPathSet pathSetOverride;
        volatile LanTransferCredentials.Value transferCredentialsOverride;
        final AtomicInteger reconcileSubmitAttempts = new AtomicInteger();
        final AtomicInteger reconcileRefreshRuns = new AtomicInteger();
        final AtomicInteger reconcileRejectsRemaining = new AtomicInteger();
        volatile boolean interceptReconcileExecutor;
        volatile CountDownLatch reconcileSubmitEvents = new CountDownLatch(0);
        volatile CountDownLatch reconcileRefreshEvent = new CountDownLatch(1);
        volatile CountDownLatch reconcileSubmitEntered;
        volatile CountDownLatch releaseReconcileSubmit;
        final ArrayBlockingQueue<String> reconcileRefreshReasons = new ArrayBlockingQueue<>(8);

        @Override
        void submitLanPathReconcileTask(Runnable task) {
            if (!interceptReconcileExecutor) {
                super.submitLanPathReconcileTask(task);
                return;
            }
            reconcileSubmitAttempts.incrementAndGet();
            CountDownLatch submitted = reconcileSubmitEvents;
            submitted.countDown();
            CountDownLatch entered = reconcileSubmitEntered;
            if (entered != null) entered.countDown();
            CountDownLatch release = releaseReconcileSubmit;
            if (release != null) {
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new java.util.concurrent.RejectedExecutionException(
                                "test did not release maintenance submission");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new java.util.concurrent.RejectedExecutionException(
                            "maintenance submission interrupted", interrupted);
                }
            }
            if (reconcileRejectsRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                throw new java.util.concurrent.RejectedExecutionException("injected maintenance rejection");
            }
            task.run();
        }

        @Override
        void runLanPathReconcileRefresh(String reason) {
            if (!interceptReconcileExecutor) {
                super.runLanPathReconcileRefresh(reason);
                return;
            }
            reconcileRefreshRuns.incrementAndGet();
            reconcileRefreshReasons.offer(reason);
            reconcileRefreshEvent.countDown();
        }

        @Override LanTransferCredentials.Value loadLanTransferCredentialsForRefresh() throws Exception {
            return transferCredentialsOverride != null
                    ? transferCredentialsOverride : super.loadLanTransferCredentialsForRefresh();
        }

        @Override int lanTransferTcpListenerPortForRefresh() { return 0; }
        volatile CountDownLatch captureEntered;
        volatile CountDownLatch releaseCapture;

        @Override
        JSONObject buildNetworkSnapshotForNetworkRefresh() {
            JSONObject snapshot = new JSONObject();
            try {
                snapshot.put("snapshot_complete", 1);
                snapshot.put("network_generation", networkGeneration);
                snapshot.put("transport", "VPN");
                snapshot.put("local_ip", "10.8.0.2");
                snapshot.put("subnet_prefix", "10.8.0.0/24");
            } catch (JSONException impossible) {
                throw new AssertionError(impossible);
            }
            return snapshot;
        }

        @Override
        LanTransferPathSet captureLanPathSetForRefresh(ConnectivityManager cm) throws IOException {
            int capture = pathSetCaptures.incrementAndGet();
            captureEvents.offer(capture);
            CountDownLatch entered = captureEntered;
            if (entered != null) entered.countDown();
            CountDownLatch release = releaseCapture;
            if (release != null) {
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new IOException("test did not release Path Set capture");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Path Set capture interrupted", interrupted);
                }
            }
            if (failPathSetCapture) throw new IOException("incomplete test snapshot");
            LanTransferPathSet override = pathSetOverride;
            return override != null ? override : LanTransferPathSet.select(
                    Collections.<LanNetworkPath>emptyList(),
                    Collections.<LanNetworkPath>emptyList(),
                    Collections.<String>emptySet());
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Field value = TrackingService.class.getDeclaredField(name);
        value.setAccessible(true);
        return value.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static ServiceController<TestTrackingService> registeredService() throws Exception {
        ServiceController<TestTrackingService> controller =
                Robolectric.buildService(TestTrackingService.class).create();
        Method register = TrackingService.class.getDeclaredMethod("registerNetworkCallback");
        register.setAccessible(true);
        register.invoke(controller.get());
        return controller;
    }

    private static LanNetworkPath usablePrivateLocalPath() throws Exception {
        java.util.Enumeration<java.net.NetworkInterface> interfaces =
                java.net.NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            java.net.NetworkInterface network = interfaces.nextElement();
            if (!network.isUp() || network.isLoopback()) continue;
            for (java.net.InterfaceAddress item : network.getInterfaceAddresses()) {
                java.net.InetAddress address = item.getAddress();
                java.net.InetAddress broadcast = item.getBroadcast();
                if (!(address instanceof Inet4Address) || !(broadcast instanceof Inet4Address)
                        || item.getNetworkPrefixLength() < 1 || item.getNetworkPrefixLength() > 30
                        || !LanNetworkPath.isUsableLanIpv4((Inet4Address) address)) continue;
                return LanNetworkPath.localInterfaceCandidate(network.getName(),
                        (Inet4Address) address, item.getNetworkPrefixLength(),
                        (Inet4Address) broadcast);
            }
        }
        throw new AssertionError(
                "CI must provide a usable private IPv4 interface; real TCP resource test cannot be skipped");
    }

    private static void awaitCapture(TestTrackingService service, int expected) throws Exception {
        Integer capture = service.captureEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull("expected Path Set capture " + expected, capture);
        assertEquals(expected, capture.intValue());
    }

    private static void assertNoFurtherCapture(TestTrackingService service, int expected)
            throws Exception {
        Integer unexpected = service.captureEvents.poll(250, TimeUnit.MILLISECONDS);
        assertNull("no additional Path Set capture is expected", unexpected);
        assertEquals(expected, service.pathSetCaptures.get());
    }

    @Test
    public void snapshotImplementationMethodsRemainPrivateBehindPackageTestSeams() throws Exception {
        assertTrue(java.lang.reflect.Modifier.isPrivate(
                TrackingService.class.getDeclaredMethod(
                        "currentLanTransferPathSet", ConnectivityManager.class).getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isPrivate(
                TrackingService.class.getDeclaredMethod("buildNetworkSnapshot").getModifiers()));
        int captureModifiers = TestTrackingService.class.getDeclaredMethod(
                "captureLanPathSetForRefresh", ConnectivityManager.class).getModifiers();
        assertTrue(!java.lang.reflect.Modifier.isPrivate(captureModifiers)
                && !java.lang.reflect.Modifier.isPublic(captureModifiers));
    }

    private static LinkProperties wifiLinkProperties(String ipv6Address, String ipv6Gateway,
            String ipv4Gateway) throws Exception {
        LinkProperties links = new LinkProperties();
        links.setInterfaceName("wlan0");
        LinkAddress ipv4Address = ReflectionHelpers.callConstructor(LinkAddress.class,
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName("192.168.1.42")),
                ReflectionHelpers.ClassParameter.from(int.class, 24));
        LinkAddress ipv6AddressValue = ReflectionHelpers.callConstructor(LinkAddress.class,
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName(ipv6Address)),
                ReflectionHelpers.ClassParameter.from(int.class, 64));
        ReflectionHelpers.callInstanceMethod(links, "addLinkAddress",
                ReflectionHelpers.ClassParameter.from(LinkAddress.class, ipv4Address));
        ReflectionHelpers.callInstanceMethod(links, "addLinkAddress",
                ReflectionHelpers.ClassParameter.from(LinkAddress.class, ipv6AddressValue));
        IpPrefix ipv4Default = ReflectionHelpers.callConstructor(IpPrefix.class,
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName("0.0.0.0")),
                ReflectionHelpers.ClassParameter.from(int.class, 0));
        IpPrefix ipv6Default = ReflectionHelpers.callConstructor(IpPrefix.class,
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName("::")),
                ReflectionHelpers.ClassParameter.from(int.class, 0));
        RouteInfo ipv4Route = ReflectionHelpers.callConstructor(RouteInfo.class,
                ReflectionHelpers.ClassParameter.from(IpPrefix.class, ipv4Default),
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName(ipv4Gateway)),
                ReflectionHelpers.ClassParameter.from(String.class, "wlan0"));
        RouteInfo ipv6Route = ReflectionHelpers.callConstructor(RouteInfo.class,
                ReflectionHelpers.ClassParameter.from(IpPrefix.class, ipv6Default),
                ReflectionHelpers.ClassParameter.from(InetAddress.class,
                        InetAddress.getByName(ipv6Gateway)),
                ReflectionHelpers.ClassParameter.from(String.class, "wlan0"));
        ReflectionHelpers.callInstanceMethod(links, "addRoute",
                ReflectionHelpers.ClassParameter.from(RouteInfo.class, ipv4Route));
        ReflectionHelpers.callInstanceMethod(links, "addRoute",
                ReflectionHelpers.ClassParameter.from(RouteInfo.class, ipv6Route));
        return links;
    }

    @Test
    public void ipv6OnlyLinkPropertiesChangesDoNotChangeIpv4SocketFingerprint() throws Exception {
        Network wifi = ShadowNetwork.newInstance(3501);
        String first = TrackingService.buildWifiLanFingerprint(wifi,
                wifiLinkProperties("2001:db8::42", "fe80::1", "192.168.1.1"));
        String ipv6Changed = TrackingService.buildWifiLanFingerprint(wifi,
                wifiLinkProperties("2001:db8::43", "fe80::2", "192.168.1.1"));
        String ipv4RouteChanged = TrackingService.buildWifiLanFingerprint(wifi,
                wifiLinkProperties("2001:db8::43", "fe80::2", "192.168.1.254"));

        assertEquals("IPv6-only changes must not retire an IPv4 UDP Listener Lease",
                first, ipv6Changed);
        assertFalse("an IPv4 gateway change must remain visible to socket reconciliation",
                first.equals(ipv4RouteChanged));
    }

    @Test
    public void defaultNetworkGenerationAndWifiMembershipShareOnePathSetCapture() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            ConnectivityManager.NetworkCallback defaultCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            ConnectivityManager.NetworkCallback wifiCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "wifiLanNetworkCallback");
            assertNotNull(defaultCallback);
            assertNotNull(wifiCallback);

            service.networkGeneration = 11L;
            Network wifiNetwork = ShadowNetwork.newInstance(3401);
            // Both event sources request reconciliation inside the coordinator debounce window.
            wifiCallback.onAvailable(wifiNetwork);
            defaultCallback.onCapabilitiesChanged(wifiNetwork, new NetworkCapabilities());

            awaitCapture(service, 1);
            assertNoFurtherCapture(service, 1);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void vpnDefaultGenerationChangeWithoutWifiMembershipStillReconcilesOnce() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            ConnectivityManager.NetworkCallback defaultCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            assertNotNull(defaultCallback);
            service.networkGeneration = 11L;
            Network vpnNetwork = ShadowNetwork.newInstance(3402);
            defaultCallback.onCapabilitiesChanged(vpnNetwork, new NetworkCapabilities());

            awaitCapture(service, 1);
            assertNoFurtherCapture(service, 1);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void staApMembershipBurstIsDebouncedIntoOneLatestTopologyRead() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            ConnectivityManager.NetworkCallback wifiCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "wifiLanNetworkCallback");
            assertNotNull(wifiCallback);
            Network sta = ShadowNetwork.newInstance(3411);
            Network ap = ShadowNetwork.newInstance(3412);
            wifiCallback.onAvailable(sta);
            wifiCallback.onAvailable(ap);
            wifiCallback.onLost(sta);
            wifiCallback.onAvailable(sta);

            awaitCapture(service, 1);
            assertNoFurtherCapture(service, 1);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void eventsDuringReconcileRequestAtMostOneFollowupCapture() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        CountDownLatch captureEntered = new CountDownLatch(1);
        CountDownLatch releaseCapture = new CountDownLatch(1);
        service.captureEntered = captureEntered;
        service.releaseCapture = releaseCapture;
        try {
            service.requestLanPathReconcile("first STA event");
            assertTrue("first complete Path Set capture must start",
                    captureEntered.await(5, TimeUnit.SECONDS));
            service.requestLanPathReconcile("AP appeared during reconcile");
            service.requestLanPathReconcile("STA LinkProperties changed during reconcile");
            service.requestLanPathReconcile("VPN default changed during reconcile");
            releaseCapture.countDown();

            awaitCapture(service, 1);
            awaitCapture(service, 2);
            assertNoFurtherCapture(service, 2);
        } finally {
            releaseCapture.countDown();
            controller.destroy();
        }
    }

    @Test
    public void unchangedDefaultGenerationDoesNotRequestPathSetReconciliation() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            ConnectivityManager.NetworkCallback defaultCallback =
                    (ConnectivityManager.NetworkCallback) field(service, "networkCallback");
            assertNotNull(defaultCallback);
            defaultCallback.onCapabilitiesChanged(
                    ShadowNetwork.newInstance(3421), new NetworkCapabilities());
            Integer unexpected = service.captureEvents.poll(250, TimeUnit.MILLISECONDS);
            assertNull("unchanged default Generation must not enumerate LAN paths", unexpected);
            assertEquals(0, service.pathSetCaptures.get());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void serviceDestroyCancelsPendingDebouncedPathReconcile() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.requestLanPathReconcile("pending before destroy");
        controller.destroy();
        Integer unexpected = service.captureEvents.poll(250, TimeUnit.MILLISECONDS);
        assertNull("destroyed Service must not execute a pending Path Set capture", unexpected);
        assertEquals(0, service.pathSetCaptures.get());
    }


    @Test
    public void nonEmptyPathSetIsPublishedToChatAndTransferDiscoveryAsOneVersion() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences featurePrefs = context.getSharedPreferences(
                "device_finder_prefs", android.content.Context.MODE_PRIVATE);
        boolean previousFeature = featurePrefs.getBoolean("lan_file_transfer_enabled", false);
        try {
            featurePrefs.edit().putBoolean("lan_file_transfer_enabled", true).commit();
            setField(service, "isListeningForRescue", true);
            setField(service, "wifiLanFingerprint", "NO_WIFI");

            LanNetworkPath initial = usablePrivateLocalPath();
            java.util.Map<String, String> peerSecrets = new java.util.HashMap<>();
            peerSecrets.put("d2-test-peer", "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
            java.lang.reflect.Constructor<LanTransferCredentials.Value> credentialsConstructor =
                    LanTransferCredentials.Value.class.getDeclaredConstructor(String.class, java.util.Map.class);
            credentialsConstructor.setAccessible(true);
            service.transferCredentialsOverride = credentialsConstructor.newInstance(null, peerSecrets);
            LanTransferPathSet firstSet = LanTransferPathSet.select(
                    Collections.<LanNetworkPath>emptyList(), Collections.singletonList(initial),
                    Collections.<String>emptySet());
            service.pathSetOverride = firstSet;

            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshWifiLanTransport", String.class);
            refresh.setAccessible(true);
            refresh.invoke(service, "D2 non-empty shared Path Set");

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanPathVersion firstVersion = lifecycle.versionFor(initial.identity());
            assertNotNull("Chat Path Plan must publish the non-empty snapshot", firstVersion);
            LanChatListenerPathPlan chatPlan =
                    (LanChatListenerPathPlan) field(service, "lanChatListenerPathPlan");
            assertNotNull("Chat consumer must publish a Path Plan", chatPlan);
            assertEquals("Chat primary must come from the captured Path Set",
                    initial.identity(), chatPlan.primary().identity());
            assertEquals("Chat Path Plan must consume the exact captured path snapshot",
                    initial.snapshotFingerprint(), chatPlan.primary().snapshotFingerprint());

            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener> tcpListeners =
                    (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener>)
                            field(service, "lanTransferTcpListeners");
            LanTransferTcpListener tcpListener = tcpListeners.get(initial.identity());
            assertNotNull("Transfer TCP consumer must publish its path resource", tcpListener);
            assertTrue("Transfer TCP listener must bind a real local Socket", tcpListener.isRunning());
            assertEquals("Transfer TCP resource must use the same Path Generation",
                    firstVersion, tcpListener.pathVersion());
            assertEquals("Transfer TCP listener must bind the captured local address",
                    initial.localAddress, tcpListener.getBoundAddress());

            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery> discoveries =
                    (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery>)
                            field(service, "lanTransferDiscoveries");
            LanTransferDiscovery discovery = discoveries.get(initial.identity());
            assertNotNull("Transfer discovery consumer must publish its path resource", discovery);
            assertTrue("Transfer discovery must be running for the captured path", discovery.isRunning());
            assertEquals("Chat and Transfer must consume the same Path Generation",
                    firstVersion, discovery.pathVersion());
            assertEquals(firstSet.paths().get(0).snapshotFingerprint(),
                    discovery.snapshotFingerprint());

            service.failPathSetCapture = true;
            refresh.invoke(service, "D2 incomplete replacement snapshot");
            assertSame("incomplete snapshot must retain the last Transfer discovery resource",
                    discovery, discoveries.get(initial.identity()));
            assertTrue("incomplete snapshot must not revoke the last Transfer Owner",
                    discovery.pathOwner().isActive());
            assertEquals("incomplete snapshot must retain the last Transfer path fingerprint",
                    initial.snapshotFingerprint(), discovery.snapshotFingerprint());
            assertEquals("incomplete snapshot must retain the last Chat Path Generation",
                    firstVersion, lifecycle.versionFor(initial.identity()));
            assertSame("incomplete snapshot must retain the last TCP listener",
                    tcpListener, tcpListeners.get(initial.identity()));
            assertTrue("incomplete snapshot must not revoke the TCP Owner",
                    tcpListener.pathOwner().isActive());
            assertTrue("incomplete snapshot must keep the TCP listener running",
                    tcpListener.isRunning());
            service.failPathSetCapture = false;

            // Same logical path, new LinkProperties: both consumers must retain the Generation
            // while Transfer updates its immutable per-path snapshot rather than rebuilding
            // against a separately enumerated topology.
            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate(initial.interfaceName,
                    (Inet4Address) InetAddress.getByName("192.168.78.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.78.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(
                    Collections.<LanNetworkPath>emptyList(), Collections.singletonList(changed),
                    Collections.<String>emptySet());
            service.pathSetOverride = changedSet;
            refresh.invoke(service, "D2 snapshot-only shared Path Set update");

            assertEquals("snapshot-only update must preserve Chat Path Generation",
                    firstVersion, lifecycle.versionFor(changed.identity()));
            assertEquals("Chat consumer must publish the changed address",
                    changed.localAddress, chatPlanAddress(
                            (LanChatListenerPathPlan) field(service, "lanChatListenerPathPlan")));
            assertSame("Transfer discovery must retain the same running resource for the same Path Version",
                    discovery, discoveries.get(changed.identity()));
            assertEquals("Transfer discovery must update from the same new snapshot",
                    changed.snapshotFingerprint(), discovery.snapshotFingerprint());
            assertEquals("Transfer resource Owner must remain bound to the shared Path Generation",
                    firstVersion, discovery.pathVersion());
            assertFalse("TCP listener bound to the retired address must be closed",
                    tcpListener.isRunning());
            assertFalse("retired TCP resource Owner must be revoked",
                    tcpListener.pathOwner().isActive());
            assertTrue("replacement address is not local in this fixture; no stale TCP listener may remain",
                    tcpListeners.get(changed.identity()) == null
                            || !tcpListeners.get(changed.identity()).isRunning());
        } finally {
            featurePrefs.edit().putBoolean("lan_file_transfer_enabled", previousFeature).commit();
            controller.destroy();
        }
    }

    @Test
    public void oneMaintenanceRejectionRetriesOnceAndThenCompletes() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.interceptReconcileExecutor = true;
        service.reconcileRejectsRemaining.set(1);
        service.reconcileSubmitEvents = new CountDownLatch(2);
        try {
            service.requestLanPathReconcile("single rejected callback");
            assertTrue("initial rejection and one retry must both be attempted",
                    service.reconcileSubmitEvents.await(5, TimeUnit.SECONDS));
            assertTrue("accepted retry must complete refresh",
                    service.reconcileRefreshEvent.await(5, TimeUnit.SECONDS));
            assertEquals(2, service.reconcileSubmitAttempts.get());
            assertEquals(1, service.reconcileRefreshRuns.get());
            assertEquals(0, field(service, "lanPathReconcileRejectRetryCount"));
            assertFalse((Boolean) field(service, "lanPathReconcileRetryExhausted"));
            assertTrue(((java.util.Set<?>) field(service, "pendingLanPathReconcileReasons")).isEmpty());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void callbacksDuringRejectedSubmissionAreMergedIntoSingleRecoveryPass() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.interceptReconcileExecutor = true;
        service.reconcileRejectsRemaining.set(1);
        service.reconcileSubmitEvents = new CountDownLatch(2);
        service.reconcileSubmitEntered = new CountDownLatch(1);
        service.releaseReconcileSubmit = new CountDownLatch(1);
        try {
            service.requestLanPathReconcile("first event before rejected submit");
            assertTrue("maintenance submission must reach the controlled rejection point",
                    service.reconcileSubmitEntered.await(5, TimeUnit.SECONDS));
            service.requestLanPathReconcile("second event during rejected submit");
            service.requestLanPathReconcile("third event during rejected submit");
            service.releaseReconcileSubmit.countDown();

            assertTrue("rejected submit and one recovery submit must occur",
                    service.reconcileSubmitEvents.await(5, TimeUnit.SECONDS));
            assertTrue("merged recovery must execute once",
                    service.reconcileRefreshEvent.await(5, TimeUnit.SECONDS));
            assertEquals(2, service.reconcileSubmitAttempts.get());
            assertEquals(1, service.reconcileRefreshRuns.get());
            String reason = service.reconcileRefreshReasons.poll(1, TimeUnit.SECONDS);
            assertNotNull(reason);
            assertTrue(reason.contains("first event before rejected submit"));
            assertTrue(reason.contains("second event during rejected submit"));
            assertTrue(reason.contains("third event during rejected submit"));
            assertNull("merged callbacks must not cause a redundant third capture",
                    service.reconcileRefreshReasons.poll(350, TimeUnit.MILLISECONDS));
            assertEquals(1, service.reconcileRefreshRuns.get());
        } finally {
            service.releaseReconcileSubmit.countDown();
            controller.destroy();
        }
    }

    @Test
    public void repeatedMaintenanceRejectionStopsAtBudgetAndNewEventWakesDirtyState() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.interceptReconcileExecutor = true;
        service.reconcileRejectsRemaining.set(20);
        service.reconcileSubmitEvents = new CountDownLatch(
                TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 1);
        try {
            service.requestLanPathReconcile("preserve original dirty event");
            assertTrue("retry attempts must stop at the finite budget",
                    service.reconcileSubmitEvents.await(5, TimeUnit.SECONDS));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (!(Boolean) field(service, "lanPathReconcileRetryExhausted")
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertTrue((Boolean) field(service, "lanPathReconcileRetryExhausted"));
            assertEquals(TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 1,
                    service.reconcileSubmitAttempts.get());
            assertEquals(TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 1,
                    field(service, "lanPathReconcileRejectRetryCount"));
            assertTrue("the original reason remains dirty after exhaustion",
                    ((java.util.Set<?>) field(service, "pendingLanPathReconcileReasons"))
                            .contains("preserve original dirty event"));
            assertNull("exhausted coordinator must not retain a self-retry future",
                    field(service, "lanPathReconcileFuture"));

            service.reconcileRejectsRemaining.set(0);
            service.reconcileSubmitEvents = new CountDownLatch(1);
            service.reconcileRefreshEvent = new CountDownLatch(1);
            service.requestLanPathReconcile("new platform event wakes coordinator");
            assertTrue("a new real event must wake the dirty coordinator",
                    service.reconcileSubmitEvents.await(5, TimeUnit.SECONDS));
            assertTrue(service.reconcileRefreshEvent.await(5, TimeUnit.SECONDS));
            assertEquals(TrackingService.LAN_PATH_RECONCILE_MAX_REJECT_RETRIES + 2,
                    service.reconcileSubmitAttempts.get());
            assertEquals(0, field(service, "lanPathReconcileRejectRetryCount"));
            assertFalse((Boolean) field(service, "lanPathReconcileRetryExhausted"));
            assertTrue(((java.util.Set<?>) field(service, "pendingLanPathReconcileReasons")).isEmpty());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void serviceDestroyCancelsPendingMaintenanceRejectionRetry() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        service.interceptReconcileExecutor = true;
        service.reconcileRejectsRemaining.set(10);
        service.reconcileSubmitEvents = new CountDownLatch(1);
        service.requestLanPathReconcile("reject then destroy");
        assertTrue("first rejected submission must be observed",
                service.reconcileSubmitEvents.await(5, TimeUnit.SECONDS));
        long retryDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        java.util.concurrent.ScheduledFuture<?> retry = null;
        while (retry == null && System.nanoTime() < retryDeadline) {
            retry = (java.util.concurrent.ScheduledFuture<?>) field(
                    service, "lanPathReconcileFuture");
            if (retry == null) Thread.yield();
        }
        assertNotNull("one bounded retry should be pending before destroy", retry);
        controller.destroy();
        assertTrue("destroy must cancel the pending retry", retry.isCancelled());
        assertEquals(1, service.reconcileSubmitAttempts.get());
        assertTrue(((java.util.Set<?>) field(service, "pendingLanPathReconcileReasons")).isEmpty());
        assertEquals(0, field(service, "lanPathReconcileRejectRetryCount"));
    }


    @Test
    public void pathChangeRetainsPeerEndpointHintsButDoesNotAuthorizeCurrentPathRoute()
            throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<String, java.net.InetSocketAddress> peers =
                    (java.util.concurrent.ConcurrentHashMap<String, java.net.InetSocketAddress>)
                            field(service, "verifiedChatPeers");
            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<String, Long> seen =
                    (java.util.concurrent.ConcurrentHashMap<String, Long>)
                            field(service, "verifiedChatPeerSeen");
            java.net.InetSocketAddress endpoint = new java.net.InetSocketAddress(
                    InetAddress.getByName("192.168.1.21"), 8888);
            peers.put("known-peer", endpoint);
            seen.put("known-peer", System.currentTimeMillis());

            Method invalidate = TrackingService.class.getDeclaredMethod(
                    "invalidatePeerRouteTrust", String.class);
            invalidate.setAccessible(true);
            invalidate.invoke(service, "test Network handoff");

            assertSame("the known endpoint remains only as a directed re-challenge hint",
                    endpoint, peers.get("known-peer"));
            assertTrue("the hint retains its bounded expiry timestamp",
                    seen.containsKey("known-peer"));

            Method hasFresh = TrackingService.class.getDeclaredMethod(
                    "hasFreshLanChatPeerRoute", String.class);
            hasFresh.setAccessible(true);
            assertFalse("a peer-wide endpoint hint cannot authorize a route on a new Path",
                    (Boolean) hasFresh.invoke(service, "known-peer"));
        } finally {
            controller.destroy();
        }
    }


    @Test
    public void manualRefreshOnUnchangedWifiPathPreservesPrimaryListenerRetryBudget()
            throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences featurePrefs = context.getSharedPreferences(
                "device_finder_prefs", android.content.Context.MODE_PRIVATE);
        boolean previousFeature = featurePrefs.getBoolean("lan_file_transfer_enabled", false);
        try {
            featurePrefs.edit().putBoolean("lan_file_transfer_enabled", true).commit();
            setField(service, "wifiLanFingerprint", "NO_WIFI");
            setField(service, "isListeningForRescue", true);
            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) field(service, "lanChatListenerRetryBackoff");
            for (int i = 0; i < LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES; i++) {
                backoff.recordFailure();
            }
            assertFalse(backoff.shouldRetry());

            Method refresh = TrackingService.class.getDeclaredMethod("refreshLanTransferDiscoveryNow");
            refresh.setAccessible(true);
            refresh.invoke(service);

            assertEquals("manual refresh with the same Wi-Fi fingerprint is not a Path change",
                    LanChatListenerRetryBackoff.MAX_CONSECUTIVE_FAILURES,
                    backoff.failureCount());
            assertFalse("unchanged path must not reopen an exhausted retry budget",
                    backoff.shouldRetry());
        } finally {
            featurePrefs.edit().putBoolean("lan_file_transfer_enabled", previousFeature).commit();
            controller.destroy();
        }
    }


    private static java.net.Inet4Address chatPlanAddress(LanChatListenerPathPlan plan) {
        return plan == null ? null : plan.primary().localAddress;
    }

    @Test
    public void incompleteSnapshotKeepsLastCompletePathGenerationAndRevision() throws Exception {
        ServiceController<TestTrackingService> controller = registeredService();
        TestTrackingService service = controller.get();
        try {
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanNetworkPath knownPath = LanNetworkPath.localInterfaceCandidate("c3-wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            lifecycle.reconcileCompletePlan(Collections.singletonList(knownPath));
            LanPathVersion knownVersion = lifecycle.versionFor(knownPath.identity());
            long knownRevision = lifecycle.currentSnapshot().revision();
            assertNotNull(knownVersion);

            service.failPathSetCapture = true;
            service.requestLanPathReconcile("incomplete LinkProperties snapshot");
            awaitCapture(service, 1);
            assertNoFurtherCapture(service, 1);

            assertSame("last complete Path Version must remain current",
                    knownVersion, lifecycle.versionFor(knownPath.identity()));
            assertEquals("incomplete snapshot must not publish a new revision",
                    knownRevision, lifecycle.currentSnapshot().revision());
            assertTrue(lifecycle.isCurrent(knownVersion));
        } finally {
            controller.destroy();
        }
    }
}
