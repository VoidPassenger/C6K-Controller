package io.github.voidpassenger.controllerc6k;

import android.app.KeyguardManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** A user-enabled remote session. Only listens while the lock-screen controls are on. */
public final class LockControls extends Service {
    private static final int ID = 642;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean active, locked;
    private final Runnable check = () -> update(isLocked(), false);
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            handler.removeCallbacks(check);
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                update(true, false);
            } else {
                update(!Intent.ACTION_USER_PRESENT.equals(action) && isLocked(), false);
                // Keyguard may still be transitioning when the display switches on.
                handler.postDelayed(check, 500);
            }
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        // USER_PRESENT can come from System UI. The filter contains only protected system broadcasts.
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, filter, RECEIVER_EXPORTED);
        else registerReceiver(screen, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!RemoteWidget.lockEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        update(isLocked(), true);
        handler.removeCallbacks(check);
        handler.postDelayed(check, 750);
        return START_STICKY;
    }

    private boolean isLocked() {
        return !getSystemService(PowerManager.class).isInteractive()
            || getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private void update(boolean showLocked, boolean force) {
        if (!force && (!active || locked == showLocked)) return;
        if (!RemoteWidget.lockEnabled(this)) { stopSelf(); return; }
        locked = showLocked;
        android.app.Notification content = RemoteWidget.build(this, true, locked);
        if (force) startForeground(ID, content);
        else getSystemService(android.app.NotificationManager.class).notify(ID, content);
        active = true;
    }

    @Override public void onDestroy() {
        active = false;
        handler.removeCallbacks(check);
        unregisterReceiver(screen);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
