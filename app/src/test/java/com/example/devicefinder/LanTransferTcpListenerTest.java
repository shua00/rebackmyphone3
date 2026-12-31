package com.example.devicefinder;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.Enumeration;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LanTransferTcpListenerTest {
    private static java.net.Inet4Address nonLoopbackIpv4Address() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();
            if (!network.isUp() || network.isLoopback()) continue;
            Enumeration<InetAddress> addresses = network.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress address = addresses.nextElement();
                if (address instanceof java.net.Inet4Address
                        && !address.isLoopbackAddress() && !address.isAnyLocalAddress())
                    return (java.net.Inet4Address) address;
            }
        }
        return null;
    }

    @Test
    public void rejectsMissingOrWeakTransferCredentials() {
        Context context = RuntimeEnvironment.getApplication();
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES, new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) {}
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        try {
            new LanTransferTcpListener(context, store, filesystem, "receiver", "short",
                    ignored -> true, null);
            fail("weak secret must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("provisioned secret"));
        } finally {
            store.closeStore();
        }
    }

    @Test
    public void listenerBindsConcreteAddressAndClosesAcceptLoop() throws Exception {
        java.net.Inet4Address address = nonLoopbackIpv4Address();
        assumeTrue("No non-loopback interface available in this test environment", address != null);
        Context context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("lan_p2p_transfer.db");
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES, new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) {}
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        LanTransferTcpListener listener = new LanTransferTcpListener(context, store, filesystem,
                "receiver", "test-transfer-secret-0123456789", ignored -> true, null);
        try {
            try {
                listener.start(InetAddress.getLoopbackAddress(), 0);
                fail("loopback must not be accepted as a Wi-Fi bind address");
            } catch (IllegalArgumentException expected) {
                // expected
            }
            listener.start(address, 0);
            assertTrue(listener.isRunning());
            assertTrue(listener.getBoundPort() > 0);
            try (Socket client = new Socket(address, listener.getBoundPort())) {
                assertTrue(client.isConnected());
                assertEquals(address, client.getLocalAddress());
            }
        } finally {
            listener.close();
            assertFalse(listener.isRunning());
            store.closeStore();
        }
    }

    @Test
    public void revokedPathOwnerPreventsTcpListenerStart() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("lan_p2p_transfer.db");
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES,
                new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) {}
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan-r3",
                (java.net.Inet4Address) InetAddress.getByName("192.168.60.2"), 24,
                (java.net.Inet4Address) InetAddress.getByName("192.168.60.255"));
        LanPathLifecycle lifecycle = new LanPathLifecycle("tcp-owner-revocation");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanTransferTcpListener listener = new LanTransferTcpListener(context, store, filesystem,
                "receiver", ignored -> "test-transfer-secret-0123456789", ignored -> true, null, owner);
        try {
            assertTrue(owner.revoke());
            try {
                listener.start(InetAddress.getLoopbackAddress(), 0);
                fail("A revoked path owner must not start a TCP listener");
            } catch (IllegalStateException expected) {
                // Owner revocation is checked before validating or binding the local address.
            }
            assertFalse(listener.isRunning());
        } finally {
            listener.close();
            store.closeStore();
        }
    }

    @Test
    public void tcpListenerCanBeReplacedAfterOldOwnerRevocation() throws Exception {
        InetAddress address = nonLoopbackAddress();
        assumeTrue("No non-loopback interface available in this test environment", address != null);
        Context context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("lan_p2p_transfer.db");
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES,
                new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) {}
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("tcp-r3-replacement",
                address, 24, null);
        assertEquals("replacement path must preserve the selected IPv4 bind address",
                address, path.localAddress);
        LanPathLifecycle lifecycle = new LanPathLifecycle("tcp-listener-replacement");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner oldOwner = new LanPathResourceOwner(version, lifecycle);
        LanTransferTcpListener oldListener = new LanTransferTcpListener(context, store, filesystem,
                "receiver", ignored -> "test-transfer-secret-0123456789", ignored -> true, null, oldOwner);
        LanPathResourceOwner nextOwner = null;
        LanTransferTcpListener nextListener = null;
        try {
            oldListener.start(path, address, 0);
            assertTrue(oldListener.isRunning());
            assertEquals(address, oldListener.getBoundAddress());
            assertTrue("old listener must own a real bound port before revocation",
                    oldListener.getBoundPort() > 0);

            oldListener.close();
            assertFalse(oldOwner.isActive());
            assertFalse(oldListener.isRunning());

            nextOwner = new LanPathResourceOwner(version, lifecycle);
            nextListener = new LanTransferTcpListener(context, store, filesystem,
                    "receiver", ignored -> "test-transfer-secret-0123456789",
                    ignored -> true, null, nextOwner);
            nextListener.start(path, address, 0);
            assertTrue(nextListener.isRunning());
            assertEquals(address, nextListener.getBoundAddress());
            assertTrue(nextListener.getBoundPort() > 0);
            assertTrue(nextOwner.isActive());
        } finally {
            if (nextListener != null) nextListener.close();
            oldListener.close();
            if (nextOwner != null) nextOwner.revoke();
            oldOwner.revoke();
            store.closeStore();
        }
    }
}
