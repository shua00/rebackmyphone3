package com.example.devicefinder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BuildIdentityTest {
    @Test
    public void buildIdentityFieldsAreConsistentAndExplicit() {
        assertEquals("TS", BuildInfo.COMPONENT);
        assertEquals(2, BuildInfo.PROTOCOL_VERSION);
        assertTrue(BuildInfo.BUILD_VERSION.matches("\\d{8}-\\d{4}-V2520"));
        assertNotNull(BuildInfo.GIT_COMMIT);
        assertTrue("unavailable".equals(BuildInfo.GIT_COMMIT)
                || BuildInfo.GIT_COMMIT.matches("[0-9a-fA-F]{40}"));
        assertTrue("true".equals(BuildInfo.BUILD_DIRTY)
                || "false".equals(BuildInfo.BUILD_DIRTY)
                || "unavailable".equals(BuildInfo.BUILD_DIRTY));
        assertTrue(BuildInfo.BUILD_TIME_GMT8.matches(
                "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\+08:00"));
        assertTrue(BuildInfo.CONFIG_FINGERPRINT.matches("[0-9a-f]{64}"));
    }
}
