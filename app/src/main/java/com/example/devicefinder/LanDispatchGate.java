package com.example.devicefinder;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Serializes the final authorization check with a UDP dispatch and path/service retirement.
 *
 * Lock order is fixed: Service Gate -> Path Gate. The caller must keep the action short:
 * it is intended for one non-blocking socket send only. Never perform encoding, persistence,
 * retries, waits, listener shutdown, or thread joins while a gate is held.
 *
 * One instance belongs to one Service Epoch. Path locks are keyed by stable Path Identity;
 * LanPathLifecycle already bounds identities per Service Epoch.
 */
public final class LanDispatchGate {
    public interface DispatchAction {
        void dispatch() throws Exception;
    }

    private final String serviceEpoch;
    private final ReentrantReadWriteLock serviceLock = new ReentrantReadWriteLock(true);
    private final ConcurrentHashMap<LanPathIdentity, ReentrantReadWriteLock> pathLocks =
            new ConcurrentHashMap<>();
    private final AtomicBoolean serviceClosed = new AtomicBoolean(false);

    public LanDispatchGate(String serviceEpoch) {
        if (serviceEpoch == null || serviceEpoch.trim().isEmpty())
            throw new IllegalArgumentException("Service Epoch is required");
        this.serviceEpoch = serviceEpoch;
    }

    private ReentrantReadWriteLock pathLock(LanPathIdentity identity) {
        if (identity == null) throw new IllegalArgumentException("Path Identity is required");
        return pathLocks.computeIfAbsent(identity, ignored -> new ReentrantReadWriteLock(true));
    }

    /**
     * Execute exactly one dispatch while both read gates are held.
     * Returns false without invoking the action when any authorization token is stale.
     */
    public boolean dispatch(LanPathVersion version, LanPathResourceOwner owner,
            LanPathLifecycle lifecycle, DispatchAction action) throws Exception {
        if (version == null || owner == null || lifecycle == null || action == null
                || !serviceEpoch.equals(version.serviceEpoch)
                || !version.equals(owner.pathVersion())
                || !lifecycle.isCurrent(version) || !owner.isActive()) return false;
        Lock serviceRead = serviceLock.readLock();
        serviceRead.lock();
        try {
            Lock pathRead = pathLock(version.pathIdentity).readLock();
            pathRead.lock();
            try {
                if (serviceClosed.get() || !serviceEpoch.equals(version.serviceEpoch)
                        || !version.equals(owner.pathVersion())
                        || !owner.isActive()
                        || !lifecycle.isCurrent(version)) return false;
                action.dispatch();
                return true;
            } finally {
                pathRead.unlock();
            }
        } finally {
            serviceRead.unlock();
        }
    }

    /**
     * Exclude dispatches on one logical path while its lifecycle/owners are published or
     * revoked. The caller performs only in-memory state changes here; close/join happens later.
     */
    public void withPathWrite(LanPathIdentity identity, Runnable mutation) {
        if (mutation == null) throw new IllegalArgumentException("Path mutation is required");
        Lock serviceRead = serviceLock.readLock();
        serviceRead.lock();
        try {
            if (serviceClosed.get()) return;
            Lock pathWrite = pathLock(identity).writeLock();
            pathWrite.lock();
            try {
                mutation.run();
            } finally {
                pathWrite.unlock();
            }
        } finally {
            serviceRead.unlock();
        }
    }

    /**
     * Exclude all dispatches and path mutations before Service teardown begins.
     * Do not hold this gate while waiting for worker termination or doing blocking cleanup.
     */
    public void closeService(Runnable teardownPublication) {
        if (teardownPublication == null)
            throw new IllegalArgumentException("Service teardown is required");
        Lock serviceWrite = serviceLock.writeLock();
        serviceWrite.lock();
        try {
            serviceClosed.set(true);
            teardownPublication.run();
        } finally {
            serviceWrite.unlock();
        }
    }

    public boolean isServiceClosed() { return serviceClosed.get(); }

    public String serviceEpoch() { return serviceEpoch; }

    int trackedPathLockCountForTest() { return pathLocks.size(); }
}
