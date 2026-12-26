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
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.text.InputType;
import android.widget.*;
import androidx.documentfile.provider.DocumentFile;
import java.io.File;
import java.io.RandomAccessFile;

public class MainActivity extends Activity {
    static final String PREFS = "xashds_settings";
    static final String KEY_TREE_URI = "game_tree_uri";
    static final String KEY_GAME_SUBFOLDER = "game_subfolder";
    static final String KEY_SERVER_STATE = "server_state";
    static final String KEY_SERVER_MAP = "server_map";
    static final String KEY_SERVER_PORT = "server_port";
    static final String KEY_MAX_PLAYERS = "max_players";
    static final String KEY_COOP_MODE = "coop_mode";
    static final String KEY_HOSTNAME = "server_hostname";
    static final String KEY_PASSWORD = "server_password";
    static final String KEY_LAN = "server_lan";
    static final String KEY_LOG_LEVEL = "server_log_level";
    static final String KEY_EXTRA_ARGS = "extra_engine_args";
    static final int REQUEST_FOLDER_ACCESS = 4103;
    static final int REQUEST_NOTIFICATIONS = 4104;
    static final int REQUEST_SERVER_ACCESS = 4105;
    private boolean pendingFolderPicker;
    private boolean pendingServerStart;

    static DocumentFile gameRoot(android.content.Context context) {
        File storage = Environment.getExternalStorageDirectory();
        return storage != null && storage.isDirectory() ? DocumentFile.fromFile(storage) : null;
    }

    private static final int BG=0xFF0B0E10, SURFACE=0xFF12171B, LINE=0xFF232B31;
    private static final int TEXT=0xFFE6EAED, MUTED=0xFF9AA5AD, BLUE=0xFF2D9CFF;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView console, stateLabel;
    private ScrollView consoleScroll;
    private long logOffset = 0;
    private long lastLogLength = 0;
    private boolean settingsVisible = false;
    private EditText mapInput, portInput, playersInput, hostnameInput, passwordInput, logLevelInput, extraArgsInput;
    private CheckBox coopToggle, lanToggle;
    private TextView folderValue;

    private final Runnable logReader = new Runnable() {
        @Override public void run() {
            if (!settingsVisible && console != null) {
                if (stateLabel != null) stateLabel.setText(prefs().getString(KEY_SERVER_STATE, "服务器未启动"));
                readNewLog();
            }
            handler.postDelayed(this, 650);
        }
    };

    int dp(float v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        renderConsole();
        handler.post(logReader);
    }

    @Override protected void onResume() {
        super.onResume();
        if (stateLabel != null) stateLabel.setText(prefs().getString(KEY_SERVER_STATE, "服务器未启动"));
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(logReader);
        super.onDestroy();
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        return t;
    }

    private Button button(String s, boolean primary) {
        Button b=new Button(this); b.setText(s); b.setTextSize(13); b.setAllCaps(false);
        b.setTextColor(primary?BG:TEXT);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary?BLUE:0xFF1B2227));
        b.setMinHeight(dp(44)); return b;
    }

    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout.LayoutParams lp(int w,int h) { return new LinearLayout.LayoutParams(w,h); }

    private void toolbar(LinearLayout root, boolean settings) {
        LinearLayout bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(settings?"设置":"XASHDS",22,TEXT,true);
        title.setLetterSpacing(.04f); bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button action=button(settings?"返回":"⚙",false);
        action.setMinWidth(dp(48)); action.setTextSize(settings?13:20);
        bar.addView(action,lp(dp(settings?72:52),dp(44)));
        action.setOnClickListener(v->{ if(settings) renderConsole(); else renderSettings(); });
        root.addView(bar);
        View line=new View(this); line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p=lp(-1,dp(1)); p.topMargin=dp(8); p.bottomMargin=dp(10); root.addView(line,p);
    }

    private void renderConsole() {
        settingsVisible=false;
        LinearLayout root=column(); root.setPadding(dp(14),dp(12),dp(14),dp(10)); root.setBackgroundColor(BG);
        setContentView(root); toolbar(root,false);
        TextView sub=text("GUNMOD  /  XASH3D DEDICATED SERVER",9,BLUE,false);
        sub.setLetterSpacing(.13f); root.addView(sub);
        LinearLayout controls=new LinearLayout(this); controls.setGravity(Gravity.CENTER_VERTICAL);
        Button start=button("启动服务器",true), stop=button("停止服务器",false);
        controls.addView(start,new LinearLayout.LayoutParams(0,dp(46),1));
        LinearLayout.LayoutParams sp= new LinearLayout.LayoutParams(0,dp(46),1); sp.leftMargin=dp(8);
        controls.addView(stop,sp);
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.topMargin=dp(10); root.addView(controls,cp);
        start.setOnClickListener(v->startServerService());
        stop.setOnClickListener(v->stopServerService());

        LinearLayout status=new LinearLayout(this); status.setGravity(Gravity.CENTER_VERTICAL);
        View dot=new View(this); dot.setBackgroundColor(0xFF73D5AA);
        status.addView(dot,lp(dp(6),dp(6)));
        stateLabel=text(prefs().getString(KEY_SERVER_STATE,"服务器未启动"),11,MUTED,false);
        LinearLayout.LayoutParams st=lp(0,-2); st.weight=1; st.leftMargin=dp(8); status.addView(stateLabel,st);
        LinearLayout.LayoutParams statusP=lp(-1,dp(34)); statusP.topMargin=dp(4); root.addView(status,statusP);

        consoleScroll=new ScrollView(this); consoleScroll.setFillViewport(false);
        console=new TextView(this); console.setTextColor(0xFFB8C8D0); console.setTextSize(11);
        console.setTypeface(Typeface.MONOSPACE); console.setTextIsSelectable(true);
        console.setPadding(dp(10),dp(10),dp(10),dp(10));
        console.setBackgroundColor(0xFF080B0D);
        consoleScroll.addView(console);
        LinearLayout.LayoutParams out=lp(-1,0); out.weight=1; out.topMargin=dp(4); root.addView(consoleScroll,out);
        TextView footer=text("Xash3D Dedicated Console  ·  Gunmod server runtime",9,0xFF65717A,false);
        LinearLayout.LayoutParams fp=lp(-1,-2); fp.topMargin=dp(7); root.addView(footer,fp);
        readNewLog();
    }

    private void renderSettings() {
        settingsVisible=true;
        LinearLayout root=column(); root.setPadding(dp(16),dp(12),dp(16),dp(12)); root.setBackgroundColor(BG);
        setContentView(root); toolbar(root,true);
        ScrollView scroll=new ScrollView(this); LinearLayout body=column(); scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        addSection(body,"游戏目录");
        folderValue=text(selectedFolderLabel(),11,MUTED,false);
        body.addView(folderValue,lp(-1,-2));
        Button choose=button("选择游戏文件夹",false);
        LinearLayout.LayoutParams chooseP=lp(-1,dp(46)); chooseP.topMargin=dp(8); body.addView(choose,chooseP);
        choose.setOnClickListener(v->openFolderPicker());

        addSection(body,"服务器");
        mapInput=field(prefs().getString(KEY_SERVER_MAP,"c0a0"),InputType.TYPE_CLASS_TEXT);
        addField(body,"启动地图",mapInput);
        portInput=field(prefs().getString(KEY_SERVER_PORT,"27015"),InputType.TYPE_CLASS_NUMBER);
        addField(body,"服务器端口",portInput);
        playersInput=field(prefs().getString(KEY_MAX_PLAYERS,"8"),InputType.TYPE_CLASS_NUMBER);
        addField(body,"最大玩家数（1–32）",playersInput);
        hostnameInput=field(prefs().getString(KEY_HOSTNAME,"XashDS-Gunmod"),InputType.TYPE_CLASS_TEXT);
        addField(body,"服务器名称",hostnameInput);
        passwordInput=field(prefs().getString(KEY_PASSWORD,""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addField(body,"服务器密码（留空则不设密码）",passwordInput);

        coopToggle=check("Co-op 模式",prefs().getBoolean(KEY_COOP_MODE,true)); body.addView(coopToggle);
        lanToggle=check("仅 LAN 服务器",prefs().getBoolean(KEY_LAN,true)); body.addView(lanToggle);
        logLevelInput=field(prefs().getString(KEY_LOG_LEVEL,"2"),InputType.TYPE_CLASS_NUMBER);
        addField(body,"控制台日志详细等级（0–5）",logLevelInput);
        extraArgsInput=field(prefs().getString(KEY_EXTRA_ARGS,""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        extraArgsInput.setSingleLine(false);
        extraArgsInput.setMinLines(2);
        extraArgsInput.setGravity(Gravity.TOP|Gravity.START);
        TextView extraLabel=text("附加引擎启动参数（支持双引号与换行，可留空）",11,MUTED,false);
        LinearLayout.LayoutParams extraLabelParams=lp(-1,-2); extraLabelParams.topMargin=dp(8); body.addView(extraLabel,extraLabelParams);
        body.addView(extraArgsInput,lp(-1,dp(82)));

        TextView note=text("原版 XashDS 的命令行/游戏目录配置在这里对应为原生 ARM64 Dedicated Engine 的服务器参数。此版本不需要旧版 x86/QEMU 翻译器。",10,MUTED,false);
        LinearLayout.LayoutParams np=lp(-1,-2); np.topMargin=dp(16); body.addView(note,np);
        Button save=button("保存设置",true);
        LinearLayout.LayoutParams saveP=lp(-1,dp(48)); saveP.topMargin=dp(18); body.addView(save,saveP);
        save.setOnClickListener(v->saveSettings());
    }

    private void addSection(LinearLayout parent,String title) {
        TextView t=text(title,14,TEXT,true); LinearLayout.LayoutParams p=lp(-1,-2);
        p.topMargin=dp(14); p.bottomMargin=dp(7); parent.addView(t,p);
        View line=new View(this); line.setBackgroundColor(LINE); parent.addView(line,lp(-1,dp(1)));
    }
    private EditText field(String value,int type) {
        EditText e=new EditText(this); e.setSingleLine(true); e.setText(value); e.setTextSize(14);
        e.setTextColor(TEXT); e.setHintTextColor(MUTED); e.setInputType(type);
        e.setPadding(dp(10),dp(5),dp(10),dp(5)); e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));
        return e;
    }
    private void addField(LinearLayout parent,String title,EditText e) {
        TextView t=text(title,11,MUTED,false); LinearLayout.LayoutParams p=lp(-1,-2);
        p.topMargin=dp(8); parent.addView(t,p); parent.addView(e,lp(-1,dp(46)));
    }
    private CheckBox check(String title,boolean checked) {
        CheckBox c=new CheckBox(this); c.setText(title); c.setTextColor(TEXT); c.setChecked(checked);
        c.setButtonTintList(android.content.res.ColorStateList.valueOf(BLUE)); return c;
    }

    private void saveSettings() {
        String map=mapInput.getText().toString().trim(), port=portInput.getText().toString().trim();
        String players=playersInput.getText().toString().trim(), host=hostnameInput.getText().toString().trim();
        String pass=passwordInput.getText().toString(), level=logLevelInput.getText().toString().trim();
        String extraArgs=extraArgsInput.getText().toString();
        int p,n,d;
        try { p=Integer.parseInt(port); n=Integer.parseInt(players); d=Integer.parseInt(level); }
        catch(NumberFormatException e) { toast("端口、玩家数和日志等级必须是数字"); return; }
        if(!map.matches("[A-Za-z0-9_-]{1,63}")) { toast("地图名格式无效"); return; }
        if(p<1||p>65535||n<1||n>32||(coopToggle.isChecked()&&n<2)||d<0||d>5) {
            toast("端口、玩家数或日志等级超出范围"); return;
        }
        if(host.isEmpty()||host.length()>64||pass.length()>32) { toast("服务器名称不能为空且不超过 64 字符；密码最多 32 字符"); return; }
        prefs().edit().putString(KEY_SERVER_MAP,map).putString(KEY_SERVER_PORT,port)
                .putString(KEY_MAX_PLAYERS,players).putString(KEY_HOSTNAME,host)
                .putString(KEY_PASSWORD,pass).putBoolean(KEY_COOP_MODE,coopToggle.isChecked())
                .putBoolean(KEY_LAN,lanToggle.isChecked()).putString(KEY_LOG_LEVEL,level)
                .putString(KEY_EXTRA_ARGS,extraArgs).apply();
        toast("设置已保存"); renderConsole();
    }

    private void openFolderPicker() {
        if(Build.VERSION.SDK_INT<30 && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) {
            pendingFolderPicker=true;
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},REQUEST_FOLDER_ACCESS);
            return;
        }
        if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()) {
            pendingFolderPicker=true;
            try { startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:"+getPackageName())),REQUEST_FOLDER_ACCESS); }
            catch(Exception e) { pendingFolderPicker=false; toast("无法打开文件访问权限设置："+e.getMessage()); }
            return;
        }
        launchFolderPicker();
    }

    private void launchFolderPicker() {
        pendingFolderPicker=false;
        Intent i=new Intent(this,GameFolderPickerActivity.class);
        i.putExtra("mode","folder");
        i.putExtra("start_path",prefs().getString(KEY_GAME_SUBFOLDER,""));
        startActivityForResult(i,GameFolderPickerActivity.REQUEST_CODE);
    }

    private String selectedFolderLabel() {
        String rel=prefs().getString(KEY_GAME_SUBFOLDER,"");
        if(rel.isEmpty()) return "尚未选择游戏文件夹";
        return new File(Environment.getExternalStorageDirectory(),rel).getAbsolutePath();
    }

    private void startServerService() {
        String rel=prefs().getString(KEY_GAME_SUBFOLDER,"");
        if(rel.isEmpty()) { toast("请先在设置中选择游戏文件夹"); renderSettings(); return; }
        if(!ensureNativeStorageAccess()) return;
        Intent i=new Intent(this,DedicatedServerService.class); i.setAction(DedicatedServerService.ACTION_START);
        i.putExtra(DedicatedServerService.EXTRA_TREE_URI,Uri.fromFile(Environment.getExternalStorageDirectory()).toString());
        i.putExtra(DedicatedServerService.EXTRA_SUBFOLDER,rel);
        try {
            logOffset=0;
            lastLogLength=0;
            if(console!=null) console.setText("");
            prefs().edit().putString(KEY_SERVER_STATE,"正在启动 Xash3D Dedicated Server…").apply();
            startForegroundService(i);
            if(stateLabel!=null) stateLabel.setText("正在启动 Xash3D Dedicated Server…");
        } catch(Exception e) { toast("启动失败："+e.getMessage()); }
    }
    private void stopServerService() {
        stopService(new Intent(this,DedicatedServerService.class));
        prefs().edit().putString(KEY_SERVER_STATE,"服务器已停止").apply();
        if(stateLabel!=null) stateLabel.setText("服务器已停止");
    }

    private boolean ensureNativeStorageAccess() {
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            pendingServerStart=true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQUEST_NOTIFICATIONS); return false;
        }
        if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()) {
            pendingServerStart=true;
            try { startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:"+getPackageName())),REQUEST_SERVER_ACCESS); }
            catch(Exception e) { pendingServerStart=false; toast("无法打开文件访问设置："+e.getMessage()); }
            return false;
        }
        if(Build.VERSION.SDK_INT<30&&checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED) {
            pendingServerStart=true;
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},REQUEST_SERVER_ACCESS); return false;
        }
        return true;
    }

    private void readNewLog() {
        File f=new File(getFilesDir(),"xashds.log");
        if(!f.isFile()) return;
        try(RandomAccessFile raf=new RandomAccessFile(f,"r")) {
            long len=raf.length();
            if(len<logOffset) logOffset=0;
            if(len==lastLogLength&&len==logOffset) return;
            if(logOffset==0&&len>180000) logOffset=len-180000;
            raf.seek(logOffset); byte[] data=new byte[(int)Math.min(60000,len-logOffset)];
            int count=raf.read(data); if(count<=0)return;
            logOffset+=count; lastLogLength=len;
            String chunk=new String(data,0,count,java.nio.charset.StandardCharsets.UTF_8);
            if(console!=null) {
                if(console.length()>180000) console.setText(console.getText().subSequence(Math.max(0,console.length()-90000),console.length()));
                console.append(chunk);
                consoleScroll.post(()->consoleScroll.fullScroll(View.FOCUS_DOWN));
            }
        } catch(Exception ignored) { }
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    @Override public void onBackPressed() {
        if (settingsVisible) { renderConsole(); return; }
        super.onBackPressed();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(request,permissions,grantResults);
        boolean granted=grantResults.length>0 && grantResults[0]==PackageManager.PERMISSION_GRANTED;
        if(request==REQUEST_FOLDER_ACCESS) {
            if(granted) launchFolderPicker(); else toast("没有存储权限，无法选择游戏文件夹");
        } else if(request==REQUEST_SERVER_ACCESS || request==REQUEST_NOTIFICATIONS) {
            if(granted && pendingServerStart) { pendingServerStart=false; startServerService(); }
            else if(!granted) { pendingServerStart=false; toast("缺少启动服务器所需的权限"); }
        }
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==REQUEST_FOLDER_ACCESS) {
            if(Build.VERSION.SDK_INT<30||Environment.isExternalStorageManager()) {
                if(pendingFolderPicker) launchFolderPicker();
            } else { pendingFolderPicker=false; toast("没有授予文件访问权限"); }
            return;
        }
        if(request==REQUEST_SERVER_ACCESS) {
            if(Build.VERSION.SDK_INT<30||Environment.isExternalStorageManager()) {
                if(pendingServerStart) { pendingServerStart=false; startServerService(); }
            } else { pendingServerStart=false; toast("没有授予文件访问权限"); }
            return;
        }
        if(request==GameFolderPickerActivity.REQUEST_CODE&&result==RESULT_OK&&data!=null) {
            String rel=data.getStringExtra("folder_path");
            if(rel!=null) prefs().edit().putString(KEY_GAME_SUBFOLDER,rel).apply();
            if(folderValue!=null) folderValue.setText(selectedFolderLabel());
        }
    }
}
