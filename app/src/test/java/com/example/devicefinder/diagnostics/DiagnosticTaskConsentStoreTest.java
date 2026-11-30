package com.example.devicefinder.diagnostics;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class DiagnosticTaskConsentStoreTest {
    private DiagnosticTaskEnvelope task(String id, String nonce) {
        char[] chars = new char[64];
        Arrays.fill(chars, 'a');
        return new DiagnosticTaskEnvelope(id, new String(chars), Arrays.asList("phone-a"),
                Arrays.asList("android.runtime"), 1800000000000L, 1800000600000L, nonce);
    }

    @Test public void requiresExplicitApprovalAndEnforcesTerminalTransitions() {
        Context context = org.robolectric.RuntimeEnvironment.getApplication();
        DiagnosticTaskConsentStore store = new DiagnosticTaskConsentStore(context);
        DiagnosticTaskVerifier.Result verified01 = verified(task("task-01", repeat('A', 22)), 1800000000100L);
        String fingerprint01 = verified01.envelope.adminKeyFingerprint;
        assertTrue(verified01.replayProtected);
        assertTrue(store.registerPending(verified01, 1800000000100L));
        assertEquals(DiagnosticTaskConsentStore.State.PENDING,
                store.getState(fingerprint01, "task-01", 1800000000200L));
        assertEquals(Arrays.asList("task-01"), store.pendingTaskIds(fingerprint01, 1800000000200L));
        assertTrue(store.reject(fingerprint01, "task-01", 1800000000200L));
        assertFalse(store.approve(fingerprint01, "task-01", 1800000000300L));
        assertEquals(DiagnosticTaskConsentStore.State.REJECTED,
                store.getState(fingerprint01, "task-01", 1800000000300L));

        DiagnosticTaskVerifier.Result verified02 = verified(task("task-02", repeat('B', 22)), 1800000000100L);
        String fingerprint02 = verified02.envelope.adminKeyFingerprint;
        assertTrue(store.registerPending(verified02, 1800000000100L));
        assertTrue(store.approve(fingerprint02, "task-02", 1800000000200L));
        assertTrue(store.isApproved(fingerprint02, "task-02", 1800000000300L));
        assertTrue(store.cancel(fingerprint02, "task-02", 1800000000300L));
        assertFalse(store.markCompleted(fingerprint02, "task-02", 1800000000400L));
        assertEquals(DiagnosticTaskConsentStore.State.CANCELLED,
                store.getState(fingerprint02, "task-02", 1800000000400L));
    }

    @Test public void expiresAndPrunesOldPendingTasks() throws Exception {
        Context context = org.robolectric.RuntimeEnvironment.getApplication();
        DiagnosticTaskConsentStore store = new DiagnosticTaskConsentStore(context);
        com.example.devicefinder.Rescue2AdminTrustStore trust =
                new com.example.devicefinder.Rescue2AdminTrustStore(context);
        java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        java.security.KeyPair pair = generator.generateKeyPair();
        String fingerprint = trust.trustP256PublicKey(pair.getPublic().getEncoded());

        DiagnosticTaskEnvelope first = new DiagnosticTaskEnvelope("task-01", fingerprint,
                Arrays.asList("phone-a"), Arrays.asList("android.runtime"),
                1800000000000L, 1800000600000L, repeat('A', 22));
        DiagnosticTaskVerifier.Result firstVerified = verifyWith(first, pair, trust, context, 1800000000100L);
        assertTrue(store.registerPending(firstVerified, 1800000000100L));
        assertEquals(DiagnosticTaskConsentStore.State.EXPIRED,
                store.getState(fingerprint, "task-01", 1800000600000L));

        DiagnosticTaskEnvelope second = new DiagnosticTaskEnvelope("task-01", fingerprint,
                Arrays.asList("phone-a"), Arrays.asList("android.runtime"),
                1800000600001L, 1800001200001L, repeat('B', 22));
        DiagnosticTaskVerifier.Result secondVerified = verifyWith(second, pair, trust, context, 1800000600100L);
        assertTrue(store.registerPending(secondVerified, 1800000600100L));
        assertEquals(DiagnosticTaskConsentStore.State.PENDING,
                store.getState(fingerprint, "task-01", 1800000600200L));
    }

    private DiagnosticTaskVerifier.Result verifyWith(DiagnosticTaskEnvelope envelope,
            java.security.KeyPair pair, com.example.devicefinder.Rescue2AdminTrustStore trust,
            Context context, long now) throws Exception {
        byte[] domain = "rebackmyphone3/rescue2-admin-task/v1\0".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.security.Signature signer = java.security.Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(domain);
        signer.update(envelope.toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return DiagnosticTaskVerifier.verifyAndConsume(envelope.toJson(), signer.sign(),
                "phone-a", now, trust, new DiagnosticTaskReplayStore(context));
    }

    private DiagnosticTaskVerifier.Result verified(DiagnosticTaskEnvelope envelope, long now) {
        // Build a test-only authenticated result through the real verifier/replay guard.
        try {
            android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
            com.example.devicefinder.Rescue2AdminTrustStore trust =
                    new com.example.devicefinder.Rescue2AdminTrustStore(context);
            java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
            generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
            java.security.KeyPair pair = generator.generateKeyPair();
            String fingerprint = trust.trustP256PublicKey(pair.getPublic().getEncoded());
            DiagnosticTaskEnvelope signed = new DiagnosticTaskEnvelope(envelope.taskId, fingerprint,
                    envelope.targetParticipantIds, envelope.probeIds, envelope.createdAtEpochMs,
                    envelope.expiresAtEpochMs, envelope.nonce);
            byte[] domain = "rebackmyphone3/rescue2-admin-task/v1\0".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            java.security.Signature signer = java.security.Signature.getInstance("SHA256withECDSA");
            signer.initSign(pair.getPrivate());
            signer.update(domain);
            signer.update(signed.toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] signature = signer.sign();
            return DiagnosticTaskVerifier.verifyAndConsume(signed.toJson(), signature,
                    "phone-a", now, trust, new DiagnosticTaskReplayStore(context));
        } catch (Exception failure) { throw new AssertionError(failure); }
    }


    @Test public void replayIsConsumedWhenConsentRegistrationFailsAtCapacity() throws Exception {
        Context context = org.robolectric.RuntimeEnvironment.getApplication();
        String prefsName = "rescue2_diagnostic_task_consent_v1";
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                prefsName, Context.MODE_PRIVATE);
        prefs.edit().clear().commit();

        com.example.devicefinder.Rescue2AdminTrustStore trust =
                new com.example.devicefinder.Rescue2AdminTrustStore(context);
        java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        java.security.KeyPair pair = generator.generateKeyPair();
        String fingerprint = trust.trustP256PublicKey(pair.getPublic().getEncoded());
        long now = 1800000000100L, expiry = 1800000600000L;
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < 64; i++)
            editor.putString("task." + fingerprint + ".occupied-" + i, "PENDING:" + expiry);
        assertTrue(editor.commit());

        DiagnosticTaskEnvelope incoming = new DiagnosticTaskEnvelope("capacity-window",
                fingerprint, Arrays.asList("phone-a"), Arrays.asList("android.runtime"),
                1800000000000L, expiry, repeat('E', 22));
        DiagnosticTaskVerifier.Result verified = verifyWith(incoming, pair, trust, context, now);
        assertTrue("signature verification and replay consumption should succeed",
                verified.accepted && verified.replayProtected);

        DiagnosticTaskConsentStore consent = new DiagnosticTaskConsentStore(context);
        assertFalse("the full active-consent table must reject registration",
                consent.registerPending(verified, now));
        assertNull("failed registration must leave no pending task",
                consent.getState(fingerprint, incoming.taskId, now));

        DiagnosticTaskVerifier.Result retry = verifyWith(incoming, pair, trust, context, now + 1);
        assertFalse("retry is rejected because replay was already consumed", retry.accepted);
        assertEquals("REPLAYED_OR_UNAVAILABLE", retry.errorCode);
        assertNull("retry still cannot recover the missing consent record",
                consent.getState(fingerprint, incoming.taskId, now + 1));
        prefs.edit().clear().commit();
    }

    private static String repeat(char c, int count) {
        char[] value = new char[count];
        Arrays.fill(value, c);
        return new String(value);
    }
    @Test public void concurrentStoreInstancesOnlyOneRegistersSamePendingTask() throws Exception {
        Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences backing = context.getSharedPreferences(
                "rescue2_diagnostic_task_consent_v1", Context.MODE_PRIVATE);
        backing.edit().clear().commit();
        DiagnosticTaskVerifier.Result verified = verified(
                task("cross-instance-register", repeat('F', 22)), 1800000000100L);
        BarrierSharedPreferences barrier = new BarrierSharedPreferences(backing);
        DiagnosticTaskConsentStore first = new DiagnosticTaskConsentStore(barrier);
        DiagnosticTaskConsentStore second = new DiagnosticTaskConsentStore(barrier);
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Future<Boolean> a = pool.submit(() -> {
                ready.countDown(); start.await(); return first.registerPending(verified, 1800000000100L);
            });
            java.util.concurrent.Future<Boolean> b = pool.submit(() -> {
                ready.countDown(); start.await(); return second.registerPending(verified, 1800000000100L);
            });
            assertTrue(ready.await(3, java.util.concurrent.TimeUnit.SECONDS));
            start.countDown();
            boolean registeredA = a.get(3, java.util.concurrent.TimeUnit.SECONDS);
            boolean registeredB = b.get(3, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue("exactly one Store instance may register a taskId", registeredA != registeredB);
            assertEquals(DiagnosticTaskConsentStore.State.PENDING,
                    first.getState(verified.envelope.adminKeyFingerprint,
                            verified.envelope.taskId, 1800000000100L));
        } finally {
            start.countDown(); pool.shutdownNow(); backing.edit().clear().commit();
        }
    }


    @Test public void registrationRejectsAtActiveAndRetainedCapacityLimits() throws Exception {
        Context context = org.robolectric.RuntimeEnvironment.getApplication();
        String prefsName = "rescue2_diagnostic_task_consent_v1";
        android.content.SharedPreferences prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        com.example.devicefinder.Rescue2AdminTrustStore trust =
                new com.example.devicefinder.Rescue2AdminTrustStore(context);
        java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        java.security.KeyPair pair = generator.generateKeyPair();
        String fingerprint = trust.trustP256PublicKey(pair.getPublic().getEncoded());
        long now = 1800000000100L, expiry = 1800000600000L;
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < 64; i++)
            editor.putString("task." + fingerprint + ".active-" + i, "PENDING:" + expiry);
        assertTrue(editor.commit());
        DiagnosticTaskEnvelope activeOverflow = new DiagnosticTaskEnvelope("active-overflow",
                fingerprint, Arrays.asList("phone-a"), Arrays.asList("android.runtime"),
                1800000000000L, expiry, repeat('C', 22));
        DiagnosticTaskVerifier.Result activeVerified = verifyWith(activeOverflow, pair, trust, context, now);
        assertFalse("the 65th active task must be rejected",
                new DiagnosticTaskConsentStore(context).registerPending(activeVerified, now));
        assertEquals(64, prefs.getAll().size());
        prefs.edit().clear().commit();
        editor = prefs.edit();
        for (int i = 0; i < 256; i++)
            editor.putString("task." + fingerprint + ".retained-" + i, "REJECTED:" + expiry);
        assertTrue(editor.commit());
        DiagnosticTaskEnvelope retainedOverflow = new DiagnosticTaskEnvelope("retained-overflow",
                fingerprint, Arrays.asList("phone-a"), Arrays.asList("android.runtime"),
                1800000000000L, expiry, repeat('D', 22));
        DiagnosticTaskVerifier.Result retainedVerified = verifyWith(retainedOverflow, pair, trust, context, now);
        assertFalse("the 257th retained task must be rejected, not evict terminal history",
                new DiagnosticTaskConsentStore(context).registerPending(retainedVerified, now));
        assertEquals(256, prefs.getAll().size());
        prefs.edit().clear().commit();
    }
}
