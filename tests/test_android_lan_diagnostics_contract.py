import gzip
import pathlib
import unittest


class AndroidLanDiagnosticsContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root = pathlib.Path(__file__).resolve().parents[1]
        cls.service = (root / "app/src/main/java/com/example/devicefinder/TrackingService.java").read_text(
            encoding="utf-8"
        )
        cls.activity = (root / "app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticHistoryActivity.java").read_text(
            encoding="utf-8"
        )
        cls.bundle = (root / "app/src/main/java/com/example/devicefinder/diagnostics/DiagnosticBundleExporter.java").read_text(
            encoding="utf-8"
        )
        cls.logger = (root / "app/src/main/java/com/example/devicefinder/FileLogger.java").read_text(
            encoding="utf-8"
        )
        cls.server = (root / "server2.py").read_text(encoding="utf-8")

    def test_challenge_timeout_captures_elapsed_time_and_device_power_state(self):
        timeout_start = self.service.index("private void logPeerChallengeTimeout(")
        timeout_end = self.service.index("private String buildLanPowerDiagnosticSnapshot(", timeout_start)
        timeout = self.service[timeout_start:timeout_end]
        self.assertIn("elapsedMs=", timeout)
        self.assertIn("buildLanPowerDiagnosticSnapshot()", timeout)

        power_start = self.service.index("private String buildLanPowerDiagnosticSnapshot(")
        power_end = self.service.index("private void rememberTimedOutPeerChallenge(", power_start)
        power = self.service[power_start:power_end]
        for field in (
            "isInteractive()", "isDeviceIdleMode()", "isIgnoringBatteryOptimizations(",
            "wakeLock.isHeld()", "wifiLock.isHeld()", "multicastLock.isHeld()",
        ):
            self.assertIn(field, power)
        self.assertIn("Build.VERSION.SDK_INT >= Build.VERSION_CODES.M", power)

    def test_peer_ack_logs_latency_and_rejections_include_power_snapshot(self):
        ack_start = self.service.index('if ("peer.ack".equals(type))')
        ack_end = self.service.index('if ("chat.ack".equals(type))', ack_start)
        ack = self.service[ack_start:ack_end]
        self.assertIn('P2P peer.ack accepted challenge=', ack)
        self.assertIn("challengeElapsedMs", ack)
        self.assertIn("P2P peer.ack rejected reason=", self.service)
        rejected_start = self.service.index("private void logPeerChallengeAckRejectedOnce(")
        rejected_end = self.service.index("private void clearPendingPeerChallenge(", rejected_start)
        rejected = self.service[rejected_start:rejected_end]
        self.assertIn("elapsedMs=", rejected)
        self.assertIn("buildLanPowerDiagnosticSnapshot()", rejected)

    def test_late_peer_ack_after_challenge_window_is_reported_once(self):
        self.assertIn("recentlyExpiredPeerChallenges", self.service)
        self.assertIn("private void rememberTimedOutPeerChallenge(", self.service)
        self.assertIn("private void logLatePeerChallengeAckIfRecent(", self.service)
        self.assertIn("late_after_timeout", self.service)
        self.assertIn("if (lateByMs > 60_000L) return;", self.service)
        self.assertIn("recentlyExpiredPeerChallenges.remove(nonce)", self.service)
        self.assertIn("recentlyExpiredPeerChallenges.size() > 256", self.service)
        self.assertIn("now - entry.getValue() > 60_000L", self.service)

    def test_primary_and_secondary_discovery_distinguish_dispatch_from_delivery(self):
        for field in (
            "datagramAttempted=", "datagramDispatchReturned=",
            "datagramSendFailures=", "deliveryConfirmed=false",
        ):
            self.assertIn(field, self.service)
        self.assertIn("mode=secondary-broadcast", self.service)
        self.assertIn('mode=secondary-broadcast status=partial', self.service)
        self.assertIn("mode=message-discovery", self.service)

    def test_fragment_build_cost_is_attributed_to_each_production_call_site(self):
        self.assertIn("private java.util.List<byte[]> buildAuthenticatedLanChatFragmentPacketsWithDiagnostics(", self.service)
        wrapper_start = self.service.index(
            "private java.util.List<byte[]> buildAuthenticatedLanChatFragmentPacketsWithDiagnostics("
        )
        wrapper_end = self.service.index(
            "private java.util.List<byte[]> buildAuthenticatedLanChatFragmentPackets(",
            wrapper_start,
        )
        wrapper = self.service[wrapper_start:wrapper_end]
        for field in ("FRAGMENT_BUILD_COMPLETED", "FRAGMENT_BUILD_FAILED",
                      "reason=", "fragments=", "durationMs=", "bodyChars="):
            self.assertIn(field, wrapper)

        for reason in ("enqueue-validation", "broadcast-prebuild",
                       "target-prebuild", "ack-window-continuation"):
            self.assertIn('"' + reason + '"', self.service)

        # The raw builder is only called by the measured wrapper and appears once as its declaration.
        self.assertEqual(2, self.service.count("buildAuthenticatedLanChatFragmentPackets("))

    def test_existing_rescue_upload_command_carries_diagnostic_history_without_server_changes(self):
        upload_start = self.service.index("private void uploadLog(final String tempUrl, final boolean clearAfter)")
        upload_end = self.service.index("\n    }", upload_start)
        upload = self.service[upload_start:upload_end]
        self.assertIn("refreshDiagnosticHistorySnapshotForUpload();", upload)
        self.assertIn('"diagnostic_history_upload.json".equals(name)', upload)
        self.assertIn("application/gzip", upload)
        self.assertIn("DiagnosticBundleExporter", upload)
        self.assertIn('"writeZip", Context.class, OutputStream.class', upload)
        self.assertIn("diagnostic_bundle_upload_", upload)
        self.assertIn("new GZIPOutputStream(compressed)", upload)
        self.assertIn("32L * 1024L * 1024L", upload)
        self.assertIn("!BuildConfig.DIAGNOSTICS_ENABLED", upload)
        self.assertIn("if (runtimeLog && file.delete())", upload)
        self.assertIn("clearAfter && !BuildConfig.DIAGNOSTICS_ENABLED", upload)
        self.assertIn("FIND_ME_UPLOAD_LOG:", self.service)
        self.assertIn("uploadLog(tempUrl, clearAfter)", self.service)

        bridge_start = self.service.index("private void refreshDiagnosticHistorySnapshotForUpload()")
        bridge_end = self.service.index("private void uploadLog(", bridge_start)
        bridge = self.service[bridge_start:bridge_end]
        self.assertIn("BuildConfig.DIAGNOSTICS_ENABLED", bridge)
        self.assertIn("DiagnosticBundleExporter", bridge)
        self.assertIn("refreshUploadHistorySnapshot", bridge)

    def test_diagnostic_zip_remains_compatible_with_existing_gzip_upload_endpoint(self):
        route_start = self.server.index('elif "POST /api/upload_log" in header_text:')
        route_end = self.server.index("# ===== GET /api/logs =====", route_start)
        route = self.server[route_start:route_end]
        self.assertIn("gzip.decompress(body_part)", route)
        self.assertIn("except Exception: log_data = body_part", route)
        self.assertIn('open(filepath, "wb")', route)
        self.assertIn("HTTP_MAX_BODY_BYTES", self.server)

        # The Android request remains application/gzip; after the unchanged server
        # decompression, the stored payload is the original ZIP byte stream.
        zip_signature = bytes([0x50, 0x4b, 0x03, 0x04]) + b"diagnostic-bundle"
        self.assertEqual(zip_signature, gzip.decompress(gzip.compress(zip_signature)))

    def test_complete_bundle_uses_consistent_history_snapshot_and_excludes_raw_database_files(self):
        self.assertIn("DiagnosticRunHistoryStore.MAX_HISTORY", self.bundle)
        self.assertIn('"reports/" + HISTORY_FILE_NAME', self.bundle)
        self.assertIn('"logs/" + file.getName()', self.bundle)
        self.assertIn("manifest.json", self.bundle)
        self.assertIn("sha256", self.bundle)
        self.assertIn("raw DB/WAL files are intentionally excluded", self.bundle)
        self.assertIn("MAX_INCLUDED_LOG_BYTES", self.bundle)
        self.assertIn("MAX_INCLUDED_LOG_FILES", self.bundle)
        self.assertIn("MAX_UPLOAD_HISTORY_REPORTS = 10", self.bundle)
        self.assertIn("UPLOAD_HISTORY_FILE_NAME", self.bundle)
        self.assertIn("runtimeLogFlushComplete", self.bundle)
        self.assertIn("FileLogger.flushPendingWrites(5000L)", self.bundle)

    def test_diagnostic_ui_exposes_complete_export_and_existing_upload_channel(self):
        self.assertIn("导出完整诊断包", self.activity)
        self.assertIn("上传诊断资料（复用现有日志通道）", self.activity)
        self.assertIn('intent.setAction("ACTION_UPLOAD_LOG")', self.activity)
        self.assertIn("DiagnosticBundleExporter.writeZip", self.activity)
        self.assertIn("REQUEST_SAVE_BUNDLE", self.activity)

    def test_file_logger_flush_barrier_is_bounded_and_only_used_at_export_boundaries(self):
        self.assertIn("public static boolean flushPendingWrites(long timeoutMs)", self.logger)
        self.assertIn("CountDownLatch barrier", self.logger)
        self.assertIn("barrier.await(timeoutMs, TimeUnit.MILLISECONDS)", self.logger)
        self.assertIn("FileLogger.flushPendingWrites(5000L)", self.service)
        self.assertIn("FileLogger.flushPendingWrites(5000L)", self.bundle)

    def test_observability_does_not_change_discovery_or_retry_tuning(self):
        policy = (
            pathlib.Path(__file__).resolve().parents[1]
            / "app/src/main/java/com/example/devicefinder/LanChatRetryPolicy.java"
        ).read_text(encoding="utf-8")
        for constant in (
            "PEER_CHALLENGE_TIMEOUT_MS = 2_500L",
            "PEER_ROUTE_REFRESH_MS = 30_000L",
            "MAX_AUTOMATIC_RETRY_ATTEMPTS = 8",
        ):
            self.assertIn(constant, policy)


if __name__ == "__main__":
    unittest.main()
