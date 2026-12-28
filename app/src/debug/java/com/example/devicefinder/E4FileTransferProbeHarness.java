package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Bundle;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Debug-only Gate 2 driver. It exercises the production File Transfer discovery,
 * pairing, sender worker, TCP listener/session, durable chunk store and filesystem.
 * No production service API or wire protocol is added for this test.
 */
final class E4FileTransferProbeHarness {
    static final int ENABLE = 30, ANNOUNCE = 31, PAIR_START = 32, PAIR_STATUS = 33,
            PAIR_CONFIRM = 34, REFRESH = 35, START_TRANSFER = 36, STATUS = 37,
            ACCEPT = 38, FEATURE_OFF = 39, WORKER_STATUS = 41;
    private static final String PREFS = "device_finder_prefs";
    private static final String FEATURE_KEY = "lan_file_transfer_enabled";
    private static final int CHUNK_SIZE = 16 * 1024;
    private static final long SOURCE_SIZE = 4L * 1024L * 1024L;

    private final E4ProcessProbeService service;
    private volatile LanTransferSenderWorker worker;
    private volatile Thread workerThread;
    private volatile String workerState = "not_started";
    private volatile int workerProgress;
    private volatile int workerNetworkSnapshotCaptures;
    private volatile List<LanNetworkPath> latestPaths = java.util.Collections.emptyList();
    private File sourceFile;
    private LanTransferStore senderStore;

    E4FileTransferProbeHarness(E4ProcessProbeService service) { this.service = service; }

    void handle(int what, Bundle data, Bundle result) throws Exception {
        switch (what) {
            case ENABLE: enable(result); break;
            case ANNOUNCE: announce(result); break;
            case PAIR_START: startPairing(result); break;
            case PAIR_STATUS: pairingStatus(result); break;
            case PAIR_CONFIRM: confirmPairing(result); break;
            case REFRESH: refresh(result); break;
            case START_TRANSFER: startTransfer(data, result); break;
            case STATUS: transferStatus(data, result); break;
            case WORKER_STATUS: workerStatus(result); break;
            case ACCEPT: accept(data, result); break;
            case FEATURE_OFF: disableAndVerify(result); break;
            default: throw new IllegalArgumentException("Unknown E4 Gate 2 command " + what);
        }
        result.putBoolean("ok", true);
        result.putInt("pid", android.os.Process.myPid());
        result.putString("serviceEpoch", serviceEpoch());
    }

    private void enable(Bundle result) throws Exception {
        if (!service.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(FEATURE_KEY, false).commit())
            throw new IllegalStateException("Unable to persist Gate 2 feature-off bootstrap");
        reconcileSharedPathSnapshot("E4 Gate 2 common Path Lifecycle bootstrap");
        LanTransferPeerDirectory.clear(service);
        if (!service.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(FEATURE_KEY, true).commit())
            throw new IllegalStateException("Unable to persist Gate 2 feature enable");
        invoke("refreshLanTransferResourcesFromCurrentSnapshot",
                new Class<?>[]{String.class}, "E4 Gate 2 enable");
        Map<?, ?> hosts = map("lanTransferPairingControlHosts");
        Map<?, ?> discoveries = map("lanTransferDiscoveries");
        result.putBoolean("featureEnabled", LanTransferFeature.isEnabled(service));
        result.putInt("pairingHostCount", hosts.size());
        result.putInt("discoveryCount", discoveries.size());
        result.putInt("tcpListenerCount", map("lanTransferTcpListeners").size());
        if (hosts.isEmpty() || discoveries.isEmpty())
            throw new IllegalStateException("Production Pairing/Discovery resources did not start");
    }

    private void announce(Bundle result) throws Exception {
        for (Object value : map("lanTransferDiscoveries").values())
            ((LanTransferDiscovery) value).announceNow();
        List<LanTransferPeerDirectory.Candidate> candidates =
                LanTransferPeerDirectory.findCurrentAll(service, service.e4PeerId(),
                        System.currentTimeMillis());
        result.putInt("candidateCount", candidates.size());
        for (LanTransferPeerDirectory.Candidate candidate : candidates) {
            if (candidate.isPairingConnectable()) {
                result.putString("candidateHost", candidate.host);
                result.putInt("candidatePairingPort", candidate.pairingPort);
                result.putInt("candidateFilePort", candidate.port);
                result.putString("candidatePathFingerprint", candidate.networkFingerprint);
                break;
            }
        }
    }

    private void startPairing(Bundle result) throws Exception {
        List<LanTransferPeerDirectory.Candidate> candidates =
                LanTransferPeerDirectory.findCurrentAll(service, service.e4PeerId(),
                        System.currentTimeMillis());
        LanTransferPeerDirectory.Candidate selected = null;
        for (LanTransferPeerDirectory.Candidate candidate : candidates) {
            if (candidate.isPairingConnectable()) { selected = candidate; break; }
        }
        if (selected == null) throw new IOException("No fresh independent File Transfer discovery candidate");
        invoke("handleLanTransferPairingStart", new Class<?>[]{String.class, String.class},
                service.e4PeerId(), selected.host);
        pairingStatus(result);
    }

    private void pairingStatus(Bundle result) throws Exception {
        for (Object value : map("lanTransferPairingInitiators").values()) {
            LanTransferPairingInitiator initiator = (LanTransferPairingInitiator) value;
            if (!service.e4PeerId().equals(initiator.remotePeerId())) continue;
            result.putBoolean("pairingFound", true);
            result.putString("pairingRole", "initiator");
            result.putString("pairingSessionId", initiator.sessionId());
            result.putString("pairingSas", initiator.shortAuthenticationCode());
            result.putString("pairingState", initiator.state().name());
            result.putBoolean("paired", isPeerTrusted());
            return;
        }
        for (Object value : map("lanTransferPairingControlHosts").values()) {
            LanTransferPairingControlHost host = (LanTransferPairingControlHost) value;
            for (LanTransferPairingControlHost.Pending pending : host.pendingSessions()) {
                if (!service.e4PeerId().equals(pending.remotePeerId)) continue;
                result.putBoolean("pairingFound", true);
                result.putString("pairingRole", "responder");
                result.putString("pairingSessionId", pending.sessionId);
                result.putString("pairingSas", pending.sas);
                result.putString("pairingState", pending.state.name());
                result.putBoolean("paired", isPeerTrusted());
                return;
            }
        }
        result.putBoolean("pairingFound", false);
        result.putBoolean("paired", isPeerTrusted());
    }

    private void confirmPairing(Bundle result) throws Exception {
        Bundle current = new Bundle();
        pairingStatus(current);
        if (!current.getBoolean("pairingFound")) {
            if (current.getBoolean("paired")) { pairingStatus(result); return; }
            throw new IllegalStateException("No pending production pairing ceremony for the peer");
        }
        invoke("handleLanTransferPairingDecision",
                new Class<?>[]{String.class, String.class, String.class, String.class, String.class},
                "ACTION_LAN_TRANSFER_PAIRING_CONFIRM", current.getString("pairingSessionId"),
                service.e4PeerId(), current.getString("pairingSas"), current.getString("pairingRole"));
        pairingStatus(result);
    }

    private void reconcileSharedPathSnapshot(String reason) throws Exception {
        ConnectivityManager cm = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) throw new IOException("ConnectivityManager unavailable");
        LanPathReconcileSnapshot snapshot = (LanPathReconcileSnapshot) invoke(
                "captureLanPathReconcileSnapshot", new Class<?>[]{ConnectivityManager.class}, cm);
        Object published = invoke("reconcileLanPathSnapshot",
                new Class<?>[]{LanPathReconcileSnapshot.class, String.class}, snapshot, reason);
        if (!Boolean.TRUE.equals(published))
            throw new IllegalStateException("Shared Path Lifecycle publication failed: " + reason);
    }

    private void refresh(Bundle result) throws Exception {
        reconcileSharedPathSnapshot("E4 Gate 2 post-pair shared snapshot refresh");
        boolean running = false;
        int port = -1;
        for (Object value : map("lanTransferTcpListeners").values()) {
            LanTransferTcpListener listener = (LanTransferTcpListener) value;
            running |= listener.isRunning();
            if (listener.isRunning()) port = listener.getBoundPort();
        }
        result.putBoolean("paired", isPeerTrusted());
        result.putInt("pairingHostCount", map("lanTransferPairingControlHosts").size());
        result.putInt("discoveryCount", map("lanTransferDiscoveries").size());
        result.putInt("tcpListenerCount", map("lanTransferTcpListeners").size());
        result.putBoolean("tcpListenerRunning", running);
        result.putInt("tcpListenerPort", port);
        if (!isPeerTrusted()) throw new SecurityException("Peer credentials are not committed");
        if (!running) throw new IllegalStateException("Production TCP file listener did not start after pairing");
    }

    private void startTransfer(Bundle data, Bundle result) throws Exception {
        if (!service.e4IsSender()) throw new IllegalStateException("Only E4 sender may start a transfer");
        String transferId = data == null ? null : data.getString("transferId");
        if (transferId == null || !transferId.matches("[A-Za-z0-9._:-]{1,128}"))
            throw new IllegalArgumentException("A valid transferId is required");
        if (!isPeerTrusted()) throw new SecurityException("Cannot start transfer before authenticated pairing");
        if (workerThread != null && workerThread.isAlive())
            throw new IllegalStateException("A Gate 2 sender worker is already running");

        File outbox = new File(service.getFilesDir(), "lan-transfer-outbox");
        if (!outbox.isDirectory() && !outbox.mkdirs())
            throw new IOException("Unable to create production File Transfer outbox");
        sourceFile = new File(outbox, "e4-gate2-source-" + transferId + ".bin");
        String wholeHash = createSourceFile(sourceFile, SOURCE_SIZE);
        LanTransferStore.Offer offer = new LanTransferStore.Offer(transferId,
                service.e4DeviceId(), service.e4PeerId(), "e4-gate2-" + transferId + ".bin",
                SOURCE_SIZE, wholeHash, System.currentTimeMillis(), "application/octet-stream");
        LanTransferCredentials.Value credentials = LanTransferCredentials.load(service);
        if (credentials == null) throw new SecurityException("Committed peer credentials are unavailable");
        senderStore = new LanTransferStore(service);
        List<LanNetworkPath> initialPaths = currentPaths();
        latestPaths = initialPaths;
        LanTransferSenderWorker.NetworkProvider networks = new LanTransferSenderWorker.NetworkProvider() {
            @Override public Network currentWifiNetwork() throws IOException {
                throw new IOException("Worker must use the single per-attempt NetworkSnapshot");
            }
            @Override public LanNetworkPath currentLanNetworkPath() throws IOException {
                throw new IOException("Worker must use the single per-attempt NetworkSnapshot");
            }
            @Override public List<LanNetworkPath> currentLanNetworkPaths() throws IOException {
                throw new IOException("Worker must use the single per-attempt NetworkSnapshot");
            }
            @Override public LanTransferSenderWorker.NetworkSnapshot currentNetworkSnapshot()
                    throws IOException {
                workerNetworkSnapshotCaptures++;
                return new LanTransferSenderWorker.NetworkSnapshot(currentPaths());
            }
        };
        LanTransferSenderWorker.EndpointProvider endpoints = new LanTransferSenderWorker.EndpointProvider() {
            @Override public LanTransferSenderWorker.Endpoint currentEndpoint() throws IOException {
                List<LanTransferSenderWorker.Endpoint> all = currentEndpoints();
                return all.isEmpty() ? null : all.get(0);
            }
            @Override public List<LanTransferSenderWorker.Endpoint> currentEndpoints() throws IOException {
                List<LanNetworkPath> paths = latestPaths.isEmpty() ? currentPaths() : latestPaths;
                List<LanTransferSenderWorker.Endpoint> found = new ArrayList<>();
                for (LanTransferPeerDirectory.Candidate candidate :
                        LanTransferPeerDirectory.findCurrentAll(service, service.e4PeerId(),
                                System.currentTimeMillis())) {
                    if (!candidate.isConnectable()) continue;
                    for (LanNetworkPath path : paths) {
                        if (candidate.networkFingerprint.equals(path.diagnosticFingerprint())) {
                            found.add(new LanTransferSenderWorker.Endpoint(candidate.host,
                                    candidate.port, candidate.networkFingerprint));
                            break;
                        }
                    }
                }
                return found;
            }
        };
        workerState = "starting";
        workerProgress = 0;
        worker = new LanTransferSenderWorker(senderStore, credentials, networks, sourceFile,
                offer, service.e4DeviceId(), endpoints, CHUNK_SIZE, 60, 120_000L,
                new LanTransferSenderWorker.Listener() {
                    @Override public void onState(String state) { workerState = state; }
                    @Override public void onProgress(int sent, int batch) {
                        workerProgress++;
                        try { Thread.sleep(25L); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                    }
                });
        workerThread = new Thread(worker, "E4-Gate2-Production-Transfer-Worker");
        workerThread.setDaemon(true);
        workerThread.start();
        result.putString("transferId", transferId);
        result.putString("sourcePath", sourceFile.getAbsolutePath());
        result.putLong("sourceSize", SOURCE_SIZE);
        result.putString("sourceSha256", wholeHash);
        result.putInt("chunkSizeBytes", CHUNK_SIZE);
        result.putInt("expectedChunks", (int) ((SOURCE_SIZE + CHUNK_SIZE - 1) / CHUNK_SIZE));
        result.putInt("initialPathCount", initialPaths.size());
        result.putInt("workerNetworkSnapshotCaptures", workerNetworkSnapshotCaptures);
    }

    private void workerStatus(Bundle result) {
        result.putString("workerState", workerState);
        result.putString("workerError", worker == null ? "" : worker.lastFailureDiagnostic());
        result.putInt("workerProgress", workerProgress);
        result.putInt("workerNetworkSnapshotCaptures", workerNetworkSnapshotCaptures);
        result.putBoolean("workerAlive", workerThread != null && workerThread.isAlive());
        result.putBoolean("sourceExists", sourceFile != null && sourceFile.isFile());
        result.putLong("sourceLength", sourceFile != null && sourceFile.isFile()
                ? sourceFile.length() : -1L);
    }

    private void transferStatus(Bundle data, Bundle result) throws Exception {
        String transferId = data == null ? null : data.getString("transferId");
        if (transferId == null || transferId.isEmpty())
            throw new IllegalArgumentException("transferId required");
        LanTransferStore store = new LanTransferStore(service);
        try {
            result.putString("transferDatabasePath", store.getWritableDatabase().getPath());
            LanTransferStore.Transfer transfer = store.getTransfer(transferId);
            result.putBoolean("transferExists", transfer != null);
            if (transfer != null) {
                result.putString("transferState", transfer.state);
                result.putLong("transferSize", transfer.offer.sizeBytes);
                result.putString("transferSha256", transfer.offer.sha256);
                result.putInt("chunkSizeBytes", transfer.chunkSizeBytes);
                result.putInt("totalChunks", transfer.totalChunks);
                result.putInt("durableChunkCount", store.loadChunkReceipts(transferId).size());
                result.putString("publishedPath", transfer.publishedPath);
                File published = transfer.publishedPath.isEmpty() ? null : new File(transfer.publishedPath);
                result.putBoolean("publishedFileExists", published != null && published.isFile());
                result.putBoolean("publishedFileHashMatches", published != null && published.isFile()
                        && transfer.offer.sha256.equals(sha256(published)));
                result.putLong("publishedFileSize", published != null && published.isFile()
                        ? published.length() : -1L);
            }
        } finally { store.closeStore(); }
        result.putString("workerState", workerState);
        result.putString("workerError", worker == null ? "" : worker.lastFailureDiagnostic());
        result.putInt("workerProgress", workerProgress);
        result.putInt("workerNetworkSnapshotCaptures", workerNetworkSnapshotCaptures);
        result.putBoolean("workerAlive", workerThread != null && workerThread.isAlive());
        result.putBoolean("sourceExists", sourceFile != null && sourceFile.isFile());
        result.putLong("sourceLength", sourceFile != null && sourceFile.isFile() ? sourceFile.length() : -1L);
    }

    private void accept(Bundle data, Bundle result) throws Exception {
        String transferId = data == null ? null : data.getString("transferId");
        if (transferId == null || transferId.isEmpty())
            throw new IllegalArgumentException("transferId required");
        if (service.e4IsSender()) throw new IllegalStateException("Only receiver may accept an incoming Offer");
        invoke("handleLanTransferUserAction", new Class<?>[]{String.class, String.class},
                "ACTION_LAN_TRANSFER_ACCEPT", transferId);
        transferStatus(data, result);
    }

    private void disableAndVerify(Bundle result) throws Exception {
        List<LanTransferTcpListener> tcp = new ArrayList<>();
        List<LanTransferPairingControlHost> hosts = new ArrayList<>();
        List<LanTransferDiscovery> discoveries = new ArrayList<>();
        for (Object value : map("lanTransferTcpListeners").values()) tcp.add((LanTransferTcpListener) value);
        for (Object value : map("lanTransferPairingControlHosts").values()) hosts.add((LanTransferPairingControlHost) value);
        for (Object value : map("lanTransferDiscoveries").values()) discoveries.add((LanTransferDiscovery) value);

        if (!service.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(FEATURE_KEY, false).commit())
            throw new IllegalStateException("Unable to persist Gate 2 feature disable");
        invoke("refreshLanTransferResourcesFromCurrentSnapshot",
                new Class<?>[]{String.class}, "E4 Gate 2 feature OFF");

        boolean released = true;
        for (LanTransferTcpListener listener : tcp)
            released &= !listener.isRunning() && listener.isTerminated()
                    && (listener.pathOwner() == null || !listener.pathOwner().isActive());
        for (LanTransferPairingControlHost host : hosts)
            released &= !host.isRunning() && (host.pathOwner() == null || !host.pathOwner().isActive());
        for (LanTransferDiscovery discovery : discoveries)
            released &= !discovery.isRunning() && (discovery.pathOwner() == null
                    || !discovery.pathOwner().isActive());

        result.putBoolean("featureEnabled", LanTransferFeature.isEnabled(service));
        result.putInt("tcpBefore", tcp.size());
        result.putInt("pairingBefore", hosts.size());
        result.putInt("discoveryBefore", discoveries.size());
        result.putInt("tcpAfter", map("lanTransferTcpListeners").size());
        result.putInt("pairingAfter", map("lanTransferPairingControlHosts").size());
        result.putInt("discoveryAfter", map("lanTransferDiscoveries").size());
        result.putInt("initiatorsAfter", map("lanTransferPairingInitiators").size());
        result.putBoolean("allTransferResourcesReleased", released);
        if (LanTransferFeature.isEnabled(service) || !released
                || !map("lanTransferTcpListeners").isEmpty()
                || !map("lanTransferPairingControlHosts").isEmpty()
                || !map("lanTransferDiscoveries").isEmpty()
                || !map("lanTransferPairingInitiators").isEmpty())
            throw new IllegalStateException("File Transfer OFF did not release all Transfer-owned resources");
    }

    private List<LanNetworkPath> currentPaths() throws IOException {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    service.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) throw new IOException("ConnectivityManager unavailable");
            LanPathSet paths = (LanPathSet) invoke("currentLanPathSet",
                    new Class<?>[]{ConnectivityManager.class}, cm);
            List<LanNetworkPath> captured = new ArrayList<>(paths.paths());
            latestPaths = java.util.Collections.unmodifiableList(captured);
            return latestPaths;
        } catch (IOException failure) { throw failure; }
        catch (Exception failure) {
            throw new IOException("Unable to capture current shared LAN Path Set", failure);
        }
    }

    private boolean isPeerTrusted() throws Exception {
        LanTransferCredentials.Value credentials = LanTransferCredentials.load(service);
        return credentials != null && credentials.trustedPeerIds.contains(service.e4PeerId());
    }

    private Map<?, ?> map(String name) throws Exception {
        Object value = field(name);
        if (!(value instanceof Map)) throw new IllegalStateException(name + " is not a resource map");
        return (Map<?, ?>) value;
    }

    private Object field(String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private Object invoke(String name, Class<?>[] parameterTypes, Object... args) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(service, args);
    }

    private String serviceEpoch() throws Exception {
        Object lifecycle = field("lanPathLifecycle");
        if (lifecycle == null) return "";
        Method method = lifecycle.getClass().getDeclaredMethod("serviceEpoch");
        method.setAccessible(true);
        Object value = method.invoke(lifecycle);
        return value == null ? "" : value.toString();
    }

    private static String createSourceFile(File file, long size) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] block = new byte[8192];
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            long written = 0L;
            while (written < size) {
                int count = (int) Math.min(block.length, size - written);
                for (int i = 0; i < count; i++) block[i] = (byte) ((written + i) * 31L + 7L);
                output.write(block, 0, count);
                digest.update(block, 0, count);
                written += count;
            }
            output.getFD().sync();
        }
        return hex(digest.digest());
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (java.io.FileInputStream input = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) >= 0) digest.update(buffer, 0, count);
        }
        return hex(digest.digest());
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes)
            out.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return out.toString();
    }

    void close() {
        LanTransferSenderWorker current = worker;
        if (current != null) current.cancel();
        Thread thread = workerThread;
        if (thread != null && thread != Thread.currentThread()) {
            try { thread.join(3000L); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        }
        if (senderStore != null) {
            try { senderStore.closeStore(); } catch (Exception ignored) { }
            senderStore = null;
        }
        if (sourceFile != null && sourceFile.exists()) sourceFile.delete();
        sourceFile = null;
    }
}
