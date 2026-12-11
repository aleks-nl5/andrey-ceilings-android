package com.libellaro.d0blibraryprobe;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;
import com.pavi2410.appupdater.AndroidAssetInstaller;
import java.io.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

// Isolated local-file experiment. Only synthetic data. No production recovery contract.
public final class ProbeActivity extends Activity {
    private static final int PICK = 51;
    private static final long MAX_BYTES = 32L * 1024 * 1024;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static volatile boolean busy;
    private static volatile String status = "";
    private TextView report;
    private Button pick, install, increment, permission;
    private SharedPreferences prefs() { return getSharedPreferences("library_probe", MODE_PRIVATE); }
    private void save(SharedPreferences.Editor editor) {
        if (!editor.commit()) throw new IllegalStateException("JOURNAL_WRITE_FAILED");
    }
    private long version() throws Exception {
        return getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode();
    }
    private File dir() { return new File(getFilesDir(), "app_updates"); }
    private File selected() {
        String name = prefs().getString("selected", "");
        return name.matches("[0-9a-f]{64}\\.apk") ? new File(dir(), name) : null;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * getResources().getDisplayMetrics().density);
        c.setPadding(p,p,p,p);
        c.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets a=i.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(p+a.left,p+a.top,p+a.right,p+a.bottom); return i;
        });
        scroll.addView(c);
        report = new TextView(this); report.setTextSize(15); report.setTextIsSelectable(true); c.addView(report);
        increment = button(c, "Increment synthetic counter", () -> save(prefs().edit().putInt("counter",prefs().getInt("counter",0)+1)));
        permission = button(c, "Allow installs from this probe", () -> startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()))));
        pick = button(c, "Select next APK (local file)", () -> {
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i,PICK);
        });
        install = button(c, "Snapshot / open library installer", this::begin);
        button(c,"Recheck installed version / data",()->{});
        setContentView(scroll);
        refresh();
    }
    private Button button(LinearLayout c,String label,Runnable action) {
        Button b=new Button(this);b.setText(label);
        b.setOnClickListener(v->{try{action.run();}catch(Exception e){status=e.getClass().getSimpleName()+": "+e.getMessage();}refresh();});
        c.addView(b);return b;
    }
    @Override protected void onResume(){super.onResume();refresh();}
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||busy)return;
        Uri uri=data.getData();
        save(prefs().edit().remove("selected").remove("selectedVersion"));
        busy=true;status="Validating local APK";refresh();
        IO.execute(()->{
            File temp=null;
            try {
                if(!dir().isDirectory()&&!dir().mkdirs())throw new IOException("DIRECTORY");
                temp=File.createTempFile("staging-",".tmp",dir());
                MessageDigest digest=MessageDigest.getInstance("SHA-256");long n=0;
                try(InputStream in=getContentResolver().openInputStream(uri); FileOutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("NO_STREAM");
                    byte[] buf=new byte[65536];int r;
                    while((r=in.read(buf))!=-1){n+=r;if(n>MAX_BYTES)throw new IOException("TOO_LARGE");out.write(buf,0,r);digest.update(buf,0,r);}
                    out.getFD().sync();
                }
                long target=validate(temp);
                String name=hex(digest.digest())+".apk";
                File dest=new File(dir(),name);
                if(dest.exists()) {
                    if(!name.equals(hash(dest)+".apk"))throw new SecurityException("EXISTING_FILE_CHANGED");
                } else if(!temp.renameTo(dest))throw new IOException("RENAME_FAILED");
                save(prefs().edit().putString("selected",name).putLong("selectedVersion",target));
                status="Selected v"+target+" / "+n+" bytes / SHA-256 "+name.substring(0,64);
            } catch(Exception e) {status="SELECT_REJECTED "+e.getClass().getSimpleName()+": "+e.getMessage();}
            finally {if(temp!=null)temp.delete();busy=false;runOnUiThread(this::refresh);}
        });
    }
    private static String hex(byte[] bytes) {
        StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
    }
    private static String hash(File f)throws Exception {
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int r;while((r=in.read(b))!=-1)d.update(b,0,r);}
        return hex(d.digest());
    }
    private long validate(File f)throws Exception {
        PackageManager pm=getPackageManager();
        PackageInfo target=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo current=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(target==null||!getPackageName().equals(target.packageName))throw new SecurityException("PACKAGE");
        long v=target.getLongVersionCode();
        if(v<=current.getLongVersionCode()||v>3)throw new SecurityException("VERSION");
        if(target.signingInfo==null||current.signingInfo==null)throw new SecurityException("SIGNING_INFO");
        android.content.pm.Signature[] a=target.signingInfo.getApkContentsSigners(),b=current.signingInfo.getApkContentsSigners();
        if(a.length!=1||b.length!=1||!Arrays.equals(a,b))throw new SecurityException("SIGNER");
        return v;
    }
    private void begin() {
        File f=selected();
        if(busy||f==null||!getPackageManager().canRequestPackageInstalls())return;
        busy=true;status="Revalidating";refresh();
        IO.execute(()->{
            try {
                long target=validate(f);
                if(!f.getName().equals(hash(f)+".apk"))throw new SecurityException("FILE_CHANGED");
                if(target!=prefs().getLong("selectedVersion",-1))throw new SecurityException("TARGET_CHANGED");
                runOnUiThread(()->{
                    try {
                        if(isFinishing()||isDestroyed()||!hasWindowFocus()) {status="Not foreground; tap Install again";return;}
                        save(prefs().edit().putLong("source",version()).putLong("target",target)
                            .putInt("snapshot",prefs().getInt("counter",0)).putString("event","HANDOFF_REQUESTED"));
                        // Use the published upstream implementation unchanged.
                        new AndroidAssetInstaller(this,getPackageName()+".updates").install(f.getAbsolutePath());
                        status="System installer requested; not proof of installation";
                    } catch(Exception e){status="HANDOFF_ERROR "+e.getClass().getSimpleName()+": "+e.getMessage();}
                    finally {busy=false;refresh();}
                });
            }catch(Exception e){status="INSTALL_REJECTED "+e.getClass().getSimpleName()+": "+e.getMessage();busy=false;runOnUiThread(this::refresh);}
        });
    }
    private void refresh() {
        if(report==null||isDestroyed())return;
        try {
            SharedPreferences s=prefs(); long v=version(),source=s.getLong("source",-1),target=s.getLong("target",-1);
            int counter=s.getInt("counter",0),snapshot=s.getInt("snapshot",-1);
            boolean allowed=getPackageManager().canRequestPackageInstalls();
            String outcome=source<0?"NO_ATTEMPT":v==target&&target>source?"TARGET_INSTALLED":v==source?"UNCHANGED / outcome unknown":"OTHER_VERSION";
            report.setText("D0B LIBRARY — synthetic only\nVersion: "+v+"\nAPI: "+Build.VERSION.SDK_INT+
                "\nInstall permission: "+allowed+"\nCounter: "+counter+"\nSnapshot: "+snapshot+
                "\nSource/target: "+source+"/"+target+"\nOutcome: "+outcome+
                "\nSnapshot matches counter: "+(snapshot>=0&&snapshot==counter)+
                "\nSelected: "+s.getString("selected","none")+"\nEvent: "+s.getString("event","NONE")+"\n"+status);
            increment.setEnabled(!busy);permission.setEnabled(!busy&&!allowed);pick.setEnabled(!busy);
            install.setEnabled(!busy&&allowed&&selected()!=null&&s.getLong("selectedVersion",-1)>v);
        }catch(Exception e){report.setText("Observation error "+e.getClass().getSimpleName());install.setEnabled(false);}
    }
}
