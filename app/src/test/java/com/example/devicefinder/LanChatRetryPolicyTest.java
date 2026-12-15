package com.example.devicefinder;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class LanChatRetryPolicyTest {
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
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(39_999L, 10_000L, true));
        assertEquals(true, LanChatRetryPolicy.shouldRunPeerDiscovery(40_000L, 10_000L, true));
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(40_000L, 10_000L, false));
    }

    @Test public void freshPeerPathIsNotProbedOnEveryUnackedMessageRetry() {
        long now = 90_000L;
        assertEquals(true, LanChatRetryPolicy.shouldProbePeerRoute(false, 0L, 0, now));
        assertEquals(false, LanChatRetryPolicy.shouldProbePeerRoute(true, now, 0, now));
        assertEquals(false, LanChatRetryPolicy.shouldProbePeerRoute(true, now - 29_999L, 1, now));
        assertEquals(true, LanChatRetryPolicy.shouldProbePeerRoute(true, now - 30_000L, 1, now));
        assertEquals(true, LanChatRetryPolicy.shouldProbePeerRoute(true, 0L, 1, now));
    }

    @Test public void maximumPendingRetryCountDoesNotBypassFreshPeerRoute() {
        long now = 120_000L;
        assertEquals(false, LanChatRetryPolicy.shouldProbePeerRoute(
                true, now - 1L, LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, now));
        assertEquals(false, LanChatRetryPolicy.shouldProbePeerRoute(
                true, now - 29_999L, LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, now));
        assertEquals(true, LanChatRetryPolicy.shouldProbePeerRoute(
                true, now - LanChatRetryPolicy.PEER_ROUTE_REFRESH_MS,
                LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, now));
        assertEquals(true, LanChatRetryPolicy.shouldProbePeerRoute(
                false, now, LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS, now));
    }

    @Test public void pathInvalidationAllowsImmediateDiscoveryAfterCooldownReset() {
        long lastProbe = 50_000L;
        long now = lastProbe + 1_000L;
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(now, lastProbe, true));
        // TrackingService resets lastPeerDiscoveryAt to zero on genuine path invalidation.
        assertEquals(true, LanChatRetryPolicy.shouldRunPeerDiscovery(now, 0L, true));
    }

    @Test public void broadcastDiscoveryTimeoutAllowsOnlyTwoFastRetriesForStillPendingRecipients() {
        // One peer ACK may release the broadcast latch while other fixed recipients remain pending.
        assertEquals(true, LanChatRetryPolicy.shouldRetryPeerDiscoveryAfterTimeout(0, true));
        assertEquals(true, LanChatRetryPolicy.shouldRetryPeerDiscoveryAfterTimeout(1, true));
        // Once all recipients are ACKed, or the two fast retries are consumed, stop probing.
        assertEquals(false, LanChatRetryPolicy.shouldRetryPeerDiscoveryAfterTimeout(2, true));
        assertEquals(false, LanChatRetryPolicy.shouldRetryPeerDiscoveryAfterTimeout(0, false));
        assertEquals(250L, LanChatRetryPolicy.peerDiscoveryTimeoutRetryDelayMs(1));
        assertEquals(750L, LanChatRetryPolicy.peerDiscoveryTimeoutRetryDelayMs(2));
        assertEquals(2, LanChatRetryPolicy.MAX_PEER_DISCOVERY_TIMEOUT_RETRIES_PER_MESSAGE);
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
        assertEquals(30_000L, LanChatRetryPolicy.outboxRetryWakeDelayMs(Integer.MAX_VALUE, true));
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

    @Test public void discoveryCooldownOutlivesChallengeNonceTimeout() {
        assertEquals(30_000L, LanChatRetryPolicy.PEER_DISCOVERY_COOLDOWN_MS);
        assertEquals(30_000L, LanChatRetryPolicy.PEER_ROUTE_REFRESH_MS);
        assertEquals(2_500L, LanChatRetryPolicy.PEER_CHALLENGE_TIMEOUT_MS);
        assertEquals(true, LanChatRetryPolicy.PEER_DISCOVERY_COOLDOWN_MS
                > LanChatRetryPolicy.PEER_CHALLENGE_TIMEOUT_MS);

        long firstDiscoveryAt = 10_000L;
        assertEquals(false, LanChatRetryPolicy.shouldRunPeerDiscovery(
                firstDiscoveryAt + 29_999L, firstDiscoveryAt, true));
        assertEquals(true, LanChatRetryPolicy.shouldRunPeerDiscovery(
                firstDiscoveryAt + LanChatRetryPolicy.PEER_DISCOVERY_COOLDOWN_MS,
                firstDiscoveryAt, true));
    }

    @Test public void finalPeerPathDispatchFailureReopensDiscovery() {
        assertEquals(true, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(
                true, false));
    }

    @Test public void dispatchFailureDoesNotResetDiscoveryWhenAlternatePathSurvives() {
        assertEquals(false, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(
                true, true));
        assertEquals(false, LanChatRetryPolicy.shouldResetDiscoveryAfterDispatchFailure(
                false, false));
    }
}
