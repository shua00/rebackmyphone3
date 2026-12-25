package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.net.InetAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceNetworkSnapshotIntegrationTest {

    private static final class FakeReader implements NetworkSnapshotProvider.NetworkReader {
        final Network network;
        final NetworkCapabilities capabilities;
        final LinkProperties links;

        FakeReader(int networkId, String iface, String ipv4) throws Exception {
            network = ReflectionHelpers.callConstructor(Network.class,
                    ReflectionHelpers.ClassParameter.from(int.class, networkId));
            capabilities = new NetworkCapabilities();
            addTransport(capabilities, NetworkCapabilities.TRANSPORT_WIFI);
            addCapability(capabilities, NetworkCapabilities.NET_CAPABILITY_INTERNET);
            addCapability(capabilities, NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            links = new LinkProperties();
            links.setInterfaceName(iface);
            if (ipv4 != null) {
                LinkAddress address = ReflectionHelpers.callConstructor(LinkAddress.class,
                        ReflectionHelpers.ClassParameter.from(InetAddress.class, InetAddress.getByName(ipv4)),
                        ReflectionHelpers.ClassParameter.from(int.class, 24));
                ReflectionHelpers.callInstanceMethod(links, "addLinkAddress",
                        ReflectionHelpers.ClassParameter.from(LinkAddress.class, address));
            }
        }

        FakeReader(int networkId, String iface, String ipv4,
                CountDownLatch entered, CountDownLatch release) throws Exception {
            this(networkId, iface, ipv4);
            // The latches are only used by the older, deliberately delayed capture.
            this.enteredLatch = entered;
            this.releaseLatch = release;
        }

        CountDownLatch enteredLatch;
        CountDownLatch releaseLatch;

        @Override public int sdkInt() { return 34; }
        @Override public boolean hasConnectivityManager() { return true; }
        @Override public Network activeNetwork() {
            if (enteredLatch != null) {
                enteredLatch.countDown();
                try {
                    if (!releaseLatch.await(5, TimeUnit.SECONDS))
                        throw new IllegalStateException("timed out waiting to release older capture");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("older capture interrupted", e);
                }
            }
            return network;
        }
        @Override public NetworkCapabilities capabilities(Network ignored) { return capabilities; }
        @Override public LinkProperties linkProperties(Network ignored) { return links; }
        @Override public boolean legacyConnected() { return true; }
        @Override public int legacyType() { return ConnectivityManager.TYPE_WIFI; }
        @Override public String legacyWifiRouteIdentity(Context ignored) { return ""; }
        @Override public String legacyWifiLocalIp(Context ignored) { return "192.168.1.199"; }
    }

    private static void addTransport(NetworkCapabilities caps, int transport) {
        ReflectionHelpers.callInstanceMethod(caps, "addTransportType",
                ReflectionHelpers.ClassParameter.from(int.class, transport));
    }

    private static void addCapability(NetworkCapabilities caps, int capability) {
        ReflectionHelpers.callInstanceMethod(caps, "addCapability",
                ReflectionHelpers.ClassParameter.from(int.class, capability));
    }

    private static ServiceController<TrackingService> createService() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(service);
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(5_000L);
            assertFalse("startup worker must stop before snapshot integration test", startup.isAlive());
        }
        return controller;
    }

    private static JSONObject capture(TrackingService service,
            NetworkSnapshotProvider.NetworkReader reader) throws Exception {
        return service.buildNetworkSnapshot(reader);
    }

    private static long staticLong(String name) throws Exception {
        Field f = TrackingService.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.getLong(null);
    }

    private static String staticString(String name) throws Exception {
        Field f = TrackingService.class.getDeclaredField(name);
        f.setAccessible(true);
        return (String) f.get(null);
    }

    @Test
    public void vpnSnapshotDoesNotBackfillAnEmptyIpv4FromAnotherInterface() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            FakeReader reader = new FakeReader(8101, "tun0", null);
            addTransport(reader.capabilities, NetworkCapabilities.TRANSPORT_VPN);

            JSONObject snapshot = capture(service, reader);

            assertEquals("VPN", snapshot.getString("transport"));
            assertEquals("", snapshot.getString("local_ip"));
            assertEquals("tun0", snapshot.getString("interface_name"));
            assertEquals(1, snapshot.getInt("snapshot_complete"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void vpnSnapshotRemainsIsolatedInSerializedReportNetworkObject() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            FakeReader reader = new FakeReader(8106, "tun-report", null);
            addTransport(reader.capabilities, NetworkCapabilities.TRANSPORT_VPN);

            JSONObject snapshot = capture(service, reader);
            JSONObject reportNetwork = TrackingService.buildReportNetworkObject(
                    snapshot, new String[] {"test-ssid", "02:00:00:00:00:01", "-48"});
            JSONObject serialized = new JSONObject(reportNetwork.toString());

            assertEquals("VPN", serialized.getString("transport"));
            assertEquals("", serialized.getString("local_ip"));
            assertEquals("tun-report", serialized.getString("interface_name"));
            assertEquals("test-ssid", serialized.getString("wifi_ssid"));
            assertEquals("02:00:00:00:00:01", serialized.getString("ap_bssid"));
            assertEquals(-48, serialized.getInt("wifi_rssi"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void incompleteCaptureDoesNotAdvanceGenerationOrChangedAt() throws Exception {
        ServiceController<TrackingService> controller = createService();
        try {
            TrackingService service = controller.get();
            FakeReader complete = new FakeReader(8102, "wlan-test", "192.0.2.42");
            JSONObject before = capture(service, complete);
            assertEquals(1, before.getInt("snapshot_complete"));
            long generation = before.getLong("network_generation");
            long changedAt = before.getLong("changed_at");

            FakeReader incomplete = new FakeReader(8103, "wlan-test", null);
            // An active API 23+ network without capabilities is not a complete snapshot.
            // Keep the reader's capabilities absent without changing the Service path.
            NetworkSnapshotProvider.NetworkReader missingCapabilities =
                    new NetworkSnapshotProvider.NetworkReader() {
                        @Override public int sdkInt() { return 34; }
                        @Override public boolean hasConnectivityManager() { return true; }
                        @Override public Network activeNetwork() { return incomplete.network; }
                        @Override public NetworkCapabilities capabilities(Network ignored) { return null; }
                        @Override public LinkProperties linkProperties(Network ignored) { return incomplete.links; }
                        @Override public boolean legacyConnected() { return true; }
                        @Override public int legacyType() { return ConnectivityManager.TYPE_WIFI; }
                        @Override public String legacyWifiRouteIdentity(Context ignored) { return ""; }
                        @Override public String legacyWifiLocalIp(Context ignored) { return "192.168.1.199"; }
                    };

            JSONObject after = capture(service, missingCapabilities);

            assertEquals(0, after.getInt("snapshot_complete"));
            assertEquals(generation, after.getLong("network_generation"));
            assertEquals(changedAt, after.getLong("changed_at"));
            assertEquals("", after.getString("local_ip"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void olderInFlightCaptureCannotOverwriteNewerCompleteCapture() throws Exception {
        ServiceController<TrackingService> controller = createService();
        CountDownLatch olderEntered = new CountDownLatch(1);
        CountDownLatch releaseOlder = new CountDownLatch(1);
        AtomicReference<Throwable> olderFailure = new AtomicReference<>();
        try {
            TrackingService service = controller.get();
            FakeReader olderReader = new FakeReader(
                    8104, "wlan-old", "192.0.2.44", olderEntered, releaseOlder);
            AtomicReference<JSONObject> olderResult = new AtomicReference<>();
            Thread older = new Thread(() -> {
                try {
                    olderResult.set(capture(service, olderReader));
                } catch (Throwable failure) {
                    olderFailure.set(failure);
                }
            }, "older-network-snapshot-capture");
            older.start();
            assertTrue("older capture must enter the reader before the newer capture",
                    olderEntered.await(5, TimeUnit.SECONDS));

            FakeReader newerReader = new FakeReader(8105, "wlan-new", "192.0.2.55");
            JSONObject newer = capture(service, newerReader);
            long newerGeneration = newer.getLong("network_generation");
            String newerSignature = NetworkSnapshotProvider.capture(
                    RuntimeEnvironment.getApplication(), newerReader).getSignature();

            releaseOlder.countDown();
            older.join(5_000L);
            assertFalse("older capture thread must finish", older.isAlive());
            if (olderFailure.get() != null) throw new AssertionError(olderFailure.get());

            assertNotNull(olderResult.get());
            assertEquals(newerGeneration, staticLong("networkGeneration"));
            assertEquals(newerSignature, staticString("lastNetworkSignature"));
        } finally {
            releaseOlder.countDown();
            controller.destroy();
        }
    }
}
