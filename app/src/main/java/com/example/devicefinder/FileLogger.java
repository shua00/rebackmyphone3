/*
 * ============================================================
 *  FileLogger.java — bounded batch file writer + daily rotation
 *  TS: 20261223-ZL03-D
 *  Protocol: v2
 * ============================================================
 */
package com.example.devicefinder;

import android.content.Context;
import android.util.Log;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class FileLogger {
    private static final String TAG = "FileLogger";
    static final long MAX_FILE_SIZE = 5L * 1024L * 1024L;
    private static final int MAX_MEMORY_LOGS = 50;
    private static final int KEEP_DAYS = 7;
    private static final String LOG_FILE_NAME = "device_log.txt";
    private static final String LOG_FILE_PREFIX = "device_log_";

    private static final int MAX_BATCH_RECORDS = 64;
    private static final int MAX_BATCH_BYTES = 64 * 1024;
    static final int MAX_PENDING_RECORDS = 2048;
    static final int MAX_PENDING_BYTES = 1024 * 1024;
    private static final long BATCH_DELAY_MS = 100L;
    private static final long CLEANUP_INTERVAL_MS = 24L * 60L * 60L * 1000L;

    private static final SimpleDateFormat sdfTime =
            new SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault());
    private static final SimpleDateFormat sdfDate =
            new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    // One lock serializes event order across memory snapshot and persistent queue.
    private static final Object LOG_LOCK = new Object();
    private static final LinkedList<String> memoryLogs = new LinkedList<>();
    private static final ArrayDeque<PendingLog> pendingLogs = new ArrayDeque<>();
    private static int pendingBytes;
    private static long droppedPendingRecords;
    private static boolean drainScheduled;
    private static long lastCleanupAtMs;

    // One existing writer thread; a one-shot 100ms coalescing delay, not a polling loop.
    private static final ScheduledExecutorService fileExecutor =
            Executors.newSingleThreadScheduledExecutor();

    private static final class PendingLog {
        final String line;
        final int estimatedRetainedBytes;

        PendingLog(String line) {
            this.line = line;
            // String storage is UTF-16; include a conservative per-record object allowance.
            // Avoid UTF-8 encoding on the caller thread: encoding belongs to the writer.
            long estimate = 2L * (line == null ? 0 : line.length()) + 64L;
            this.estimatedRetainedBytes = (int) Math.min(Integer.MAX_VALUE, estimate);
        }
    }

    static final class BatchWriteStats {
        final int recordsWritten;
        final int openCount;
        final int flushCount;
        final int cleanupScanCount;
        final int archiveCount;
        final long bytesWritten;

        BatchWriteStats(int recordsWritten, int openCount, int flushCount,
                        int cleanupScanCount, int archiveCount, long bytesWritten) {
            this.recordsWritten = recordsWritten;
            this.openCount = openCount;
            this.flushCount = flushCount;
            this.cleanupScanCount = cleanupScanCount;
            this.archiveCount = archiveCount;
            this.bytesWritten = bytesWritten;
        }
    }

    /**
     * INFO/WARN/ERROR: memory snapshot + logcat immediately; file persistence is
     * coalesced on the existing single writer thread.
     */
    public static void log(Context context, String tag, String msg) {
        final String safeTag = sanitizeLogField(tag);
        final String safeMsg = sanitizeLogField(msg);
        final String line;
        final Context appCtx = context.getApplicationContext();
        boolean scheduleDrain = false;

        synchronized (LOG_LOCK) {
            String time;
            synchronized (sdfTime) {
                time = sdfTime.format(new Date());
            }
            line = time + " | " + safeTag + " | " + safeMsg;

            memoryLogs.add(line);
            if (memoryLogs.size() > MAX_MEMORY_LOGS) {
                memoryLogs.removeFirst();
            }

            enqueuePendingLogLocked(new PendingLog(line));

            if (!drainScheduled) {
                drainScheduled = true;
                scheduleDrain = true;
            }
        }

        Log.i("DF_" + safeTag, safeMsg);
        if (scheduleDrain) {
            try {
                fileExecutor.schedule(() -> drainPendingLogs(appCtx),
                        BATCH_DELAY_MS, TimeUnit.MILLISECONDS);
            } catch (RuntimeException e) {
                synchronized (LOG_LOCK) {
                    drainScheduled = false;
                }
                Log.e(TAG, "无法调度日志批量写入: " + e.getMessage());
            }
        }
    }

    /** DEBUG: logcat only; intentionally excluded from file and cloud reporting. */
    public static void logD(String tag, String msg) {
        Log.d("DF_" + sanitizeLogField(tag), sanitizeLogField(msg));
    }

    /**
     * Escape ISO control characters before data reaches memory, Logcat or persistent files.
     * CR/LF retain their established short escapes; other C0/C1 controls use \\uXXXX.
     */
    static String sanitizeLogField(String value) {
        if (value == null || value.isEmpty()) return value;
        StringBuilder safe = new StringBuilder(value.length());
        final char[] hex = "0123456789abcdef".toCharArray();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\r') {
                safe.append("\\r");
            } else if (c == '\n') {
                safe.append("\\n");
            } else if (Character.isISOControl(c)) {
                safe.append("\\u");
                safe.append(hex[(c >>> 12) & 0x0f]);
                safe.append(hex[(c >>> 8) & 0x0f]);
                safe.append(hex[(c >>> 4) & 0x0f]);
                safe.append(hex[c & 0x0f]);
            } else {
                safe.append(c);
            }
        }
        return safe.toString();
    }

    static String encodeLineRecord(String line) {
        String safe = sanitizeLogField(line == null ? "" : line);
        return safe + "\n";
    }

    private static void enqueuePendingLogLocked(PendingLog pending) {
        if (pending.estimatedRetainedBytes <= MAX_PENDING_BYTES) {
            while (!pendingLogs.isEmpty()
                    && (pendingLogs.size() >= MAX_PENDING_RECORDS
                    || pendingBytes + pending.estimatedRetainedBytes > MAX_PENDING_BYTES)) {
                PendingLog removed = pendingLogs.removeFirst();
                pendingBytes -= removed.estimatedRetainedBytes;
                droppedPendingRecords++;
            }
            pendingLogs.addLast(pending);
            pendingBytes += pending.estimatedRetainedBytes;
        } else {
            // Logcat and the in-memory snapshot still receive this record.
            droppedPendingRecords++;
        }
    }

    static void resetPendingQueueForTests() {
        synchronized (LOG_LOCK) {
            pendingLogs.clear();
            pendingBytes = 0;
            droppedPendingRecords = 0L;
        }
    }

    static void enqueuePendingForTests(String line) {
        synchronized (LOG_LOCK) {
            enqueuePendingLogLocked(new PendingLog(line));
        }
    }

    static int pendingLogCountForTests() {
        synchronized (LOG_LOCK) {
            return pendingLogs.size();
        }
    }

    static long droppedPendingRecordsForTests() {
        synchronized (LOG_LOCK) {
            return droppedPendingRecords;
        }
    }

    static boolean isDrainScheduledForTests() {
        synchronized (LOG_LOCK) {
            return drainScheduled;
        }
    }

    static void drainPendingLogsForTests(Context context) {
        drainPendingLogs(context);
    }

    private static void drainPendingLogs(Context context) {
        while (true) {
            List<String> batch = new ArrayList<>(MAX_BATCH_RECORDS);
            int batchBytes = 0;

            synchronized (LOG_LOCK) {
                if (droppedPendingRecords > 0) {
                    String marker = "FileLogger | pending file-log queue overflow; dropped="
                            + droppedPendingRecords;
                    batch.add(marker);
                    batchBytes += encodeLineRecord(marker).getBytes(StandardCharsets.UTF_8).length;
                    droppedPendingRecords = 0;
                }

                while (!pendingLogs.isEmpty() && batch.size() < MAX_BATCH_RECORDS) {
                    PendingLog next = pendingLogs.peekFirst();
                    if (!batch.isEmpty() && batchBytes + next.estimatedRetainedBytes > MAX_BATCH_BYTES) {
                        break;
                    }
                    pendingLogs.removeFirst();
                    pendingBytes -= next.estimatedRetainedBytes;
                    batch.add(next.line);
                    batchBytes += next.estimatedRetainedBytes;
                }

                if (batch.isEmpty()) {
                    drainScheduled = false;
                    return;
                }
            }

            // Do not replay a failed/partial append batch: it may already have reached disk.
            // writeBatchToFile reports I/O failures to Logcat; the bounded queue remains non-blocking.
            writeBatchToFile(context, batch, System.currentTimeMillis());
        }
    }

    /**
     * Writes one ordered batch with one append stream/flush in the normal case.
     * Package-private so Robolectric tests can verify filesystem semantics and I/O counts.
     */
    static BatchWriteStats writeBatchToFile(Context context, List<String> lines, long nowMs) {
        int openCount = 0;
        int flushCount = 0;
        int cleanupScanCount = 0;
        int archiveCount = 0;
        long bytesWritten = 0L;
        int recordsWritten = 0;
        BufferedOutputStream writer = null;

        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null || lines == null || lines.isEmpty()) {
                return new BatchWriteStats(0, 0, 0, 0, 0, 0L);
            }

            Date now = new Date(nowMs);
            String today;
            synchronized (sdfDate) {
                today = sdfDate.format(now);
            }
            File logFile = new File(dir, LOG_FILE_NAME);

            // Preserve the previous cross-process/day rollover behavior.
            if (logFile.exists() && logFile.length() > 0
                    && !today.equals(formatFileDate(logFile.lastModified()))) {
                if (!archiveCurrentLog(dir, logFile, now)) {
                    return new BatchWriteStats(0, 0, 0, 0, 0, 0L);
                }
                archiveCount++;
            }

            long currentLength = logFile.exists() ? logFile.length() : 0L;
            for (String line : lines) {
                byte[] encoded = encodeLineRecord(line).getBytes(StandardCharsets.UTF_8);

                // Rotate before a record would exceed the existing 5 MiB file budget.
                if (currentLength > 0L && currentLength + encoded.length > MAX_FILE_SIZE) {
                    if (writer != null) {
                        writer.flush();
                        flushCount++;
                        writer.close();
                        writer = null;
                    }
                    if (!archiveCurrentLog(dir, logFile, now)) {
                        break;
                    }
                    archiveCount++;
                    currentLength = 0L;
                }

                if (writer == null) {
                    writer = new BufferedOutputStream(new FileOutputStream(logFile, true));
                    openCount++;
                }
                writer.write(encoded);
                currentLength += encoded.length;
                bytesWritten += encoded.length;
                recordsWritten++;
            }

            if (writer != null) {
                writer.flush();
                flushCount++;
                writer.close();
                writer = null;
            }

            if (lastCleanupAtMs == 0L || nowMs - lastCleanupAtMs >= CLEANUP_INTERVAL_MS) {
                cleanOldLogs(dir);
                cleanupScanCount++;
                lastCleanupAtMs = nowMs;
            }
        } catch (Exception e) {
            Log.e(TAG, "写入日志批次失败: " + e.getMessage());
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Exception ignored) {
                    // Best-effort close after an I/O failure.
                }
            }
        }

        return new BatchWriteStats(recordsWritten, openCount, flushCount,
                cleanupScanCount, archiveCount, bytesWritten);
    }

    private static String formatFileDate(long timestamp) {
        synchronized (sdfDate) {
            return sdfDate.format(new Date(timestamp));
        }
    }

    /**
     * Archive failure preserves the source file and stops the current batch.
     */
    static boolean archiveCurrentLog(File dir, File current, Date now) {
        if (current == null || !current.exists() || current.length() == 0L) return true;
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HHmmss_SSS", Locale.US).format(now);
        File archived = new File(dir, LOG_FILE_PREFIX + stamp + ".txt");
        int suffix = 1;
        while (archived.exists()) {
            archived = new File(dir, LOG_FILE_PREFIX + stamp + "_" + suffix++ + ".txt");
        }
        if (!current.renameTo(archived)) {
            Log.e(TAG, "日志归档失败，保留原文件并暂停本批写入: " + current.getName());
            return false;
        }
        Log.i(TAG, "日志已归档: " + archived.getName() + " (" + archived.length() + " bytes)");
        return true;
    }

    private static void cleanOldLogs(File dir) {
        try {
            long now = System.currentTimeMillis();
            long maxAge = KEEP_DAYS * 24L * 60L * 60L * 1000L;
            File[] files = dir.listFiles((d, name) ->
                    name.startsWith(LOG_FILE_PREFIX) && name.endsWith(".txt"));
            if (files == null) return;
            for (File file : files) {
                if (now - file.lastModified() > maxAge) {
                    // Retention cleanup is best-effort; never delete the active file.
                    file.delete();
                }
            }
        } catch (Exception ignored) {
            Log.w(TAG, "历史日志清理失败");
        }
    }

    public static String getMemoryLogs() {
        synchronized (LOG_LOCK) {
            if (memoryLogs.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            for (String log : memoryLogs) sb.append(log).append("\n");
            return sb.toString();
        }
    }

    static void resetFileMaintenanceForTests() {
        synchronized (LOG_LOCK) {
            lastCleanupAtMs = 0L;
        }
    }
}
