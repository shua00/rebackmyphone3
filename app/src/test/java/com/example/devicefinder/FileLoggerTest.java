package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Date;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FileLoggerTest {
    private Context context;
    private File logDir;

    @Before public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        logDir = context.getExternalFilesDir(null);
        assertNotNull(logDir);
        long writerIdleDeadline = System.currentTimeMillis() + 5000L;
        while (FileLogger.isDrainScheduledForTests()
                && System.currentTimeMillis() < writerIdleDeadline) {
            Thread.sleep(10L);
        }
        assertFalse("previous asynchronous writer task must finish before filesystem cleanup",
                FileLogger.isDrainScheduledForTests());
        FileLogger.resetPendingQueueForTests();
        FileLogger.resetFileMaintenanceForTests();

        // Clear only after the prior writer is idle; otherwise it could recreate a deleted file.
        File[] existing = logDir.listFiles();
        if (existing != null) {
            for (File file : existing) {
                if (file.getName().equals("device_log.txt")
                        || (file.getName().startsWith("device_log_")
                        && file.getName().endsWith(".txt"))) {
                    file.delete();
                }
            }
        }
    }

    @Test public void fileLogRecordsUseRealLineBreaksAndEscapeEmbeddedEventBreaks() {
        String first = FileLogger.encodeLineRecord("first event");
        String second = FileLogger.encodeLineRecord("second\ncontinued");
        String combined = first + second;

        assertEquals("first event\n", first);
        assertEquals("second\\ncontinued\n", second);
        assertEquals(2, combined.split("\n", -1).length - 1);
        assertTrue(combined.endsWith("\n"));
    }

    @Test public void allIsoControlCharactersAreEscapedForLogSinks() {
        String raw = "tab" + '\t' + " nul" + ((char) 0) + " esc"
                + ((char) 0x1b) + " del" + ((char) 0x7f) + " c1" + ((char) 0x85);
        String safe = FileLogger.sanitizeLogField(raw);
        assertEquals("tab\\u0009 nul\\u0000 esc\\u001b del\\u007f c1\\u0085", safe);
        assertFalse(safe.contains("\t"));
        assertFalse(safe.contains(String.valueOf((char) 0x1b)));
        assertEquals("tag\\nmessage\\u0000\\n",
                FileLogger.encodeLineRecord("tag\nmessage" + ((char) 0)));
    }

    @Test public void logSanitizesBeforeMemorySnapshotAndPersistentQueue() throws Exception {
        String marker = "r6-log-sink-" + System.nanoTime();
        FileLogger.log(context, "R6" + ((char) 0x1b) + "TAG",
                marker + "-line1\nline2\tend" + ((char) 0));
        String snapshot = FileLogger.getMemoryLogs();
        assertTrue(snapshot.contains("R6\\u001bTAG"));
        assertTrue(snapshot.contains(marker + "-line1\\nline2\\u0009end\\u0000"));
        assertFalse(snapshot.contains(marker + "-line1\nline2\tend"));
        File current = new File(logDir, "device_log.txt");
        long deadline = System.currentTimeMillis() + 5000L;
        String content = "";
        while (System.currentTimeMillis() < deadline) {
            if (current.exists()) {
                content = new String(Files.readAllBytes(current.toPath()), StandardCharsets.UTF_8);
                if (content.contains(marker)) break;
            }
            Thread.sleep(20L);
        }
        assertTrue(content.contains(marker + "-line1\\nline2\\u0009end\\u0000"));
    }

    @Test public void batchUsesOneOpenAndOneFlushForMultipleRecordsAndPreservesOrder() throws Exception {
        long now = System.currentTimeMillis();
        List<String> lines = Arrays.asList("first", "second", "third");

        FileLogger.BatchWriteStats stats = FileLogger.writeBatchToFile(context, lines, now);
        File current = new File(logDir, "device_log.txt");
        String content = new String(Files.readAllBytes(current.toPath()), StandardCharsets.UTF_8);

        assertEquals(3, stats.recordsWritten);
        assertEquals(1, stats.openCount);
        assertEquals(1, stats.flushCount);
        assertEquals(1, stats.cleanupScanCount);
        assertEquals("first\nsecond\nthird\n", content);
    }

    @Test public void cleanupRunsOncePerTwentyFourHoursRatherThanForEveryBatch() throws Exception {
        long now = System.currentTimeMillis();
        FileLogger.writeBatchToFile(context, Arrays.asList("first"), now);

        File agedBeforeFirstCleanup = new File(logDir, "device_log_aged-first.txt");
        assertTrue(agedBeforeFirstCleanup.createNewFile());
        agedBeforeFirstCleanup.setLastModified(now - 9L * 24L * 60L * 60L * 1000L);

        FileLogger.BatchWriteStats withinWindow =
                FileLogger.writeBatchToFile(context, Arrays.asList("second"), now + 1000L);
        assertEquals(0, withinWindow.cleanupScanCount);
        assertTrue("cleanup must be throttled inside the 24h window", agedBeforeFirstCleanup.exists());

        FileLogger.BatchWriteStats afterWindow = FileLogger.writeBatchToFile(
                context, Arrays.asList("third"), now + 24L * 60L * 60L * 1000L + 1L);
        assertEquals(1, afterWindow.cleanupScanCount);
        assertFalse("expired archive should be removed at the next scheduled cleanup",
                agedBeforeFirstCleanup.exists());
    }

    @Test public void firstBatchCleansExpiredArchivesAndKeepsRecentArchives() throws Exception {
        long now = System.currentTimeMillis();
        File expired = new File(logDir, "device_log_expired.txt");
        File recent = new File(logDir, "device_log_recent.txt");
        assertTrue(expired.createNewFile());
        assertTrue(recent.createNewFile());
        expired.setLastModified(now - 8L * 24L * 60L * 60L * 1000L);
        recent.setLastModified(now - 2L * 24L * 60L * 60L * 1000L);

        FileLogger.writeBatchToFile(context, Arrays.asList("record"), now);

        assertFalse(expired.exists());
        assertTrue(recent.exists());
    }

    @Test public void dayRolloverArchivesExistingFileBeforeWritingNewDay() throws Exception {
        long now = System.currentTimeMillis();
        File current = new File(logDir, "device_log.txt");
        try (FileOutputStream output = new FileOutputStream(current)) {
            output.write("previous-day\n".getBytes(StandardCharsets.UTF_8));
        }
        current.setLastModified(now - 2L * 24L * 60L * 60L * 1000L);

        FileLogger.BatchWriteStats stats =
                FileLogger.writeBatchToFile(context, Arrays.asList("new-day"), now);

        assertEquals(1, stats.archiveCount);
        assertFalse("new current file must be created", current.length() == 0L);
        assertTrue(new String(Files.readAllBytes(current.toPath()), StandardCharsets.UTF_8)
                .contains("new-day\n"));
        File[] archives = logDir.listFiles((dir, name) ->
                name.startsWith("device_log_") && name.endsWith(".txt"));
        assertNotNull(archives);
        assertTrue(Arrays.stream(archives).anyMatch(file -> file.length() > 0L));
    }

    @Test public void sizeLimitArchivesBeforeAppendingRecordThatWouldExceedFiveMiB() throws Exception {
        long now = System.currentTimeMillis();
        File current = new File(logDir, "device_log.txt");
        byte[] almostFull = new byte[(int) FileLogger.MAX_FILE_SIZE - 1];
        Arrays.fill(almostFull, (byte) 'x');
        try (FileOutputStream output = new FileOutputStream(current)) {
            output.write(almostFull);
        }

        FileLogger.BatchWriteStats stats =
                FileLogger.writeBatchToFile(context, Arrays.asList("y"), now);

        assertEquals(1, stats.archiveCount);
        assertEquals(2L, current.length());
        assertEquals(1, stats.openCount);
        assertEquals(1, stats.flushCount);
    }

    @Test public void asynchronousLogApiDrainsQueuedRecordsInInsertionOrder() throws Exception {
        String marker = "file-logger-queue-" + System.nanoTime();
        FileLogger.log(context, "BATCH_QUEUE_TEST", marker + "-one");
        FileLogger.log(context, "BATCH_QUEUE_TEST", marker + "-two");
        FileLogger.log(context, "BATCH_QUEUE_TEST", marker + "-three");

        File current = new File(logDir, "device_log.txt");
        long deadline = System.currentTimeMillis() + 5000L;
        String content = "";
        while (System.currentTimeMillis() < deadline) {
            if (current.exists()) {
                content = new String(Files.readAllBytes(current.toPath()), StandardCharsets.UTF_8);
                if (content.contains(marker + "-three")) break;
            }
            Thread.sleep(20L);
        }

        int first = content.indexOf(marker + "-one");
        int second = content.indexOf(marker + "-two");
        int third = content.indexOf(marker + "-three");
        assertTrue("queued records should reach persistent storage", first >= 0);
        assertTrue("second record should be persisted", second > first);
        assertTrue("third record should be persisted", third > second);
    }

    @Test public void boundedPendingQueueDropsOldestWithVisibleOverflowMarker() throws Exception {
        FileLogger.resetPendingQueueForTests();
        for (int i = 0; i < FileLogger.MAX_PENDING_RECORDS; i++) {
            FileLogger.enqueuePendingForTests("queue-record-" + i);
        }
        FileLogger.enqueuePendingForTests("queue-record-last");

        assertEquals(FileLogger.MAX_PENDING_RECORDS, FileLogger.pendingLogCountForTests());
        assertEquals(1L, FileLogger.droppedPendingRecordsForTests());

        FileLogger.drainPendingLogsForTests(context);
        String content = new String(Files.readAllBytes(
                new File(logDir, "device_log.txt").toPath()), StandardCharsets.UTF_8);
        assertTrue(content.contains("pending file-log queue overflow; dropped=1"));
        assertFalse(content.contains("queue-record-0"));
        assertTrue(content.contains("queue-record-1"));
        assertTrue(content.contains("queue-record-last"));
        assertEquals(0, FileLogger.pendingLogCountForTests());
    }

    @Test public void pendingQueueAlsoEnforcesEstimatedRetainedMemoryLimit() throws Exception {
        FileLogger.resetPendingQueueForTests();
        String payload = new String(new char[3000]).replace('\0', 'x');
        for (int i = 0; i < 500; i++) {
            FileLogger.enqueuePendingForTests("memory-record-" + i + "-" + payload);
        }

        assertTrue(FileLogger.pendingLogCountForTests() < 500);
        assertTrue(FileLogger.droppedPendingRecordsForTests() > 0L);
        FileLogger.drainPendingLogsForTests(context);
        String content = new String(Files.readAllBytes(
                new File(logDir, "device_log.txt").toPath()), StandardCharsets.UTF_8);
        assertTrue(content.contains("pending file-log queue overflow; dropped="));
        assertEquals(0, FileLogger.pendingLogCountForTests());
    }

    @Test public void archiveRenameFailurePreservesOriginalLogFile() {
        File source = new File(logDir, "unmovable-device-log.txt") {
            @Override public boolean exists() { return true; }
            @Override public long length() { return 10L; }
            @Override public boolean renameTo(File destination) { return false; }
        };

        assertFalse(FileLogger.archiveCurrentLog(logDir, source, new Date()));
        assertTrue(source.exists());
    }

    @Test public void peerChallengeStageFailureIsIncludedInPersistentLoggerSnapshot() throws Exception {
        TrackingService service = Robolectric.buildService(TrackingService.class).create().get();
        String challengeId = "file-log-test-" + System.nanoTime();
        java.lang.reflect.Method logFailure = TrackingService.class.getDeclaredMethod(
                "logPeerChallengeStageFailure", String.class, String.class, String.class,
                String.class, String.class, long.class);
        logFailure.setAccessible(true);

        logFailure.invoke(service, challengeId, "registry", "peer-test",
                "test_failure", "path-test", 42L);

        assertTrue(FileLogger.getMemoryLogs().contains(
                "P2P peer.challenge stage_failed challenge=" + challengeId));
    }
}
