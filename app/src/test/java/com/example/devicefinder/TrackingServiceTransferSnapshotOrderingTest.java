package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.SharedPreferences;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.util.ReflectionHelpers;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceTransferSnapshotOrderingTest {

    public static class ObservingService extends TrackingService {
        final List<String> consumedFingerprints = new ArrayList<>();

        @Override
        void reconcileLanTransferConsumers(LanPathSet paths, String reason) {
            consumedFingerprints.add(paths.snapshotFingerprint());
        }
    }

    private static final class Reader implements LanPathReconcileSnapshot.NetworkReader {
        final Network network;
        final NetworkCapabilities capabilities = new NetworkCapabilities();
        final LinkProperties links = new LinkProperties();

        Reader(Network network, String address) throws Exception {
            this.network = network;
            ReflectionHelpers.callInstanceMethod(capabilities, "addTransportType",
                    ReflectionHelpers.ClassParameter.from(int.class,
                            NetworkCapabilities.TRANSPORT_WIFI));
            links.setInterfaceName("wlan-r2");
            LinkAddress linkAddress = ReflectionHelpers.callConstructor(LinkAddress.class,
                    ReflectionHelpers.ClassParameter.from(InetAddress.class,
                            InetAddress.getByName(address)),
                    ReflectionHelpers.ClassParameter.from(int.class, 24));
            ReflectionHelpers.callInstanceMethod(links, "addLinkAddress",
                    ReflectionHelpers.ClassParameter.from(LinkAddress.class, linkAddress));
        }

        @Override public int sdkInt() { return 34; }
        @Override public Network[] allNetworks() { return new Network[] { network }; }
        @Override public Network activeNetwork() { return network; }
        @Override public NetworkCapabilities capabilities(Network ignored) { return capabilities; }
        @Override public LinkProperties linkProperties(Network ignored) { return links; }
        @Override public List<LanNetworkPath> localInterfaceCandidates() {
            return Collections.emptyList();
        }
    }

    private static ServiceController<ObservingService> createService() throws Exception {
        ServiceController<ObservingService> controller =
                Robolectric.buildService(ObservingService.class).create();
        Field startupField = TrackingService.class.getDeclaredField("startupThread");
        startupField.setAccessible(true);
        Thread startup = (Thread) startupField.get(controller.get());
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(5_000L);
            assertFalse("startup worker must stop before snapshot ordering test", startup.isAlive());
        }
        return controller;
    }

    private static void refresh(TrackingService service,
            LanPathReconcileSnapshot snapshot, String reason) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(
                "refreshLanTransferResources", LanPathReconcileSnapshot.class, String.class);
        method.setAccessible(true);
        method.invoke(service, snapshot, reason);
    }

    @Test
    public void olderTransferSnapshotCannotReachConsumersAfterNewerLifecyclePlan()
            throws Exception {
        ServiceController<ObservingService> controller = createService();
        try {
            ObservingService service = controller.get();
            SharedPreferences preferences = service.getApplicationContext()
                    .getSharedPreferences("device_finder_prefs", 0);
            assertTrue(preferences.edit().putBoolean("lan_file_transfer_enabled", true).commit());

            Network sameNetwork = ShadowNetwork.newInstance(9901);
            LanPathReconcileSnapshot older = LanPathReconcileSnapshot.capture(
                    new Reader(sameNetwork, "192.168.10.2"));
            LanPathReconcileSnapshot newer = LanPathReconcileSnapshot.capture(
                    new Reader(sameNetwork, "192.168.20.2"));

            assertEquals("both observations must represent the same logical Path Identity",
                    older.pathSet().paths().get(0).identity(),
                    newer.pathSet().paths().get(0).identity());
            assertNotEquals("dynamic path attributes must change the snapshot fingerprint",
                    older.pathSet().snapshotFingerprint(),
                    newer.pathSet().snapshotFingerprint());

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            lifecycle.reconcileCompletePlan(newer.pathSet().paths());

            // B is the newer reconciliation's Transfer refresh. A models an older
            // Transfer-only capture that completed later and must not be admitted.
            refresh(service, newer, "newer path publication");
            refresh(service, older, "delayed older transfer capture");

            assertEquals("the stale A snapshot must not reach any Transfer resource consumer",
                    1, service.consumedFingerprints.size());
            assertEquals("consumers must retain B's exact immutable path snapshot",
                    newer.pathSet().snapshotFingerprint(),
                    service.consumedFingerprints.get(0));
        } finally {
            controller.destroy();
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }
}
