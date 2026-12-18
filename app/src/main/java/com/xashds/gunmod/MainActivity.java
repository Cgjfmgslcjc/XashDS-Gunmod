package com.xashds.gunmod;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    static final String PREFS = "xashds_settings";
    static final String KEY_TREE_URI = "game_tree_uri";
    static final String KEY_GAME_SUBFOLDER = "game_subfolder";
    static final String KEY_SERVER_STATE = "server_state";
    static final String KEY_SERVER_MAP = "server_map";
    static final String KEY_SERVER_PORT = "server_port";
    static final String KEY_MAX_PLAYERS = "max_players";
    static final String KEY_COOP_MODE = "coop_mode";
    private static final String KEY_NOTIFICATION_REQUESTED = "notification_permission_requested";
    static final int REQUEST_TREE = 4101;
    static final int REQUEST_PICK_FOLDER = 4102;
    static final int REQUEST_ALL_FILES = 4103;
    static final int REQUEST_NOTIFICATIONS = 4104;

    private static final int BG = 0xFF0B0E10;
    private static final int PANEL = 0xFF151B20;
    private static final int TEXT = 0xFFE8EDF1;
    private static final int MUTED = 0xFF98A5AE;
    private static final int ACCENT = 0xFF4DA3FF;

    private TextView directoryValue;
    private TextView engineState;
    private Button startButton;
    private EditText mapInput;
    private EditText portInput;
    private EditText maxPlayersInput;
    private CheckBox coopToggle;

    int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (engineState != null) {
            String status = getPreferencesStore().getString(KEY_SERVER_STATE, null);
            if (status != null) engineState.setText(status);
        }
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button action(String value, boolean primary) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(primary ? BG : TEXT);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? ACCENT : 0xFF29333B));
        button.setMinHeight(dp(48));
        return button;
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(20));
        root.setBackgroundColor(BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("XASHDS", 28, TEXT));
        TextView subtitle = label("GUNMOD  /  ANDROID DEDICATED SERVER", 10, ACCENT);
        subtitle.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(5);
        root.addView(subtitle, subtitleParams);

        addDivider(root, 22, 20);
        root.addView(sectionTitle("游戏资源目录"));

        directoryValue = label("", 12, MUTED);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(-1, -2);
        valueParams.topMargin = dp(10);
        root.addView(directoryValue, valueParams);

        Button choose = action("选择资源目录", false);
        LinearLayout.LayoutParams chooseParams = new LinearLayout.LayoutParams(-1, -2);
        chooseParams.topMargin = dp(12);
        root.addView(choose, chooseParams);
        choose.setOnClickListener(v -> openSystemTreePicker());

        Button browse = action("浏览所选目录", false);
        LinearLayout.LayoutParams browseParams = new LinearLayout.LayoutParams(-1, -2);
        browseParams.topMargin = dp(8);
        root.addView(browse, browseParams);
        browse.setOnClickListener(v -> openCustomPicker());

        addDivider(root, 24, 20);
        root.addView(sectionTitle("服务器参数"));

        mapInput = inputField(getPreferencesStore().getString(KEY_SERVER_MAP, "c0a0"), InputType.TYPE_CLASS_TEXT);
        addInput(root, "地图名", mapInput);

        portInput = inputField(getPreferencesStore().getString(KEY_SERVER_PORT, "27015"), InputType.TYPE_CLASS_NUMBER);
        addInput(root, "端口", portInput);

        maxPlayersInput = inputField(getPreferencesStore().getString(KEY_MAX_PLAYERS, "8"), InputType.TYPE_CLASS_NUMBER);
        addInput(root, "最大玩家数（1–32）", maxPlayersInput);

        coopToggle = new CheckBox(this);
        coopToggle.setText("Co-op 模式");
        coopToggle.setTextColor(TEXT);
        coopToggle.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        coopToggle.setChecked(getPreferencesStore().getBoolean(KEY_COOP_MODE, true));
        root.addView(coopToggle, new LinearLayout.LayoutParams(-1, dp(48)));

        addDivider(root, 12, 12);
        root.addView(sectionTitle("服务器状态"));

        engineState = label("Dedicated ARM64 Runtime 将由构建流程内置；启动前需要授权原生文件访问。", 12, 0xFFFFC477);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, -2);
        stateParams.topMargin = dp(12);
        root.addView(engineState, stateParams);

        startButton = action("启动服务器", true);
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(-1, -2);
        startParams.topMargin = dp(16);
        root.addView(startButton, startParams);
        startButton.setOnClickListener(v -> startServerService());

        Button stop = action("停止服务器", false);
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(-1, -2);
        stopParams.topMargin = dp(8);
        root.addView(stop, stopParams);
        stop.setOnClickListener(v -> stopServerService());

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));
        addDivider(root, 12, 10);
        root.addView(label("服务端仅加载 Dedicated Engine 与 Gunmod server .so，不包含客户端游戏库。", 10, MUTED));
        refreshDirectory();
    }

    private EditText inputField(String value, int inputType) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(value);
        input.setTextSize(14);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setInputType(inputType);
        input.setPadding(dp(12), dp(8), dp(12), dp(8));
        input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        input.setMinHeight(dp(44));
        return input;
    }

    private void addInput(LinearLayout parent, String title, EditText input) {
        TextView caption = label(title, 11, MUTED);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, -2);
        captionParams.topMargin = dp(8);
        parent.addView(caption, captionParams);
        parent.addView(input, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private TextView sectionTitle(String text) {
        TextView title = label(text, 15, TEXT);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return title;
    }

    private void addDivider(LinearLayout root, int top, int bottom) {
        View line = new View(this);
        line.setBackgroundColor(0xFF283139);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(top);
        params.bottomMargin = dp(bottom);
        root.addView(line, params);
    }

    private void openSystemTreePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_TREE);
    }

    private void openCustomPicker() {
        Uri tree = getSelectedTree();
        if (tree == null) {
            Toast.makeText(this, "请先选择游戏资源目录", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, GameFolderPickerActivity.class);
        intent.putExtra(GameFolderPickerActivity.EXTRA_TREE_URI, tree.toString());
        startActivityForResult(intent, REQUEST_PICK_FOLDER);
    }

    private Uri getSelectedTree() {
        String value = getPreferencesStore().getString(KEY_TREE_URI, null);
        return value == null ? null : Uri.parse(value);
    }

    private SharedPreferences getPreferencesStore() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void refreshDirectory() {
        Uri uri = getSelectedTree();
        directoryValue.setText(uri == null
                ? "尚未选择目录"
                : "已授权目录：\n" + uri);
    }

    private boolean ensureNativeStorageAccess() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferencesStore().getBoolean(KEY_NOTIFICATION_REQUESTED, false)) {
            getPreferencesStore().edit().putBoolean(KEY_NOTIFICATION_REQUESTED, true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            Toast.makeText(this, "请允许通知，以便在后台运行时显示服务器状态；拒绝后仍可启动服务器。", Toast.LENGTH_LONG).show();
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    Intent settings = new Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivityForResult(settings, REQUEST_ALL_FILES);
                } catch (Exception e) {
                    Toast.makeText(this, "无法打开所有文件访问设置：" + e.getMessage(), Toast.LENGTH_LONG).show();
                }
                Toast.makeText(this, "Xash3D 使用原生文件系统读取地图和资源，需要允许此应用访问所有文件。", Toast.LENGTH_LONG).show();
                return false;
            }
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQUEST_ALL_FILES);
            return false;
        }
        return true;
    }

    private void startServerService() {
        Uri tree = getSelectedTree();
        if (tree == null) {
            Toast.makeText(this, "请先选择游戏资源目录", Toast.LENGTH_LONG).show();
            return;
        }
        if (!ensureNativeStorageAccess()) return;

        String map = mapInput.getText().toString().trim();
        String portText = portInput.getText().toString().trim();
        String maxPlayersText = maxPlayersInput.getText().toString().trim();
        if (!map.matches("[A-Za-z0-9_-]{1,63}")) {
            Toast.makeText(this, "地图名只能包含字母、数字、下划线和连字符", Toast.LENGTH_LONG).show();
            return;
        }

        int port;
        int maxPlayers;
        try {
            port = Integer.parseInt(portText);
            maxPlayers = Integer.parseInt(maxPlayersText);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "端口和最大玩家数必须是数字", Toast.LENGTH_LONG).show();
            return;
        }
        if (port < 1 || port > 65535) {
            Toast.makeText(this, "端口范围必须是 1–65535", Toast.LENGTH_LONG).show();
            return;
        }
        if (maxPlayers < 1 || maxPlayers > 32) {
            Toast.makeText(this, "最大玩家数范围必须是 1–32", Toast.LENGTH_LONG).show();
            return;
        }
        if (coopToggle.isChecked() && maxPlayers < 2) {
            Toast.makeText(this, "Co-op 模式至少需要 2 个玩家位", Toast.LENGTH_LONG).show();
            return;
        }

        getPreferencesStore().edit()
                .putString(KEY_SERVER_MAP, map)
                .putString(KEY_SERVER_PORT, Integer.toString(port))
                .putString(KEY_MAX_PLAYERS, Integer.toString(maxPlayers))
                .putBoolean(KEY_COOP_MODE, coopToggle.isChecked())
                .apply();

        Intent intent = new Intent(this, DedicatedServerService.class);
        intent.setAction(DedicatedServerService.ACTION_START);
        intent.putExtra(DedicatedServerService.EXTRA_TREE_URI, tree.toString());
        intent.putExtra(DedicatedServerService.EXTRA_SUBFOLDER,
                getPreferencesStore().getString(KEY_GAME_SUBFOLDER, ""));
        try {
            getPreferencesStore().edit().putString(KEY_SERVER_STATE, "正在启动 Xash3D Dedicated Server…").apply();
            startForegroundService(intent);
            engineState.setText("正在启动 Xash3D Dedicated Server…");
            Toast.makeText(this, "正在启动独立服务器", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "启动失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void stopServerService() {
        Intent intent = new Intent(this, DedicatedServerService.class);
        stopService(intent);
        getPreferencesStore().edit().putString(KEY_SERVER_STATE, "服务器已停止").apply();
        engineState.setText("服务器已停止");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ALL_FILES) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()) {
                Toast.makeText(this, "原生文件访问权限已授予；再次点击启动服务器。", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQUEST_TREE) {
            Uri uri = data.getData();
            if (uri == null) return;
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try {
                getContentResolver().takePersistableUriPermission(uri, flags);
                getPreferencesStore().edit().putString(KEY_TREE_URI, uri.toString()).apply();
                refreshDirectory();
            } catch (SecurityException e) {
                Toast.makeText(this, "无法保留目录授权：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_PICK_FOLDER) {
            String relative = data.getStringExtra(GameFolderPickerActivity.RESULT_RELATIVE_PATH);
            if (relative != null) {
                getPreferencesStore().edit().putString(KEY_GAME_SUBFOLDER, relative).apply();
                refreshDirectory();
                Toast.makeText(this, "已选择：" + (relative.isEmpty() ? "授权目录根目录" : relative), Toast.LENGTH_SHORT).show();
            }
        }
    }
}
