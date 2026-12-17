package com.example.devicefinder.diagnostics;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;

import com.example.devicefinder.BuildInfo;
import com.example.devicefinder.FileLogger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Complete, offline diagnostic bundle.
 *
 * Runtime FileLogger output and the structured diagnostic history are deliberately
 * joined at export time. The SQLite database is read through its API; the DB/WAL files
 * themselves are never copied because that would not be a consistent snapshot.
 */
public final class DiagnosticBundleExporter {
    public static final String HISTORY_FILE_NAME = "diagnostic_history.json";
    public static final String UPLOAD_HISTORY_FILE_NAME = "diagnostic_history_upload.json";
    private static final int MAX_UPLOAD_HISTORY_REPORTS = 10;
    private static final String CURRENT_LOG = "device_log.txt";
    private static final String ARCHIVE_PREFIX = "device_log_";
    private static final long MAX_INCLUDED_LOG_BYTES = 32L * 1024L * 1024L;
    private static final int MAX_INCLUDED_LOG_FILES = 32;
    private static final Object SNAPSHOT_LOCK = new Object();

    private DiagnosticBundleExporter() {}

    /**
     * Refreshes a stable JSON snapshot beside FileLogger files for the legacy upload_log
     * transport. This is derived from committed SQLite rows, never copied from a live DB/WAL.
     */
    public static File refreshHistorySnapshot(Context context) throws IOException {
        return refreshHistorySnapshot(context, HISTORY_FILE_NAME,
                DiagnosticRunHistoryStore.MAX_HISTORY);
    }

    /** Smaller recent-history sidecar for the existing server upload channel. */
    public static File refreshUploadHistorySnapshot(Context context) throws IOException {
        return refreshHistorySnapshot(context, UPLOAD_HISTORY_FILE_NAME,
                MAX_UPLOAD_HISTORY_REPORTS);
    }

    private static File refreshHistorySnapshot(Context context, String fileName, int limit)
            throws IOException {
        if (context == null) throw new IllegalArgumentException("Context is required");
        File directory = context.getApplicationContext().getExternalFilesDir(null);
        if (directory == null || (!directory.isDirectory() && !directory.mkdirs()))
            throw new IOException("Application external-files directory is unavailable");

        synchronized (SNAPSHOT_LOCK) {
            final List<DiagnosticRun> reports;
            try (DiagnosticRunHistoryStore store =
                         new DiagnosticRunHistoryStore(context.getApplicationContext())) {
                reports = store.list(limit);
            } catch (RuntimeException failure) {
                throw new IOException("Unable to read committed diagnostic history", failure);
            }

            JSONObject root = new JSONObject();
            JSONArray encodedReports = new JSONArray();
            try {
                root.put("schemaVersion", 1);
                root.put("generatedAtEpochMs", System.currentTimeMillis());
                root.put("reportCount", reports.size());
                root.put("historyLimit", limit);
                for (DiagnosticRun report : reports)
                    encodedReports.put(new JSONObject(DiagnosticJsonReport.toJson(report)));
                root.put("reports", encodedReports);
            } catch (JSONException failure) {
                throw new IOException("Unable to encode diagnostic history", failure);
            }

            File destination = new File(directory, fileName);
            File temporary = new File(directory, fileName + ".tmp");
            File backup = new File(directory, fileName + ".bak");
            byte[] bytes = root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try (FileOutputStream output = new FileOutputStream(temporary, false)) {
                output.write(bytes);
                output.flush();
                output.getFD().sync();
            }

            if (backup.exists() && !backup.delete())
                throw new IOException("Unable to remove stale diagnostic snapshot backup");
            boolean movedOld = destination.exists();
            if (movedOld && !destination.renameTo(backup))
                throw new IOException("Unable to preserve previous diagnostic snapshot");
            if (!temporary.renameTo(destination)) {
                if (movedOld) backup.renameTo(destination);
                throw new IOException("Unable to publish diagnostic history snapshot");
            }
            if (backup.exists()) backup.delete();
            return destination;
        }
    }

    /**
     * Writes one ZIP containing runtime logs, committed structured diagnostic history,
     * and a manifest with hashes and any bounded-log omissions. Closes the supplied stream.
     */
    public static void writeZip(Context context, OutputStream destination) throws IOException {
        if (context == null || destination == null)
            throw new IllegalArgumentException("Context and destination are required");
        File directory = context.getApplicationContext().getExternalFilesDir(null);
        if (directory == null || !directory.isDirectory())
            throw new IOException("Application external-files directory is unavailable");

        // FileLogger writes asynchronously; this one-shot barrier makes the export include
        // every log write queued before the user requested the bundle.
        boolean runtimeLogsFlushed = FileLogger.flushPendingWrites(5000L);
        File history = refreshHistorySnapshot(context);
        List<File> candidates = listRuntimeLogs(directory);
        List<File> includedLogs = selectBoundedLogs(candidates);
        List<String> omittedLogs = new ArrayList<>();
        for (File file : candidates) if (!includedLogs.contains(file)) omittedLogs.add(file.getName());

        long capturedAtEpochMs = System.currentTimeMillis();
        long capturedAtElapsedRealtimeMs = SystemClock.elapsedRealtime();
        JSONArray included = new JSONArray();
        JSONObject collectionStatus = buildCollectionStatus(
                candidates, includedLogs, omittedLogs, history, runtimeLogsFlushed,
                capturedAtEpochMs, capturedAtElapsedRealtimeMs);
        try (ZipOutputStream zip = new ZipOutputStream(
                new BufferedOutputStream(destination))) {
            for (File file : includedLogs) {
                String entryName = "logs/" + file.getName();
                included.put(copyEntry(zip, entryName, file));
            }
            included.put(copyEntry(zip, "reports/" + HISTORY_FILE_NAME, history));
            included.put(copyJsonEntry(zip, "collection_status.json", collectionStatus));

            JSONObject manifest = new JSONObject();
            try {
                manifest.put("bundleSchemaVersion", 2);
                manifest.put("capturedAtEpochMs", capturedAtEpochMs);
                manifest.put("capturedAtElapsedRealtimeMs", capturedAtElapsedRealtimeMs);
                manifest.put("bootId", readBootId());
                manifest.put("appVersion", BuildInfo.BUILD_VERSION);
                // Keep legacy buildId semantics for old consumers; artifactBuildId is the unique identity.
                manifest.put("buildId", BuildInfo.BUILD_VERSION);
                manifest.put("buildVersion", BuildInfo.BUILD_VERSION);
                manifest.put("artifactBuildId", BuildInfo.BUILD_ID);
                manifest.put("buildSource", BuildInfo.BUILD_SOURCE);
                manifest.put("gitCommit", BuildInfo.GIT_COMMIT);
                manifest.put("buildTimeUtc", BuildInfo.BUILD_TIME_UTC);
                manifest.put("buildTimeUtc8", BuildInfo.BUILD_TIME_UTC8);
                manifest.put("buildVariant", BuildInfo.BUILD_VARIANT);
                manifest.put("buildRunId", BuildInfo.BUILD_RUN_ID);
                manifest.put("buildRunAttempt", BuildInfo.BUILD_RUN_ATTEMPT);
                manifest.put("buildDirty", BuildInfo.BUILD_DIRTY);
                manifest.put("deviceModel", Build.MODEL == null ? "unknown" : Build.MODEL);
                manifest.put("manufacturer", Build.MANUFACTURER == null ? "unknown" : Build.MANUFACTURER);
                manifest.put("androidApi", Build.VERSION.SDK_INT);
                manifest.put("includedEntryCount", included.length());
                manifest.put("entries", included);
                manifest.put("collectionStatusPath", "collection_status.json");
                manifest.put("omittedRuntimeLogs", collectionStatus.optJSONArray("omittedRuntimeLogs"));
                manifest.put("runtimeLogTruncated", !omittedLogs.isEmpty());
                manifest.put("runtimeLogFlushComplete", runtimeLogsFlushed);
                manifest.put("databasePolicy",
                        "Diagnostic history is exported as a committed SQLite API snapshot; raw DB/WAL files are intentionally excluded.");
                manifest.put("privacyNote",
                        "Runtime logs may contain device, peer, network-path, and message identifiers. Review before sharing. Chat/file payloads and business databases are not included by this exporter.");
            } catch (JSONException failure) {
                throw new IOException("Unable to encode diagnostic bundle manifest", failure);
            }
            zip.putNextEntry(new ZipEntry("manifest.json"));
            zip.write(manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
        }
    }

    private static JSONObject buildCollectionStatus(List<File> candidates,
            List<File> includedLogs, List<String> omittedLogs, File history,
            boolean runtimeLogsFlushed, long capturedAtEpochMs,
            long capturedAtElapsedRealtimeMs) throws IOException {
        JSONObject status = new JSONObject();
        JSONArray omitted = new JSONArray();
        long candidateBytes = 0L;
        long includedBytes = 0L;
        long oldestLogMtime = Long.MAX_VALUE;
        long newestLogMtime = 0L;
        for (File file : candidates) {
            candidateBytes += Math.max(0L, file.length());
            oldestLogMtime = Math.min(oldestLogMtime, file.lastModified());
            newestLogMtime = Math.max(newestLogMtime, file.lastModified());
        }
        for (File file : includedLogs) includedBytes += Math.max(0L, file.length());
        for (String name : omittedLogs) {
            File omittedFile = new File(history.getParentFile(), name);
            JSONObject item = new JSONObject();
            try {
                item.put("name", name);
                item.put("bytes", omittedFile.exists() ? omittedFile.length() : JSONObject.NULL);
                item.put("reason", includedLogs.size() >= MAX_INCLUDED_LOG_FILES
                        ? "file_count_limit_or_budget" : "byte_budget");
                omitted.put(item);
            } catch (JSONException failure) {
                throw new IOException("Unable to encode omitted log status", failure);
            }
        }
        int historyReportCount = 0;
        String historyReadStatus = "ok";
        try (InputStream input = new FileInputStream(history)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            JSONObject historyJson = new JSONObject(new String(
                    bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
            historyReportCount = historyJson.optInt("reportCount", 0);
        } catch (Exception failure) {
            historyReadStatus = "error:" + failure.getClass().getSimpleName();
        }
        try {
            status.put("schemaVersion", 1);
            status.put("capturedAtEpochMs", capturedAtEpochMs);
            status.put("capturedAtElapsedRealtimeMs", capturedAtElapsedRealtimeMs);
            status.put("sources", new JSONObject()
                    .put("runtime_logs", new JSONObject()
                            .put("status", candidates.isEmpty() ? "empty" : "ok")
                            .put("candidateFileCount", candidates.size())
                            .put("includedFileCount", includedLogs.size())
                            .put("candidateBytes", candidateBytes)
                            .put("includedBytes", includedBytes)
                            .put("oldestFileMtimeEpochMs",
                                    oldestLogMtime == Long.MAX_VALUE ? JSONObject.NULL : oldestLogMtime)
                            .put("newestFileMtimeEpochMs", newestLogMtime == 0L ? JSONObject.NULL : newestLogMtime)
                            .put("flushComplete", runtimeLogsFlushed)
                            .put("omitted", omitted))
                    .put("diagnostic_history", new JSONObject()
                            .put("status", historyReadStatus)
                            .put("snapshotPath", "reports/" + HISTORY_FILE_NAME)
                            .put("reportCount", historyReportCount)
                            .put("rawDatabaseIncluded", false)));
            JSONArray warnings = new JSONArray();
            if (!runtimeLogsFlushed) warnings.put("runtime_log_flush_timeout");
            if (!omittedLogs.isEmpty()) warnings.put("runtime_logs_omitted_by_export_budget");
            if ("unavailable".equals(readBootId())) warnings.put("boot_id_unavailable");
            status.put("warnings", warnings);
        } catch (JSONException failure) {
            throw new IOException("Unable to encode collection status", failure);
        }
        return status;
    }

    private static JSONObject copyJsonEntry(ZipOutputStream zip, String entryName,
            JSONObject content) throws IOException {
        byte[] bytes = content.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (Exception unavailable) {
            throw new IOException("SHA-256 unavailable", unavailable);
        }
        digest.update(bytes);
        zip.putNextEntry(new ZipEntry(entryName));
        zip.write(bytes);
        zip.closeEntry();
        JSONObject item = new JSONObject();
        try {
            item.put("path", entryName);
            item.put("bytes", bytes.length);
            item.put("sha256", toHex(digest.digest()));
        } catch (JSONException failure) {
            throw new IOException("Unable to encode collection status metadata", failure);
        }
        return item;
    }

    private static String readBootId() {
        File bootIdFile = new File("/proc/sys/kernel/random/boot_id");
        try (InputStream input = new FileInputStream(bootIdFile)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[128];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            String value = new String(bytes.toByteArray(),
                    java.nio.charset.StandardCharsets.UTF_8).trim();
            return value.isEmpty() ? "unavailable" : value;
        } catch (Exception unavailable) {
            return "unavailable";
        }
    }

    private static List<File> listRuntimeLogs(File directory) {
        File[] files = directory.listFiles((dir, name) ->
                CURRENT_LOG.equals(name)
                        || (name.startsWith(ARCHIVE_PREFIX) && name.endsWith(".txt")));
        if (files == null || files.length == 0) return Collections.emptyList();
        List<File> result = new ArrayList<>();
        Collections.addAll(result, files);
        result.sort(Comparator.comparingLong(File::lastModified)
                .thenComparing(File::getName));
        return result;
    }

    private static List<File> selectBoundedLogs(List<File> candidates) {
        List<File> newestFirst = new ArrayList<>(candidates);
        newestFirst.sort(Comparator.comparingLong(File::lastModified).reversed()
                .thenComparing(File::getName, Comparator.reverseOrder()));
        List<File> selected = new ArrayList<>();
        long bytes = 0L;
        for (File file : newestFirst) {
            long length = Math.max(0L, file.length());
            if (selected.size() >= MAX_INCLUDED_LOG_FILES
                    || length > MAX_INCLUDED_LOG_BYTES - bytes) continue;
            selected.add(file);
            bytes += length;
        }
        selected.sort(Comparator.comparingLong(File::lastModified)
                .thenComparing(File::getName));
        return selected;
    }

    private static JSONObject copyEntry(ZipOutputStream zip, String entryName, File file)
            throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (Exception unavailable) {
            throw new IOException("SHA-256 unavailable", unavailable);
        }
        long bytes = 0L;
        zip.putNextEntry(new ZipEntry(entryName));
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                zip.write(buffer, 0, count);
                digest.update(buffer, 0, count);
                bytes += count;
            }
        }
        zip.closeEntry();

        JSONObject item = new JSONObject();
        try {
            item.put("path", entryName);
            item.put("bytes", bytes);
            item.put("sha256", toHex(digest.digest()));
        } catch (JSONException failure) {
            throw new IOException("Unable to encode bundle entry metadata", failure);
        }
        return item;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) result.append(String.format(Locale.US, "%02x", value & 0xff));
        return result.toString();
    }
}
