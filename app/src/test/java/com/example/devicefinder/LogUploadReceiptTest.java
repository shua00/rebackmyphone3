package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LogUploadReceiptTest {
    private static final String REQUEST_ID = "123e4567-e89b-12d3-a456-426614174000";
    private static final String DEVICE_ID = "android-test-device";

    @Test public void matchingCorrelatedReceiptIsAccepted() {
        String body = "{\"status\":\"ok\",\"request_id\":\"" + REQUEST_ID
                + "\",\"device_id\":\"" + DEVICE_ID + "\"}";
        assertTrue(LogUploadReceipt.isValid(body, REQUEST_ID, DEVICE_ID));
        assertTrue(LogUploadReceipt.shouldClearAfter(true, body, REQUEST_ID, DEVICE_ID));
    }

    @Test public void mismatchedRequestIdOrDeviceIdIsRejected() {
        String wrongRequest = "{\"status\":\"ok\",\"request_id\":\"other\",\"device_id\":\""
                + DEVICE_ID + "\"}";
        String wrongDevice = "{\"status\":\"ok\",\"request_id\":\"" + REQUEST_ID
                + "\",\"device_id\":\"other\"}";
        assertFalse(LogUploadReceipt.isValid(wrongRequest, REQUEST_ID, DEVICE_ID));
        assertFalse(LogUploadReceipt.isValid(wrongDevice, REQUEST_ID, DEVICE_ID));
        assertFalse(LogUploadReceipt.shouldClearAfter(true, wrongRequest, REQUEST_ID, DEVICE_ID));
    }

    @Test public void emptyHtmlMalformedAndNonOkBodiesAreRejected() {
        assertFalse(LogUploadReceipt.isValid("", REQUEST_ID, DEVICE_ID));
        assertFalse(LogUploadReceipt.isValid("<html>proxy error</html>", REQUEST_ID, DEVICE_ID));
        assertFalse(LogUploadReceipt.isValid("{broken", REQUEST_ID, DEVICE_ID));
        assertFalse(LogUploadReceipt.isValid("{\"status\":\"conflict\"}", REQUEST_ID, DEVICE_ID));
    }

    @Test public void legacyUncorrelatedStatusOkRemainsCompatible() {
        assertTrue(LogUploadReceipt.isValid("{\"status\":\"ok\"}", null, DEVICE_ID));
        assertTrue(LogUploadReceipt.shouldClearAfter(true, "{\"status\":\"ok\"}", null, DEVICE_ID));
    }

    @Test public void clearAfterFalseNeverDeletesEvenWithValidReceipt() {
        String body = "{\"status\":\"ok\"}";
        assertTrue(LogUploadReceipt.isValid(body, null, DEVICE_ID));
        assertFalse(LogUploadReceipt.shouldClearAfter(false, body, null, DEVICE_ID));
    }
}
