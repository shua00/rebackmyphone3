package com.example.devicefinder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivityDeviceAdminFlowTest {
    private static final int REQ_DEVICE_ADMIN = 103;

    @Test
    public void canceledDeviceAdminResultContinuesToAccessibilityGuide() throws Exception {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).create();
        MainActivity activity = controller.get();
        try {
            setField(activity, "isRequestingPermission", true);
            setField(activity, "waitingForDeviceAdmin", true);

            Method callback = MainActivity.class.getDeclaredMethod(
                    "onActivityResult", int.class, int.class, Intent.class);
            callback.setAccessible(true);
            callback.invoke(activity, REQ_DEVICE_ADMIN, Activity.RESULT_CANCELED, null);
            ShadowLooper.idleMainLooper();

            assertFalse((Boolean) getField(activity, "waitingForDeviceAdmin"));
            assertFalse((Boolean) getField(activity, "isRequestingPermission"));
            assertTrue((Boolean) getField(activity, "deviceAdminReturnHandled"));
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull("declining Device Admin must continue to the next guide", dialog);
            assertTrue("the next guide must be visible rather than a blank Activity", dialog.isShowing());
            assertTrue("the accessibility guide state must be entered",
                    (Boolean) getField(activity, "isAccessibilityDialogShowing"));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void onResumeFallbackAlsoContinuesWhenSystemOmitsResultCallback() throws Exception {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).create();
        MainActivity activity = controller.get();
        try {
            setField(activity, "isRequestingPermission", true);
            setField(activity, "waitingForDeviceAdmin", true);
            controller.start().resume();
            ShadowLooper.idleMainLooper();

            assertFalse((Boolean) getField(activity, "waitingForDeviceAdmin"));
            assertFalse((Boolean) getField(activity, "isRequestingPermission"));
            assertTrue((Boolean) getField(activity, "deviceAdminReturnHandled"));
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(dialog);
            assertTrue(dialog.isShowing());
            assertTrue("the accessibility guide state must be entered",
                    (Boolean) getField(activity, "isAccessibilityDialogShowing"));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
