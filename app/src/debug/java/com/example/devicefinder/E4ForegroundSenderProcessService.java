package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Intent;

/**
 * Gate 2-only sender role. The production SenderService shares this process and its
 * app-private identity/ledger. Keep credential-refresh notifications inside this role:
 * a default-process TrackingService would see the shared feature flag and contend for
 * the same TCP listener port.
 */
public final class E4ForegroundSenderProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return ""; }
    @Override protected String deviceId() { return "e4_sender"; }
    @Override protected String peerId() { return "e4_receiver"; }
    @Override protected boolean isSender() { return true; }

    @Override public ComponentName startForegroundService(Intent intent) {
        if (intent != null && intent.getComponent() != null
                && TrackingService.class.getName().equals(intent.getComponent().getClassName())
                && "ACTION_LAN_TRANSFER_CREDENTIALS_UPDATED".equals(intent.getAction())) {
            Intent scoped = new Intent(intent).setClass(this, E4ForegroundSenderProcessService.class);
            return super.startForegroundService(scoped);
        }
        return super.startForegroundService(intent);
    }
}
