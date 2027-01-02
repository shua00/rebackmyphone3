package com.example.devicefinder;

import org.json.JSONObject;

/** Validates the HTTP receipt before a requested local-log cleanup is allowed. */
final class LogUploadReceipt {
    private LogUploadReceipt() {}

    static boolean isValid(String responseBody, String expectedRequestId, String expectedDeviceId) {
        if (responseBody == null || responseBody.trim().isEmpty()) return false;
        try {
            JSONObject receipt = new JSONObject(responseBody);
            if (!"ok".equals(receipt.optString("status", ""))) return false;
            if (expectedRequestId != null && !expectedRequestId.isEmpty()) {
                return expectedRequestId.equals(receipt.optString("request_id", ""))
                        && expectedDeviceId != null
                        && expectedDeviceId.equals(receipt.optString("device_id", ""));
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean shouldClearAfter(boolean clearAfter, String responseBody,
                                    String expectedRequestId, String expectedDeviceId) {
        return clearAfter && isValid(responseBody, expectedRequestId, expectedDeviceId);
    }
}
