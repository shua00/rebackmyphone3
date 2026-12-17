package com.example.devicefinder;

import org.junit.Test;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import static org.junit.Assert.*;

public class LanPathVersionAccessorAuditTest {
    @Test public void weakerAccessorCanPassWhileFullBindingCheckRejectsStalePathVersion()
            throws Exception {
        LanPathIdentity identity = LanNetworkPath.localInterfaceCandidate(
                "wlan-u19", (java.net.Inet4Address) InetAddress.getByName("192.168.10.2"),
                24, (java.net.Inet4Address) InetAddress.getByName("192.168.10.255")).identity();
        LanPathVersion oldVersion = new LanPathGenerationRegistry("service-old-u19")
                .currentOrCreate(identity);
        LanPathVersion newVersion = new LanPathGenerationRegistry("service-new-u19")
                .currentOrCreate(identity);
        assertEquals("both independent epochs start at the same numeric generation",
                oldVersion.pathGeneration, newVersion.pathGeneration);
        assertNotEquals(oldVersion, newVersion);

        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket oldSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        DatagramSocket newSocket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        try {
            String path = "same-path-fingerprint-u19";
            registry.registerListener(path, oldSocket, oldVersion);
            registry.recordVerifiedPeer("peer-u19", path,
                    new InetSocketAddress(InetAddress.getByName("192.168.10.20"), 8888),
                    1_000L, 121_000L, oldSocket, oldVersion.pathGeneration);
            LanChatPathRegistry.RouteBinding oldBinding =
                    registry.getFreshPeerRouteBinding("peer-u19", path, 1_001L);
            assertNotNull(oldBinding);

            // Replace the listener with a new service epoch but the same path fingerprint
            // and numeric pathGeneration. The captured old listener/socket remains open.
            registry.registerListener(path, newSocket, newVersion);

            assertTrue("local accessor checks listener usability/path/generation only",
                    oldBinding.isCurrentAndUsable());
            assertFalse("full registry check compares current listener identity and PathVersion",
                    registry.isCurrentBinding(oldBinding));
        } finally {
            oldSocket.close();
            newSocket.close();
        }
    }
}
