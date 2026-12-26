package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class LanChatRetryPolicyTest {
    @Test public void targetBuildAdmissionMirrorsTransactionalRetryRules() {
        assertEquals(true, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 0, "", 0L, "192.168.1.8:8888", 100_000L));
        assertEquals(false, LanChatRetryPolicy.isTargetBuildEligible(
                "acked", 0, "", 0L, "192.168.1.8:8888", 100_000L));
        assertEquals(false, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                "", 0L, "192.168.1.8:8888", 100_000L));
        assertEquals(false, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 1, "192.168.1.8:8888", 99_900L,
                "192.168.1.8:8888", 100_149L));
        assertEquals(true, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 1, "192.168.1.8:8888", 99_900L,
                "192.168.1.8:8888", 100_150L));
        // A changed verified endpoint is immediately eligible, as in markAttempt().
        assertEquals(true, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 5, "192.168.1.8:8888", 99_999L,
                "192.168.1.9:8888", 100_000L));
        assertEquals(false, LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 1, "192.168.1.8:8888", 1L, "", 100_000L));
    }

    @Test public void mixedTargetsOnlyBuildWhenRouteAndRetryAdmissionBothPass() {
        // Model one routable/due peer plus four peers excluded by route, ACK, backoff or budget.
        int buildCount = 0;
        if (LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 0, "", 0L, "192.168.1.8:8888", 100_000L)) buildCount++;
        // No route candidate: production route snapshot has no endpoint, so no policy call/build.
        String noRouteEndpoint = null;
        if (LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 0, "", 0L, noRouteEndpoint, 100_000L)) buildCount++;
        if (LanChatRetryPolicy.isTargetBuildEligible(
                "pending", 1, "192.168.1.9:8888", 99_900L,
                "192.168.1.9:8888", 100_000L)) buildCount++;
        if (LanChatRetryPolicy.isTargetBuildEligible(
                "acked", 0, "", 0L, "192.168.1.10:8888", 100_000L)) buildCount++;
        if (LanChatRetryPolicy.isTargetBuildEligible(
                "pending", LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                "", 0L, "192.168.1.11:8888", 100_000L)) buildCount++;
        assertEquals("only the routable and retry-due target may be prebuilt", 1, buildCount);
    }

    @Test public void perTargetRetryBackoffIsBoundedAndDeterministic() {
        assertEquals(250L, LanChatRetryPolicy.retryDelayAfterAttemptMs(1));
        assertEquals(250L, LanChatRetryPolicy.retryDelayAfterAttemptMs(2));
        assertEquals(10_000L, LanChatRetryPolicy.retryDelayAfterAttemptMs(3));
        assertEquals(20_000L, LanChatRetryPolicy.retryDelayAfterAttemptMs(4));
        assertEquals(40_000L, LanChatRetryPolicy.retryDelayAfterAttemptMs(5));
        assertEquals(60_000L, LanChatRetryPolicy.retryDelayAfterAttemptMs(6));
    }

    @Test public void onlyConcreteRecoveryEventsBypassOutboxBackoff() {
        assertEquals(true, LanChatRetryPolicy.shouldImmediatelyRetryForRecovery(true, false));
        assertEquals(true, LanChatRetryPolicy.shouldImmediatelyRetryForRecovery(false, true));
        // ACK-timeout route refresh alone has neither recovery flag and must use Outbox backoff.
        assertEquals(false, LanChatRetryPolicy.shouldImmediatelyRetryForRecovery(false, false));
    }

    @Test public void repeatedRouteRefreshRequestsRespectPeerDiscoveryCooldown() {
        assertEquals(true, LanChatRetryPolicy.shouldRunPeerDiscovery(10_000L, 0L, true));
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(11_499L, 10_000L, true));
        assertEquals(true, LanChatRetryPolicy.shouldRunPeerDiscovery(11_500L, 10_000L, true));
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(20_000L, 10_000L, false));
    }

    @Test public void schedulerWakeDoesNotTurnIntoAnExtraDeliveryAttempt() {
        assertEquals(1_500L, LanChatRetryPolicy.outboxRetryWakeDelayMs(1, false));
        assertEquals(4_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(2, false));
        assertEquals(10_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(3, false));
        assertEquals(60_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(9, false));
    }

    @Test public void unattemptedRouteProbeRemainsResponsiveWithoutResettingRetryBudget() {
        assertEquals(1_500L, LanChatRetryPolicy.outboxRetryWakeDelayMs(1, true));
        assertEquals(4_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(2, true));
        assertEquals(5_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(Integer.MAX_VALUE, true));
        assertEquals(Long.MAX_VALUE, LanChatRetryPolicy.outboxRetryWakeDelayMs(Integer.MAX_VALUE, false));
    }
    @Test public void repeatedRecoveryFailuresUseBoundedExponentialBackoff() {
        assertEquals(500L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(0));
        assertEquals(500L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(1));
        assertEquals(1_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(2));
        assertEquals(2_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(3));
        assertEquals(4_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(4));
        assertEquals(8_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(5));
        assertEquals(16_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(6));
        assertEquals(32_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(7));
        assertEquals(60_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(8));
        assertEquals(60_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(99));
        assertEquals(60_000L, LanChatRetryPolicy.recoveryFailureRetryDelayMs(Integer.MAX_VALUE));
    }

    @Test public void pendingOutboxCapacityIsRaisedAndByteBounded() {
        assertEquals(200, LanChatRetryPolicy.MAX_PENDING_MESSAGES);
        assertEquals(8L * 1024L * 1024L, LanChatRetryPolicy.MAX_PENDING_BODY_BYTES);
    }

    @Test public void dispatchFailureReopensDiscoveryOnlyWhenNoAlternateRouteRemains() {
        assertEquals(true, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(true, false));
        assertEquals(false, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(true, true));
        assertEquals(false, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(false, false));
        assertEquals(false, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(false, true));
    }

}
