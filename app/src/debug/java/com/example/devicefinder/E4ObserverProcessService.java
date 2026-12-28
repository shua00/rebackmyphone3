package com.example.devicefinder;

/** Debug-only third Guest role. It is a distinct TrackingService process and SQLite namespace. */
public final class E4ObserverProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return "e4_observer_"; }
    @Override protected String deviceId() { return "e4_observer"; }
    @Override protected String peerId() { return "e4_sender"; }
    @Override protected boolean isSender() { return false; }
}
