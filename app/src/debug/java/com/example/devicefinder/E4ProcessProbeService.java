package com.example.devicefinder;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;

import java.lang.reflect.Field;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Debug-only probe surface. It exposes process and ledger facts to instrumentation;
 * it does not add an exported or production service API.
 */
abstract class E4ProcessProbeService extends TrackingService {
    private Context databaseContext;
    private SharedPreferences identityPreferences;
    private Messenger probeMessenger;
    private E4CrossProcessSessionHarness sessionHarness;
    private ExecutorService probeExecutor;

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
        identityPreferences.edit().putString("saved_device_id", deviceId()).commit();
        super.onCreate();
        sessionHarness = new E4CrossProcessSessionHarness(this);
        probeExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "E4-Debug-Probe");
            thread.setDaemon(true);
            return thread;
        });
        probeMessenger = new Messenger(new Handler(getMainLooper()) {
            @Override public void handleMessage(Message message) {
                final int what = message.what;
                final Bundle data = message.getData() == null
                        ? new Bundle() : new Bundle(message.getData());
                final Messenger replyTo = message.replyTo;
                probeExecutor.execute(() -> handleProbeMessage(what, data, replyTo));
            }
        });
    }

    private void handleProbeMessage(int what, Bundle data, Messenger replyTo) {
        Bundle result = new Bundle();
        try {
            if (what >= E4CrossProcessSessionHarness.CONFIGURE_RECEIVER) {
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
        } catch (Throwable failure) {
            result.putBoolean("ok", false);
            result.putString("error", failure.toString());
        }
        Message reply = Message.obtain(null, what);
        reply.setData(result);
        try { if (replyTo != null) replyTo.send(reply); }
        catch (RemoteException ignored) { }
    }

    @Override public void onDestroy() {
        if (sessionHarness != null) sessionHarness.close();
        if (probeExecutor != null) probeExecutor.shutdownNow();
        super.onDestroy();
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
