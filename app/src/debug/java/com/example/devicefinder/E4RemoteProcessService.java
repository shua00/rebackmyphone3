package com.example.devicefinder;

public final class E4RemoteProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return "e4_remote_"; }
    @Override protected String deviceId() { return "e4_receiver"; }
    @Override protected String peerId() { return "e4_sender"; }
    @Override protected boolean isSender() { return false; }
}
