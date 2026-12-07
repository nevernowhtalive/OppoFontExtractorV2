package com.example.oppofontextractor;

import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Typeface;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    private static final int PICK_FOLDER=11, PICK_FILE=12;
    private TextView status, results, permission;
    private Uri outputTree;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayList<File> found=new ArrayList<>();
    private int scanned=0, extracted=0;
    private volatile boolean stop=false;

    @Override public void onCreate(Bundle b){ super.onCreate(b); buildUi(); updatePermission(); }
    private void buildUi(){
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(30,36,30,24); root.setBackgroundColor(Color.rgb(245,247,251));
        TextView title=new TextView(this); title.setText("OPPO 字体提取器"); title.setTextSize(25); title.setTextColor(Color.rgb(25,38,58)); title.setGravity(Gravity.CENTER); title.setTypeface(null,Typeface.BOLD); title.setPadding(0,8,0,20); root.addView(title);
        TextView sub=new TextView(this); sub.setText("V2.0 · 自动扫描可访问的手机存储\n适配目标：OPPO Reno / ColorOS 11.1 / Android 11"); sub.setTextSize(14); sub.setTextColor(0xff596579); sub.setPadding(0,0,0,18); root.addView(sub);
        permission=label(""); root.addView(permission);
        Button grant=button("① 开启文件扫描权限"); root.addView(grant); grant.setOnClickListener(v->requestAccess());
        Button scan=button("② 自动扫描手机字体"); root.addView(scan); scan.setOnClickListener(v->startScan());
        Button choose=button("③ 手动选择主题文件扫描"); root.addView(choose); choose.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_FILE);});
        Button folder=button("④ 选择字体导出文件夹"); root.addView(folder); folder.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);startActivityForResult(i,PICK_FOLDER);});
        status=label("等待操作。先开启权限，再点击自动扫描。"); status.setPadding(4,18,4,10); root.addView(status);
        results=label("扫描结果将显示在这里。"); root.addView(results);
        TextView note=label("权限说明：Android 11 不允许普通应用读取其他应用的私有目录（例如 Android/data）。本工具只扫描系统允许访问的共享存储；无法保证读取主题商店私有缓存或解密受保护资源。"); note.setTextSize(12); note.setPadding(4,20,4,0); root.addView(note);
        setContentView(root);
    }
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);return b;}
    private TextView label(String s){TextView t=new TextView(this);t.setText(s);t.setTextSize(14);t.setTextColor(0xff526075);t.setPadding(4,8,4,12);return t;}
    private void updatePermission(){if(permission!=null)permission.setText(Environment.isExternalStorageManager()?"文件扫描权限：已开启":"文件扫描权限：尚未开启");}
    private void requestAccess(){try{if(!Environment.isExternalStorageManager()){Intent i=new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName()));startActivity(i);}else Toast.makeText(this,"权限已经开启",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"无法打开权限设置，请在系统设置中允许文件访问",Toast.LENGTH_LONG).show();}}
    @Override protected void onResume(){super.onResume();updatePermission();}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(c!=RESULT_OK||d==null)return;
        if(r==PICK_FOLDER){outputTree=d.getData();getContentResolver().takePersistableUriPermission(outputTree,d.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));status.setText("导出文件夹已设置。");}
        if(r==PICK_FILE){Uri u=d.getData();status.setText("正在检查所选文件…");new Thread(()->inspectPicked(u)).start();}
    }
    private void startScan(){if(!Environment.isExternalStorageManager()){requestAccess();status.setText("请先在系统设置中允许文件访问，然后返回应用点击自动扫描。");return;}
        stop=false;found.clear();scanned=0;status.setText("正在扫描共享存储，请稍候…");results.setText("");
        new Thread(()->{File root=Environment.getExternalStorageDirectory();walk(root,0);int exported=0;StringBuilder errors=new StringBuilder();if(outputTree!=null){for(File f:found){if(stop)break;try{String n=f.getName().toLowerCase(Locale.ROOT);if(isFont(n)){try(InputStream in=new FileInputStream(f)){saveStream(in,f.getName());exported++;}}else if(isArchiveCandidate(n)){try(InputStream in=new FileInputStream(f)){exported+=extractZip(in,f.getName());}}}catch(Exception ex){if(errors.length()<500)errors.append("\n").append(f.getName()).append("：").append(ex.getMessage());}}}final int outCount=exported;final String err=errors.toString();handler.post(()->{status.setText("扫描结束。检查文件："+scanned+" 个；发现字体/主题包："+found.size()+" 个；提取字体："+outCount+" 个。"+(outputTree==null?"\n提示：先选择导出文件夹，再扫描即可自动提取。":(err.isEmpty()?"":"\n部分文件未能处理："+err)));showFound();});}).start();
    }
    private void walk(File dir,int depth){if(stop||depth>12||dir==null||!dir.isDirectory())return;File[] fs=dir.listFiles();if(fs==null)return;
        for(File f:fs){if(stop)return;try{if(f.isDirectory()){String p=f.getAbsolutePath();if(p.contains("/Android/data")||p.contains("/Android/obb"))continue;walk(f,depth+1);}else{scanned++;String n=f.getName().toLowerCase(Locale.ROOT);if(isFont(n)||isArchiveCandidate(n))found.add(f);}}catch(SecurityException ignored){}}
    }
    private boolean isFont(String n){return n.endsWith(".ttf")||n.endsWith(".otf");}
    private boolean isArchiveCandidate(String n){return n.endsWith(".zip")||n.endsWith(".itz")||n.endsWith(".theme")||n.endsWith(".apk")||n.endsWith(".rar");}
    private void showFound(){StringBuilder s=new StringBuilder();int shown=0;for(File f:found){if(shown++>=80){s.append("\n…其余结果省略");break;}s.append(f.getName()).append("\n").append(f.getAbsolutePath()).append("\n\n");}if(found.isEmpty())s.append("没有发现可识别的字体或主题包。主题商店资源可能位于系统私有目录，普通应用无法读取。");results.setText(s.toString());}
    private void inspectPicked(Uri u){int count=0;String name=queryName(u);try(InputStream in=getContentResolver().openInputStream(u)){if(in==null)throw new IOException("无法打开文件");if(isFont(name.toLowerCase(Locale.ROOT))){saveStream(in,name);count=1;}else{count=extractZip(in,name);}}catch(Exception e){final String m="扫描失败："+e.getMessage();handler.post(()->status.setText(m));return;}final int c=count;handler.post(()->status.setText(c>0?"完成：找到并导出 "+c+" 个字体。":"未在该文件中发现可直接识别的 TTF/OTF 字体。"));}
    private String queryName(Uri u){try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "selected_file";}
    private int extractZip(InputStream input,String archiveName)throws IOException{int n=0;try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(input))){ZipEntry e;byte[] b=new byte[8192];while((e=z.getNextEntry())!=null){if(!e.isDirectory()&&isFont(e.getName().toLowerCase(Locale.ROOT))){String base=new File(e.getName()).getName();ByteArrayOutputStream out=new ByteArrayOutputStream();int r;while((r=z.read(b))!=-1)out.write(b,0,r);saveBytes(out.toByteArray(),base);n++;}z.closeEntry();}}return n;}
    private void saveStream(InputStream in,String name)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] x=new byte[8192];int r;while((r=in.read(x))!=-1)b.write(x,0,r);saveBytes(b.toByteArray(),name);}
    private void saveBytes(byte[] data,String name)throws IOException{if(outputTree==null)throw new IOException("请先选择导出文件夹");String safe=name.replaceAll("[^\\p{L}\\p{N}._-]","_");if(!isFont(safe.toLowerCase(Locale.ROOT)))safe+=".ttf";String mime=safe.toLowerCase(Locale.ROOT).endsWith(".otf")?"font/otf":"font/ttf";Uri out=android.provider.DocumentsContract.createDocument(getContentResolver(),outputTree,mime,safe);if(out==null)throw new IOException("无法创建输出文件");try(OutputStream os=getContentResolver().openOutputStream(out)){if(os==null)throw new IOException("无法写入输出文件");os.write(data);}}
}
