package com.example.devicefinder;

import android.content.Context;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LanPeerIdentityTest {
    private Context context;

    @Before public void resetState() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().clear().commit();
        context.getSharedPreferences("lan_transfer_secure_credentials", Context.MODE_PRIVATE)
                .edit().clear().commit();
        context.deleteDatabase("lan_p2p_delivery.db");
    }

    @Test public void cleanInstallCreatesAndPersistsRandomUuid() {
        String first = LanPeerIdentity.resolve(context);
        assertTrue(Pattern.matches("android-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", first));
        assertEquals(first, LanPeerIdentity.resolve(context));
        assertEquals(first, context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .getString("saved_device_id", null));
    }

    @Test public void serviceStartupReadinessPreferencesDoNotBlockCleanIdentityInitialization() {
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE).edit()
                .putString("lan_listener_state_v1", "UNKNOWN")
                .putString("lan_listener_detail_v1", "service-created")
                .putLong("lan_listener_updated_at_v1", 1L)
                .putString("startup_stage_v1", "SERVICE_CREATED")
                .putString("startup_outcome_v1", "RUNNING")
                .putLong("startup_updated_at_v1", 1L)
                .putString("startup_instance_v1", "test")
                .putInt("startup_attempts_v1", 0)
                .putString("startup_previous_stage_v1", "UNKNOWN")
                .putString("startup_previous_outcome_v1", "INTERRUPTED")
                .putString("startup_previous_failure_v1", "Previous Service instance ended before READY")
                .putLong("startup_previous_updated_at_v1", 1L)
                .commit();
        assertTrue(LanPeerIdentity.resolve(context).startsWith("android-"));
    }

    @Test public void existingLegacyPeerIdIsPreservedVerbatim() {
        String legacy = "Pixel_7_1234";
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().putString("saved_device_id", legacy).commit();
        assertEquals(legacy, LanPeerIdentity.resolve(context));
    }

    @Test public void nonStringStoredIdentityFailsClosed() {
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().putInt("saved_device_id", 42).commit();
        assertThrows(IllegalStateException.class, () -> LanPeerIdentity.resolve(context));
    }

    @Test public void malformedStoredIdentityFailsClosed() {
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().putString("saved_device_id", "bad/peer/id").commit();
        assertThrows(IllegalStateException.class, () -> LanPeerIdentity.resolve(context));
    }

    @Test public void missingIdentityWithExistingPreferencesFailsClosed() {
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().putString("saved_server_url", "https://example.invalid").commit();
        assertThrows(IllegalStateException.class, () -> LanPeerIdentity.resolve(context));
        assertNull(context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .getString("saved_device_id", null));
    }

    @Test public void missingIdentityWithExistingChatDatabaseFailsClosed() throws Exception {
        File database = context.getDatabasePath("lan_p2p_delivery.db");
        File parent = database.getParentFile();
        assertTrue(parent == null || parent.exists() || parent.mkdirs());
        assertTrue(database.createNewFile());
        assertThrows(IllegalStateException.class, () -> LanPeerIdentity.resolve(context));
    }

    @Test public void identityMarkerWithoutPeerIdFailsClosed() {
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE)
                .edit().putBoolean("peer_identity_initialized_v1", true).commit();
        assertThrows(IllegalStateException.class, () -> LanPeerIdentity.resolve(context));
    }

    @Test public void independentCleanInstallInitializationsProduceDifferentIds() {
        String first = LanPeerIdentity.resolve(context);
        context.getSharedPreferences("device_finder_prefs", Context.MODE_PRIVATE).edit().clear().commit();
        String second = LanPeerIdentity.resolve(context);
        assertNotEquals(first, second);
    }
}
