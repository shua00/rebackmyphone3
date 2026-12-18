package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.DatagramSocket;
import java.net.InetAddress;
import org.junit.Test;

public class LanListenerReadyResourceOwnerAuditTest {
    private static LanNetworkPath path() throws Exception {
        return LanNetworkPath.localInterfaceCandidate("wlan0",
                (java.net.Inet4Address) InetAddress.getByName("192.168.1.2"), 24,
                (java.net.Inet4Address) InetAddress.getByName("192.168.1.255"));
    }

    @Test public void accessorCanRemainReadyAfterOwnerRevocationButRuntimeLeaseCannot()
            throws Exception {
        LanNetworkPath path = path();
        LanPathLifecycle lifecycle = new LanPathLifecycle("u24-owner-revoke-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance instance =
                new LanChatListenerInstance(path.snapshotFingerprint(), version, owner);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(registry);
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            assertTrue(instance.markIngressReady());
            LanChatListenerRuntime.Lease lease = runtime.register(
                    path.snapshotFingerprint(), socket, version, owner);
            assertTrue(instance.isIngressReady());
            assertTrue(runtime.isCurrent(lease));

            assertTrue(owner.revoke());

            // This accessor is deliberately a local instance-state signal only.
            // It does not independently establish current resource authorization.
            assertTrue("local READY bit remains set until the owner is stopped/retired",
                    instance.isIngressReady());
            assertFalse("the Runtime Lease is no longer current after owner revocation",
                    runtime.isCurrent(lease));
            assertFalse("the exact owner is no longer active", lease.resourceOwner.isActive());
            assertTrue("logical PathVersion itself remains current in this test",
                    lifecycle.isCurrent(version));
        } finally {
            socket.close();
        }
    }

    @Test public void lifecycleRetirementInvalidatesRuntimeLeaseEvenIfInstanceReadyBitRemains()
            throws Exception {
        LanNetworkPath path = path();
        LanPathLifecycle lifecycle = new LanPathLifecycle("u24-path-retire-epoch");
        LanPathVersion version = lifecycle.reconcileCompletePlan(
                java.util.Collections.singletonList(path)).current.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance instance =
                new LanChatListenerInstance(path.snapshotFingerprint(), version, owner);
        LanChatListenerRuntime runtime = new LanChatListenerRuntime(new LanChatPathRegistry());
        DatagramSocket socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            assertTrue(instance.markIngressReady());
            LanChatListenerRuntime.Lease lease = runtime.register(
                    path.snapshotFingerprint(), socket, version, owner);
            assertTrue(runtime.isCurrent(lease));

            lifecycle.reconcileCompletePlan(java.util.Collections.<LanNetworkPath>emptyList());

            assertTrue(instance.isIngressReady());
            assertFalse(runtime.isCurrent(lease));
            assertFalse(owner.isActive());
        } finally {
            socket.close();
        }
    }
}
