package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetworkInfo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** TS 2026-12-26: HTTP report failure must not admit or restart the LAN Primary Listener. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceReportFailureIsolationTest {
    private ServiceController<TrackingService> controller;
    private TrackingService service;
    private ServerSocket server;
    private Thread serverThread;
    private final CountDownLatch configGetSeen = new CountDownLatch(1);
    private final AtomicReference<Throwable> serverFailure = new AtomicReference<>();

    @Before
    public void setUp() throws Exception {
        controller = Robolectric.buildService(TrackingService.class).create();
        service = controller.get();

        Thread startup = (Thread) getField(service, "startupThread");
        if (startup != null && startup != Thread.currentThread()) {
            startup.interrupt();
            startup.join(5_000L);
            assertFalse("startup worker must stop before report-failure isolation test",
                    startup.isAlive());
        }

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        Method cleanupCallbacks = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanupCallbacks.setAccessible(true);
        cleanupCallbacks.invoke(service, connectivity);
        ((Handler) getField(service, "handler")).removeCallbacksAndMessages(null);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // Keep the Service alive but remove startup-only path/listener state. The test observes
        // whether the report-failure branch itself publishes a new Primary Listener owner.
        setField(service, "lanChatListenerPathPlan", null);
        assertNull(getField(service, "activeLanChatListenerInstance"));
        assertFalse((Boolean) getField(service, "isListeningForRescue"));
    }

    @After
    public void tearDown() throws Exception {
        if (server != null) server.close();
        if (serverThread != null) {
            serverThread.join(2_000L);
            assertFalse("local HTTP fixture must terminate", serverThread.isAlive());
        }
        if (controller != null) controller.destroy();
    }

    @Test
    public void httpReportFailureFetchesRemoteConfigWithoutStartingPrimaryListener()
            throws Exception {
        server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        server.setSoTimeout(10_000);
        serverThread = new Thread(this::serveReportFailureThenConfigFetch,
                "ReportFailureIsolation-HTTP");
        serverThread.start();

        String baseUrl = "http://127.0.0.1:" + server.getLocalPort();
        SharedPreferences preferences = service.getSharedPreferences(
                "device_finder_prefs", Context.MODE_PRIVATE);
        assertTrue(preferences.edit()
                .putString("saved_server_url", baseUrl + "/report")
                .putString("saved_config_url", baseUrl + "/config")
                .commit());
        setField(service, "lastConfigFetchTime", 0L);

        Location recent = new Location("gps");
        recent.setLatitude(51.5d);
        recent.setLongitude(-0.12d);
        recent.setAccuracy(5.0f);
        recent.setTime(System.currentTimeMillis());
        setField(service, "lastLocation", recent);

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo connectedWifi = ShadowNetworkInfo.newInstance(
                NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI, 0, true, true);
        Shadows.shadowOf(connectivity).setActiveNetworkInfo(connectedWifi);

        Method sendReport = TrackingService.class.getDeclaredMethod(
                "sendReport", boolean.class, boolean.class, String.class);
        sendReport.setAccessible(true);
        sendReport.invoke(service, false, true, null);

        assertTrue("report failure must still launch remote-config fetch",
                configGetSeen.await(10, TimeUnit.SECONDS));
        assertNull("local HTTP fixture must complete without error", serverFailure.get());

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (((AtomicBoolean) getField(service, "reportInFlight")).get()
                && System.nanoTime() < deadline) {
            Thread.sleep(10L);
        }
        assertFalse("report worker must finish", 
                ((AtomicBoolean) getField(service, "reportInFlight")).get());
        assertEquals("ordinary report failure remains accounted", 1,
                getField(service, "consecutiveFailures"));

        assertFalse("HTTP failure must not start or publish a LAN Primary Listener",
                (Boolean) getField(service, "isListeningForRescue"));
        assertNull("HTTP failure must not publish a Primary Listener instance",
                getField(service, "activeLanChatListenerInstance"));
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        assertTrue("HTTP failure must not install a Listener runtime owner",
                runtime.instanceSnapshot().isEmpty());
    }

    private void serveReportFailureThenConfigFetch() {
        try {
            for (int requestIndex = 0; requestIndex < 2; requestIndex++) {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(5_000);
                    String requestLine = readRequest(socket.getInputStream());
                    boolean configRequest = requestLine.startsWith("GET /config ");
                    String status = configRequest
                            ? "200 OK" : "503 Service Unavailable";
                    OutputStream output = socket.getOutputStream();
                    output.write(("HTTP/1.1 " + status + "\r\n"
                            + "Content-Length: 0\r\n"
                            + "Connection: close\r\n\r\n")
                            .getBytes(StandardCharsets.US_ASCII));
                    output.flush();
                    if (configRequest) configGetSeen.countDown();
                }
            }
        } catch (Throwable failure) {
            serverFailure.set(failure);
        }
    }

    private static String readRequest(InputStream input) throws IOException {
        ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
        int state = 0;
        int value;
        while ((value = input.read()) != -1) {
            headerBytes.write(value);
            if (state == 0 && value == '\r') state = 1;
            else if (state == 1 && value == '\n') state = 2;
            else if (state == 2 && value == '\r') state = 3;
            else if (state == 3 && value == '\n') { state = 4; break; }
            else state = value == '\r' ? 1 : 0;
        }
        if (state != 4) throw new IOException("incomplete HTTP request headers");
        String headers = headerBytes.toString("ISO-8859-1");
        Matcher matcher = Pattern.compile("(?im)^Content-Length:\\s*(\\d+)\\s*$")
                .matcher(headers);
        int contentLength = matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
        for (int i = 0; i < contentLength; i++) {
            if (input.read() == -1) throw new IOException("truncated HTTP request body");
        }
        int lineEnd = headers.indexOf("\r\n");
        return lineEnd < 0 ? headers : headers.substring(0, lineEnd);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
