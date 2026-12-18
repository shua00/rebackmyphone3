package com.example.devicefinder;

import static org.junit.Assert.*;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class LanTransferPairingReplayGuardAuditTest {
    private static final String LOCAL = "u27-local-peer";
    private static final String PREFLIGHT = "u27-preflight-peer";
    private static final String ATTACKER = "u27-unpaired-sender";
    private static final String VICTIM = "u27-legitimate-peer";

    @Test public void globalCapacityFailsClosedAndExpiresAtTtlBoundary() {
        LanTransferPairingReplayGuard guard = new LanTransferPairingReplayGuard(1_000L);
        long now = 50_000L;
        for (int i = 0; i < 256; i++) {
            assertTrue("each distinct session/sender key consumes one global slot",
                    guard.accept("session-" + i, ATTACKER, 1L, now));
        }
        assertFalse("the 257th live key is rejected at the global cap",
                guard.accept("session-over-cap", VICTIM, 1L, now));
        assertFalse("replay remains blocked before expiry",
                guard.accept("session-over-cap", VICTIM, 1L, now + 999L));
        assertTrue("expired entries are pruned at now >= expiresAt",
                guard.accept("session-after-ttl", VICTIM, 1L, now + 1_000L));
    }

    @Test public void unknownCancelFramesOverTcpCanExhaustProductionHostReplayGuard()
            throws Exception {
        AtomicInteger pairingRequests = new AtomicInteger();
        LanTransferPairingControlHost host = new LanTransferPairingControlHost(LOCAL,
                (sessionId, remotePeerId, sas, expiresAtElapsedMs) ->
                        pairingRequests.incrementAndGet());
        InetAddress loopback = InetAddress.getLoopbackAddress();
        host.start(loopback, 0);
        try {
            // Positive control: a valid P-256 REQUEST reaches Host.handle and is accepted.
            LanTransferPairingHandshake.InitiatorStart beforeFlood =
                    LanTransferPairingHandshake.begin(PREFLIGHT, LOCAL, UUID.randomUUID().toString(), 1L);
            LanTransferPairingControlProtocol.Message positiveResponse =
                    exchange(host.getBoundPort(), beforeFlood.request);
            assertEquals(LanTransferPairingControlProtocol.Type.RESPONSE, positiveResponse.type);
            assertEquals(1, pairingRequests.get());

            // A legitimate CANCEL for an existing session remains accepted at sequence 2.
            LanTransferPairingControlProtocol.Message activeCancel =
                    new LanTransferPairingControlProtocol.Message(
                            LanTransferPairingControlProtocol.Type.CANCEL,
                            beforeFlood.request.sessionId, PREFLIGHT, LOCAL, 2L, new byte[0]);
            LanTransferPairingControlProtocol.Message cancelAck =
                    exchange(host.getBoundPort(), activeCancel);
            assertEquals("valid active-session cancellation receives its ACK",
                    LanTransferPairingControlProtocol.Type.ACK, cancelAck.type);
            assertEquals(2L, cancelAck.sequence);
            assertTrue("valid active-session cancellation still removes the pending session",
                    host.pendingSessions().isEmpty());

            // One positive-control session already occupies a replay slot. 255 distinct
            // syntactically valid, empty-payload CANCELs from an unpaired sender fill 256.
            for (int i = 0; i < 255; i++) {
                LanTransferPairingControlProtocol.Message cancel =
                        new LanTransferPairingControlProtocol.Message(
                                LanTransferPairingControlProtocol.Type.CANCEL,
                                UUID.randomUUID().toString(), ATTACKER, LOCAL, 1L, new byte[0]);
                sendAndRequireSilentClose(host.getBoundPort(), cancel);
            }

            // The frame is a valid pairing REQUEST with a real ephemeral key, but the
            // transport drops it at ReplayGuard admission before Host.handle is called.
            LanTransferPairingHandshake.InitiatorStart victim =
                    LanTransferPairingHandshake.begin(VICTIM, LOCAL, UUID.randomUUID().toString(), 1L);
            assertTrue("capacity rejection closes the TCP stream without a pairing response",
                    exchangeExpectEof(host.getBoundPort(), victim.request));
            assertEquals("the legitimate request never reaches the production Host listener",
                    1, pairingRequests.get());
        } finally {
            host.close();
        }
    }

    private static LanTransferPairingControlProtocol.Message exchange(int port,
            LanTransferPairingControlProtocol.Message request) throws Exception {
        try (Socket socket = connect(port)) {
            writeFrame(socket, request);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            int length = in.readInt();
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            return LanTransferPairingControlProtocol.decode(bytes);
        }
    }

    private static boolean exchangeExpectEof(int port,
            LanTransferPairingControlProtocol.Message request) throws Exception {
        try (Socket socket = connect(port)) {
            writeFrame(socket, request);
            return socket.getInputStream().read() == -1;
        }
    }

    private static void sendAndRequireSilentClose(int port,
            LanTransferPairingControlProtocol.Message request) throws Exception {
        try (Socket socket = connect(port)) {
            writeFrame(socket, request);
            assertEquals("unknown CANCEL is silently discarded by Host", -1,
                    socket.getInputStream().read());
        }
    }

    private static Socket connect(int port) throws IOException {
        Socket socket = new Socket();
        socket.setSoTimeout(3_000);
        socket.connect(new java.net.InetSocketAddress(InetAddress.getLoopbackAddress(), port), 3_000);
        return socket;
    }

    private static void writeFrame(Socket socket,
            LanTransferPairingControlProtocol.Message request) throws IOException {
        byte[] frame = LanTransferPairingControlProtocol.encode(request);
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        out.writeInt(frame.length);
        out.write(frame);
        out.flush();
        socket.shutdownOutput();
    }
}
