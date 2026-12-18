package com.xashds.gunmod;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.documentfile.provider.DocumentFile;

import java.util.Arrays;
import java.util.Comparator;

public class GameFolderPickerActivity extends Activity {
    public static final String EXTRA_TREE_URI = "tree_uri";
    public static final String RESULT_RELATIVE_PATH = "relative_path";

    private static final int BG = 0xFF0B0E10;
    private static final int ROW = 0xFF151B20;
    private static final int TEXT = 0xFFE8EDF1;
    private static final int MUTED = 0xFF98A5AE;
    private static final int ACCENT = 0xFF4DA3FF;

    private DocumentFile root;
    private DocumentFile current;
    private String relativePath = "";
    private LinearLayout entries;
    private TextView breadcrumb;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        String raw = getIntent().getStringExtra(EXTRA_TREE_URI);
        if (raw == null) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        root = DocumentFile.fromTreeUri(this, android.net.Uri.parse(raw));
        if (root == null || !root.isDirectory()) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        current = root;
        render();
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTextColor(TEXT);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF29333B));
        button.setMinHeight(dp(46));
        return button;
    }

    private void render() {
        LinearLayout base = new LinearLayout(this);
        base.setOrientation(LinearLayout.VERTICAL);
        base.setPadding(dp(16), dp(18), dp(16), dp(14));
        base.setBackgroundColor(BG);
        setContentView(base);

        base.addView(text("选择游戏目录", 20, TEXT));
        breadcrumb = text("", 11, MUTED);
        LinearLayout.LayoutParams crumbParams = new LinearLayout.LayoutParams(-1, -2);
        crumbParams.topMargin = dp(8);
        base.addView(breadcrumb, crumbParams);

        LinearLayout actions = new LinearLayout(this);
        Button up = button("上一级");
        Button choose = button("选择当前目录");
        actions.addView(up, new LinearLayout.LayoutParams(0, dp(48), 1));
        actions.addView(choose, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, -2);
        actionParams.topMargin = dp(12);
        base.addView(actions, actionParams);
        up.setOnClickListener(v -> goUp());
        choose.setOnClickListener(v -> selectCurrent());

        ScrollView scroll = new ScrollView(this);
        entries = new LinearLayout(this);
        entries.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(entries);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollParams.topMargin = dp(12);
        base.addView(scroll, scrollParams);
        populate();
    }

    private void populate() {
        breadcrumb.setText(relativePath.isEmpty() ? "已授权目录 / 根目录" : "已授权目录 / " + relativePath);
        entries.removeAllViews();

        DocumentFile[] children = current.listFiles();
        Arrays.sort(children, new Comparator<DocumentFile>() {
            @Override
            public int compare(DocumentFile a, DocumentFile b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName()));
            }
        });

        for (DocumentFile child : children) {
            if (!child.isDirectory()) continue;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(15), dp(12), dp(15));
            row.setBackgroundColor(ROW);
            TextView name = text("▰   " + child.getName(), 14, TEXT);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            TextView arrow = text("›", 22, MUTED);
            row.addView(arrow);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(2);
            entries.addView(row, rowParams);
            row.setOnClickListener(v -> {
                current = child;
                relativePath = relativePath.isEmpty() ? child.getName() : relativePath + "/" + child.getName();
                populate();
            });
        }

        if (entries.getChildCount() == 0) {
            TextView empty = text("此目录没有子文件夹", 12, MUTED);
            empty.setPadding(dp(12), dp(18), 0, 0);
            entries.addView(empty);
        }
    }

    private void goUp() {
        if (relativePath.isEmpty()) return;
        int slash = relativePath.lastIndexOf('/');
        relativePath = slash < 0 ? "" : relativePath.substring(0, slash);
        current = root;
        if (!relativePath.isEmpty()) {
            for (String segment : relativePath.split("/")) {
                DocumentFile next = current.findFile(segment);
                if (next == null || !next.isDirectory()) {
                    relativePath = "";
                    current = root;
                    break;
                }
                current = next;
            }
        }
        populate();
    }

    private void selectCurrent() {
        Intent result = new Intent();
        result.putExtra(RESULT_RELATIVE_PATH, relativePath);
        setResult(RESULT_OK, result);
        finish();
    }
}
