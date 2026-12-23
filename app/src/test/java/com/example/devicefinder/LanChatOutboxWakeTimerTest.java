package com.example.devicefinder;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class LanChatOutboxWakeTimerTest {
 static final class ManualScheduler implements LanChatOutboxWakeTimer.Scheduler {
  final List<Task> tasks=new ArrayList<>();
  public LanChatOutboxWakeTimer.Cancellable schedule(Runnable r,long delay){Task t=new Task(r,delay);tasks.add(t);return t;}
  int active(){int n=0;for(Task t:tasks)if(!t.isDone())n++;return n;}
 }
 static final class Task implements LanChatOutboxWakeTimer.Cancellable {
  final Runnable r; final long delay; boolean cancelled,completed;
  Task(Runnable r,long d){this.r=r;delay=d;}
  public void cancel(){cancelled=true;} public boolean isDone(){return cancelled||completed;}
  void runEvenIfCancelled(){r.run();completed=true;}
 }
 @Test public void earlierDeadlineReplacesLaterAndStaleCallbackIsIgnored(){
  ManualScheduler s=new ManualScheduler(); final long[] now={1000L}; final int[] wakes={0};
  LanChatOutboxWakeTimer t=new LanChatOutboxWakeTimer(s,()->now[0],()->wakes[0]++);
  assertTrue(t.scheduleAt(20_000L)); Task later=s.tasks.get(0);
  assertFalse(t.scheduleAt(30_000L)); assertSame(later,s.tasks.get(0));
  assertTrue(t.scheduleAt(10_000L)); Task earlier=s.tasks.get(1);
  assertTrue(later.cancelled); assertEquals(1,s.active()); assertEquals(9000L,earlier.delay);
  later.runEvenIfCancelled(); assertEquals(0,wakes[0]); assertEquals(10_000L,t.deadlineAtMs());
  earlier.runEvenIfCancelled(); assertEquals(1,wakes[0]); assertFalse(t.hasPendingWake());
  assertEquals(Long.MAX_VALUE,t.deadlineAtMs());
 }
 @Test public void cancelInvalidatesAlreadyDequeuedCallback(){
  ManualScheduler s=new ManualScheduler(); final int[] wakes={0};
  LanChatOutboxWakeTimer t=new LanChatOutboxWakeTimer(s,()->100L,()->wakes[0]++);
  assertTrue(t.scheduleAt(5000L)); Task task=s.tasks.get(0); t.cancel();
  assertTrue(task.cancelled); assertFalse(t.hasPendingWake()); assertEquals(Long.MAX_VALUE,t.deadlineAtMs());
  task.runEvenIfCancelled(); assertEquals(0,wakes[0]);
 }
 @Test public void onlyOneLiveTimerOwnsTheDeadline(){
  ManualScheduler s=new ManualScheduler(); LanChatOutboxWakeTimer t=new LanChatOutboxWakeTimer(s,()->0L,()->{});
  t.scheduleAt(10_000L);t.scheduleAt(20_000L);t.scheduleAt(5_000L);assertEquals(1,s.active());
 }
}
