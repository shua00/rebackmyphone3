package com.example.devicefinder;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Owns one independent partial CPU WakeLock for one LAN fragment-build invocation.
 * The factory must return a fresh lock per call; no shared/reference-counted lock is used.
 */
final class LanChatBuildWakeLockGuard {
    static final long TIMEOUT_MS = 60_000L;

    interface Lock {
        void acquire(long timeoutMs);
        boolean isHeld();
        void release();
    }

    interface LockFactory {
        Lock create();
    }

    private LanChatBuildWakeLockGuard() {}

    static <T> T run(LockFactory factory, Callable<T> operation,
            Consumer<String> diagnostic) throws Exception {
        Lock lock = null;
        try {
            lock = factory.create();
            if (lock == null) {
                logSafely(diagnostic, "unavailable: PowerManager or WakeLock was null");
            } else {
                lock.acquire(TIMEOUT_MS);
            }
        } catch (RuntimeException acquireFailure) {
            lock = null;
            logSafely(diagnostic, "acquire failed: "
                    + acquireFailure.getClass().getSimpleName());
        }

        try {
            return operation.call();
        } finally {
            if (lock != null) {
                try {
                    // A timed-out lock is already released by Android; do not release twice.
                    if (lock.isHeld()) lock.release();
                } catch (RuntimeException releaseFailure) {
                    logSafely(diagnostic, "release failed: "
                            + releaseFailure.getClass().getSimpleName());
                }
            }
        }
    }

    private static void logSafely(Consumer<String> diagnostic, String message) {
        try {
            if (diagnostic != null) diagnostic.accept(message);
        } catch (RuntimeException ignored) {
            // Diagnostics must never prevent message validation or fragment construction.
        }
    }
}
