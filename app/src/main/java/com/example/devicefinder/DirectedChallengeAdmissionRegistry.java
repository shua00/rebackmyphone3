package com.example.devicefinder;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Atomic in-flight admission for directed peer challenges.
 * Queue admission and nonce lifetime are separate; an Admission is retained until
 * the corresponding nonce is ACKed, times out, or fails to dispatch.
 */
final class DirectedChallengeAdmissionRegistry {
    private final ConcurrentHashMap<Key, Admission> active = new ConcurrentHashMap<>();

    Admission tryAcquire(String peerId, LanChatDispatchContext context) {
        if (peerId == null || peerId.trim().isEmpty() || context == null
                || context.pathVersion == null || context.resourceOwner == null
                || !context.isCurrent()) return null;
        Key key = new Key(peerId, context.pathFingerprint, context.listenerGeneration,
                context.pathVersion, context.lease, context.resourceOwner);
        Admission admission = new Admission(key);
        return active.putIfAbsent(key, admission) == null ? admission : null;
    }

    boolean release(Admission admission) {
        return admission != null && active.remove(admission.key, admission);
    }

    int size() { return active.size(); }

    static final class Admission {
        private final Key key;
        private Admission(Key key) { this.key = key; }
    }

    private static final class Key {
        final String peerId;
        final String pathFingerprint;
        final long listenerGeneration;
        final Object pathVersion;
        final Object lease;
        final Object resourceOwner;

        Key(String peerId, String pathFingerprint, long listenerGeneration,
                Object pathVersion, Object lease, Object resourceOwner) {
            this.peerId = peerId;
            this.pathFingerprint = pathFingerprint;
            this.listenerGeneration = listenerGeneration;
            this.pathVersion = pathVersion;
            this.lease = lease;
            this.resourceOwner = resourceOwner;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Key)) return false;
            Key that = (Key) other;
            return listenerGeneration == that.listenerGeneration
                    && peerId.equals(that.peerId)
                    && pathFingerprint.equals(that.pathFingerprint)
                    && Objects.equals(pathVersion, that.pathVersion)
                    && lease == that.lease
                    && resourceOwner == that.resourceOwner;
        }

        @Override public int hashCode() {
            int result = Objects.hash(peerId, pathFingerprint, listenerGeneration);
            result = 31 * result + (pathVersion == null ? 0 : pathVersion.hashCode());
            result = 31 * result + System.identityHashCode(lease);
            result = 31 * result + System.identityHashCode(resourceOwner);
            return result;
        }
    }
}
