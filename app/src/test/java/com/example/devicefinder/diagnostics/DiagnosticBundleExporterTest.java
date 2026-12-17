package com.example.devicefinder.diagnostics;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class DiagnosticBundleExporterTest {
    private Context context;
    private File directory;

    @Before public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        directory = context.getExternalFilesDir(null);
        assertNotNull(directory);
        if (!directory.exists()) assertTrue(directory.mkdirs());
        clearRuntimeFiles();
        try (DiagnosticRunHistoryStore store = new DiagnosticRunHistoryStore(context)) {
            store.clear();
        }
    }

    @After public void tearDown() throws Exception {
        clearRuntimeFiles();
        try (DiagnosticRunHistoryStore store = new DiagnosticRunHistoryStore(context)) {
            store.clear();
        }
    }

    @Test public void completeZipContainsRuntimeLogsCommittedHistoryAndIntegrityManifest()
            throws Exception {
        File log = new File(directory, "device_log.txt");
        try (FileOutputStream output = new FileOutputStream(log)) {
            output.write("P2P peer.ack accepted elapsedMs=812 power={deviceIdle=true}\n"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        DiagnosticRun report = sampleReport();
        try (DiagnosticRunHistoryStore store = new DiagnosticRunHistoryStore(context)) {
            store.save(report);
        }

        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        DiagnosticBundleExporter.writeZip(context, encoded);

        Map<String, byte[]> entries = readZip(encoded.toByteArray());
        assertTrue(entries.containsKey("logs/device_log.txt"));
        assertTrue(entries.containsKey("reports/diagnostic_history.json"));
        assertTrue(entries.containsKey("collection_status.json"));
        assertTrue(entries.containsKey("manifest.json"));
        assertFalse(entries.containsKey("diagnostic_run_history.db"));
        assertFalse(entries.containsKey("diagnostic_run_history.db-wal"));

        String logText = new String(entries.get("logs/device_log.txt"),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(logText.contains("elapsedMs=812"));
        String history = new String(entries.get("reports/diagnostic_history.json"),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(history.contains(report.metadata.runId));
        assertTrue(history.contains("android_local"));
        String manifest = new String(entries.get("manifest.json"),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(manifest.contains("sha256"));
        assertTrue(manifest.contains("runtimeLogTruncated"));
        assertTrue(manifest.contains("runtimeLogFlushComplete"));
        assertTrue(manifest.contains("capturedAtElapsedRealtimeMs"));
        assertTrue(manifest.contains("bootId"));
        assertTrue(manifest.contains("collectionStatusPath"));
        assertTrue(manifest.contains("databasePolicy"));
        assertTrue(manifest.contains("committed SQLite API snapshot"));
        org.json.JSONObject manifestJson = new org.json.JSONObject(manifest);
        assertEquals(com.example.devicefinder.BuildInfo.BUILD_VERSION,
                manifestJson.getString("appVersion"));
        assertEquals(com.example.devicefinder.BuildInfo.BUILD_VERSION,
                manifestJson.getString("buildId"));
        assertEquals(com.example.devicefinder.BuildInfo.BUILD_VERSION,
                manifestJson.getString("buildVersion"));
        assertEquals(com.example.devicefinder.BuildInfo.BUILD_ID,
                manifestJson.getString("artifactBuildId"));
        assertEquals(com.example.devicefinder.BuildInfo.BUILD_TIME_UTC8,
                manifestJson.getString("buildTimeUtc8"));

        String collection = new String(entries.get("collection_status.json"),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(collection.contains("runtime_logs"));
        assertTrue(collection.contains("candidateFileCount"));
        assertTrue(collection.contains("includedFileCount"));
        assertTrue(collection.contains("diagnostic_history"));
        assertTrue(collection.contains("\"reportCount\":1"));
    }

    @Test public void uploadSnapshotIsDerivedFromCommittedHistoryAndReplacedAtomically()
            throws Exception {
        DiagnosticRun report = sampleReport();
        try (DiagnosticRunHistoryStore store = new DiagnosticRunHistoryStore(context)) {
            store.save(report);
        }
        File snapshot = DiagnosticBundleExporter.refreshHistorySnapshot(context);
        assertTrue(snapshot.isFile());
        String json = new String(java.nio.file.Files.readAllBytes(snapshot.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(json.contains(report.metadata.runId));
        assertTrue(json.contains("\"reportCount\":1"));
        assertFalse(new File(directory, DiagnosticBundleExporter.HISTORY_FILE_NAME + ".tmp").exists());
    }

    @Test public void uploadHistorySnapshotIsBoundedToTenMostRecentReports() throws Exception {
        try (DiagnosticRunHistoryStore store = new DiagnosticRunHistoryStore(context)) {
            for (int i = 0; i < 12; i++) store.save(sampleReport());
        }
        File snapshot = DiagnosticBundleExporter.refreshUploadHistorySnapshot(context);
        String json = new String(java.nio.file.Files.readAllBytes(snapshot.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(json.contains("\"reportCount\":10"));
        assertTrue(json.contains("\"historyLimit\":10"));
        assertTrue(snapshot.getName().equals(DiagnosticBundleExporter.UPLOAD_HISTORY_FILE_NAME));
    }

    private DiagnosticRun sampleReport() {
        DiagnosticRun.Metadata metadata = DiagnosticRun.Metadata.createForFeature(
                "android_local", System.currentTimeMillis(), "test-build", "test-commit",
                "TestDevice", 34, "WIFI", "READ_ONLY", "LOCAL");
        Map<String, Long> metrics = new LinkedHashMap<>();
        metrics.put("rttMs", 12L);
        DiagnosticRun.CaseResult result = new DiagnosticRun.CaseResult(
                "network.round_trip", DiagnosticRun.Status.PASS, 12L, "", metrics);
        return new DiagnosticRun(metadata, Collections.singletonList(result), 1);
    }

    private Map<String, byte[]> readZip(byte[] encoded) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(encoded))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                ByteArrayOutputStream content = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int count;
                while ((count = zip.read(buffer)) != -1) content.write(buffer, 0, count);
                entries.put(entry.getName(), content.toByteArray());
                zip.closeEntry();
            }
        }
        return entries;
    }

    private void clearRuntimeFiles() {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            String name = file.getName();
            if (name.equals("device_log.txt") || name.startsWith("device_log_")
                    || name.startsWith("diagnostic_history")) file.delete();
        }
    }
}
