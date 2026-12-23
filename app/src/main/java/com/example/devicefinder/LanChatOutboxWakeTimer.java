package com.example.devicefinder;
// TS 2026-12-23 B1: one generation-owned timer; stale callbacks cannot wake the Outbox.
final class LanChatOutboxWakeTimer {
    interface Cancellable { void cancel(); boolean isDone(); }
    interface Scheduler { Cancellable schedule(Runnable task, long delayMs); }
    interface Clock { long nowMs(); }
    private final Object lock = new Object();
    private final Scheduler scheduler;
    private final Clock clock;
    private final Runnable wake;
    private Cancellable future;
    private long deadlineAtMs = Long.MAX_VALUE;
    private long generation;
    private boolean closed;
    LanChatOutboxWakeTimer(Scheduler scheduler, Clock clock, Runnable wake) {
        if (scheduler == null || clock == null || wake == null) throw new IllegalArgumentException("missing timer dependency");
        this.scheduler = scheduler; this.clock = clock; this.wake = wake;
    }
    boolean scheduleAt(long requestedDeadlineAtMs) {
        synchronized (lock) {
            if (closed || requestedDeadlineAtMs == Long.MAX_VALUE) return false;
            if (future != null && !future.isDone() && deadlineAtMs <= requestedDeadlineAtMs) return false;
            if (future != null) future.cancel();
            final long token = ++generation;
            long delay = Math.max(1L, requestedDeadlineAtMs - clock.nowMs());
            try {
                Cancellable next = scheduler.schedule(() -> fire(token), delay);
                future = next; deadlineAtMs = requestedDeadlineAtMs; return true;
            } catch (RuntimeException failure) {
                future = null; deadlineAtMs = Long.MAX_VALUE; generation++; throw failure;
            }
        }
    }
    private void fire(long token) {
        synchronized (lock) {
            if (closed || token != generation) return;
            future = null; deadlineAtMs = Long.MAX_VALUE;
        }
        wake.run();
    }
    void cancel() {
        synchronized (lock) {
            generation++;
            if (future != null) future.cancel();
            future = null; deadlineAtMs = Long.MAX_VALUE;
        }
    }
    void close() {
        synchronized (lock) {
            closed = true; generation++;
            if (future != null) future.cancel();
            future = null; deadlineAtMs = Long.MAX_VALUE;
        }
    }
    long deadlineAtMs() { synchronized (lock) { return deadlineAtMs; } }
    long generation() { synchronized (lock) { return generation; } }
    boolean hasPendingWake() { synchronized (lock) { return future != null && !future.isDone(); } }
}
