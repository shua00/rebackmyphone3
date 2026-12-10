package com.example.devicefinder;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Immutable proof captured on the authenticated ACK ingress thread.
 *
 * A receipt authorizes only the message-scoped durable ACK mutation that was in flight
 * when the exact listener/route was live. It is not a route lease and never authorizes
 * a reply, peer-route refresh, fragment-window advance, or payload dispatch.
 */
final class LanChatAckIngressReceipt {
    final String messageId;
    final String peerId;
    final String pathFingerprint;
    final DatagramSocket socket;
    final long listenerGeneration;
    final long resourceLeaseId;
    final InetSocketAddress endpoint;
    final String ackType;
    final int fragmentIndex;
    final LanChatPathRegistry.RouteBinding routeBinding;

    private LanChatAckIngressReceipt(String messageId, String peerId,
            LanChatDispatchContext context, InetSocketAddress endpoint,
            String ackType, int fragmentIndex,
            LanChatPathRegistry.RouteBinding routeBinding) {
        this.messageId = messageId;
        this.peerId = peerId;
        this.pathFingerprint = context.pathFingerprint;
        this.socket = context.socket;
        this.listenerGeneration = context.listenerGeneration;
        this.resourceLeaseId = context.lease.resourceLeaseId;
        this.endpoint = endpoint;
        this.ackType = ackType;
        this.fragmentIndex = fragmentIndex;
        this.routeBinding = routeBinding;
    }

    /** Accept only chat.ack/-1 or chat.fragment.ack with an in-range fragment index. */
    static LanChatAckIngressReceipt capture(String messageId, String peerId,
            InetAddress sourceAddress, int sourcePort, LanChatDispatchContext context,
            String ackType, int fragmentIndex, LanDispatchGate gate,
            LanPathLifecycle lifecycle, LanChatPathRegistry registry, long nowElapsedMs) {
        boolean ordinaryAck = "chat.ack".equals(ackType) && fragmentIndex == -1;
        boolean fragmentAck = "chat.fragment.ack".equals(ackType)
                && fragmentIndex >= 0 && fragmentIndex < LanP2pFragments.MAX_FRAGMENTS;
        if (messageId == null || messageId.isEmpty() || peerId == null || peerId.isEmpty()
                || sourceAddress == null || sourcePort < 1 || sourcePort > 65535
                || context == null || context.role != LanChatListenerKey.Role.UNICAST
                || gate == null || lifecycle == null || registry == null
                || (!ordinaryAck && !fragmentAck)) return null;
        final InetSocketAddress endpoint = new InetSocketAddress(sourceAddress, sourcePort);
        final AtomicReference<LanChatAckIngressReceipt> captured = new AtomicReference<>();
        try {
            // This read-side admission is serialized with Path Owner/Listener retirement.
            // Keep the action in-memory only: no SQLite work or network I/O under the gate.
            boolean admitted = context.dispatch(gate, lifecycle, () -> {
                LanChatPathRegistry.RouteBinding binding =
                        registry.findCurrentPeerRouteBinding(peerId, context.pathFingerprint,
                                context.socket, context.listenerGeneration, endpoint, nowElapsedMs);
                if (binding == null || !binding.isCurrentAndUsable()
                        || binding.listener.resourceOwner != context.resourceOwner
                        || (binding.pathVersion != null
                            && !binding.pathVersion.equals(context.pathVersion))) return;
                captured.set(new LanChatAckIngressReceipt(messageId, peerId, context,
                        endpoint, ackType, fragmentIndex, binding));
            });
            return admitted ? captured.get() : null;
        } catch (Exception rejected) {
            return null;
        }
    }

    boolean matches(String candidateMessageId, String candidatePeerId,
            InetAddress address, int port, LanChatDispatchContext context,
            String candidateAckType, int candidateFragmentIndex) {
        if (context == null || address == null || routeBinding == null
                || !messageId.equals(candidateMessageId) || !peerId.equals(candidatePeerId)
                || !ackType.equals(candidateAckType) || fragmentIndex != candidateFragmentIndex
                || socket != context.socket || !pathFingerprint.equals(context.pathFingerprint)
                || listenerGeneration != context.listenerGeneration
                || resourceLeaseId != context.lease.resourceLeaseId
                || !endpoint.equals(new InetSocketAddress(address, port))) return false;
        return routeBinding.listener != null && routeBinding.route != null
                && routeBinding.listener.socket == socket
                && routeBinding.listener.generation == listenerGeneration
                && pathFingerprint.equals(routeBinding.route.pathFingerprint)
                && peerId.equals(routeBinding.route.peerId)
                && endpoint.equals(routeBinding.route.endpoint)
                && (routeBinding.pathVersion == null
                    || routeBinding.pathVersion.equals(context.pathVersion));
    }

    /** Shared by ordinary and fragment ACK workers; stale contexts need a captured receipt. */
    /** A retired context passes only with this receipt; it never restores route/send authority. */
    static boolean isPersistenceAllowed(boolean storeAvailable, InetAddress sourceAddress,
            LanChatDispatchContext context, boolean receiptAdmitted) {
        return storeAvailable && sourceAddress != null && context != null
                && (context.isCurrent() || receiptAdmitted);
    }
}