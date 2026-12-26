package com.xashds.gunmod;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.net.wifi.WifiManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class DedicatedServerService extends Service {
    public static final String ACTION_START = "com.xashds.gunmod.START";
    public static final String EXTRA_TREE_URI = "tree_uri";
    public static final String EXTRA_SUBFOLDER = "subfolder";
    private static final String CHANNEL_ID = "xashds_server";
    private static final int NOTIFICATION_ID = 1001;

    private boolean nativeStarted;
    private PowerManager.WakeLock wakeLock;
    private WifiManager.MulticastLock multicastLock;
    private boolean notificationOngoing = true;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable engineMonitor = new Runnable() {
        @Override
        public void run() {
            if (!nativeStarted) return;
            try {
                if (!NativeServer.nativeIsRunning()) {
                    int exitCode = NativeServer.nativeGetExitCode();
                    NativeServer.nativeStop();
                    nativeStarted = false;
                    releaseServerWakeLock();
                    releaseMulticastLock();
                    notificationOngoing = false;
                    setNotificationText("服务器已退出，退出码 " + exitCode + "；日志位于应用私有目录");
                    stopForeground(STOP_FOREGROUND_DETACH);
                    stopSelf();
                    return;
                }
                mainHandler.postDelayed(this, 2000);
            } catch (Throwable e) {
                try {
                    NativeServer.nativeStop();
                } catch (Throwable ignored) {
                }
                nativeStarted = false;
                releaseServerWakeLock();
                releaseMulticastLock();
                notificationOngoing = false;
                setNotificationText("服务器监控失败：" + e);
                stopForeground(STOP_FOREGROUND_DETACH);
                stopSelf();
            }
        }
    };
    private String notificationText = "正在准备 Dedicated Server";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICATION_ID, buildNotification());

        android.content.SharedPreferences preferences =
                getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String uriText = intent == null ? null : intent.getStringExtra(EXTRA_TREE_URI);
        String subfolder = intent == null ? null : intent.getStringExtra(EXTRA_SUBFOLDER);
        if (uriText == null) uriText = preferences.getString(MainActivity.KEY_TREE_URI, null);
        if (subfolder == null) subfolder = preferences.getString(MainActivity.KEY_GAME_SUBFOLDER, "");

        if (uriText == null) {
            failAndStop(startId, "未配置游戏资源目录");
            return START_NOT_STICKY;
        }

        if (intent != null && intent.getStringExtra(EXTRA_TREE_URI) != null) {
            preferences.edit()
                    .putString(MainActivity.KEY_TREE_URI, uriText)
                    .putString(MainActivity.KEY_GAME_SUBFOLDER, subfolder)
                    .apply();
        }

        try {
            StoragePathResolver.GamePath gamePath =
                    StoragePathResolver.resolve(Uri.parse(uriText), subfolder);

            File nativeDirectory = new File(getApplicationInfo().nativeLibraryDir);
            File engineLibrary = new File(nativeDirectory, "libxash_ded.so");
            File filesystemLibrary = new File(nativeDirectory, "libfilesystem_stdio.so");
            File serverLibrary = new File(nativeDirectory, "libhl_android_arm64.so");

            if (!engineLibrary.isFile() || !filesystemLibrary.isFile() || !serverLibrary.isFile()) {
                failAndStop(startId, "APK 缺少 Dedicated Engine、文件系统插件或 Gunmod 服务端库");
                return START_NOT_STICKY;
            }

            String map = preferences.getString(MainActivity.KEY_SERVER_MAP, "c0a0");
            int port = Integer.parseInt(preferences.getString(MainActivity.KEY_SERVER_PORT, "27015"));
            int maxPlayers = Integer.parseInt(preferences.getString(MainActivity.KEY_MAX_PLAYERS, "8"));
            boolean coop = preferences.getBoolean(MainActivity.KEY_COOP_MODE, true);
            boolean lan = preferences.getBoolean(MainActivity.KEY_LAN, true);
            String hostname = preferences.getString(MainActivity.KEY_HOSTNAME, "XashDS-Gunmod");
            String password = preferences.getString(MainActivity.KEY_PASSWORD, "");
            int logLevel = Integer.parseInt(preferences.getString(MainActivity.KEY_LOG_LEVEL, "2"));
            if (map == null || !map.matches("[A-Za-z0-9_-]{1,63}") ||
                    port < 1 || port > 65535 || maxPlayers < 1 || maxPlayers > 32 ||
                    (coop && maxPlayers < 2) || logLevel < 0 || logLevel > 5 ||
                    hostname == null || hostname.isEmpty() || hostname.length() > 64 ||
                    password == null || password.length() > 32) {
                failAndStop(startId, "服务器参数无效，请返回管理界面检查地图、端口和玩家数");
                return START_NOT_STICKY;
            }

            File logFile = new File(getFilesDir(), "xashds.log");
            String[] managedArguments = new String[] {
                    "-rodir", gamePath.baseDirectory,
                    "-game", gamePath.gameDirectory,
                    "-dll", serverLibrary.getAbsolutePath(),
                    "-port", Integer.toString(port),
                    "-maxplayers", Integer.toString(maxPlayers),
                    "-log", "xashds.log",
                    "-dev", Integer.toString(logLevel),
                    "+sv_lan", lan ? "1" : "0",
                    "+coop", coop ? "1" : "0",
                    "+deathmatch", coop ? "0" : "1",
                    "+hostname", hostname,
                    "+sv_password", password,
                    "+map", map
            };
            List<String> arguments = new ArrayList<>(Arrays.asList(managedArguments));
            String extraArguments = preferences.getString(MainActivity.KEY_EXTRA_ARGS, "");
            try {
                arguments.addAll(parseExtraArguments(extraArguments));
            } catch (IllegalArgumentException e) {
                failAndStop(startId, "附加启动参数格式错误：" + e.getMessage());
                return START_NOT_STICKY;
            }

            if (NativeServer.nativeIsRunning()) {
                nativeStarted = true;
                acquireServerWakeLock();
                acquireMulticastLock();
                setNotificationText("Dedicated Server 正在运行");
                mainHandler.removeCallbacks(engineMonitor);
                mainHandler.postDelayed(engineMonitor, 2000);
                return START_STICKY;
            }

            // Reap a previous engine thread, then clear the old console log before
            // Xash3D opens it with -log. This prevents stale output appearing in a
            // newly started server session.
            NativeServer.nativeStop();
            try (FileOutputStream ignored = new FileOutputStream(logFile, false)) {
                // Truncate the existing log atomically from the app's point of view.
            }
            nativeStarted = NativeServer.nativeStart(
                    engineLibrary.getAbsolutePath(),
                    gamePath.baseDirectory,
                    getFilesDir().getAbsolutePath(),
                    arguments.toArray(new String[0]));

            if (!nativeStarted) {
                failAndStop(startId, "Dedicated Engine 启动失败；请检查 " + logFile.getAbsolutePath());
                return START_NOT_STICKY;
            }

            acquireServerWakeLock();
            acquireMulticastLock();
            setNotificationText("Dedicated Engine 已启动，正在初始化 Gunmod");
            mainHandler.removeCallbacks(engineMonitor);
            mainHandler.postDelayed(engineMonitor, 2000);
            return START_STICKY;
        } catch (IOException e) {
            failAndStop(startId, e.getMessage());
            return START_NOT_STICKY;
        } catch (Throwable e) {
            failAndStop(startId, "Native Runtime 错误：" + e);
            return START_NOT_STICKY;
        }
    }

    private static List<String> parseExtraArguments(String input) {
        List<String> result = new ArrayList<>();
        if (input == null || input.trim().isEmpty()) return result;
        StringBuilder token = new StringBuilder();
        boolean quoted = false, escaping = false, tokenStarted = false;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '\0')
                throw new IllegalArgumentException("参数中不能包含空字符");
            if (ch == '\n' || ch == '\r') {
                if (quoted) throw new IllegalArgumentException("双引号内不能换行");
                if (tokenStarted) {
                    addExtraArgument(result, token.toString());
                    token.setLength(0);
                    tokenStarted = false;
                }
                continue;
            }
            if (escaping) { token.append(ch); escaping = false; tokenStarted = true; }
            else if (ch == '\\') { escaping = true; tokenStarted = true; }
            else if (ch == '"') { quoted = !quoted; tokenStarted = true; }
            else if (Character.isWhitespace(ch) && !quoted) {
                if (tokenStarted) { addExtraArgument(result, token.toString()); token.setLength(0); tokenStarted = false; }
            } else { token.append(ch); tokenStarted = true; }
        }
        if (escaping) token.append('\\');
        if (quoted) throw new IllegalArgumentException("双引号没有闭合");
        if (tokenStarted) addExtraArgument(result, token.toString());
        return result;
    }

    private static void addExtraArgument(List<String> result, String value) {
        if (value.isEmpty()) return;
        String normalized = value.toLowerCase(Locale.ROOT);
        String[] reserved = {"-rodir", "-game", "-dll", "-port", "-maxplayers", "-log", "-dev",
                "+map", "+coop", "+deathmatch", "+hostname", "+sv_lan", "+sv_password"};
        for (String option : reserved) {
            if (normalized.equals(option) || normalized.startsWith(option + "="))
                throw new IllegalArgumentException("参数 " + value + " 已由设置页面管理");
        }
        result.add(value);
    }
    private void acquireServerWakeLock() {
        PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
        if (manager == null) return;
        if (wakeLock == null) {
            wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "XashDS:DedicatedServer");
            wakeLock.setReferenceCounted(false);
        }
        if (!wakeLock.isHeld()) wakeLock.acquire();
    }

    private void releaseServerWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
    }

    private void acquireMulticastLock() {
        WifiManager manager = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (manager == null) return;
        if (multicastLock == null) {
            multicastLock = manager.createMulticastLock("XashDS:LAN");
            multicastLock.setReferenceCounted(false);
        }
        if (!multicastLock.isHeld()) multicastLock.acquire();
    }

    private void releaseMulticastLock() {
        if (multicastLock != null && multicastLock.isHeld()) multicastLock.release();
        multicastLock = null;
    }

    private void failAndStop(int startId, String reason) {
        notificationOngoing = false;
        setNotificationText("启动失败：" + reason);
        stopForeground(STOP_FOREGROUND_DETACH);
        stopSelf(startId);
    }

    private void setNotificationText(String text) {
        notificationText = text;
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                .putString(MainActivity.KEY_SERVER_STATE, text).apply();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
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
                .setContentText(notificationText)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setOngoing(notificationOngoing);
        return builder.build();
    }

    @Override
    public void onDestroy() {
        mainHandler.removeCallbacks(engineMonitor);
        if (nativeStarted) {
            try {
                NativeServer.nativeStop();
            } catch (Throwable ignored) {
                // Process teardown must continue even if native shutdown failed.
            }
            nativeStarted = false;
            getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                    .putString(MainActivity.KEY_SERVER_STATE, "服务器已停止").apply();
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.cancel(NOTIFICATION_ID);
        }
        releaseServerWakeLock();
        releaseMulticastLock();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
