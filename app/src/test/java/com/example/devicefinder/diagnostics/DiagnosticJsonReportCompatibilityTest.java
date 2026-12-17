package com.example.devicefinder.diagnostics;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class DiagnosticJsonReportCompatibilityTest {
    // Schema v1 report produced before build-identity metadata was introduced.
    private static final String LEGACY_REPORT =
            "{"
            + "\"schemaVersion\":1,"
            + "\"featureId\":\"lan_transfer\","
            + "\"runId\":\"legacy-run-001\","
            + "\"startedAtEpochMs\":1700000000000,"
            + "\"appVersion\":\"20261201-1200-V2520\","
            + "\"commit\":\"abc123\","
            + "\"deviceModel\":\"LegacyDevice\","
            + "\"androidApi\":30,"
            + "\"networkType\":\"wifi\","
            + "\"profile\":\"SECURE\","
            + "\"side\":\"sender\","
            + "\"expectedCaseCount\":1,"
            + "\"passCount\":1,"
            + "\"failCount\":0,"
            + "\"skippedCount\":0,"
            + "\"timeoutCount\":0,"
            + "\"cancelledCount\":0,"
            + "\"acceptancePassed\":true,"
            + "\"cases\":[{"
            + "\"caseId\":\"discovery\","
            + "\"status\":\"PASS\","
            + "\"durationMs\":12,"
            + "\"failureCode\":\"\","
            + "\"metrics\":{\"peerCount\":1}"
            + "}]"
            + "}";

    @Test public void legacyMetadataConstructorsRemainSourceCompatible() {
        DiagnosticRun.Metadata original = new DiagnosticRun.Metadata(
                "legacy-run", 1700000000000L, "old-version", "old-commit",
                "OldDevice", 30, "wifi", "SECURE", "sender");
        DiagnosticRun.Metadata featureAware = new DiagnosticRun.Metadata(
                "lan_transfer", "legacy-run-2", 1700000000000L, "old-version",
                "old-commit", "OldDevice", 30, "wifi", "SECURE", "sender");
        assertEquals("unknown", original.buildId);
        assertEquals("unknown", featureAware.buildId);
        assertEquals("none", original.buildRunId);
        assertEquals("unknown", featureAware.buildDirty);
    }

    @Test public void legacySchemaV1ReportLoadsWithUnknownBuildMetadata() throws Exception {
        DiagnosticRun report = DiagnosticJsonReport.fromJson(LEGACY_REPORT);

        assertEquals("legacy-run-001", report.metadata.runId);
        assertEquals("20261201-1200-V2520", report.metadata.appVersion);
        assertEquals("unknown", report.metadata.buildId);
        assertEquals("unknown", report.metadata.buildSource);
        assertEquals("unknown", report.metadata.buildTimeUtc);
        assertEquals("unknown", report.metadata.buildTimeUtc8);
        assertEquals("unknown", report.metadata.buildVariant);
        assertEquals("none", report.metadata.buildRunId);
        assertEquals("none", report.metadata.buildRunAttempt);
        assertEquals("unknown", report.metadata.buildDirty);
        assertTrue(report.isCompleteAndPassing());
    }

    @Test public void legacyReportStillRendersInMarkdownAndHtml() throws Exception {
        DiagnosticRun report = DiagnosticJsonReport.fromJson(LEGACY_REPORT);

        String markdown = DiagnosticReportRenderer.toMarkdown(report);
        String html = DiagnosticReportRenderer.toHtml(report);

        assertTrue(markdown.contains("Build ID: unknown"));
        assertTrue(markdown.contains("Build time (UTC+08:00): unknown"));
        assertTrue(html.contains("Build ID"));
        assertTrue(html.contains("unknown"));
        assertTrue(html.contains("LegacyDevice"));
    }
}
