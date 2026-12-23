package com.example.devicefinder;

/** Debug-only Service instance hosted in a second Linux process. */
public final class E4RemoteProcessService extends E4ProcessProbeService {
    @Override protected String databasePrefix() { return "e4_remote_"; }
}
