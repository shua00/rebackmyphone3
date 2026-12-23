package com.example.devicefinder;

/** Debug-only Service instance hosted in the app's default Linux process. */
public final class E4LocalProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return "e4_local_"; }
}
