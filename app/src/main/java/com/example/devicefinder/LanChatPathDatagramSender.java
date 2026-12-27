package com.example.devicefinder;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;

/**
 * The production path-authorized UDP sender. It owns no socket or lease; each call must
 * carry the exact captured context, which is revalidated by LanChatDispatchContext and
 * LanDispatchGate immediately before the datagram is emitted.
 */
final class LanChatPathDatagramSender {
    private final LanDispatchGate gate;
    private final LanPathLifecycle lifecycle;

    LanChatPathDatagramSender(LanDispatchGate gate, LanPathLifecycle lifecycle) {
        if (gate == null || lifecycle == null) {
            throw new IllegalArgumentException("path gate and lifecycle required");
        }
        this.gate = gate;
        this.lifecycle = lifecycle;
    }

    void send(LanChatDispatchContext context, DatagramPacket packet) throws IOException {
        if (context == null || packet == null || context.socket == null || context.socket.isClosed()) {
            throw new SocketException("UDP socket or Lease context unavailable before send");
        }
        final DatagramSocket socket = context.socket;
        final boolean dispatched;
        try {
            dispatched = context.dispatch(gate, lifecycle, () -> {
                if (socket.isClosed()) throw new SocketException("UDP socket closed inside dispatch gate");
                socket.send(packet);
            });
        } catch (IOException failure) {
            throw failure;
        } catch (Exception failure) {
            SocketException wrapped = new SocketException(
                    "LAN UDP dispatch authorization failed: " + failure.getClass().getSimpleName());
            wrapped.initCause(failure);
            throw wrapped;
        }
        if (!dispatched) throw new SocketException("LAN UDP dispatch context is stale");
    }

    /**
     * SV 2026-12-27 BC-06E: fixed-recipient payloads carry the exact captured Peer×Path
     * binding through the existing Path Read Gate. This is the final authorization check;
     * no endpoint-only or replacement-route resolution is allowed.
     */
    void sendTarget(LanChatDispatchContext context, DatagramPacket packet,
            LanChatPathRegistry registry, LanChatPathRegistry.RouteBinding binding,
            String peerId) throws IOException {
        if (context == null || packet == null || context.socket == null || context.socket.isClosed()
                || registry == null || binding == null || peerId == null || peerId.trim().isEmpty()
                || packet.getAddress() == null || packet.getPort() < 1 || packet.getPort() > 65535
                || context.lease == null || context.lease.registryListener == null) {
            throw new SocketException("Fixed-target UDP dispatch requires an exact RouteBinding and Lease");
        }
        final DatagramSocket socket = context.socket;
        final InetSocketAddress endpoint = new InetSocketAddress(packet.getAddress(), packet.getPort());
        final boolean dispatched;
        try {
            dispatched = context.dispatch(gate, lifecycle, () -> {
                if (socket.isClosed()) throw new SocketException("UDP socket closed inside dispatch gate");
                boolean current = registry.isCurrentDispatchBinding(binding, peerId, endpoint,
                        context.pathFingerprint, context.lease.registryListener, socket,
                        context.pathVersion, context.resourceOwner, context.listenerGeneration,
                        android.os.SystemClock.elapsedRealtime());
                if (!current) throw new SocketException("Fixed-target Peer×Path RouteBinding is stale");
                socket.send(packet);
            });
        } catch (IOException failure) {
            throw failure;
        } catch (Exception failure) {
            SocketException wrapped = new SocketException(
                    "LAN fixed-target dispatch authorization failed: " + failure.getClass().getSimpleName());
            wrapped.initCause(failure);
            throw wrapped;
        }
        if (!dispatched) throw new SocketException("LAN fixed-target dispatch context is stale");
    }
}
