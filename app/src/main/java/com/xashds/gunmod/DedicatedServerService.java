package com.xashds.gunmod;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

public class DedicatedServerService extends Service {
    public static final String ACTION_START = "com.xashds.gunmod.START";
    public static final String EXTRA_TREE_URI = "tree_uri";
    public static final String EXTRA_SUBFOLDER = "subfolder";
    private static final String CHANNEL_ID = "xashds_server";
    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String uri = intent == null ? null : intent.getStringExtra(EXTRA_TREE_URI);
        String subfolder = intent == null ? null : intent.getStringExtra(EXTRA_SUBFOLDER);
        startForeground(NOTIFICATION_ID, buildNotification());
        if (uri != null) {
            android.content.SharedPreferences.Editor editor = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                    .edit().putString(MainActivity.KEY_TREE_URI, uri);
            if (subfolder != null) editor.putString(MainActivity.KEY_GAME_SUBFOLDER, subfolder);
            editor.apply();
        }
        // Native Dedicated Engine has not been linked in this bootstrap commit.
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "XashDS 服务器", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("显示 Dedicated Server 运行状态");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setContentTitle("XashDS-Gunmod")
                .setContentText("管理服务已运行；游戏引擎尚未接入")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setOngoing(true);
        return builder.build();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
