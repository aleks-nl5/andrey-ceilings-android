package com.libellaro.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.libellaro.admin.issuer.IssuerKey;
import com.libellaro.admin.issuer.RegistryBackup;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** First-run setup. Existing registry launches directly into normal work. */
public final class CustodyActivity extends Activity {
    private static final int IMPORT=10,RESTORE=11;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Button create,choose,restore,retry;
    private TextView status;
    private AlertDialog prompt;
    private boolean busy=true,picking,foreground,ready;
    private Uri source;
    private int sourceCode;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(24*getResources().getDisplayMetrics().density);form.setPadding(p,p,p,p);scroll.addView(form);
        TextView title=new TextView(this);title.setText(R.string.admin_title);title.setTextSize(26);form.addView(title);
        TextView warning=new TextView(this);warning.setText(R.string.setup_help);form.addView(warning);
        choose=button(form,R.string.import_key,()->pick(IMPORT));
        create=button(form,R.string.create,()->ask(0,null));
        restore=button(form,R.string.restore_registry,()->pick(RESTORE));
        status=new TextView(this);status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(status);
        retry=button(form,R.string.retry_password,()->ask(sourceCode,source));
        setContentView(scroll);buttons();
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                boolean has=store.hasIssuer();
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    ready=has;busy=false;buttons();route();
                });
            }catch(RegistryDatabaseKey.LegacyRegistry failure){storageBlocked(R.string.registry_legacy);}
            catch(Exception failure){storageBlocked(R.string.registry_recovery_required);}
        });
    }
    @Override protected void onStart(){super.onStart();foreground=true;route();}
    private void route(){
        if(ready&&foreground&&!isDestroyed()&&!isFinishing()){
            startActivity(new Intent(this,RegistryActivity.class));finish();
        }
    }
    private Button button(LinearLayout form,int label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());form.addView(b);return b;
    }
    private void buttons(){
        boolean idle=!busy&&!picking&&!ready;create.setEnabled(idle);choose.setEnabled(idle);restore.setEnabled(idle);
        retry.setVisibility(source==null?android.view.View.GONE:android.view.View.VISIBLE);retry.setEnabled(idle);
    }
    private void pick(int code){
        if(busy||picking)return;
        picking=true;buttons();
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),code);}
        catch(Exception failure){picking=false;status.setText(R.string.registry_failure);buttons();}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=IMPORT&&code!=RESTORE)return;
        picking=false;
        Uri uri=data==null?null:data.getData();
        if(result==RESULT_OK&&uri!=null&&"content".equals(uri.getScheme())){
            source=uri;sourceCode=code;buttons();ask(code,uri);
        }else buttons();
    }
    private void ask(int code,Uri uri){
        if(busy||picking||ready||(prompt!=null&&prompt.isShowing()))return;
        int action=code==0?R.string.create_confirm:code==IMPORT?R.string.import_key:R.string.restore_selected;
        prompt=AdminPasswordPrompt.show(this,action,code==RESTORE?R.string.restore_confirm:0,code==0,
                password->setup(code,uri,password));
    }
    private void setup(int code,Uri uri,char[] password){
        if(busy||ready){Arrays.fill(password,'\0');return;}
        busy=true;buttons();status.setText(R.string.working);
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                if(store.hasIssuer())throw new AdminRegistry.Rejected(AdminRegistry.Problem.OCCUPIED);
                if(code==0){
                    try(IssuerKey key=IssuerKey.generate()){store.provision(key.exportEncrypted(password),password);}
                }else{
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new java.io.IOException();
                        if(code==IMPORT)store.provision(RegistryBackup.readIssuer(in),password);
                        else store.restore(RegistryBackup.read(in),password);
                    }
                }
                result(true,R.string.local_saved);
            }catch(AdminRegistry.Rejected failure){
                result(false,failure.problem==AdminRegistry.Problem.OCCUPIED?R.string.restore_occupied:R.string.failure);
            }catch(Exception failure){result(false,code==RESTORE?R.string.restore_failure:R.string.failure);}
            finally{Arrays.fill(password,'\0');}
        });
    }
    private void storageBlocked(int message){
        runOnUiThread(()->{
            if(isDestroyed()||isFinishing())return;
            busy=true;ready=false;status.setText(message);buttons();
        });
    }
    private void result(boolean success,int message){
        runOnUiThread(()->{
            if(isDestroyed()||isFinishing())return;
            busy=false;ready=success;status.setText(message);buttons();route();
        });
    }
    @Override protected void onStop(){foreground=false;if(prompt!=null)prompt.dismiss();super.onStop();}
    @Override protected void onDestroy(){io.shutdown();source=null;super.onDestroy();}
}
