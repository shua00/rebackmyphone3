package com.example.devicefinder;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** B2 service-level guard: AP wildcard ingress is HELLO-only, not a general chat ingress. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceSecondaryIngressIntegrationTest {
    private static Object field(Object target, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    @Test
    public void wildcardIngressRejectsAuthenticatedChatFramesBeforeReceiveOrAckWork() throws Exception {
        TrackingService service = new TrackingService();
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        String path = "ap|b2-ap0|192.168.210.67/24";
        DatagramSocket ingressSocket = new DatagramSocket(
                0, InetAddress.getByName("127.0.0.1"));
        try {
            LanChatListenerRuntime.Lease lease = runtime.register(path,
                    LanChatListenerKey.Role.BROADCAST_INGRESS, ingressSocket, 17L);
            LanChatDispatchContext ingress = LanChatDispatchContext.capture(runtime,
                    ingressSocket, path, LanChatListenerKey.Role.BROADCAST_INGRESS, 17L);
            assertNotNull(ingress);
            assertTrue(ingress.isCurrent());
            assertTrue("wildcard ingress permits discovery HELLO",
                    LanChatBroadcastIngressPolicy.allowsFrameType("peer.hello"));
            assertFalse("wildcard ingress must not accept peer ACK",
                    LanChatBroadcastIngressPolicy.allowsFrameType("peer.ack"));
            assertFalse("wildcard ingress must not accept chat fragments",
                    LanChatBroadcastIngressPolicy.allowsFrameType("chat.fragment"));

            JSONObject frame = LanP2pProtocol.create(
                    "chat.message", "b2-remote-peer", "android", "android-main");
            frame.put("message_id", "b2-ingress-must-not-accept-chat");
            frame.put("target_peer_id", "*");
            frame.put("body", "must be rejected at wildcard ingress");
            String secret = (String) field(TrackingService.class, "RESCUE_SECRET");
            byte[] bytes = LanP2pProtocol.encode(frame, secret);
            DatagramPacket packet = new DatagramPacket(bytes, bytes.length,
                    InetAddress.getByName("192.168.210.99"), 8888);

            service.handleSecondaryLanRealtimePacket(
                    ingressSocket, packet, 1_000L, ingress);

            Map<?, ?> pending = (Map<?, ?>) field(service, "pendingLanChatV2Receives");
            assertTrue("wildcard ingress must reject chat.message before receive persistence/ACK",
                    pending.isEmpty());
            assertTrue("rejected chat frame must not create an authenticated peer route",
                    ((LanChatPathRegistry) field(service, "lanChatPathRegistry"))
                            .getFreshPeerRoutes("b2-remote-peer", 1_001L).isEmpty());
            assertTrue("the receive-only ingress Lease remains current after a rejected frame",
                    runtime.isCurrent(lease));
        } finally {
            ingressSocket.close();
        }
    }
}
