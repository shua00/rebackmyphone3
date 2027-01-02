package com.example.devicefinder;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReportResponseContractTest {
    @Test public void acceptsOnlyObjectWithExactSuccessStatus() {
        assertNotNull(ReportResponseContract.parseAcceptedResponse("{\"status\":\"success\"}"));
        assertNull(ReportResponseContract.parseAcceptedResponse(null));
        assertNull(ReportResponseContract.parseAcceptedResponse(""));
        assertNull(ReportResponseContract.parseAcceptedResponse("<html>ok</html>"));
        assertNull(ReportResponseContract.parseAcceptedResponse("{"));
        assertNull(ReportResponseContract.parseAcceptedResponse("[]"));
        assertNull(ReportResponseContract.parseAcceptedResponse("{}"));
        assertNull(ReportResponseContract.parseAcceptedResponse("{\"status\":\"ok\"}"));
        assertNull(ReportResponseContract.parseAcceptedResponse("{\"status\":\"error\"}"));
    }

    @Test public void acceptsExplicitZeroPartialAndFullBatchPrefixes() throws Exception {
        assertEquals(0, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":0}"), 3));
        assertEquals(2, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":2}"), 3));
        assertEquals(3, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":3}"), 3));
    }

    @Test public void rejectsAmbiguousOrInvalidBatchPrefixReceipts() throws Exception {
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"error\",\"accepted_is_prefix\":true,\"accepted\":1}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted\":1}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":\"true\",\"accepted\":1}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":\"1\"}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":-1}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":1.5}"), 3));
        assertEquals(-1, ReportResponseContract.acceptedPrefixCount(
                new JSONObject("{\"status\":\"success\",\"accepted_is_prefix\":true,\"accepted\":4}"), 3));
    }

    @Test public void feedbackAcceptedMustBeAnExactNonNegativeJsonInteger() throws Exception {
        assertEquals(2, ReportResponseContract.nonNegativeInteger(
                new JSONObject("{\"feedback_accepted\":2}"), "feedback_accepted"));
        assertEquals(-1, ReportResponseContract.nonNegativeInteger(
                new JSONObject("{\"feedback_accepted\":\"2\"}"), "feedback_accepted"));
        assertEquals(-1, ReportResponseContract.nonNegativeInteger(
                new JSONObject("{\"feedback_accepted\":-1}"), "feedback_accepted"));
        assertEquals(-1, ReportResponseContract.nonNegativeInteger(
                new JSONObject("{\"feedback_accepted\":1.2}"), "feedback_accepted"));
        assertEquals(-1, ReportResponseContract.nonNegativeInteger(new JSONObject("{}"), "feedback_accepted"));
    }
}
