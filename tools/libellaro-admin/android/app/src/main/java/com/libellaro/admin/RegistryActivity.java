package com.libellaro.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** TEST only; key is unlocked per operation, never retained in an Activity. */
public final class RegistryActivity extends Activity {
    private static final int SAVE_LICENSE=20, SAVE_BACKUP=21, OPEN_BACKUP=22, QR_IMAGE=23, QR_CAMERA=24;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private EditText customer,request,password;
    private TextView status,details;
    private Button issue,reissue,history,more,copy,save,backup,restore,scan,camera;
    private CheckBox show;
    private AdminRegistry.Entry selected;
    private long before=Long.MAX_VALUE;
    private String historyFilter="";
    private boolean busy,picking;
    private int generation;
    private byte[] pendingExport;
    private Uri restoreSource;
    private AlertDialog historyDialog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(24*getResources().getDisplayMetrics().density);
        form.setPadding(p,p,p,p); scroll.addView(form);
        TextView title=new TextView(this); title.setText(R.string.open_registry); title.setTextSize(24); form.addView(title);
        customer=field(form,R.string.customer,120,InputType.TYPE_CLASS_TEXT);
        request=field(form,R.string.request,512,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        password=field(form,R.string.local_password,256,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        show=new CheckBox(this); show.setText(R.string.show_password); show.setSaveEnabled(false);
        show.setOnCheckedChangeListener((v,checked)->{
            password.setTransformationMethod(checked?null:PasswordTransformationMethod.getInstance());
            password.setSelection(password.length());
        });
        form.addView(show);
        issue=button(form,R.string.issue,()->issue(null));
        reissue=button(form,R.string.reissue,()->{
            if (selected==null || busy || picking) return;
            AdminRegistry.Entry previous=selected;
            int epoch=generation;
            new AlertDialog.Builder(this).setMessage(R.string.reissue_confirm)
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(R.string.reissue,(d,w)->{
                        if(epoch!=generation)return;
                        customer.setText(previous.customer()); request.setText(previous.license().request());
                        issue(previous.license().id());
                    }).show();
        });
        history=button(form,R.string.history,()->{
            before=Long.MAX_VALUE; historyFilter=customer.getText().toString(); loadHistory();
        });
        more=button(form,R.string.more_history,()->loadHistory());
        copy=button(form,R.string.copy_license,()->{
            if(selected==null)return;
            ClipboardManager manager=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if(manager!=null){
                manager.setPrimaryClip(ClipData.newPlainText("LBL1",selected.license().token()));
                status.setText(R.string.license_copied);
            }
        });
        save=button(form,R.string.save_license,()->{
            if(selected==null||busy||picking)return;
            pendingExport=selected.license().token().getBytes(StandardCharsets.US_ASCII);
            picking=true; buttons();
            try {
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/octet-stream")
                        .putExtra(Intent.EXTRA_TITLE,selected.license().id()+".lic"),SAVE_LICENSE);
            } catch(Exception failure) {pendingExport=null;picking=false;status.setText(R.string.save_failure);buttons();}
        });
        camera=button(form,R.string.scan_camera,()->{
            if(busy||picking)return;
            clearSelection();picking=true;buttons();
            try{startActivityForResult(new Intent(this,QrCameraActivity.class),QR_CAMERA);}
            catch(Exception failure){picking=false;status.setText(R.string.camera_unavailable);buttons();}
        });
        scan=button(form,R.string.scan_image,()->pickInput(QR_IMAGE,"image/*"));
        backup=button(form,R.string.backup_registry,()->makeBackup());
        restore=button(form,R.string.restore_registry,()->{
            if(restoreSource==null)pickInput(OPEN_BACKUP,"*/*");
            else new AlertDialog.Builder(this).setMessage(R.string.restore_confirm)
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(R.string.restore_selected,(d,w)->restoreBackup()).show();
        });
        status=new TextView(this); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);form.addView(status);
        details=new TextView(this);details.setTextIsSelectable(true);form.addView(details);
        android.text.TextWatcher invalidate=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){clearSelection();buttons();}
            public void afterTextChanged(android.text.Editable e){}
        };
        customer.addTextChangedListener(invalidate);request.addTextChangedListener(invalidate);
        setContentView(scroll);buttons();
    }

    private EditText field(LinearLayout form,int label,int max,int type){
        EditText text=new EditText(this);text.setHint(label);text.setSingleLine(true);text.setInputType(type);
        text.setSaveEnabled(false);text.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        text.setFilters(new InputFilter[]{(source,start,end,dest,dstart,dend)->{
            if(dest.length()-(dend-dstart)+(end-start)<=max)return null;
            android.widget.Toast.makeText(this,R.string.input_too_long,android.widget.Toast.LENGTH_SHORT).show();
            return dest.subSequence(dstart,dend);
        }});form.addView(text);return text;
    }
    private Button button(LinearLayout form,int label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());form.addView(b);return b;
    }
    private char[] secret(){
        char[] p=new char[password.length()];password.getText().getChars(0,p.length,p,0);clearPassword();return p;
    }
    private void clearPassword(){password.getText().clear();show.setChecked(false);}
    private void clearSelection(){selected=null;details.setText("");}
    private void buttons(){
        boolean idle=!busy&&!picking;
        customer.setEnabled(idle);request.setEnabled(idle);password.setEnabled(idle);show.setEnabled(idle);
        camera.setEnabled(idle);scan.setEnabled(idle);backup.setEnabled(idle);restore.setEnabled(idle);
        restore.setText(restoreSource==null?R.string.restore_registry:R.string.restore_selected);
        issue.setEnabled(idle);history.setEnabled(idle);more.setEnabled(idle&&before!=Long.MAX_VALUE&&before>0);
        reissue.setEnabled(idle&&selected!=null);copy.setEnabled(idle&&selected!=null);save.setEnabled(idle&&selected!=null);
    }
    private void present(AdminRegistry.Entry value){
        customer.setText(value.customer());request.setText(value.license().request());selected=value;
        details.setText(getString(R.string.license_info,value.customer(),value.license().id().toString(),
                value.license().deviceFingerprint(),value.license().token()));buttons();
    }
    private void issue(UUID previous){
        if(busy||picking)return;
        String req=request.getText().toString(), name=customer.getText().toString();
        char[] p=secret();clearSelection();busy=true;buttons();status.setText(R.string.working);
        int epoch=generation;
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                AdminRegistry.Entry entry=store.issue(req,name,previous,p);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;
                    if(epoch==generation){present(entry);status.setText(R.string.issued);}
                    buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.registry_failure);}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private void loadHistory(){
        if(busy||picking)return;
        char[] p=secret();clearSelection();busy=true;buttons();status.setText(R.string.working);
        int epoch=generation;long cursor=before;String filter=historyFilter;
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                List<AdminRegistry.Entry> page=store.history(filter,cursor,p);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;
                    if(epoch==generation){
                        before=page.size()==100?page.get(page.size()-1).sequence():0;
                        status.setText(page.isEmpty()?R.string.no_history:R.string.history);
                        if(!page.isEmpty()){
                            String[] labels=new String[page.size()];
                            for(int i=0;i<page.size();i++){
                                AdminRegistry.Entry e=page.get(i);
                                labels[i]=e.customer()+" — "+e.license().id()+" — "+new java.util.Date(e.issuedAt());
                            }
                            historyDialog=new AlertDialog.Builder(this).setTitle(R.string.history).setItems(labels,(d,w)->{
                                if(epoch==generation)present(page.get(w));
                            }).setNegativeButton(android.R.string.cancel,null).create();
                            historyDialog.setOnDismissListener(d->historyDialog=null);historyDialog.show();
                        }
                    }
                    buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.registry_failure);}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private void failed(int epoch,int message){
        runOnUiThread(()->{
            if(isDestroyed()||isFinishing())return;
            busy=false;if(epoch==generation)status.setText(message);buttons();
        });
    }
    private void pickInput(int code,String type){
        if(busy||picking)return;
        picking=true;buttons();
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type),code);}
        catch(Exception failure){picking=false;status.setText(R.string.registry_failure);buttons();}
    }
    private void makeBackup(){
        if(busy||picking)return;
        char[] p=secret();clearSelection();busy=true;buttons();status.setText(R.string.working);
        int epoch=generation;
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                byte[] data=store.backup(p);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;
                    if(epoch==generation){
                        pendingExport=data;picking=true;
                        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"libellaro-test.lbreg"),SAVE_BACKUP);}
                        catch(Exception failure){picking=false;pendingExport=null;status.setText(R.string.save_failure);}
                    }
                    buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.registry_failure);}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private void restoreBackup(){
        if(busy||picking||restoreSource==null)return;
        Uri uri=restoreSource;restoreSource=null;
        char[] p=secret();clearSelection();busy=true;buttons();status.setText(R.string.working);
        int epoch=generation;
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this);InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new java.io.IOException();
                store.restore(com.libellaro.admin.issuer.RegistryBackup.read(in),p);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;if(epoch==generation){before=Long.MAX_VALUE;status.setText(R.string.restored);}buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.restore_failure);}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private void scanImage(Uri uri){
        clearSelection();busy=true;buttons();int epoch=generation;
        io.execute(()->{
            try{
                String decoded=QrImageRequest.decode(getContentResolver(),uri);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;if(epoch==generation){request.setText(decoded);status.setText(R.string.qr_ready);}buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.qr_failure);}
        });
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==QR_CAMERA){
            picking=false;clearSelection();
            if(result==RESULT_OK&&data!=null){
                try{
                    String valid=com.libellaro.admin.issuer.IssuerLicense.parseRequest(data.getStringExtra(QrCameraActivity.REQUEST)).value();
                    request.setText(valid);status.setText(R.string.qr_ready);
                }catch(Exception invalid){status.setText(R.string.qr_failure);}
            }else if(data!=null&&data.getBooleanExtra("camera_unavailable",false))status.setText(R.string.camera_unavailable);
            buttons();return;
        }
        if(code==QR_IMAGE||code==OPEN_BACKUP){
            picking=false;Uri selectedUri=data==null?null:data.getData();
            if(result==RESULT_OK&&selectedUri!=null&&"content".equals(selectedUri.getScheme())){
                if(code==QR_IMAGE){scanImage(selectedUri);return;}
                restoreSource=selectedUri;status.setText(R.string.restore_password);
            }
            buttons();return;
        }
        if(code!=SAVE_LICENSE&&code!=SAVE_BACKUP)return;
        picking=false;byte[] snapshot=pendingExport;pendingExport=null;
        Uri uri=data==null?null:data.getData();
        if(result!=RESULT_OK||snapshot==null||uri==null||!"content".equals(uri.getScheme())){buttons();return;}
        busy=true;buttons();int epoch=generation;
        io.execute(()->{
            try{
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new java.io.IOException();
                    out.write(snapshot);out.flush();
                }
                try(InputStream in=getContentResolver().openInputStream(uri)){
                    if(in==null)throw new java.io.IOException();
                    for(byte b:snapshot)if(in.read()!=(b&255))throw new java.io.IOException();
                    if(in.read()!=-1)throw new java.io.IOException();
                }
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;if(epoch==generation)status.setText(code==SAVE_BACKUP?R.string.backup_saved:R.string.license_saved);buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.save_failure);}
        });
    }
    @Override protected void onStop(){
        generation++;if(historyDialog!=null)historyDialog.dismiss();clearPassword();clearSelection();status.setText("");buttons();super.onStop();
    }
    @Override protected void onDestroy(){io.shutdownNow();pendingExport=null;super.onDestroy();}
}
