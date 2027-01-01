package com.example.devicefinder;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Debug-only probe surface. It exposes process and ledger facts to instrumentation;
 * it does not add an exported or production service API.
 */
abstract class E4ProcessProbeService extends TrackingService {
    private Context databaseContext;
    private SharedPreferences identityPreferences;
    private Messenger probeMessenger;
    private E4CrossProcessSessionHarness sessionHarness;
    private E4FileTransferProbeHarness transferHarness;
    private HandlerThread probeThread;

    protected abstract String databasePrefix();
    protected abstract String deviceId();
    protected abstract String peerId();
    protected abstract boolean isSender();

    final String e4DeviceId() { return deviceId(); }
    final String e4PeerId() { return peerId(); }
    final boolean e4IsSender() { return isSender(); }

    @Override public Context getApplicationContext() {
        Context scoped = databaseContext;
        return scoped == null ? super.getApplicationContext() : scoped;
    }

    /**
     * E4 roles run TrackingService subclasses in dedicated test processes. Do not let
     * those debug-only instances register app-wide keepalive jobs/alarms: JobScheduler
     * would start the default-process TrackingService too, creating a second UDP Listener
     * on the same port and splitting incoming fragments across processes.
     */
    @Override public Object getSystemService(String name) {
        if (Context.ALARM_SERVICE.equals(name)
                || Context.JOB_SCHEDULER_SERVICE.equals(name)) {
            return null;
        }
        return super.getSystemService(name);
    }

    @Override public SharedPreferences getSharedPreferences(String name, int mode) {
        if ("device_finder_prefs".equals(name) && identityPreferences != null) {
            return identityPreferences;
        }
        return super.getSharedPreferences(name, mode);
    }

    @Override public void onCreate() {
        databaseContext = new E4DatabaseContext(this, databasePrefix());
        identityPreferences = super.getSharedPreferences(
                databasePrefix() + "device_finder_prefs", Context.MODE_PRIVATE);
        if (!identityPreferences.contains("saved_device_id")) {
            identityPreferences.edit().putString("saved_device_id", deviceId()).commit();
        }
        super.onCreate();
        sessionHarness = new E4CrossProcessSessionHarness(this);
        transferHarness = new E4FileTransferProbeHarness(this);
        probeThread = new HandlerThread("E4-Debug-Probe");
        probeThread.start();
        probeMessenger = new Messenger(new Handler(probeThread.getLooper()) {
            @Override public void handleMessage(Message message) {
                handleProbeMessage(message);
            }
        });
    }

    private void handleProbeMessage(Message message) {
        int what = message.what;
        Bundle data = message.getData() == null ? new Bundle() : message.getData();
        Bundle result = new Bundle();
        try {
            if (what >= E4FileTransferProbeHarness.ENABLE) {
                transferHarness.handle(what, data, result);
            } else if (what >= E4CrossProcessSessionHarness.CONFIGURE_RECEIVER) {
                sessionHarness.handle(what, data, result);
            } else {
                LanChatStore store = currentStore();
                SQLiteDatabase db = store.getWritableDatabase();
                if (what == 2) {
                    db.execSQL("INSERT OR REPLACE INTO lan_meta(key,value) VALUES(?,?)",
                            new Object[]{data.getString("key"), data.getString("value")});
                } else if (what == 3) {
                    android.database.Cursor cursor = db.rawQuery(
                            "SELECT value FROM lan_meta WHERE key=?",
                            new String[]{data.getString("key")});
                    try {
                        result.putBoolean("present", cursor.moveToFirst());
                        if (cursor.moveToFirst()) result.putString("value", cursor.getString(0));
                    } finally { cursor.close(); }
                }
                result.putBoolean("ok", true);
            }
            result.putInt("pid", Process.myPid());
            result.putString("databasePath", currentStore().getWritableDatabase().getPath());
            result.putString("serviceEpoch", currentServiceEpoch());
            result.putString("e4DeviceId", deviceId());
            result.putString("e4PeerId", peerId());
            result.putBoolean("e4IsSender", isSender());
            result.putString("actualDeviceId", TrackingService.getUniqueDeviceId(this));
        } catch (Throwable failure) {
            result.putBoolean("ok", false);
            result.putString("error", failure.toString());
        }
        Message reply = Message.obtain(null, what);
        reply.setData(result);
        try { if (message.replyTo != null) message.replyTo.send(reply); }
        catch (RemoteException ignored) { }
    }

    @Override public void onDestroy() {
        if (transferHarness != null) transferHarness.close();
        if (sessionHarness != null) sessionHarness.close();
        if (probeThread != null) {
            probeThread.quitSafely();
            try { probeThread.join(3000L); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        }
        super.onDestroy();
    }

    private String currentServiceEpoch() throws Exception {
        Field field = TrackingService.class.getDeclaredField("lanPathLifecycle");
        field.setAccessible(true);
        Object lifecycle = field.get(this);
        if (lifecycle == null) return "";
        Method method = lifecycle.getClass().getDeclaredMethod("serviceEpoch");
        method.setAccessible(true);
        Object value = method.invoke(lifecycle);
        return value == null ? "" : value.toString();
    }

    private LanChatStore currentStore() throws Exception {
        Field field = TrackingService.class.getDeclaredField("lanChatStore");
        field.setAccessible(true);
        return (LanChatStore) field.get(this);
    }

    @Override public IBinder onBind(android.content.Intent intent) {
        return probeMessenger.getBinder();
    }

    private static final class E4DatabaseContext extends ContextWrapper {
        private final String prefix;
        E4DatabaseContext(Context base, String prefix) { super(base); this.prefix = prefix; }
        @Override public Context getApplicationContext() { return this; }
        private String scoped(String name) { return prefix + name; }
        @Override public java.io.File getDatabasePath(String name) {
            return getBaseContext().getDatabasePath(scoped(name));
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory) {
            return getBaseContext().openOrCreateDatabase(scoped(name), mode, factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory,
                android.database.DatabaseErrorHandler errorHandler) {
            return getBaseContext().openOrCreateDatabase(scoped(name), mode, factory, errorHandler);
        }
        @Override public boolean deleteDatabase(String name) {
            return getBaseContext().deleteDatabase(scoped(name));
        }
    }
}
