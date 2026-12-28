package com.example.devicefinder;

/**
 * Gate 2-only sender role. Its empty database prefix deliberately maps the production
 * SenderService and this role to the same app-private ledger and identity preferences.
 * Existing Gate 1 E4LocalProcessService keeps its historical e4_local_ isolation prefix.
 */
public final class E4ForegroundSenderProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return ""; }
    @Override protected String deviceId() { return "e4_sender"; }
    @Override protected String peerId() { return "e4_receiver"; }
    @Override protected boolean isSender() { return true; }
}
