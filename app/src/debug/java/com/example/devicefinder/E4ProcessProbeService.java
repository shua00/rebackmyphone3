package com.example.devicefinder;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;

import java.lang.reflect.Field;

/**
 * Debug-only probe surface. It exposes process and ledger facts to instrumentation;
 * it does not add an exported or production service API.
 */
abstract class E4ProcessProbeService extends TrackingService {
    private Context databaseContext;
    private Messenger probeMessenger;

    protected abstract String databasePrefix();

    @Override public Context getApplicationContext() {
        Context scoped = databaseContext;
        return scoped == null ? super.getApplicationContext() : scoped;
    }

    @Override public void onCreate() {
        databaseContext = new E4DatabaseContext(this, databasePrefix());
        super.onCreate();
        probeMessenger = new Messenger(new Handler(getMainLooper()) {
            @Override public void handleMessage(Message message) {
                Bundle result = new Bundle();
                try {
                    LanChatStore store = currentStore();
                    SQLiteDatabase db = store.getWritableDatabase();
                    if (message.what == 2) {
                        db.execSQL("INSERT OR REPLACE INTO lan_meta(key,value) VALUES(?,?)",
                                new Object[]{message.getData().getString("key"),
                                        message.getData().getString("value")});
                    } else if (message.what == 3) {
                        android.database.Cursor cursor = db.rawQuery(
                                "SELECT value FROM lan_meta WHERE key=?",
                                new String[]{message.getData().getString("key")});
                        try {
                            result.putBoolean("present", cursor.moveToFirst());
                            if (cursor.moveToFirst()) result.putString("value", cursor.getString(0));
                        } finally { cursor.close(); }
                    }
                    result.putInt("pid", Process.myPid());
                    result.putString("databasePath", db.getPath());
                    result.putBoolean("ok", true);
                } catch (Throwable failure) {
                    result.putBoolean("ok", false);
                    result.putString("error", failure.toString());
                }
                Message reply = Message.obtain(null, message.what);
                reply.setData(result);
                try { if (message.replyTo != null) message.replyTo.send(reply); }
                catch (RemoteException ignored) { }
            }
        });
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
