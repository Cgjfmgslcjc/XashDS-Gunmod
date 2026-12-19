package com.xashds.gunmod;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.documentfile.provider.DocumentFile;
import java.io.File;
import java.util.Arrays;
import java.util.Comparator;

public class GameFolderPickerActivity extends Activity {
    public static final String EXTRA_TREE_URI="tree_uri";
    public static final String EXTRA_START_PATH="start_path";
    public static final String RESULT_RELATIVE_PATH="relative_path";
    public static final int REQUEST_CODE=4102;
    private static final int BG=0xFF0B0E10,SURFACE=0xFF12171B,TEXT=0xFFE6EAED,MUTED=0xFF9AA5AD,BLUE=0xFF2D9CFF;
    private DocumentFile root,current;
    private String path="";
    private LinearLayout list;
    private TextView breadcrumb;

    int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(12);b.setAllCaps(false);b.setTextColor(TEXT);b.setBackgroundColor(0xFF1B2227);return b;}

    @Override public void onCreate(Bundle b) {
        super.onCreate(b); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        String raw=getIntent().getStringExtra(EXTRA_TREE_URI);
        if(raw==null){setResult(RESULT_CANCELED);finish();return;}
        Uri uri=Uri.parse(raw);
        if("file".equalsIgnoreCase(uri.getScheme())) root=DocumentFile.fromFile(new File(uri.getPath()));
        else root=DocumentFile.fromTreeUri(this,uri);
        if(root==null||!root.isDirectory()){setResult(RESULT_CANCELED);finish();return;}
        path=getIntent().getStringExtra(EXTRA_START_PATH);if(path==null)path="";
        current=resolve(path);if(current==null||!current.isDirectory()){path="";current=root;}
        LinearLayout base=new LinearLayout(this);base.setOrientation(1);base.setPadding(dp(16),dp(16),dp(16),dp(12));base.setBackgroundColor(BG);setContentView(base);
        base.addView(text("选择游戏文件夹",19,TEXT));
        breadcrumb=text("",11,MUTED);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.topMargin=dp(10);base.addView(breadcrumb,bp);
        LinearLayout nav=new LinearLayout(this);Button up=button("上一级"),choose=button("选择当前目录");
        nav.addView(up,new LinearLayout.LayoutParams(0,dp(44),1));nav.addView(choose,new LinearLayout.LayoutParams(0,dp(44),1));
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=dp(12);base.addView(nav,np);
        up.setOnClickListener(v->goUp());choose.setOnClickListener(v->selectCurrent());
        ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.topMargin=dp(12);base.addView(scroll,lp);render();
    }
    DocumentFile resolve(String p){DocumentFile f=root;if(p==null||p.isEmpty())return f;for(String x:p.split("/")){f=f.findFile(x);if(f==null)return null;}return f;}
    String childPath(String name){return path.isEmpty()?name:path+"/"+name;}
    void render(){
        breadcrumb.setText("内部存储 / "+(path.isEmpty()?"（根目录）":path));list.removeAllViews();
        DocumentFile[] children=current.listFiles();
        Arrays.sort(children,new Comparator<DocumentFile>(){public int compare(DocumentFile a,DocumentFile b){if(a.isDirectory()!=b.isDirectory())return a.isDirectory()?-1:1;return String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName()));}});
        for(DocumentFile f:children){if(!f.isDirectory())continue;
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(10),dp(12),dp(8),dp(12));row.setBackgroundColor(SURFACE);
            TextView name=text("📁  "+f.getName(),14,TEXT);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            row.addView(text("›",21,MUTED));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(1);list.addView(row,rp);
            row.setOnClickListener(v->{path=childPath(f.getName());current=f;render();});
        }
        if(list.getChildCount()==0){TextView empty=text("此目录没有子文件夹",12,MUTED);empty.setPadding(dp(10),dp(18),0,0);list.addView(empty);}
    }
    void goUp(){if(path.isEmpty())return;int n=path.lastIndexOf('/');path=n<0?"":path.substring(0,n);current=resolve(path);if(current==null){path="";current=root;}render();}
    void selectCurrent(){Intent result=new Intent();result.putExtra(RESULT_RELATIVE_PATH,path);setResult(RESULT_OK,result);finish();}
}
