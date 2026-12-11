package com.libellaro.d0bprobe;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;

// Disposable observation harness. No real data, real backup, network, or production updater.
public final class ProbeActivity extends Activity {
    static final Object GUARD=new Object();
    static final ExecutorService IO=Executors.newSingleThreadExecutor();
    static volatile Intent confirmation;
    static volatile boolean busy;
    static volatile String selected="", error="";
    static volatile long candidateVersion;
    static final int PICK=51, NONE=Integer.MIN_VALUE;
    private static final long MAX_BYTES=32L*1024*1024;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private TextView report;
    private Button pick,grant,install,confirm,increment,abandon,recheck;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("d0b_journal",MODE_PRIVATE);}
    static boolean failure(int s){return s>=PackageInstaller.STATUS_FAILURE && s<=PackageInstaller.STATUS_FAILURE_INCOMPATIBLE;}
    static void persist(SharedPreferences.Editor e){if(!e.commit())throw new IllegalStateException("JOURNAL_WRITE_FAILED");}
    private PackageInstaller installer(){return getPackageManager().getPackageInstaller();}
    private long version()throws Exception{return getPackageManager().getPackageInfo(getPackageName(),0).getLongVersionCode();}
    private File apk(){return new File(getFilesDir(),"verified-candidate.apk");}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(16*getResources().getDisplayMetrics().density);c.setPadding(p,p,p,p);
        c.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(p+a.left,p+a.top,p+a.right,p+a.bottom);return i;});
        scroll.addView(c);
        report=new TextView(this);report.setTextSize(15);report.setTextIsSelectable(true);c.addView(report);
        increment=button(c,"Increment synthetic counter",()->{synchronized(GUARD){SharedPreferences s=prefs(this);if(!s.getBoolean("locked",false))persist(s.edit().putInt("counter",s.getInt("counter",0)+1));}refresh();});
        grant=button(c,"Allow installs from this probe",()->{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));});
        pick=button(c,"Select next APK (local file)",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);});
        install=button(c,"Prepare snapshot / commit update",this::begin);
        confirm=button(c,"Open system confirmation",()->{Intent i; synchronized(GUARD){i=confirmation;confirmation=null;}if(i!=null)try{startActivity(i);}catch(Exception e){error="CONFIRM "+e.getClass().getSimpleName();}refresh();});
        abandon=button(c,"Request session abandonment",()->new AlertDialog.Builder(this).setTitle("Abandon only the test session?").setMessage("No unlock until a terminal failure is recorded and the session is absent.").setNegativeButton("No",null).setPositiveButton("Yes",(d,w)->cancelSession()).show());
        recheck=button(c,"Recheck / reconcile",this::refresh);
        setContentView(scroll);
    }
    private Button button(LinearLayout c,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->{try{action.run();}catch(Exception e){error=e.getClass().getSimpleName();refresh();}});c.addView(b);return b;}
    private final Runnable tick=new Runnable(){public void run(){refresh();timer.postDelayed(this,800);}};
    @Override protected void onResume(){super.onResume();timer.removeCallbacks(tick);timer.post(tick);}
    @Override protected void onPause(){timer.removeCallbacks(tick);super.onPause();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||busy||prefs(this).getBoolean("locked",false))return;
        Uri uri=data.getData();busy=true;selected="";candidateVersion=0;error="";refresh();
        IO.execute(()->{
            File temp=new File(getFilesDir(),"candidate-staging.apk");
            try{
                MessageDigest digest=MessageDigest.getInstance("SHA-256");long n=0;
                try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("NO_STREAM");
                    byte[] buf=new byte[65536];int r;
                    while((r=in.read(buf))!=-1){n+=r;if(n>MAX_BYTES)throw new IOException("TOO_LARGE");out.write(buf,0,r);digest.update(buf,0,r);}
                    out.getFD().sync();
                }
                long v=validate(temp);
                if(apk().exists()&&!apk().delete())throw new IOException("OLD_FILE");
                if(!temp.renameTo(apk()))throw new IOException("RENAME_FAILED");
                selected="v"+v+" / "+n+" bytes / SHA256 "+hex(digest.digest());candidateVersion=v;
            }catch(Exception e){error="SELECT_REJECTED "+e.getClass().getSimpleName()+": "+e.getMessage();selected="";candidateVersion=0;}
            finally{temp.delete();busy=false;runOnUiThread(this::refresh);}
        });
    }
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
    private long validate(File f)throws Exception{
        PackageManager pm=getPackageManager();
        PackageInfo target=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo current=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(target==null||!getPackageName().equals(target.packageName))throw new SecurityException("PACKAGE");
        long v=target.getLongVersionCode();
        if(v<=current.getLongVersionCode()||v>3)throw new SecurityException("VERSION");
        if(target.signingInfo==null||current.signingInfo==null)throw new SecurityException("SIGNING_INFO");
        android.content.pm.Signature[] a=target.signingInfo.getApkContentsSigners(),b=current.signingInfo.getApkContentsSigners();
        if(a.length!=1||b.length!=1||!a[0].equals(b[0]))throw new SecurityException("SIGNER");
        return v;
    }
    private void begin(){
        if(busy||candidateVersion==0||!getPackageManager().canRequestPackageInstalls())return;
        synchronized(GUARD){
            SharedPreferences s=prefs(this);
            if(s.getBoolean("locked",false)||!installer().getMySessions().isEmpty())return;
            busy=true;error="";confirmation=null;
            try{
                persist(s.edit().putBoolean("locked",true).putLong("source",version()).putLong("target",candidateVersion)
                    .putInt("snapshot",s.getInt("counter",0)).putInt("session",-1).putInt("callback",NONE)
                    .putString("nonce",UUID.randomUUID().toString()).putString("event","SNAPSHOT_BEFORE_SESSION"));
            }catch(Exception e){busy=false;error="PREPARE "+e.getClass().getSimpleName();refresh();return;}
        }
        refresh();
        IO.execute(()->{
            int id=-1;boolean attempted=false;
            try{
                SharedPreferences s=prefs(this);long target=validate(apk());
                if(target!=s.getLong("target",-1))throw new SecurityException("TARGET_CHANGED");
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(getPackageName());params.setSize(apk().length());
                if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
                id=installer().createSession(params);
                synchronized(GUARD){persist(s.edit().putInt("session",id).putString("event","SESSION_CREATED"));}
                try(PackageInstaller.Session session=installer().openSession(id)){
                    try(InputStream in=new FileInputStream(apk());OutputStream out=session.openWrite("base.apk",0,apk().length())){
                        byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);session.fsync(out);
                    }
                    Intent result=new Intent(this,InstallResultReceiver.class).setAction("com.libellaro.d0bprobe.RESULT."+s.getString("nonce",""));
                    int flags=PendingIntent.FLAG_UPDATE_CURRENT;
                    if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
                    PendingIntent pi=PendingIntent.getBroadcast(this,id,result,flags);
                    synchronized(GUARD){persist(s.edit().putString("event","COMMIT_ATTEMPT"));}
                    attempted=true;session.commit(pi.getIntentSender());
                }
            }catch(Exception e){
                error="INSTALL "+e.getClass().getSimpleName();
                if(!attempted){
                    try{
                        if(id>=0)installer().abandonSession(id);
                        synchronized(GUARD){
                            SharedPreferences s=prefs(this);
                            if(installer().getMySessions().isEmpty()&&version()==s.getLong("source",-1)
                                &&s.getInt("snapshot",-1)==s.getInt("counter",0))
                                persist(s.edit().putBoolean("locked",false).putString("event","LOCAL_PRECOMMIT_FAILURE_SAFE"));
                        }
                    }catch(Exception ignored){error+=" / PRECOMMIT_RECOVERY_UNKNOWN";}
                }
            }finally{busy=false;runOnUiThread(this::refresh);}
        });
    }
    private void cancelSession(){
        if(busy)return;
        SharedPreferences s=prefs(this);int id=s.getInt("session",-1);
        if(!s.getBoolean("locked",false)||id<0)return;
        try{
            if(installer().getSessionInfo(id)!=null){
                installer().abandonSession(id);
                error="Abandon requested; waiting for terminal evidence";
            }else error="Session absent; absence alone is not cancellation";
        }catch(Exception e){error="ABANDON "+e.getClass().getSimpleName();}
        refresh();
    }
    private void refresh(){
        if(report==null||isDestroyed())return;
        synchronized(GUARD){
            SharedPreferences s=prefs(this);
            try{
                long v=version(),source=s.getLong("source",-1),target=s.getLong("target",-1);
                int id=s.getInt("session",-1),status=s.getInt("callback",NONE);
                boolean locked=s.getBoolean("locked",false),intact=s.getInt("snapshot",-1)==s.getInt("counter",0);
                boolean live=id>=0&&installer().getSessionInfo(id)!=null;
                boolean empty=installer().getMySessions().isEmpty();
                if(locked&&!busy&&!live&&empty&&intact){
                    if(v==target&&target>source){
                        persist(s.edit().putBoolean("locked",false).putString("event","INSTALLED_TARGET_AND_COUNTER_OK"));confirmation=null;locked=false;candidateVersion=0;selected="";
                    }else if(v==source&&failure(status)){
                        persist(s.edit().putBoolean("locked",false).putString("event","TERMINAL_FAILURE_AND_COUNTER_OK"));confirmation=null;locked=false;
                    }
                }
                boolean allowed=getPackageManager().canRequestPackageInstalls();
                report.setText("D0B ONLY — synthetic data\nVersion: "+v+"\nAPI: "+Build.VERSION.SDK_INT+
                    "\nInstall permission: "+allowed+"\nSelected: "+(selected.isEmpty()?"none":selected)+
                    "\nState: "+(locked?"LOCKED":"READY")+"\nCounter: "+s.getInt("counter",0)+
                    "\nSnapshot: "+s.getInt("snapshot",-1)+"\nSource/target: "+source+"/"+target+
                    "\nSession: "+id+" / present="+live+"\nOwned sessions empty: "+empty+
                    "\nCallback: "+(status==NONE?"NONE":status==PackageInstaller.STATUS_PENDING_USER_ACTION?"PENDING_USER_ACTION":status==PackageInstaller.STATUS_SUCCESS?"SUCCESS":Integer.toString(status))+
                    "\nConfirmation available: "+(confirmation!=null)+"\nEvent: "+s.getString("event","NONE")+"\n"+error);
                increment.setEnabled(!locked);grant.setEnabled(!locked&&!busy&&!allowed);
                pick.setEnabled(!locked&&!busy);install.setEnabled(!locked&&!busy&&allowed&&candidateVersion>v&&empty);
                confirm.setEnabled(locked&&!busy&&confirmation!=null);abandon.setEnabled(locked&&!busy&&live);
            }catch(Exception e){report.setText("Observation error "+e.getClass().getSimpleName());for(Button b:new Button[]{increment,grant,pick,install,confirm,abandon})b.setEnabled(false);}
        }
    }
}
