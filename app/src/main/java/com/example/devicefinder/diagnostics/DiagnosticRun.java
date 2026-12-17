package com.example.devicefinder.diagnostics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.example.devicefinder.BuildInfo;

/** Immutable, feature-independent result model for reusable diagnostic runs. */
public final class DiagnosticRun {
    public static final int SCHEMA_VERSION = 1;
    public enum Status { PASS, FAIL, SKIPPED, TIMEOUT, CANCELLED }

    public static final class Metadata {
        public final String runId;
        public final long startedAtEpochMs;
        public final String featureId, appVersion, commit, deviceModel, networkType, profile, side;
        public final String buildId, buildSource, buildTimeUtc, buildTimeUtc8;
        public final String buildVariant, buildRunId, buildRunAttempt, buildDirty;
        public final int androidApi;
        public Metadata(String runId, long startedAtEpochMs, String appVersion, String commit,
                String deviceModel, int androidApi, String networkType, String profile, String side) {
            this("lan_transfer", runId, startedAtEpochMs, appVersion, commit, deviceModel,
                    androidApi, networkType, profile, side,
                    "unknown", "unknown", "unknown", "unknown",
                    "unknown", "none", "none", "unknown");
        }
        public Metadata(String featureId, String runId, long startedAtEpochMs, String appVersion,
                String commit, String deviceModel, int androidApi, String networkType,
                String profile, String side) {
            this(featureId, runId, startedAtEpochMs, appVersion, commit, deviceModel,
                    androidApi, networkType, profile, side,
                    "unknown", "unknown", "unknown", "unknown",
                    "unknown", "none", "none", "unknown");
        }
        public Metadata(String featureId, String runId, long startedAtEpochMs, String appVersion,
                String commit, String deviceModel, int androidApi, String networkType,
                String profile, String side, String buildId, String buildSource,
                String buildTimeUtc, String buildTimeUtc8, String buildVariant,
                String buildRunId, String buildRunAttempt, String buildDirty) {
            this.featureId = bounded(featureId, 64, "featureId");
            this.runId = bounded(runId, 64, "runId");
            this.startedAtEpochMs = startedAtEpochMs;
            this.appVersion = bounded(appVersion, 80, "appVersion");
            this.commit = bounded(commit, 64, "commit");
            this.deviceModel = bounded(deviceModel, 100, "deviceModel");
            this.androidApi = androidApi;
            this.networkType = bounded(networkType, 24, "networkType");
            this.profile = bounded(profile, 32, "profile");
            this.side = bounded(side, 16, "side");
            this.buildId = bounded(buildId, 256, "buildId");
            this.buildSource = bounded(buildSource, 32, "buildSource");
            this.buildTimeUtc = bounded(buildTimeUtc, 40, "buildTimeUtc");
            this.buildTimeUtc8 = bounded(buildTimeUtc8, 40, "buildTimeUtc8");
            this.buildVariant = bounded(buildVariant, 24, "buildVariant");
            this.buildRunId = bounded(buildRunId, 40, "buildRunId");
            this.buildRunAttempt = bounded(buildRunAttempt, 16, "buildRunAttempt");
            this.buildDirty = bounded(buildDirty, 16, "buildDirty");
            if (startedAtEpochMs <= 0 || androidApi < 1)
                throw new IllegalArgumentException("Invalid diagnostic metadata");
        }
        public static Metadata create(long startedAtEpochMs, String appVersion, String commit,
                String deviceModel, int androidApi, String networkType, String profile, String side) {
            return createForFeature("lan_transfer", startedAtEpochMs, appVersion, commit,
                    deviceModel, androidApi, networkType, profile, side);
        }
        public static Metadata createForFeature(String featureId, long startedAtEpochMs,
                String appVersion, String commit, String deviceModel, int androidApi,
                String networkType, String profile, String side) {
            return new Metadata(featureId, UUID.randomUUID().toString(), startedAtEpochMs,
                    appVersion, commit, deviceModel, androidApi, networkType, profile, side);
        }

        /** Captures the exact build identity when a diagnostic run begins. */
        public static Metadata createForCurrentBuild(String featureId, long startedAtEpochMs,
                String deviceModel, int androidApi, String networkType, String profile, String side) {
            return new Metadata(featureId, UUID.randomUUID().toString(), startedAtEpochMs,
                    BuildInfo.BUILD_VERSION, BuildInfo.GIT_COMMIT, deviceModel, androidApi,
                    networkType, profile, side, BuildInfo.BUILD_ID, BuildInfo.BUILD_SOURCE,
                    BuildInfo.BUILD_TIME_UTC, BuildInfo.BUILD_TIME_UTC8,
                    BuildInfo.BUILD_VARIANT, BuildInfo.BUILD_RUN_ID,
                    BuildInfo.BUILD_RUN_ATTEMPT, BuildInfo.BUILD_DIRTY);
        }
    }

    public static final class CaseResult {
        public final String caseId, failureCode;
        public final Status status;
        public final long durationMs;
        public final Map<String, Long> metrics;
        public CaseResult(String caseId, Status status, long durationMs, String failureCode,
                Map<String, Long> metrics) {
            this.caseId = bounded(caseId, 80, "caseId");
            if (status == null || durationMs < 0)
                throw new IllegalArgumentException("Invalid diagnostic case result");
            this.status = status;
            this.durationMs = durationMs;
            this.failureCode = failureCode == null || failureCode.isEmpty()
                    ? "" : bounded(failureCode, 80, "failureCode");
            if (status == Status.PASS && !this.failureCode.isEmpty())
                throw new IllegalArgumentException("Passing case cannot have a failure code");
            if ((status == Status.FAIL || status == Status.TIMEOUT || status == Status.CANCELLED)
                    && this.failureCode.isEmpty())
                throw new IllegalArgumentException("Unsuccessful case requires a stable failure code");
            LinkedHashMap<String, Long> copy = new LinkedHashMap<>();
            if (metrics != null) {
                if (metrics.size() > 32) throw new IllegalArgumentException("Too many diagnostic metrics");
                for (Map.Entry<String, Long> entry : metrics.entrySet()) {
                    String key = bounded(entry.getKey(), 48, "metric key");
                    if (entry.getValue() == null || entry.getValue() < 0)
                        throw new IllegalArgumentException("Diagnostic metrics must be non-negative integers");
                    copy.put(key, entry.getValue());
                }
            }
            this.metrics = Collections.unmodifiableMap(copy);
        }
    }

    public final Metadata metadata;
    public final List<CaseResult> cases;
    public final int expectedCaseCount;
    public DiagnosticRun(Metadata metadata, List<CaseResult> cases, int expectedCaseCount) {
        if (metadata == null || cases == null || cases.size() > 128
                || expectedCaseCount < 1 || expectedCaseCount > 128 || cases.size() > expectedCaseCount)
            throw new IllegalArgumentException("Invalid diagnostic run");
        this.metadata = metadata;
        this.expectedCaseCount = expectedCaseCount;
        ArrayList<CaseResult> copy = new ArrayList<>(cases.size());
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        for (CaseResult result : cases) {
            if (result == null || !ids.add(result.caseId))
                throw new IllegalArgumentException("Null or duplicate diagnostic case");
            copy.add(result);
        }
        this.cases = Collections.unmodifiableList(copy);
    }
    public int count(Status status) {
        int count = 0;
        for (CaseResult result : cases) if (result.status == status) count++;
        return count;
    }
    public boolean isCompleteAndPassing() {
        return cases.size() == expectedCaseCount && count(Status.FAIL) == 0
                && count(Status.SKIPPED) == 0 && count(Status.TIMEOUT) == 0
                && count(Status.CANCELLED) == 0 && expectedCaseCount > 0;
    }
    private static String bounded(String value, int max, String field) {
        if (value == null || value.trim().isEmpty() || value.length() > max)
            throw new IllegalArgumentException("Invalid " + field);
        return value.trim();
    }
}
