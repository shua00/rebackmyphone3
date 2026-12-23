package com.example.devicefinder;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Proves two Debug TrackingService instances have distinct Linux PIDs and SQLite files. */
@RunWith(AndroidJUnit4.class)
public final class E4IndependentProcessIsolationTest {
    private static final long TIMEOUT_SECONDS = 20L;

    @Test public void servicesRunInDifferentProcessesWithIndependentSqliteLedgers()
            throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        BoundService local = bind(context, E4LocalProcessService.class);
        BoundService remote = bind(context, E4RemoteProcessService.class);
        try {
            Bundle localInfo = request(local.messenger, 1, null);
            Bundle remoteInfo = request(remote.messenger, 1, null);
            assertTrue(localInfo.getString("error", ""), localInfo.getBoolean("ok"));
            assertTrue(remoteInfo.getString("error", ""), remoteInfo.getBoolean("ok"));
            assertNotEquals("Debug services must have different Linux PIDs",
                    localInfo.getInt("pid"), remoteInfo.getInt("pid"));
            assertNotEquals("each Service must own a distinct SQLite file",
                    localInfo.getString("databasePath"), remoteInfo.getString("databasePath"));

            Bundle write = new Bundle();
            write.putString("key", "e4-process-isolation-marker");
            write.putString("value", "local-only");
            assertTrue(request(local.messenger, 2, write).getBoolean("ok"));

            Bundle remoteRead = request(remote.messenger, 3, write);
            assertTrue(remoteRead.getBoolean("ok"));
            assertFalse("a write in the local process must not appear in remote SQLite",
                    remoteRead.getBoolean("present"));

            Bundle localRead = request(local.messenger, 3, write);
            assertTrue(localRead.getBoolean("ok"));
            assertTrue("the local ledger must retain its own committed marker",
                    localRead.getBoolean("present"));
            assertEquals("local-only", localRead.getString("value"));
        } finally {
            context.unbindService(local.connection);
            context.unbindService(remote.connection);
            context.stopService(new Intent(context, E4LocalProcessService.class));
            context.stopService(new Intent(context, E4RemoteProcessService.class));
        }
    }

    private static BoundService bind(Context context, Class<?> serviceClass) throws Exception {
        Intent intent = new Intent(context, serviceClass);
        CountDownLatch connected = new CountDownLatch(1);
        final Messenger[] messenger = new Messenger[1];
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                messenger[0] = new Messenger(binder);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) { }
        };
        assertTrue("Debug test Service must bind", context.bindService(intent, connection,
                Context.BIND_AUTO_CREATE));
        assertTrue("Debug test Service did not connect", connected.await(TIMEOUT_SECONDS,
                TimeUnit.SECONDS));
        return new BoundService(connection, messenger[0]);
    }

    private static Bundle request(Messenger target, int what, Bundle data) throws Exception {
        CountDownLatch replyLatch = new CountDownLatch(1);
        final Bundle[] response = new Bundle[1];
        Messenger reply = new Messenger(new android.os.Handler(
                InstrumentationRegistry.getInstrumentation().getTargetContext().getMainLooper()) {
            @Override public void handleMessage(Message message) {
                response[0] = message.getData();
                replyLatch.countDown();
            }
        });
        Message message = Message.obtain(null, what);
        message.replyTo = reply;
        if (data != null) message.setData(data);
        target.send(message);
        assertTrue("Debug Service probe did not respond", replyLatch.await(TIMEOUT_SECONDS,
                TimeUnit.SECONDS));
        return response[0];
    }

    private static final class BoundService {
        final ServiceConnection connection;
        final Messenger messenger;
        BoundService(ServiceConnection connection, Messenger messenger) {
            this.connection = connection;
            this.messenger = messenger;
        }
    }
}
