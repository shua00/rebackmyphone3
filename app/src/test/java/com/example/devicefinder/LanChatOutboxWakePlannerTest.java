package com.example.devicefinder;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
public class LanChatOutboxWakePlannerTest {
 @Test public void earliestDueTargetWinsOnlyWithFreshRoute() {
  LanChatStore.Target slow=new LanChatStore.Target("slow","pending",3,"192.168.1.3",8888,"",20_000L);
  LanChatStore.Target fast=new LanChatStore.Target("fast","pending",1,"192.168.1.4",8888,"",10_000L);
  assertEquals(10_250L,LanChatOutboxWakePlanner.earliestTargetRetryAtMs(Arrays.asList(slow,fast),new HashSet<>(Arrays.asList("slow","fast")),10_000L));
 }
 @Test public void ackedExhaustedAndNoRouteTargetsDoNotArmTargetRetry() {
  LanChatStore.Target noRoute=new LanChatStore.Target("offline","pending",2,"",0,"",10_000L);
  LanChatStore.Target acked=new LanChatStore.Target("acked","acked",1,"",0,"",10_000L);
  LanChatStore.Target exhausted=new LanChatStore.Target("done","pending",LanChatRetryPolicy.MAX_AUTOMATIC_RETRY_ATTEMPTS,"",0,"",10_000L);
  assertEquals(Long.MAX_VALUE,LanChatOutboxWakePlanner.earliestTargetRetryAtMs(Arrays.asList(noRoute,acked,exhausted),new HashSet<>(Arrays.asList("acked","done")),20_000L));
 }
 @Test public void unattemptedFreshRouteGetsBoundedContinuation() {
  LanChatStore.Target fresh=new LanChatStore.Target("fresh","pending",0,"192.168.1.9",8888,"",0L);
  assertEquals(51_500L,LanChatOutboxWakePlanner.earliestTargetRetryAtMs(Collections.singletonList(fresh),Collections.singleton("fresh"),50_000L));
 }
 @Test public void noRoutePeerUsesOneProbePerSixtySecondInterval() {
  LanChatStore.Target offline=new LanChatStore.Target("offline","pending",2,"192.168.1.7",8888,"192.168.1.7:8888",10_000L);
  Map<String,Long> probes=new HashMap<>(); probes.put("offline",10_000L);
  assertEquals(70_000L,LanChatOutboxWakePlanner.earliestRouteProbeAtMs(Collections.singletonList(offline),Collections.emptySet(),probes,20_000L));
  probes.put("offline",70_000L);
  assertEquals(130_000L,LanChatOutboxWakePlanner.earliestRouteProbeAtMs(Collections.singletonList(offline),Collections.emptySet(),probes,70_000L));
 }
 @Test public void directChallengesRespectPerPeerSixtySecondCooldownAcrossMessages() {
  assertEquals(true,LanChatOutboxWakePlanner.shouldProbePeerNow(null,100_000L));
  assertEquals(false,LanChatOutboxWakePlanner.shouldProbePeerNow(100_000L,159_999L));
  assertEquals(true,LanChatOutboxWakePlanner.shouldProbePeerNow(100_000L,160_000L));
 }
 @Test public void targetsWithoutAStoredChallengeEndpointDoNotArmFallbackWakes() {
  LanChatStore.Target noEndpoint=new LanChatStore.Target("offline","pending",1,"",0,"",1_000L);
  assertEquals(Long.MAX_VALUE,LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
    Collections.singletonList(noEndpoint),Collections.emptySet(),Collections.emptyMap(),1_000L));
 }
 @Test public void overdueProbeBehindBatchGetsBoundedContinuationNotOneMillisecondLoop() {
  LanChatStore.Target offline=new LanChatStore.Target("offline","pending",1,"192.168.1.7",8888,"",1_000L);
  assertEquals(101_500L,LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
    Collections.singletonList(offline),Collections.emptySet(),Collections.singletonMap("offline",1_000L),100_000L));
 }
 @Test public void healthyPeerDeadlineIsNotDelayedByOfflineFallback() {
  long now=100_000L;
  LanChatStore.Target offline=new LanChatStore.Target("offline","pending",2,"192.168.1.7",8888,"192.168.1.7:8888",10_000L);
  LanChatStore.Target healthy=new LanChatStore.Target("healthy","pending",1,"192.168.1.8",8888,"",99_900L);
  Map<String,Long> probes=Collections.singletonMap("offline",now);
  long target=LanChatOutboxWakePlanner.earliestTargetRetryAtMs(Arrays.asList(offline,healthy),Collections.singleton("healthy"),now);
  long probe=LanChatOutboxWakePlanner.earliestRouteProbeAtMs(Arrays.asList(offline,healthy),Collections.singleton("healthy"),probes,now);
  assertEquals(100_150L,target); assertEquals(160_000L,probe); assertEquals(100_150L,Math.min(target,probe));
 }

 @Test public void confirmedPeerMissDeadlineIsComposedIntoTheSingleWakeDeadline() {
  LanChatStore.Target offline=new LanChatStore.Target("offline","pending",2,"192.168.1.7",8888,"",1_000L);
  LanPeerDiscoveryBackoff backoff=new LanPeerDiscoveryBackoff();
  assertTrue(backoff.recordMissIfDue("offline",50_000L));
  assertTrue(backoff.recordMissIfDue("offline",110_000L));
  long deadline=LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
    Collections.singletonList(offline),Collections.emptySet(),Collections.singletonMap("offline",110_000L),
    1_000_000L,backoff,120_000L);
  assertEquals(1_290_000L,deadline);
 }
 @Test public void healthyPeerRemainsEarlierThanOfflinePeerBackoffDeadline() {
  LanChatStore.Target offline=new LanChatStore.Target("offline","pending",2,"192.168.1.7",8888,"",1_000L);
  LanChatStore.Target healthy=new LanChatStore.Target("healthy","pending",1,"192.168.1.8",8888,"",1_000L);
  LanPeerDiscoveryBackoff backoff=new LanPeerDiscoveryBackoff();
  assertTrue(backoff.recordMissIfDue("offline",50_000L));
  assertTrue(backoff.recordMissIfDue("offline",110_000L));
  long deadline=LanChatOutboxWakePlanner.earliestRouteProbeAtMs(
    Arrays.asList(offline,healthy),Collections.emptySet(),Collections.singletonMap("offline",110_000L),
    1_000_000L,backoff,120_000L);
  assertEquals(1_060_000L,deadline);
 }
}
