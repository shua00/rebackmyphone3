package com.example.devicefinder;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.database.Cursor;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

/**
 * Debug-only bridge for E4-B. All send, receive, Inbox, Outbox, fragment ACK and final ACK
 * work is performed by the two real TrackingService instances in their own Linux processes.
 */
final class E4CrossProcessSessionHarness {
    static final int CONFIGURE_RECEIVER = 4;
    static final int CONFIGURE_SENDER = 5;
    static final int SEND_LONG_MESSAGE = 6;
    static final int SENDER_STATUS = 7;
    static final int RECEIVER_STATUS = 8;
    static final int STOP_SESSION = 9;
    static final int COMMIT_RESTART_FIXTURE = 10;
    static final int NETWORK_STATUS = 11;
    static final int BLOCK_ACK_WORKER = 12;
    static final int RELEASE_ACK_WORKER = 13;
    static final int ACK_RACE_STATUS = 14;
    static final int SEND_BROADCAST_DISCOVERY_MESSAGE = 15;
    static final int DISCOVERY_STATUS = 16;
    static final int KILL_PROCESS = 17;
    static final int PEER_READINESS = 18;
    static final int SEND_DIRECTED_DISCOVERY_CHALLENGES = 19;
    static final int SET_TEST_DEVICE_ID = 20;

    private static final int RECEIVER_PORT = 8888;
    private static final int SENDER_ACK_PORT = 8887;
    private static final long ROUTE_TTL_MS = 120000L;
    private static final int MAX_MULTI_PEER_TARGETS = 8;

    private final E4ProcessProbeService service;
    private LanNetworkPath sessionPath;
    private String sessionPathFingerprint;
    private InetAddress sessionPeerAddress;
    private DatagramSocket sessionSocket;
    private LanChatListenerRuntime.Lease sessionLease;
    private LanChatListenerRuntime.Lease receiverLease;
    private final Bundle senderNetworkDiagnostics = new Bundle();
    private final Bundle receiverNetworkDiagnostics = new Bundle();
    private LanChatListenerInstance sessionInstance;
    private LanChatDispatchContext sessionContext;
    private volatile boolean ackReceiverRunning;
    private volatile Thread ackReceiverThread;
    private volatile String ackReceiverFailure = "";
    private final AtomicInteger ackIngressPacketsObserved = new AtomicInteger();
    private final AtomicInteger fragmentAckIngressPacketsObserved = new AtomicInteger();
    private volatile CountDownLatch ackWorkerBlockRelease;
    private volatile boolean ackWorkerBlocked;
    private volatile String ackRaceMessageId = "";
    private volatile String discoverySendFailure = "";

    E4CrossProcessSessionHarness(E4ProcessProbeService service) {
        this.service = service;
    }

    /** Validate an explicit multi-recipient request without consulting or mutating route state. */
    static List<String> validatePeerIds(List<String> peerIds, String senderPeerId) {
        if (peerIds == null || peerIds.size() < 2 || peerIds.size() > MAX_MULTI_PEER_TARGETS) {
            throw new IllegalArgumentException("peerIds must contain 2.." + MAX_MULTI_PEER_TARGETS + " peers");
        }
        java.util.LinkedHashSet<String> unique = new java.util.LinkedHashSet<>();
        for (String peerId : peerIds) {
            if (!LanP2pProtocol.isValidPeerId(peerId)) {
                throw new IllegalArgumentException("invalid peerId in multi-peer request");
            }
            if (peerId.equals(senderPeerId)) {
                throw new IllegalArgumentException("sender cannot be a multi-peer recipient");
            }
            if (!unique.add(peerId)) {
                throw new IllegalArgumentException("duplicate peerId in multi-peer request: " + peerId);
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(unique));
    }

    void handle(int what, Bundle data, Bundle result) throws Exception {
        switch (what) {
            case CONFIGURE_RECEIVER:
                configureReceiver(data, result);
                break;
            case CONFIGURE_SENDER:
                configureSender(data, result);
                break;
            case SEND_LONG_MESSAGE:
                sendLongMessage(data, result);
                break;
            case SENDER_STATUS:
                senderStatus(data, result);
                break;
            case RECEIVER_STATUS:
                receiverStatus(data, result);
                break;
            case STOP_SESSION:
                String serviceMemoryLogs = FileLogger.getMemoryLogs();
                result.putString("serviceMemoryLogs", serviceMemoryLogs.length() > 12000
                        ? serviceMemoryLogs.substring(serviceMemoryLogs.length() - 12000) : serviceMemoryLogs);
                close();
                result.putBoolean("stopped", true);
                break;
            case COMMIT_RESTART_FIXTURE:
                commitRestartFixture(data, result);
                break;
            case NETWORK_STATUS:
                publishNetworkStatus(result);
                break;
            case BLOCK_ACK_WORKER:
                blockAckWorker(data, result);
                break;
            case RELEASE_ACK_WORKER:
                releaseAckWorker();
                result.putBoolean("released", true);
                break;
            case ACK_RACE_STATUS:
                ackRaceStatus(data, result);
                break;
            case SEND_BROADCAST_DISCOVERY_MESSAGE:
                sendBroadcastDiscoveryMessage(data, result);
                break;
            case DISCOVERY_STATUS:
                discoveryStatus(data, result);
                break;
            case KILL_PROCESS:
                scheduleProcessKill(result);
                break;
            case PEER_READINESS:
                peerReadinessStatus(data, result);
                break;
            case SEND_DIRECTED_DISCOVERY_CHALLENGES:
                sendDirectedDiscoveryChallenges(data, result);
                break;
            case SET_TEST_DEVICE_ID:
                String testDeviceId = data == null ? null : data.getString("deviceId");
                if (testDeviceId == null || testDeviceId.trim().isEmpty()) {
                    throw new IllegalArgumentException("deviceId required");
                }
                if (!service.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                        .edit().putString("saved_device_id", testDeviceId).commit()) {
                    throw new IllegalStateException("could not persist test Peer ID");
                }
                result.putString("actualDeviceId", TrackingService.getUniqueDeviceId(service));
                break;
            default:
                throw new IllegalArgumentException("Unknown E4 session command " + what);
        }
        result.putBoolean("ok", true);
    }

    /**
     * Read-only Debug probe for real Service callback effects. NetworkSnapshotProvider.capture()
     * observes the current Android Network without advancing TrackingService's published
     * Network Generation; the generation and Path Lifecycle values below are read from the
     * Service instance after its own NetworkCallbacks have processed the transition.
     */
    private void publishNetworkStatus(Bundle result) throws Exception {
        awaitStartupInitialization();
        NetworkSnapshotProvider.Snapshot snapshot = NetworkSnapshotProvider.capture(service);
        result.putString("snapshotTransport", snapshot.getTransport());
        result.putString("snapshotLocalIp", snapshot.getLocalIp());
        result.putString("snapshotInterfaceName", snapshot.getInterfaceName());
        result.putString("snapshotGatewayIp", snapshot.getGatewayIp());
        result.putBoolean("snapshotComplete", snapshot.isComplete());
        result.putBoolean("snapshotValidated", snapshot.isValidated());
        result.putBoolean("multicastLockHeld", multicastLockHeld());
        result.putBoolean("multicastLockOwnedByActiveListener", multicastLockOwnedByActiveListener());
        result.putLong("publishedNetworkGeneration",
                ((Number) field("networkGeneration")).longValue());
        result.putLong("publishedNetworkChangedAt",
                ((Number) field("lastNetworkChangedAt")).longValue());
        Object signature = field("lastNetworkSignature");
        result.putString("publishedNetworkSignature",
                signature == null ? "" : signature.toString());
        result.putBoolean("networkCallbacksRegistered",
                Boolean.TRUE.equals(field("networkCallbacksRegistered")));
        LanNetworkEventFilter eventFilter =
                (LanNetworkEventFilter) field("lanNetworkEventFilter");
        result.putInt("trackedNetworkCount",
                eventFilter == null ? 0 : eventFilter.trackedNetworkCountForTest());

        Object fingerprint = field("wifiLanFingerprint");
        result.putString("wifiLanFingerprint",
                fingerprint == null ? "" : fingerprint.toString());

        LanPathLifecycle lifecycle = pathLifecycle();
        LanPathLifecycle.Snapshot pathSnapshot =
                lifecycle == null ? null : lifecycle.currentSnapshot();
        result.putLong("pathRevision", pathSnapshot == null ? -1L : pathSnapshot.revision());
        result.putInt("pathCount", pathSnapshot == null ? 0 : pathSnapshot.paths().size());
        StringBuilder pathSummary = new StringBuilder();
        if (pathSnapshot != null) {
            for (LanNetworkPath path : pathSnapshot.paths()) {
                if (pathSummary.length() > 0) pathSummary.append(" || ");
                LanPathVersion version = pathSnapshot.versionFor(path.identity());
                pathSummary.append(path.kind).append('|').append(path.interfaceName)
                        .append('|').append(path.identity().stableKey())
                        .append("|generation=").append(version == null ? -1L : version.pathGeneration);
            }
        }
        result.putString("pathSummary", pathSummary.toString());

        LanChatListenerPathPlan plan =
                (LanChatListenerPathPlan) field("lanChatListenerPathPlan");
        result.putInt("listenerPlanCount", plan == null ? 0 : plan.listenerCount());
        LanChatListenerRuntime runtime = listenerRuntime();
        result.putInt("listenerInstanceCount", runtime.instanceCount());
        result.putInt("listenerLeaseCount", runtime.snapshot().size());

        LanChatListenerInstance active =
                (LanChatListenerInstance) field("activeLanChatListenerInstance");
        result.putBoolean("activeListenerPresent", active != null);
        if (active != null) {
            java.net.DatagramSocket socket = active.socket();
            result.putString("activeListenerPathFingerprint", active.pathFingerprint);
            result.putLong("activeListenerPathGeneration",
                    active.pathVersion == null ? active.generation : active.pathVersion.pathGeneration);
            result.putBoolean("activeListenerStopRequested", active.isStopRequested());
            result.putBoolean("activeListenerSocketOpen",
                    socket != null && !socket.isClosed() && socket.isBound());
            result.putBoolean("activeListenerPathCurrent",
                    active.pathVersion != null && lifecycle != null
                            && lifecycle.isCurrent(active.pathVersion));
            result.putBoolean("activeListenerOwnerActive",
                    active.resourceOwner == null || active.resourceOwner.isActive());
            LanChatListenerRuntime.Lease lease =
                    runtime.get(active.pathFingerprint, active.role);
            result.putLong("activeListenerResourceLeaseId",
                    lease == null ? -1L : lease.resourceLeaseId);
        }
    }

    private void configureReceiver(Bundle data, Bundle result) throws Exception {
        String peerIp = data == null ? null : data.getString("e4PeerIp");
        if (peerIp == null || peerIp.isEmpty()) throw new IllegalArgumentException("e4PeerIp required for receiver role");
        sessionPeerAddress = InetAddress.getByName(peerIp);
        requireRole(false, "receiver");
        awaitStartupInitialization();
        boolean skipRouteBinding = data != null && data.getBoolean("skipRouteBinding", false);
        if (skipRouteBinding) clearPeerDiscoveryState();
        LanChatListenerPathPlan plan = ensureCurrentPathPlan();
        LanNetworkPath path = plan.primary();
        String expectedFingerprint = listenerPathFingerprint(path);
        if (!isCurrentBoundPrimaryPath(path)
                && field("activeLanChatListenerInstance") == null
                && Boolean.FALSE.equals(field("isListeningForRescue"))) {
            // The production refresh already retires a stale active Listener. Only
            // start one here when no primary Listener attempt is currently owned.
            invoke("triggerRescueListener", new Class<?>[0]);
        }
        LanChatListenerRuntime runtime = listenerRuntime();
        LanChatPathRegistry registry = pathRegistry();

        LanChatListenerRuntime.Lease lease = awaitPrimaryListener(path, expectedFingerprint, runtime);
        DatagramSocket socket = lease.socket;
        String fingerprint = (String) field("rescueSocketPathFingerprint");
        if (fingerprint == null || fingerprint.isEmpty()) fingerprint = expectedFingerprint;
        long now = SystemClock.elapsedRealtime();
        if (!skipRouteBinding && registry.recordVerifiedPeer(service.e4PeerId(), fingerprint,
                new InetSocketAddress(sessionPeerAddress, SENDER_ACK_PORT), now,
                now + ROUTE_TTL_MS, socket, lease.generation) == null) {
            throw new IllegalStateException("receiver could not publish the sender route binding");
        }

        sessionPath = path;
        sessionPathFingerprint = fingerprint;
        receiverLease = lease;
        publishE4NetworkDiagnostics(receiverNetworkDiagnostics, "receiver");
        result.putAll(receiverNetworkDiagnostics);
        result.putInt("pid", android.os.Process.myPid());
        result.putString("actualDeviceId", TrackingService.getUniqueDeviceId(service));
        result.putString("databasePath", currentStore().getWritableDatabase().getPath());
        result.putString("localAddress", path.localAddress.getHostAddress());
        result.putString("pathFingerprint", fingerprint);
        result.putInt("listenerPort", socket.getLocalPort());
        result.putLong("listenerGeneration", lease.generation);
        result.putString("serviceEpoch", lease.pathVersion == null ? "" : lease.pathVersion.serviceEpoch);
        result.putLong("resourceLeaseId", lease.resourceLeaseId);
        result.putInt("peerRowCount", countPeerRows(service.e4PeerId()));
        result.putBoolean("routeBindingCurrent",
                registry.findCurrentPeerRouteBinding(service.e4PeerId(), fingerprint,
                        socket, lease.generation,
                        new InetSocketAddress(sessionPeerAddress, SENDER_ACK_PORT),
                        SystemClock.elapsedRealtime()) != null);
    }

    private void configureSender(Bundle data, Bundle result) throws Exception {
        String peerIp = data == null ? null : data.getString("e4PeerIp");
        if (peerIp == null || peerIp.isEmpty()) throw new IllegalArgumentException("e4PeerIp required for sender role");
        sessionPeerAddress = InetAddress.getByName(peerIp);
        requireRole(true, "sender");
        awaitStartupInitialization();
        boolean skipRouteBinding = data != null && data.getBoolean("skipRouteBinding", false);
        if (skipRouteBinding) clearPeerDiscoveryState();
        LanChatListenerPathPlan plan = ensureCurrentPathPlan();
        LanNetworkPath path = plan.primary();
        String fingerprint = listenerPathFingerprint(path);
        LanPathLifecycle lifecycle = pathLifecycle();
        LanChatListenerRuntime runtime = listenerRuntime();

        awaitSenderStartupListenerAttempt();
        LanPathVersion version = lifecycle.versionFor(path.identity());
        if (version == null) throw new IllegalStateException("sender PathVersion was not published");

        DatagramSocket socket = new DatagramSocket(null);
        try {
            if (path.kind == LanNetworkPath.Kind.ANDROID_NETWORK) {
                if (path.network == null) throw new IllegalStateException("Android path has no Network");
                path.network.bindSocket(socket);
            }
            // Match the production Listener socket's wildcard bind. Binding to a specific
            // local address can force the emulator's self-addressed UDP packet out of the
            // guest rather than through the kernel's local-delivery route.
            socket.bind(new InetSocketAddress(SENDER_ACK_PORT));
            socket.setSoTimeout(500);
            LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
            LanChatListenerRuntime.Lease lease =
                    runtime.register(fingerprint, socket, version, owner);
            if (lease == null) throw new IllegalStateException("sender ACK socket lease was rejected");

            LanChatListenerInstance instance =
                    new LanChatListenerInstance(fingerprint, lease.pathVersion, lease.resourceOwner);
            if (!instance.attachSocket(socket) || !runtime.installInstance(instance)) {
                runtime.remove(lease);
                throw new IllegalStateException("sender ACK socket could not publish its Listener instance");
            }

            setField("activeLanChatListenerInstance", instance);
            setField("lanChatListenerPathPlan", plan);
            setField("rescueSocketBoundPath", path);
            setField("lanChatBoundWifiNetwork",
                    path.kind == LanNetworkPath.Kind.ANDROID_NETWORK ? path.network : null);
            setField("rescueSocketPathFingerprint", fingerprint);
            setField("rescueSocketRef", socket);
            ((java.util.concurrent.atomic.AtomicLong) field("lanSocketGeneration"))
                    .set(lease.generation);

            LanChatDispatchContext context = LanChatDispatchContext.capture(
                    runtime, socket, fingerprint, lease.generation);
            if (context == null) throw new IllegalStateException("sender ACK ingress context is not current");

            long now = SystemClock.elapsedRealtime();
            if (!skipRouteBinding && pathRegistry().recordVerifiedPeer(service.e4PeerId(), fingerprint,
                    new InetSocketAddress(sessionPeerAddress, RECEIVER_PORT), now,
                    now + ROUTE_TTL_MS, socket, lease.generation) == null) {
                throw new IllegalStateException("sender could not publish the receiver route binding");
            }

            sessionPath = path;
            sessionPathFingerprint = fingerprint;
            sessionSocket = socket;
            sessionLease = lease;
            sessionInstance = instance;
            sessionContext = context;
            startAckReceiver();
            publishE4NetworkDiagnostics(senderNetworkDiagnostics, "sender");
            result.putAll(senderNetworkDiagnostics);

            result.putInt("pid", android.os.Process.myPid());
            result.putString("actualDeviceId", TrackingService.getUniqueDeviceId(service));
            result.putString("databasePath", currentStore().getWritableDatabase().getPath());
            result.putString("localAddress", path.localAddress.getHostAddress());
            result.putString("pathFingerprint", fingerprint);
            result.putInt("ackPort", socket.getLocalPort());
            result.putLong("listenerGeneration", lease.generation);
            result.putInt("peerRowCount", countPeerRows(service.e4PeerId()));
            result.putBoolean("routeBindingCurrent",
                    pathRegistry().findCurrentPeerRouteBinding(service.e4PeerId(), fingerprint,
                            socket, lease.generation,
                            new InetSocketAddress(sessionPeerAddress, RECEIVER_PORT),
                            SystemClock.elapsedRealtime()) != null);
        } catch (Exception failure) {
            if (!socket.isClosed()) socket.close();
            throw failure;
        }
    }

    private void clearPeerDiscoveryState() throws Exception {
        currentStore().getWritableDatabase().delete("lan_peers", null, null);
        clearMapField("verifiedChatPeers");
        clearMapField("verifiedChatPeerSeen");
        clearMapField("verifiedChatPeerRouteVersions");
    }

    private void clearMapField(String name) throws Exception {
        Object value = field(name);
        if (value instanceof java.util.Map) ((java.util.Map<?, ?>) value).clear();
    }

    private int countPeerRows(String peerId) throws Exception {
        Cursor cursor = currentStore().getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM lan_peers WHERE peer_id=?", new String[]{peerId});
        try { return cursor.moveToFirst() ? cursor.getInt(0) : 0; }
        finally { cursor.close(); }
    }

    private int countAllPeerRows() throws Exception {
        Cursor cursor = currentStore().getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM lan_peers", null);
        try { return cursor.moveToFirst() ? cursor.getInt(0) : 0; }
        finally { cursor.close(); }
    }

    /** Start the production empty-recipient first-discovery path on the normal send executor. */
    private LanChatPathRegistry.RouteBinding freshRouteBindingForPeer(String peerId) throws Exception {
        if (peerId == null || peerId.isEmpty() || sessionSocket == null || sessionSocket.isClosed()
                || sessionPathFingerprint == null) return null;
        List<LanChatPathRegistry.RouteBinding> bindings =
                pathRegistry().getFreshPeerRouteBindings(peerId, SystemClock.elapsedRealtime());
        for (LanChatPathRegistry.RouteBinding binding : bindings) {
            if (binding == null || !binding.isCurrentAndUsable() || binding.listener == null
                    || binding.listener.socket != sessionSocket
                    || !sessionPathFingerprint.equals(binding.route.pathFingerprint)
                    || binding.route.endpoint == null || binding.route.endpoint.getAddress() == null
                    || binding.route.endpoint.getPort() != RECEIVER_PORT) continue;
            return binding;
        }
        return null;
    }

    private void putPeerTargetStatuses(Bundle result, LanChatStore store, String messageId)
            throws Exception {
        ArrayList<Bundle> peerTargets = new ArrayList<>();
        int ackedCount = 0;
        for (LanChatStore.Target target : store.loadTargets(messageId)) {
            Bundle item = new Bundle();
            item.putString("peerId", target.peerId);
            item.putString("status", target.status);
            item.putInt("attemptCount", target.attemptCount);
            item.putString("lastAttemptEndpoint", target.lastAttemptEndpoint);
            item.putLong("lastAttemptAtMs", target.lastAttemptAtMs);
            item.putBoolean("acked", store.isTargetAcked(messageId, target.peerId));
            if (LanChatDeliveryState.TARGET_ACKED.equals(target.status)) ackedCount++;
            item.putString("fragmentAckBitmap",
                    store.loadTargetFragmentAckBitmap(messageId, target.peerId));
            LanChatPathRegistry.RouteBinding binding = freshRouteBindingForPeer(target.peerId);
            item.putBoolean("routeBindingCurrent", binding != null);
            if (binding != null) {
                item.putString("routeEndpoint", binding.route.endpoint.toString());
                item.putString("routePathFingerprint", binding.route.pathFingerprint);
                item.putLong("listenerGeneration", binding.listener.generation);
            }
            peerTargets.add(item);
        }
        result.putParcelableArrayList("peerTargets", peerTargets);
        result.putInt("targetCount", peerTargets.size());
        result.putInt("ackedTargetCount", ackedCount);
    }

    private void putPeerReadiness(Bundle data, Bundle result) throws Exception {
        ArrayList<String> requested = data == null ? null : data.getStringArrayList("peerIds");
        if (requested == null) return;
        List<String> peerIds = validatePeerIds(requested, service.e4DeviceId());
        Object verifiedValue = field("verifiedChatPeers");
        java.util.Map<?, ?> verified = verifiedValue instanceof java.util.Map
                ? (java.util.Map<?, ?>) verifiedValue : Collections.emptyMap();
        ArrayList<Bundle> readiness = new ArrayList<>();
        int readyCount = 0;
        for (String peerId : peerIds) {
            int rows = countPeerRows(peerId);
            boolean cacheContains = verified.containsKey(peerId);
            LanChatPathRegistry.RouteBinding binding = freshRouteBindingForPeer(peerId);
            boolean ready = isPeerReadinessSatisfied(rows, binding != null);
            if (ready) readyCount++;
            Bundle item = new Bundle();
            item.putString("peerId", peerId);
            item.putInt("peerRowCount", rows);
            item.putBoolean("verifiedPeerCacheContains", cacheContains);
            item.putBoolean("routeBindingCurrent", binding != null);
            item.putBoolean("ready", ready);
            if (binding != null) {
                item.putString("endpoint", binding.route.endpoint.toString());
                item.putString("pathFingerprint", binding.route.pathFingerprint);
                item.putLong("listenerGeneration", binding.listener.generation);
            }
            readiness.add(item);
        }
        result.putParcelableArrayList("peerReadiness", readiness);
        result.putInt("readyPeerCount", readyCount);
        result.putBoolean("allPeersReady", readyCount == peerIds.size());
    }

    static boolean isPeerReadinessSatisfied(int peerRowCount, boolean currentRouteBinding) {
        // The Peer×Path RouteBinding is authoritative. verifiedChatPeers is only a
        // peer-wide compatibility cache and may legitimately lose a CAS race.
        return peerRowCount > 0 && currentRouteBinding;
    }

    private void peerReadinessStatus(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        putPeerReadiness(data, result);
        result.putString("senderDeviceId", service.e4DeviceId());
        result.putBoolean("senderAckIngressCurrent", sessionSocket != null
                && !sessionSocket.isClosed() && sessionContext != null
                && sessionContext.isCurrent());
        String serviceMemoryLogs = FileLogger.getMemoryLogs();
        result.putString("serviceMemoryLogs", serviceMemoryLogs.length() > 12000
                ? serviceMemoryLogs.substring(serviceMemoryLogs.length() - 12000) : serviceMemoryLogs);
        result.putInt("pendingPeerChallengeCount",
                ((java.util.Map<?, ?>) field("pendingPeerChallenges")).size());
        result.putLong("lastPeerDiscoveryAt", (Long) field("lastPeerDiscoveryAt"));
        result.putBoolean("peerDiscoveryInFlight",
                ((java.util.concurrent.atomic.AtomicBoolean) field("peerDiscoveryInFlight")).get());
    }

    /**
     * Test-only transport adapter for first discovery when the AVD cannot forward IPv4
     * broadcasts. It invokes the production path-gated directed Challenge sender; recipients
     * must answer through their real Listener and authenticated peer.ack ingress.
     */
    private void sendDirectedDiscoveryChallenges(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        if (sessionSocket == null || sessionSocket.isClosed() || sessionContext == null
                || !sessionContext.isCurrent()) {
            throw new IllegalStateException("directed discovery ACK ingress is not configured");
        }
        ArrayList<String> peerIds = data == null ? null : data.getStringArrayList("peerIds");
        ArrayList<String> peerIps = data == null ? null : data.getStringArrayList("peerIps");
        if (peerIds == null || peerIps == null || peerIds.size() != 2 || peerIps.size() != 2) {
            throw new IllegalArgumentException("exactly two peer IDs and IPs are required");
        }
        if (countAllPeerRows() != 0 || !verifiedChatPeersEmpty()) {
            throw new IllegalStateException("directed first discovery requires empty peer rows/cache");
        }
        final boolean peerRowsEmptyBeforeDispatch = true;
        List<String> validated = validatePeerIds(peerIds, service.e4DeviceId());
        // Retire only stale test-session challenges; do not create or publish peer/route state.
        java.util.Map<?, ?> pending = (java.util.Map<?, ?>) field("pendingPeerChallenges");
        ArrayList<String> stale = new ArrayList<>();
        for (Object key : pending.keySet()) stale.add(String.valueOf(key));
        for (String nonce : stale) invoke("clearPendingPeerChallenge", new Class<?>[]{String.class}, nonce);
        Method challenge = TrackingService.class.getDeclaredMethod("sendDirectedPeerChallenge",
                LanChatDispatchContext.class, DatagramSocket.class, String.class,
                InetAddress.class, int.class);
        challenge.setAccessible(true);
        for (int i = 0; i < validated.size(); i++) {
            InetAddress address = InetAddress.getByName(peerIps.get(i));
            if (!(address instanceof Inet4Address) || !address.isSiteLocalAddress()) {
                throw new IllegalArgumentException("peer address must be an IPv4 LAN address");
            }
            challenge.invoke(service, sessionContext, sessionSocket, validated.get(i), address, RECEIVER_PORT);
        }
        // A fast authenticated ACK removes its pending challenge immediately. Therefore
        // pendingPeerChallengeExpectedIds is not a durable dispatch receipt: poll the
        // authoritative Peer×Path registry instead of requiring challenges to remain pending.
        long deadline = SystemClock.elapsedRealtime() + 10_000L;
        ArrayList<String> authenticatedPeers = new ArrayList<>();
        while (SystemClock.elapsedRealtime() < deadline) {
            authenticatedPeers.clear();
            for (String peerId : validated) {
                if (freshRouteBindingForPeer(peerId) != null) authenticatedPeers.add(peerId);
            }
            if (authenticatedPeers.size() == validated.size()) break;
            SystemClock.sleep(50L);
        }
        if (authenticatedPeers.size() != validated.size()) {
            throw new IllegalStateException("directed first discovery did not produce two current authenticated routes; "
                    + "authenticated=" + authenticatedPeers);
        }
        result.putStringArrayList("authenticatedPeers", authenticatedPeers);
        result.putInt("authenticatedRouteCount", authenticatedPeers.size());
        result.putBoolean("broadcastBypassedForTransportOnly", true);
        result.putBoolean("peerRowsEmptyBeforeDispatch", peerRowsEmptyBeforeDispatch);
    }

    private void sendBroadcastDiscoveryMessage(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        if (sessionSocket == null || sessionSocket.isClosed() || sessionContext == null
                || !sessionContext.isCurrent()) {
            throw new IllegalStateException("broadcast discovery ACK ingress is not configured");
        }
        String messageId = data == null ? null : data.getString("messageId");
        String body = data == null ? null : data.getString("body");
        if (messageId == null || messageId.isEmpty() || body == null || body.isEmpty()) {
            throw new IllegalArgumentException("messageId and body are required");
        }
        LanChatStore store = currentStore();
        int initialPeerRowCount = countAllPeerRows();
        if (initialPeerRowCount != 0 || !verifiedChatPeersEmpty()) {
            throw new IllegalStateException("N5 requires no persisted or cached peer before first broadcast");
        }
        if (!store.enqueueWithRecipientSnapshot(messageId, service.e4DeviceId(),
                body, System.currentTimeMillis(), Collections.emptyMap())) {
            throw new IllegalStateException("empty-recipient Outbox admission failed");
        }
        if (!store.loadTargets(messageId).isEmpty()) {
            throw new IllegalStateException("N5 message unexpectedly acquired a preseeded recipient");
        }

        // Isolate this Guest as a fresh first-discovery sender. These are test-only
        // resets of in-memory cooldown/reservation state; no route or peer is fabricated.
        setField("lastPeerDiscoveryAt", 0L);
        ((java.util.concurrent.atomic.AtomicBoolean) field("peerDiscoveryInFlight")).set(false);
        ((LanPeerDiscoveryBackoff) field("lanPeerDiscoveryBackoff")).clear();
        java.util.Map<?, ?> pending = (java.util.Map<?, ?>) field("pendingPeerChallenges");
        java.util.ArrayList<String> staleChallenges = new java.util.ArrayList<>();
        for (Object key : pending.keySet()) staleChallenges.add(String.valueOf(key));
        for (String nonce : staleChallenges) {
            invoke("clearPendingPeerChallenge", new Class<?>[]{String.class}, nonce);
        }
        java.util.Set<String> pendingBefore = new java.util.HashSet<>();
        pending = (java.util.Map<?, ?>) field("pendingPeerChallenges");
        for (Object key : pending.keySet()) pendingBefore.add(String.valueOf(key));

        discoverySendFailure = "";
        ExecutorService immediate = (ExecutorService) field("lanChatImmediateExecutor");
        immediate.execute(() -> {
            try {
                invoke("sendLocalUdpMessage", new Class<?>[]{String.class, String.class}, body, messageId);
            } catch (Exception failure) {
                discoverySendFailure = failure.getClass().getSimpleName() + ":" + failure.getMessage();
            }
        });

        long deadline = SystemClock.elapsedRealtime() + 10_000L;
        java.util.ArrayList<String> challengeIds = new java.util.ArrayList<>();
        while (SystemClock.elapsedRealtime() < deadline) {
            pending = (java.util.Map<?, ?>) field("pendingPeerChallenges");
            challengeIds.clear();
            for (Object key : pending.keySet()) {
                String nonce = String.valueOf(key);
                if (!pendingBefore.contains(nonce)) challengeIds.add(nonce);
            }
            if (!challengeIds.isEmpty()) break;
            SystemClock.sleep(100L);
        }
        if (challengeIds.isEmpty()) {
            throw new IllegalStateException("production empty-recipient send did not register a fresh peer.hello challenge"
                    + (discoverySendFailure.isEmpty() ? "" : "; sendFailure=" + discoverySendFailure));
        }
        result.putString("messageId", messageId);
        result.putString("body", body);
        result.putInt("initialTargetCount", 0);
        result.putBoolean("discoveryPending", store.isDiscoveryPending(messageId));
        result.putInt("initialPeerRowCount", initialPeerRowCount);
        result.putBoolean("dispatchQueued", true);
        result.putStringArrayList("challengeIds", challengeIds);
        result.putBoolean("discoveryBroadcastTriggered", true);
    }

    private boolean verifiedChatPeersEmpty() throws Exception {
        Object value = field("verifiedChatPeers");
        return !(value instanceof java.util.Map) || ((java.util.Map<?, ?>) value).isEmpty();
    }

    private void discoveryStatus(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        String messageId = data == null ? null : data.getString("messageId");
        if (messageId == null || messageId.isEmpty()) {
            throw new IllegalArgumentException("messageId required");
        }
        LanChatStore store = currentStore();
        List<LanChatStore.Target> targets = store.loadTargets(messageId);
        result.putInt("targetCount", targets.size());
        if (!targets.isEmpty()) result.putString("targetStatus", targets.get(0).status);
        result.putBoolean("allTargetsAcked", store.allTargetsAcked(messageId));
        result.putBoolean("discoveryPending", store.isDiscoveryPending(messageId));
        result.putInt("peerRowCount", countPeerRows(service.e4PeerId()));
        result.putBoolean("verifiedPeerCacheContains",
                ((java.util.Map<?, ?>) field("verifiedChatPeers")).containsKey(service.e4PeerId()));
        long generation = ((java.util.concurrent.atomic.AtomicLong) field("lanSocketGeneration")).get();
        result.putBoolean("routeBindingCurrent", pathRegistry().findCurrentPeerRouteBinding(
                service.e4PeerId(), sessionPathFingerprint, sessionSocket, generation,
                new InetSocketAddress(sessionPeerAddress, RECEIVER_PORT),
                SystemClock.elapsedRealtime()) != null);
        result.putInt("ackIngressPacketsObserved", ackIngressPacketsObserved.get());
        result.putInt("fragmentAckIngressPacketsObserved", fragmentAckIngressPacketsObserved.get());
        result.putBoolean("ackWorkerBlocked", ackWorkerBlocked);
        result.putString("sendFailure", discoverySendFailure);
        putPeerTargetStatuses(result, store, messageId);
        putPeerReadiness(data, result);
    }

    private void sendLongMessage(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        if (sessionSocket == null || sessionSocket.isClosed() || sessionContext == null) {
            throw new IllegalStateException("sender ACK ingress is not configured");
        }
        String messageId = data == null ? null : data.getString("messageId");
        String body = data == null ? null : data.getString("body");
        if (messageId == null || messageId.isEmpty() || body == null) {
            throw new IllegalArgumentException("messageId and body are required");
        }

        ArrayList<String> requestedPeerIds = data == null ? null : data.getStringArrayList("peerIds");
        List<String> targetPeerIds;
        java.util.Map<String, InetSocketAddress> routes;
        if (requestedPeerIds == null) {
            // Backward-compatible two-AVD profile: the existing single receiver route.
            targetPeerIds = Collections.singletonList(service.e4PeerId());
            routes = Collections.singletonMap(service.e4PeerId(),
                    new InetSocketAddress(sessionPeerAddress, RECEIVER_PORT));
        } else {
            targetPeerIds = validatePeerIds(requestedPeerIds, service.e4DeviceId());
            java.util.LinkedHashMap<String, InetSocketAddress> multiRoutes =
                    new java.util.LinkedHashMap<>();
            for (String peerId : targetPeerIds) {
                LanChatPathRegistry.RouteBinding binding = freshRouteBindingForPeer(peerId);
                if (binding == null) {
                    throw new IllegalStateException("no current authenticated route binding for peer " + peerId);
                }
                multiRoutes.put(peerId, binding.route.endpoint);
            }
            routes = multiRoutes;
        }

        LanChatStore store = currentStore();
        // Remove incidental rows before freezing exactly the explicit authenticated recipients.
        // RouteRegistry and verifiedChatPeers remain intact; production dispatch still resolves
        // every target through the current Path/Listener lease.
        store.getWritableDatabase().delete("lan_peers", null, null);
        boolean enqueued = store.enqueueWithRecipientSnapshot(
                messageId, service.e4DeviceId(), body, System.currentTimeMillis(), routes);
        if (!enqueued) throw new IllegalStateException("durable sender Outbox admission failed");
        List<LanChatStore.Target> frozenTargets = store.loadTargets(messageId);
        java.util.LinkedHashSet<String> actualPeerIds = new java.util.LinkedHashSet<>();
        for (LanChatStore.Target target : frozenTargets) actualPeerIds.add(target.peerId);
        java.util.LinkedHashSet<String> expectedPeerIds =
                new java.util.LinkedHashSet<>(targetPeerIds);
        if (frozenTargets.size() != targetPeerIds.size() || !actualPeerIds.equals(expectedPeerIds)) {
            throw new IllegalStateException("E4 sender Outbox target snapshot differs from explicit peer set; expected="
                    + expectedPeerIds + " actual=" + actualPeerIds);
        }

        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, body, messageId);
        result.putString("messageId", messageId);
        result.putInt("fragmentCount", LanP2pFragments.preflightMessageBody(body).fragmentCount);
        result.putString("senderPeerId", service.e4DeviceId());
        result.putString("targetPeerId", targetPeerIds.size() == 1 ? targetPeerIds.get(0) : "");
        result.putStringArrayList("targetPeerIds", new ArrayList<>(targetPeerIds));
        result.putInt("targetCount", frozenTargets.size());
    }

    /**
     * E4-C fixture: drive the production fragment coordinator and durable Inbox committer
     * without claiming to exercise UDP/authenticated ingress. This isolates process-death
     * persistence from the single-emulator network topology.
     */
    private void commitRestartFixture(Bundle data, Bundle result) throws Exception {
        requireRole(false, "receiver");
        String messageId = data == null ? null : data.getString("messageId");
        String body = data == null ? null : data.getString("body");
        String senderId = data == null ? null : data.getString("senderId");
        if (messageId == null || messageId.isEmpty() || body == null || body.isEmpty()
                || senderId == null || senderId.isEmpty()) {
            throw new IllegalArgumentException("messageId, body and senderId are required");
        }
        LanP2pFragments.PreparedMessage prepared = LanP2pFragments.prepare(body);
        if (prepared.fragmentCount != 1) {
            throw new IllegalArgumentException("E4-C restart fixture requires one fragment");
        }
        LanP2pFragments.Fragment fragment = prepared.fragments.get(0);
        final java.util.Set<String> receiveKeys = java.util.Collections.newSetFromMap(
                new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
        LanChatFragmentReceiveCoordinator.Result received =
                LanChatFragmentReceiveCoordinator.receive(currentStore(),
                        "android:" + TrackingService.getUniqueDeviceId(service), senderId,
                        messageId, fragment.index, fragment.count, fragment.totalBytes,
                        fragment.sha256, System.currentTimeMillis(), fragment.base64Data,
                        "E4-C sender", System.currentTimeMillis(), () -> true,
                        new LanChatFragmentReceiveCoordinator.AckSender() {
                            @Override public boolean sendFragmentAck() { return true; }
                            @Override public boolean sendFinalAck() { return true; }
                        },
                        (assembledBody, displayName) -> service.persistIncomingLongLanChat(
                                senderId, messageId, assembledBody, displayName,
                                System.currentTimeMillis()),
                        new LanChatFragmentReceiveCoordinator.ReceiveGate() {
                            @Override public boolean tryAcquire(String key) { return receiveKeys.add(key); }
                            @Override public void release(String key) { receiveKeys.remove(key); }
                        });
        result.putString("receiveStatus", received.status.name());
        result.putBoolean("inboxCommitted", received.inboxCommitted());
        result.putBoolean("fragmentCacheCleared", received.cacheCleared);
        result.putBoolean("fragmentAckAcceptedByFixture", received.fragmentAckSent);
        result.putBoolean("finalAckAcceptedByFixture", received.finalAckSent);
        if (!received.inboxCommitted()) {
            throw new IllegalStateException("production fragment coordinator did not commit Inbox: "
                    + received.status + "/" + received.failureType);
        }
    }

    /** Block only the Service's asynchronous ACK persistence executor for a deterministic lease race. */
    private void blockAckWorker(Bundle data, Bundle result) throws Exception {
        if (ackWorkerBlocked) throw new IllegalStateException("ACK worker is already blocked");
        ackRaceMessageId = data == null ? "" : data.getString("messageId", "");
        if (ackRaceMessageId.isEmpty()) throw new IllegalArgumentException("ACK race messageId required");
        ackIngressPacketsObserved.set(0);
        fragmentAckIngressPacketsObserved.set(0);
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        ackWorkerBlockRelease = release;
        ExecutorService executor = (ExecutorService) field("lanChatAckExecutor");
        ackWorkerBlocked = true;
        executor.execute(() -> {
            started.countDown();
            boolean interrupted = false;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90L);
            try {
                while (release.getCount() > 0L && System.nanoTime() < deadline) {
                    try {
                        release.await(1L, TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {
                        // A pre-existing executor-thread interrupt must not silently open
                        // the deterministic ACK/Lease race window.
                        interrupted = true;
                    }
                }
            } finally {
                ackWorkerBlocked = false;
                if (interrupted) Thread.currentThread().interrupt();
            }
        });
        if (!started.await(5L, TimeUnit.SECONDS)) {
            release.countDown();
            throw new IllegalStateException("ACK executor blocker did not start");
        }
        result.putBoolean("ackWorkerBlocked", ackWorkerBlocked);
    }

    private void releaseAckWorker() {
        CountDownLatch release = ackWorkerBlockRelease;
        if (release != null) release.countDown();
    }

    private void scheduleProcessKill(Bundle result) {
        final int pid = android.os.Process.myPid();
        result.putInt("scheduledPid", pid);
        result.putBoolean("killScheduled", true);
        // Reply over Binder first; kill only the dedicated :e4_remote service process.
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                () -> android.os.Process.killProcess(pid), 350L);
    }

    private void ackRaceStatus(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        String messageId = data == null ? null : data.getString("messageId");
        if (messageId == null || messageId.isEmpty()) {
            throw new IllegalArgumentException("messageId required");
        }
        LanChatStore store = currentStore();
        result.putBoolean("allTargetsAcked", store.allTargetsAcked(messageId));
        result.putBoolean("targetAcked", store.isTargetAcked(messageId, service.e4PeerId()));
        result.putString("ackBitmap", store.loadTargetFragmentAckBitmap(messageId, service.e4PeerId()));
        result.putInt("ackIngressPacketsObserved", ackIngressPacketsObserved.get());
        result.putInt("fragmentAckIngressPacketsObserved",
                fragmentAckIngressPacketsObserved.get());
        result.putBoolean("ackWorkerBlocked", ackWorkerBlocked);
        long generation = ((java.util.concurrent.atomic.AtomicLong) field("lanSocketGeneration")).get();
        result.putBoolean("sessionSocketCurrent", sessionSocket != null && !sessionSocket.isClosed()
                && field("rescueSocketRef") == sessionSocket
                && Boolean.TRUE.equals(invoke("isCurrentLanChatSocket",
                        new Class<?>[]{DatagramSocket.class, long.class}, sessionSocket, generation)));
        result.putBoolean("sessionDispatchContextCurrent",
                sessionContext != null && sessionContext.isCurrent());
        result.putBoolean("sessionPathVersionCurrent", sessionContext != null
                && sessionContext.pathVersion != null
                && pathLifecycle().isCurrent(sessionContext.pathVersion));
        result.putBoolean("sessionResourceOwnerActive", sessionContext != null
                && sessionContext.resourceOwner != null && sessionContext.resourceOwner.isActive());
        result.putString("ackReceiverFailure", ackReceiverFailure);
    }

    private void senderStatus(Bundle data, Bundle result) throws Exception {
        requireRole(true, "sender");
        String messageId = data == null ? null : data.getString("messageId");
        if (messageId == null || messageId.isEmpty()) throw new IllegalArgumentException("messageId required");
        LanChatStore store = currentStore();
        // Read the monotonic whole-message completion latch before its per-target mirror.
        // The final ACK can commit between independent SQLite reads; reading targetAcked
        // first could otherwise return a stale false beside a fresh allTargetsAcked=true.
        result.putBoolean("allTargetsAcked", store.allTargetsAcked(messageId));
        result.putString("ackBitmap", store.loadTargetFragmentAckBitmap(messageId, service.e4PeerId()));
        result.putBoolean("targetAcked", store.isTargetAcked(messageId, service.e4PeerId()));
        result.putString("ackReceiverFailure", ackReceiverFailure);
        result.putString("senderDeviceId", service.e4DeviceId());
        result.putString("senderActualDeviceId", TrackingService.getUniqueDeviceId(service));
        result.putString("senderRecentLogs", FileLogger.getMemoryLogs().replace("\n", " || "));
        result.putAll(senderNetworkDiagnostics);
        result.putBoolean("ackReceiverRunning", ackReceiverRunning);
        result.putBoolean("usableWifiLanPath",
                Boolean.TRUE.equals(invoke("hasUsableWifiLanPath", new Class<?>[0])));
        Object socketValue = field("rescueSocketRef");
        long generation = ((java.util.concurrent.atomic.AtomicLong) field("lanSocketGeneration")).get();
        result.putBoolean("sessionSocketCurrent", socketValue == sessionSocket
                && sessionSocket != null && !sessionSocket.isClosed()
                && Boolean.TRUE.equals(invoke("isCurrentLanChatSocket",
                        new Class<?>[]{DatagramSocket.class, long.class}, sessionSocket, generation)));
        result.putBoolean("sessionDispatchContextCurrent",
                sessionContext != null && sessionContext.isCurrent());
        result.putBoolean("sessionPathVersionCurrent", sessionContext != null
                && sessionContext.pathVersion != null
                && pathLifecycle().isCurrent(sessionContext.pathVersion));
        result.putBoolean("sessionResourceOwnerActive", sessionContext != null
                && sessionContext.resourceOwner != null
                && sessionContext.resourceOwner.isActive());
        boolean dispatchGateAllowsNoop = false;
        if (sessionContext != null) {
            dispatchGateAllowsNoop = sessionContext.dispatch(
                    (LanDispatchGate) field("lanDispatchGate"), pathLifecycle(), () -> { });
        }
        result.putBoolean("dispatchGateAllowsNoop", dispatchGateAllowsNoop);
        result.putInt("runtimeListenerCount", listenerRuntime().unicastListenerCount());
        result.putInt("registryListenerCount", pathRegistry().unicastListenerCount());
        boolean routeBindingCurrent = false;
        if (sessionPath != null && sessionSocket != null) {
            routeBindingCurrent = pathRegistry().findCurrentPeerRouteBinding(
                    service.e4PeerId(), sessionPathFingerprint, sessionSocket, generation,
                    new InetSocketAddress(sessionPeerAddress, service.e4IsSender() ? RECEIVER_PORT : SENDER_ACK_PORT),
                    SystemClock.elapsedRealtime()) != null;
        }
        result.putBoolean("sessionRouteBindingCurrent", routeBindingCurrent);
        Object activeAdvances = field("activeLanChatFragmentAdvances");
        Object pendingAdvances = field("pendingLanChatFragmentAdvances");
        result.putInt("activeFragmentAdvanceCount",
                activeAdvances instanceof java.util.Set ? ((java.util.Set<?>) activeAdvances).size() : -1);
        result.putInt("pendingFragmentAdvanceCount",
                pendingAdvances instanceof java.util.Set ? ((java.util.Set<?>) pendingAdvances).size() : -1);
        List<LanChatStore.Target> targets = store.loadTargets(messageId);
        result.putInt("targetCount", targets.size());
        StringBuilder targetSummary = new StringBuilder();
        for (LanChatStore.Target target : targets) {
            if (targetSummary.length() > 0) targetSummary.append(";");
            targetSummary.append(target.peerId).append("|").append(target.status)
                    .append("|").append(target.endpointIp).append(":").append(target.endpointPort);
        }
        result.putString("targets", targetSummary.toString());
        Cursor targetProgress = store.getReadableDatabase().rawQuery(
                "SELECT status,attempt_count,last_attempt_endpoint,last_attempt_at,"
                        + "last_sent_endpoint,last_error,fragment_count,fragment_ack_bitmap "
                        + "FROM lan_outbox_targets WHERE message_id=? AND peer_id=?",
                new String[]{messageId, service.e4PeerId()});
        try {
            if (targetProgress.moveToFirst()) {
                result.putString("targetStatus", targetProgress.getString(0));
                result.putInt("targetAttemptCount", targetProgress.getInt(1));
                result.putString("lastAttemptEndpoint", targetProgress.getString(2));
                result.putLong("lastAttemptAtMs", targetProgress.getLong(3));
                result.putString("lastSentEndpoint", targetProgress.getString(4));
                result.putString("lastTargetError", targetProgress.getString(5));
                result.putInt("targetFragmentCount", targetProgress.getInt(6));
                result.putString("durableAckBitmap", targetProgress.getString(7));
            }
        } finally {
            targetProgress.close();
        }
        Object routeSnapshot = invoke("resolveLanChatTargetRoutes",
                new Class<?>[]{String.class, List.class, LanChatStore.class},
                messageId, targets, store);
        java.lang.reflect.Field endpoints = routeSnapshot.getClass().getDeclaredField("dispatchEndpoints");
        endpoints.setAccessible(true);
        java.util.Map<?, ?> endpointMap = (java.util.Map<?, ?>) endpoints.get(routeSnapshot);
        result.putInt("dispatchRouteCount", endpointMap.size());
        result.putString("dispatchRoutes", endpointMap.toString());
        putPeerTargetStatuses(result, store, messageId);
    }

    private void receiverStatus(Bundle data, Bundle result) throws Exception {
        requireRole(false, "receiver");
        String messageId = data == null ? null : data.getString("messageId");
        if (messageId == null || messageId.isEmpty()) throw new IllegalArgumentException("messageId required");
        String scope = "android:" + service.e4DeviceId();
        Cursor cursor = currentStore().getReadableDatabase().rawQuery(
                "SELECT body FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                new String[]{scope, service.e4PeerId(), messageId});
        try {
            boolean present = cursor.moveToFirst();
            result.putBoolean("inboxPresent", present);
            if (present) result.putString("inboxBody", cursor.getString(0));
        } finally {
            cursor.close();
        }
        List<LanChatStore.IncomingFragment> fragments = currentStore().loadIncomingFragments(
                scope, service.e4PeerId(), messageId, System.currentTimeMillis());
        result.putInt("partialFragmentCount", fragments.size());
        StringBuilder fragmentIndexes = new StringBuilder();
        for (LanChatStore.IncomingFragment fragment : fragments) {
            if (fragmentIndexes.length() > 0) fragmentIndexes.append(',');
            fragmentIndexes.append(fragment.fragmentIndex);
        }
        result.putString("partialFragmentIndexes", fragmentIndexes.toString());
        result.putString("receiverScope", scope);
        result.putAll(receiverNetworkDiagnostics);
        Object receiverSocketValue = field("rescueSocketRef");
        long receiverGeneration = ((java.util.concurrent.atomic.AtomicLong) field("lanSocketGeneration")).get();
        result.putBoolean("receiverListeningFlag", Boolean.TRUE.equals(field("isListeningForRescue")));
        result.putBoolean("receiverSocketCurrent", receiverSocketValue instanceof DatagramSocket
                && !((DatagramSocket) receiverSocketValue).isClosed()
                && Boolean.TRUE.equals(invoke("isCurrentLanChatSocket",
                        new Class<?>[]{DatagramSocket.class, long.class},
                        (DatagramSocket) receiverSocketValue, receiverGeneration)));
        result.putBoolean("receiverDispatchContextCurrent", receiverLease != null
                && receiverLease.socket == receiverSocketValue && listenerRuntime().isCurrent(receiverLease));
        result.putBoolean("receiverResourceOwnerActive", receiverLease != null
                && receiverLease.resourceOwner != null && receiverLease.resourceOwner.isActive());
        result.putBoolean("receiverPathVersionCurrent", receiverLease != null
                && receiverLease.pathVersion != null
                && pathLifecycle().isCurrent(receiverLease.pathVersion));
        result.putInt("receiverRuntimeListenerCount", listenerRuntime().unicastListenerCount());
        result.putInt("receiverRegistryListenerCount", pathRegistry().unicastListenerCount());
        result.putString("receiverSocketFingerprint", (String) field("rescueSocketPathFingerprint"));
        result.putString("receiverExpectedFingerprint", sessionPathFingerprint);
        Object receiverThreadValue = field("rescueListenerThread");
        result.putBoolean("receiverListenerThreadAlive",
                receiverThreadValue instanceof Thread && ((Thread) receiverThreadValue).isAlive());
        result.putString("receiverListenerThreadName",
                receiverThreadValue instanceof Thread ? ((Thread) receiverThreadValue).getName() : "none");
        result.putString("receiverDeviceId", service.e4DeviceId());
        result.putString("receiverActualDeviceId", TrackingService.getUniqueDeviceId(service));
        result.putString("receiverListenerThreadState",
                receiverThreadValue instanceof Thread ? ((Thread) receiverThreadValue).getState().name() : "none");
        StringBuilder listenerStack = new StringBuilder();
        if (receiverThreadValue instanceof Thread) {
            for (StackTraceElement element : ((Thread) receiverThreadValue).getStackTrace()) {
                if (listenerStack.length() > 0) listenerStack.append(" <- ");
                listenerStack.append(element.getClassName()).append(".").append(element.getMethodName())
                        .append(":").append(element.getLineNumber());
            }
        }
        result.putString("receiverListenerThreadStack", listenerStack.toString());
        result.putString("receiverRecentLogs", FileLogger.getMemoryLogs().replace("\n", " || "));
    }

    private boolean multicastLockHeld() throws Exception {
        Object lock = field("multicastLock");
        return lock instanceof WifiManager.MulticastLock && ((WifiManager.MulticastLock) lock).isHeld();
    }

    private boolean multicastLockOwnedByActiveListener() throws Exception {
        Object active = field("activeLanChatListenerInstance");
        Object owner = field("multicastLockOwner");
        return active != null && owner == active && multicastLockHeld();
    }

    private void publishE4NetworkDiagnostics(Bundle result, String role) throws Exception {
        result.putBoolean(role + "MulticastLockHeld", multicastLockHeld());
        result.putBoolean(role + "MulticastLockOwnedByActiveListener",
                multicastLockOwnedByActiveListener());
        Object socketValue = field("rescueSocketRef");
        if (socketValue instanceof DatagramSocket) {
            DatagramSocket socket = (DatagramSocket) socketValue;
            result.putBoolean(role + "ServiceUdpSocketPresent", true);
            result.putBoolean(role + "ServiceUdpSocketBound", socket.isBound());
            result.putBoolean(role + "ServiceUdpSocketClosed", socket.isClosed());
            result.putString(role + "ServiceUdpSocketLocal",
                    socket.getLocalAddress().getHostAddress() + ":" + socket.getLocalPort());
        } else {
            result.putBoolean(role + "ServiceUdpSocketPresent", false);
        }
        Object boundPathValue = field("rescueSocketBoundPath");
        if (boundPathValue instanceof LanNetworkPath) {
            LanNetworkPath path = (LanNetworkPath) boundPathValue;
            result.putString(role + "ServiceUdpBoundPath",
                    path.kind + "|" + path.interfaceName + "|"
                            + (path.localAddress == null ? "none" : path.localAddress.getHostAddress())
                            + "/" + path.prefixLength);
            result.putString(role + "ServiceUdpBoundNetwork",
                    path.network == null ? "none" : path.network.toString());
        } else {
            result.putString(role + "ServiceUdpBoundPath", "none");
            result.putString(role + "ServiceUdpBoundNetwork", "none");
        }
        Object boundNetworkValue = field("lanChatBoundWifiNetwork");
        result.putString(role + "ServiceUdpWifiNetwork",
                boundNetworkValue == null ? "none" : boundNetworkValue.toString());
        ConnectivityManager cm = (ConnectivityManager) service.getSystemService(
                Context.CONNECTIVITY_SERVICE);
        if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network active = cm.getActiveNetwork();
            result.putString(role + "DefaultNetwork", active == null ? "none" : active.toString());
            if (active != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                LinkProperties links = cm.getLinkProperties(active);
                result.putString(role + "DefaultNetworkCapabilities",
                        caps == null ? "none" : caps.toString());
                result.putString(role + "DefaultNetworkLinkProperties",
                        links == null ? "none" : links.toString());
            }
            StringBuilder networks = new StringBuilder();
            for (Network network : cm.getAllNetworks()) {
                if (networks.length() > 0) networks.append(" || ");
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                LinkProperties links = cm.getLinkProperties(network);
                networks.append(network).append("|caps=").append(caps)
                        .append("|links=").append(links);
            }
            result.putString(role + "AllAndroidNetworks", networks.toString());
        }
    }

    private void awaitStartupInitialization() throws Exception {
        Thread startup = (Thread) field("startupThread");
        if (startup == null || startup == Thread.currentThread()) return;
        startup.join(TimeUnit.SECONDS.toMillis(20));
        if (startup.isAlive()) {
            throw new IllegalStateException("TrackingService startup did not settle before E4 session setup");
        }
    }

    private LanChatListenerPathPlan ensureCurrentPathPlan() throws Exception {
        ConnectivityManager cm = (ConnectivityManager) service.getSystemService(
                Context.CONNECTIVITY_SERVICE);
        if (cm == null) throw new IllegalStateException("ConnectivityManager unavailable");
        // Reuse the production complete-snapshot publisher and Path Write Gate. The test
        // must never mutate LanPathLifecycle directly or bypass listener-generation ownership.
        Object snapshot = invoke("captureLanPathReconcileSnapshot",
                new Class<?>[]{ConnectivityManager.class}, cm);
        Object published = invoke("reconcileLanPathSnapshot",
                new Class<?>[]{LanPathReconcileSnapshot.class, String.class},
                snapshot, "e4-cross-process");
        if (!Boolean.TRUE.equals(published)) {
            throw new IllegalStateException("TrackingService rejected the complete E4 LAN path snapshot");
        }
        LanChatListenerPathPlan plan = (LanChatListenerPathPlan) field("lanChatListenerPathPlan");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (plan == null && System.nanoTime() < deadline) {
            Thread.sleep(20L);
            plan = (LanChatListenerPathPlan) field("lanChatListenerPathPlan");
        }
        if (plan == null || plan.primary() == null || plan.primary().localAddress == null) {
            throw new IllegalStateException("TrackingService did not publish a usable LAN path plan");
        }
        return plan;
    }

    private LanChatListenerRuntime.Lease awaitPrimaryListener(LanNetworkPath path,
            String fingerprint, LanChatListenerRuntime runtime) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            Object socketValue = field("rescueSocketRef");
            String publishedFingerprint = (String) field("rescueSocketPathFingerprint");
            String lookupFingerprint = publishedFingerprint == null || publishedFingerprint.isEmpty()
                    ? fingerprint : publishedFingerprint;
            LanChatListenerRuntime.Lease lease = runtime.get(lookupFingerprint);
            if (socketValue instanceof DatagramSocket && lease != null
                    && lease.socket == socketValue && runtime.isCurrent(lease)
                    && isCurrentBoundPrimaryPath(path)
                    && multicastLockOwnedByActiveListener()) return lease;
            Thread.sleep(20L);
        }
        throw new IllegalStateException("receiver production UDP/8888 Listener did not become current");
    }

    private void awaitSenderStartupListenerAttempt() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            Object socketValue = field("rescueSocketRef");
            if (socketValue instanceof DatagramSocket) {
                DatagramSocket socket = (DatagramSocket) socketValue;
                if (!socket.isClosed()) {
                    Thread worker = (Thread) field("rescueListenerThread");
                    LanChatListenerInstance instance =
                            (LanChatListenerInstance) field("activeLanChatListenerInstance");
                    if (instance == null) {
                        throw new IllegalStateException("sender startup socket has no Listener owner");
                    }
                    invoke("revokeLanChatListenerResource",
                            new Class<?>[]{LanChatListenerInstance.class}, instance);
                    socket.close();
                    awaitThreadStopped(worker);
                }
                return;
            }
            if (Boolean.FALSE.equals(field("isListeningForRescue"))) return;
            Thread.sleep(20L);
        }
        throw new IllegalStateException("sender's startup listener did not settle before ACK socket setup");
    }

    private void startAckReceiver() throws Exception {
        ackReceiverRunning = true;
        ackReceiverFailure = "";
        ackIngressPacketsObserved.set(0);
        final DatagramSocket socket = sessionSocket;
        final LanChatDispatchContext context = sessionContext;
        Thread thread = new Thread(() -> {
            while (ackReceiverRunning && socket != null && !socket.isClosed()) {
                byte[] buffer = new byte[4096];
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                try {
                    socket.receive(packet);
                    service.handleSecondaryLanRealtimePacket(
                            socket, packet, SystemClock.elapsedRealtime(), context);
                    try {
                        JSONObject ingress = new JSONObject(new String(packet.getData(),
                                packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8));
                        if (ackRaceMessageId.equals(ingress.optString("message_id"))) {
                            if ("chat.ack".equals(ingress.optString("type"))) {
                                ackIngressPacketsObserved.incrementAndGet();
                            } else if ("chat.fragment.ack".equals(ingress.optString("type"))) {
                                fragmentAckIngressPacketsObserved.incrementAndGet();
                            }
                        }
                    } catch (Exception ignored) { }
                } catch (SocketTimeoutException timeout) {
                    // A bounded socket timeout permits prompt shutdown without periodic polling.
                } catch (SocketException closed) {
                    if (ackReceiverRunning) ackReceiverFailure = closed.toString();
                    break;
                } catch (Throwable failure) {
                    ackReceiverFailure = failure.toString();
                }
            }
            ackReceiverRunning = false;
        }, "E4-Production-ACK-Ingress");
        thread.setDaemon(true);
        if (sessionInstance == null || !sessionInstance.attachThread(thread)) {
            throw new IllegalStateException("E4 ACK ingress thread could not attach to its Listener owner");
        }
        ackReceiverThread = thread;
        // Keep the Service's single-listener ownership flags consistent with the test-owned
        // ACK ingress Lease. Otherwise the startup listener's delayed retry callback can
        // race this Listener and claim the same Service/path slot.
        setField("rescueListenerThread", thread);
        setField("isListeningForRescue", true);
        thread.start();
    }

    private String listenerPathFingerprint(LanNetworkPath path) throws Exception {
        if (path.kind == LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE) {
            return path.diagnosticFingerprint();
        }
        String wifiFingerprint = (String) field("wifiLanFingerprint");
        return wifiFingerprint == null || wifiFingerprint.isEmpty()
                ? path.diagnosticFingerprint() : wifiFingerprint;
    }

    private boolean isCurrentBoundPrimaryPath(LanNetworkPath path) throws Exception {
        Object result = invoke("isCurrentBoundPrimaryPath",
                new Class<?>[]{LanNetworkPath.class}, path);
        return Boolean.TRUE.equals(result);
    }

    private LanChatStore currentStore() throws Exception {
        return (LanChatStore) field("lanChatStore");
    }

    private LanPathLifecycle pathLifecycle() throws Exception {
        return (LanPathLifecycle) field("lanPathLifecycle");
    }

    private LanChatListenerRuntime listenerRuntime() throws Exception {
        return (LanChatListenerRuntime) field("lanChatListenerRuntime");
    }

    private LanChatPathRegistry pathRegistry() throws Exception {
        return (LanChatPathRegistry) field("lanChatPathRegistry");
    }

    private Object field(String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private void setField(String name, Object value) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }

    private Object invoke(String name, Class<?>[] parameterTypes, Object... args) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(service, args);
    }

    private void requireRole(boolean sender, String role) {
        if (service.e4IsSender() != sender) {
            throw new IllegalStateException("This Debug Service is not the E4 " + role);
        }
    }

    private static void awaitThreadStopped(Thread thread) throws InterruptedException {
        if (thread == null || thread == Thread.currentThread()) return;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (thread.isAlive() && System.nanoTime() < deadline) {
            thread.join(25L);
        }
    }

    void close() {
        releaseAckWorker();
        ackReceiverRunning = false;
        LanChatListenerInstance instance = sessionInstance;
        LanChatListenerRuntime.Lease lease = sessionLease;
        DatagramSocket socket = sessionSocket;
        try {
            if (instance != null) invoke("revokeLanChatListenerResource",
                    new Class<?>[]{LanChatListenerInstance.class}, instance);
            else if (lease != null) listenerRuntime().remove(lease);
        } catch (Exception ignored) { }
        if (socket != null && !socket.isClosed()) socket.close();
        Thread thread = ackReceiverThread;
        if (thread != null && thread != Thread.currentThread()) {
            try { awaitThreadStopped(thread); } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            if (instance != null) listenerRuntime().removeInstance(instance);
            Object lock = field("rescueLock");
            synchronized (lock) {
                if (field("activeLanChatListenerInstance") == instance) {
                    setField("activeLanChatListenerInstance", null);
                    setField("rescueListenerThread", null);
                    setField("isListeningForRescue", false);
                    if (field("rescueSocketRef") == socket) {
                        setField("rescueSocketRef", null);
                        setField("rescueSocketPathFingerprint", null);
                        setField("rescueSocketBoundPath", null);
                        setField("lanChatBoundWifiNetwork", null);
                    }
                }
            }
        } catch (Exception ignored) { }
        sessionSocket = null;
        sessionLease = null;
        sessionInstance = null;
        sessionContext = null;
    }
}
