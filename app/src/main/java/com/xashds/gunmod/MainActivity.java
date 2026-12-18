package com.xashds.gunmod;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    static final String PREFS = "xashds_settings";
    static final String KEY_TREE_URI = "game_tree_uri";
    static final String KEY_GAME_SUBFOLDER = "game_subfolder";
    static final int REQUEST_TREE = 4101;
    static final int REQUEST_PICK_FOLDER = 4102;

    private static final int BG = 0xFF0B0E10;
    private static final int PANEL = 0xFF151B20;
    private static final int TEXT = 0xFFE8EDF1;
    private static final int MUTED = 0xFF98A5AE;
    private static final int ACCENT = 0xFF4DA3FF;

    private TextView directoryValue;
    private TextView engineState;
    private Button startButton;
    private boolean serviceRequested;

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
        setContentView(root);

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
        root.addView(sectionTitle("服务器"));

        engineState = label("引擎尚未集成 — 当前版本仅包含管理界面骨架", 12, 0xFFFFC477);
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
        root.addView(label("Xash3D Dedicated Engine 与 Gunmod server .so 将作为应用内置 Native Runtime。", 10, MUTED));
        refreshDirectory();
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

    private void startServerService() {
        Uri tree = getSelectedTree();
        if (tree == null) {
            Toast.makeText(this, "请先选择游戏资源目录", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(this, DedicatedServerService.class);
        intent.setAction(DedicatedServerService.ACTION_START);
        intent.putExtra(DedicatedServerService.EXTRA_TREE_URI, tree.toString());
        intent.putExtra(DedicatedServerService.EXTRA_SUBFOLDER,
                getPreferencesStore().getString(KEY_GAME_SUBFOLDER, ""));
        try {
            startForegroundService(intent);
            engineState.setText("管理服务已启动；Dedicated Engine 尚未接入，当前不会启动真实游戏服务器。");
            Toast.makeText(this, "服务管理骨架已启动（尚无游戏引擎）", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "启动失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void stopServerService() {
        Intent intent = new Intent(this, DedicatedServerService.class);
        stopService(intent);
        engineState.setText("服务已停止");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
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
