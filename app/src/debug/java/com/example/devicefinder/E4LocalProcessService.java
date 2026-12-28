package com.example.devicefinder;

public final class E4LocalProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return "e4_local_"; }
    @Override protected String deviceId() { return "e4_sender"; }
    @Override protected String peerId() { return "e4_receiver"; }
    @Override protected boolean isSender() { return true; }
}
