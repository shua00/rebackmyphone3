package com.example.devicefinder;

import org.json.JSONObject;

/** Strict business-level receipt checks for report/report_batch responses. */
final class ReportResponseContract {
    private ReportResponseContract() {}

    static JSONObject parseAcceptedResponse(String body) {
        if (body == null || body.trim().isEmpty()) return null;
        try {
            JSONObject response = new JSONObject(body);
            return "success".equals(response.optString("status", "")) ? response : null;
        } catch (Exception invalidJson) {
            return null;
        }
    }

    /**
     * Returns -1 unless the server explicitly confirms a valid accepted prefix.
     * Zero is a valid explicit answer and must remain distinguishable from an absent receipt.
     */
    static int acceptedPrefixCount(JSONObject response, int batchSize) {
        if (response == null || batchSize < 0
                || !"success".equals(response.optString("status", ""))
                || !Boolean.TRUE.equals(response.opt("accepted_is_prefix"))) {
            return -1;
        }
        int accepted = nonNegativeInteger(response, "accepted");
        return accepted >= 0 && accepted <= batchSize ? accepted : -1;
    }

    /** Returns -1 for absent, coercible-string, fractional, negative, or out-of-range values. */
    static int nonNegativeInteger(JSONObject object, String key) {
        if (object == null || key == null) return -1;
        Object value = object.opt(key);
        if (!(value instanceof Number)) return -1;
        double numeric = ((Number) value).doubleValue();
        if (Double.isNaN(numeric) || Double.isInfinite(numeric)
                || numeric < 0d || numeric > Integer.MAX_VALUE
                || numeric != Math.rint(numeric)) {
            return -1;
        }
        return (int) numeric;
    }
}
