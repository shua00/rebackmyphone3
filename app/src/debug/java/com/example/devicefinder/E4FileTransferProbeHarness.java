package com.example.devicefinder;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Bundle;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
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
            PAIR_CONFIRM = 34, REFRESH = 35, STATUS = 37, ACCEPT = 38,
            FEATURE_OFF = 39, START_SENDER_SERVICE = 42, CANCEL_SENDER_SERVICE = 43,
            DIAGNOSTICS = 44;
    private static final String PREFS = "device_finder_prefs";
    private static final String FEATURE_KEY = "lan_file_transfer_enabled";
    private static final int CHUNK_COUNT = 256;
    private static final int CHUNK_SIZE = LanTransferStore.DEFAULT_CHUNK_SIZE;
    private static final long SOURCE_SIZE = (long) CHUNK_SIZE * CHUNK_COUNT;

    private final E4ProcessProbeService service;
    private File sourceFile;

    E4FileTransferProbeHarness(E4ProcessProbeService service) { this.service = service; }

    void handle(int what, Bundle data, Bundle result) throws Exception {
        switch (what) {
            case ENABLE: enable(result); break;
            case ANNOUNCE: announce(result); break;
            case PAIR_START: startPairing(result); break;
            case PAIR_STATUS: pairingStatus(result); break;
            case PAIR_CONFIRM: confirmPairing(result); break;
            case REFRESH: refresh(result); break;
            case START_SENDER_SERVICE: startSenderService(data, result); break;
            case CANCEL_SENDER_SERVICE: cancelSenderService(result); break;
            case DIAGNOSTICS: diagnostics(result); break;
            case STATUS: transferStatus(data, result); break;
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
        boolean defaultTrackingServiceRunning = false;
        ActivityManager manager = (ActivityManager) service.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager != null) {
            List<ActivityManager.RunningServiceInfo> services = manager.getRunningServices(256);
            if (services != null) for (ActivityManager.RunningServiceInfo info : services) {
                if (info.service != null
                        && TrackingService.class.getName().equals(info.service.getClassName())
                        && service.getPackageName().equals(info.process)) {
                    defaultTrackingServiceRunning = true;
                    break;
                }
            }
        }
        result.putBoolean("defaultTrackingServiceRunning", defaultTrackingServiceRunning);
        String logs = FileLogger.getMemoryLogs();
        String logTail = logs.length() <= 3000 ? logs : logs.substring(logs.length() - 3000);
        result.putString("transferRuntimeLogs", logTail);
        if (!isPeerTrusted()) throw new SecurityException("Peer credentials are not committed");
        if (service.e4IsSender() && defaultTrackingServiceRunning)
            throw new IllegalStateException("Default-process TrackingService started alongside Gate 2 sender role; "
                    + "this can contend for the File Transfer TCP port. " + logTail);
        if (!running)
            throw new IllegalStateException("Production TCP file listener did not start after pairing; "
                    + "tcpListenerCount=" + map("lanTransferTcpListeners").size() + " " + logTail);
    }

    private void startSenderService(Bundle data, Bundle result) throws Exception {
        if (!service.e4IsSender()) throw new IllegalStateException("Only E4 sender may enqueue a foreground transfer");
        String transferId = data == null ? null : data.getString("transferId");
        if (transferId == null || !transferId.matches("[A-Za-z0-9._:-]{1,128}"))
            throw new IllegalArgumentException("A valid transferId is required");
        if (!isPeerTrusted()) throw new SecurityException("Cannot enqueue before authenticated pairing");
        if (!LanTransferFeature.isEnabled(service))
            throw new SecurityException("File Transfer feature must be enabled before enqueue");
        publishSenderContextParity(result);

        File outbox = new File(service.getFilesDir(), "lan-transfer-outbox");
        if (!outbox.isDirectory() && !outbox.mkdirs())
            throw new IOException("Unable to create production File Transfer outbox");
        sourceFile = new File(outbox, "e4-gate2-source-" + transferId + ".bin");
        String wholeHash = createSourceFile(sourceFile, SOURCE_SIZE);
        LanTransferStore.Offer offer = new LanTransferStore.Offer(transferId,
                service.e4DeviceId(), service.e4PeerId(), "e4-gate2-" + transferId + ".bin",
                SOURCE_SIZE, wholeHash, System.currentTimeMillis(), "application/octet-stream");
        List<LanNetworkPath> initialPaths = currentPaths();
        if (initialPaths.isEmpty()) throw new IOException("E4 sender has no complete shared LAN Path Set");

        // Exercise the production public API, persisted one-job queue and foreground start.
        LanTransferSenderService.enqueue(service, offer, sourceFile.getAbsolutePath());
        boolean queuePersisted = LanTransferSenderService.hasPendingJob(service);
        if (!queuePersisted)
            throw new IllegalStateException("Production SenderService queue was not persisted");

        boolean duplicateQueueRejected = false;
        try {
            LanTransferSenderService.enqueue(service, offer, sourceFile.getAbsolutePath());
        } catch (IllegalStateException expected) {
            duplicateQueueRejected = true;
        }
        if (!duplicateQueueRejected)
            throw new IllegalStateException("Production SenderService accepted a second simultaneous queue item");

        result.putString("transferId", transferId);
        result.putString("sourcePath", sourceFile.getAbsolutePath());
        result.putLong("sourceSize", SOURCE_SIZE);
        result.putString("sourceSha256", wholeHash);
        result.putInt("chunkSizeBytes", CHUNK_SIZE);
        result.putInt("expectedChunks", (int) ((SOURCE_SIZE + CHUNK_SIZE - 1) / CHUNK_SIZE));
        result.putInt("initialPathCount", initialPaths.size());
        result.putBoolean("queuePersisted", queuePersisted);
        result.putBoolean("duplicateQueueRejected", duplicateQueueRejected);
        publishSenderServiceStatus(result);
    }

    /**
     * Compare the E4 role-scoped Context with the real Application Context consumed by
     * LanTransferSenderService. This is diagnostic-only and does not mutate either context.
     */
    private void publishSenderContextParity(Bundle result) {
        Context app = service.getBaseContext().getApplicationContext();
        result.putString("e4RoleDeviceId", service.e4DeviceId());
        result.putString("e4RolePeerId", service.e4PeerId());
        result.putString("serviceContextDeviceId", savedDeviceId(service.getApplicationContext()));
        result.putString("applicationContextDeviceId", savedDeviceId(app));
        result.putBoolean("serviceContextFeatureEnabled", LanTransferFeature.isEnabled(service));
        result.putBoolean("applicationContextFeatureEnabled", LanTransferFeature.isEnabled(app));
        result.putString("serviceContextFilesDir", safeFilesDir(service.getApplicationContext()));
        result.putString("applicationContextFilesDir", safeFilesDir(app));
        result.putString("serviceContextTransferDb", safeTransferDbPath(service.getApplicationContext()));
        result.putString("applicationContextTransferDb", safeTransferDbPath(app));
        result.putBoolean("serviceContextQueuePending",
                LanTransferSenderService.hasPendingJob(service.getApplicationContext()));
        result.putBoolean("applicationContextQueuePending",
                LanTransferSenderService.hasPendingJob(app));
        result.putBoolean("serviceContextPeerTrusted", trustedPeer(service.getApplicationContext()));
        result.putBoolean("applicationContextPeerTrusted", trustedPeer(app));
        result.putInt("serviceContextCandidateCount", candidateCount(service.getApplicationContext()));
        result.putInt("applicationContextCandidateCount", candidateCount(app));
        result.putString("contextParity",
                "role=" + service.e4DeviceId()
                + " serviceId=" + result.getString("serviceContextDeviceId")
                + " appId=" + result.getString("applicationContextDeviceId")
                + " serviceFeature=" + result.getBoolean("serviceContextFeatureEnabled")
                + " appFeature=" + result.getBoolean("applicationContextFeatureEnabled")
                + " serviceTrusted=" + result.getBoolean("serviceContextPeerTrusted")
                + " appTrusted=" + result.getBoolean("applicationContextPeerTrusted")
                + " serviceCandidates=" + result.getInt("serviceContextCandidateCount")
                + " appCandidates=" + result.getInt("applicationContextCandidateCount")
                + " serviceDb=" + result.getString("serviceContextTransferDb")
                + " appDb=" + result.getString("applicationContextTransferDb"));
    }

    private void diagnostics(Bundle result) {
        publishSenderServiceStatus(result);
        publishSenderContextParity(result);
        result.putInt("probePid", android.os.Process.myPid());
        result.putString("memoryLogTail", tail(FileLogger.getMemoryLogs(), 8000));
        Context app = service.getBaseContext().getApplicationContext();
        File external = app.getExternalFilesDir(null);
        result.putString("deviceLogPath", external == null ? "" :
                new File(external, "device_log.txt").getAbsolutePath());
        result.putString("deviceLogTail", readFileTail(external == null ? null :
                new File(external, "device_log.txt"), 8000));
        if (sourceFile != null) {
            result.putString("sourcePath", sourceFile.getAbsolutePath());
            result.putBoolean("sourceExists", sourceFile.isFile());
            result.putLong("sourceLength", sourceFile.isFile() ? sourceFile.length() : -1L);
        }
    }

    private boolean trustedPeer(Context context) {
        try {
            LanTransferCredentials.Value credentials = LanTransferCredentials.load(context);
            return credentials != null && credentials.trustedPeerIds.contains(service.e4PeerId());
        } catch (Exception failure) {
            return false;
        }
    }

    private int candidateCount(Context context) {
        try {
            return LanTransferPeerDirectory.findCurrentAll(context, service.e4PeerId(),
                    System.currentTimeMillis()).size();
        } catch (Exception failure) {
            return -1;
        }
    }

    private static String savedDeviceId(Context context) {
        try {
            String value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString("saved_device_id", null);
            return value == null ? "<missing>" : value;
        } catch (Exception failure) {
            return "ERROR:" + failure.getClass().getSimpleName();
        }
    }

    private static String safeFilesDir(Context context) {
        try {
            File dir = context.getFilesDir();
            return dir == null ? "" : dir.getAbsolutePath();
        } catch (Exception failure) {
            return "ERROR:" + failure.getClass().getSimpleName();
        }
    }

    private static String safeTransferDbPath(Context context) {
        try {
            return context.getDatabasePath("lan_p2p_transfer.db").getAbsolutePath();
        } catch (Exception failure) {
            return "ERROR:" + failure.getClass().getSimpleName() + ":" + failure.getMessage();
        }
    }

    private static String tail(String value, int maxChars) {
        if (value == null) return "";
        return value.length() <= maxChars ? value : value.substring(value.length() - maxChars);
    }

    private static String readFileTail(File file, int maxBytes) {
        if (file == null || !file.isFile()) return "missing";
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            long start = Math.max(0L, input.length() - maxBytes);
            input.seek(start);
            byte[] bytes = new byte[(int) (input.length() - start)];
            input.readFully(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (Exception failure) {
            return "ERROR:" + failure.getClass().getSimpleName() + ":" + failure.getMessage();
        }
    }

    private void cancelSenderService(Bundle result) {
        if (LanTransferSenderService.hasPendingJob(service))
            LanTransferSenderService.cancelLocal(service);
        publishSenderServiceStatus(result);
    }

    private void publishSenderServiceStatus(Bundle result) {
        result.putBoolean("senderQueuePending", LanTransferSenderService.hasPendingJob(service));
        boolean running = false;
        boolean foreground = false;
        int pid = -1;
        String process = "";
        ActivityManager manager = (ActivityManager) service.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager != null) {
            List<ActivityManager.RunningServiceInfo> services = manager.getRunningServices(256);
            if (services != null) {
                for (ActivityManager.RunningServiceInfo info : services) {
                    if (info.service != null
                            && LanTransferSenderService.class.getName().equals(info.service.getClassName())) {
                        running = true;
                        foreground = info.foreground;
                        pid = info.pid;
                        process = info.process == null ? "" : info.process;
                        break;
                    }
                }
            }
        }
        result.putBoolean("senderServiceRunning", running);
        result.putBoolean("senderServiceForeground", foreground);
        result.putInt("senderServicePid", pid);
        result.putString("senderServiceProcess", process);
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
        result.putBoolean("sourceExists", sourceFile != null && sourceFile.isFile());
        result.putLong("sourceLength", sourceFile != null && sourceFile.isFile() ? sourceFile.length() : -1L);
        publishSenderServiceStatus(result);
        String logs = FileLogger.getMemoryLogs();
        result.putString("senderServiceLogs", logs.length() <= 4000 ? logs : logs.substring(logs.length() - 4000));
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
            return java.util.Collections.unmodifiableList(captured);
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
        // The instrumentation finally block cancels the production foreground service.
        if (sourceFile != null && sourceFile.exists()) sourceFile.delete();
        sourceFile = null;
    }
}
