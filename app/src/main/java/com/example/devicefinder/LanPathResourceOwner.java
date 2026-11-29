package com.example.devicefinder;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Independent resource-incarnation token for one listener/runtime.
 * Multiple resources on the same logical path deliberately receive different owner objects
 * while sharing the same immutable PathVersion.
 */
public final class LanPathResourceOwner {
    private final LanPathVersion pathVersion;
    private final AtomicBoolean active = new AtomicBoolean(true);

    public LanPathResourceOwner(LanPathVersion pathVersion) {
        if (pathVersion == null) throw new IllegalArgumentException("PathVersion is required");
        this.pathVersion = pathVersion;
    }

    public LanPathVersion pathVersion() { return pathVersion; }
    public boolean isActive() { return active.get(); }
    public boolean revoke() { return active.compareAndSet(true, false); }
    public boolean matches(LanPathIdentity identity) {
        return identity != null && pathVersion.pathIdentity.equals(identity);
    }
}
