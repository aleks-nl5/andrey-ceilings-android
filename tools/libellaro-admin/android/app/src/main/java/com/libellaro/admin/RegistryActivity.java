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
    private static final int SAVE_LICENSE=20, SAVE_BACKUP=21, OPEN_BACKUP=22, QR_IMAGE=23, QR_CAMERA=24, SAVE_KEY=25;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private EditText customer,request,filter;
    private LinearLayout issuePanel,historyPanel,backupPanel,resultPanel;
    private Button issueTab,historyTab,backupTab,exportKey;
    private int section;
    private AlertDialog passwordDialog;
    private TextView status,details;
    private Button issue,reissue,history,more,copy,save,backup,restore,scan,camera;
    private AdminRegistry.Entry selected;
    private long before=Long.MAX_VALUE;
    private String historyFilter="";
    private boolean busy,picking;
    private int generation;
    private byte[] pendingExport;
    private AlertDialog historyDialog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(24*getResources().getDisplayMetrics().density);
        form.setPadding(padding,padding,padding,padding); scroll.addView(form);
        TextView title=new TextView(this);title.setText(R.string.admin_title);title.setTextSize(25);form.addView(title);
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);form.addView(nav);
        issueTab=tab(nav,R.string.issue_tab,()->navigate(0));
        historyTab=tab(nav,R.string.history_tab,()->navigate(1));
        backupTab=tab(nav,R.string.backup_tab,()->navigate(2));
        status=new TextView(this);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);form.addView(status);
        issuePanel=panel(form);
        customer=field(issuePanel,R.string.customer_short,120,InputType.TYPE_CLASS_TEXT);
        camera=button(issuePanel,R.string.scan_camera,()->{
            if(busy||picking)return;
            clearSelection();picking=true;buttons();
            try{startActivityForResult(new Intent(this,QrCameraActivity.class),QR_CAMERA);}
            catch(Exception failure){picking=false;status.setText(R.string.camera_unavailable);buttons();}
        });
        scan=button(issuePanel,R.string.scan_image,()->pickInput(QR_IMAGE,"image/*"));
        request=field(issuePanel,R.string.request,512,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        issue=button(issuePanel,R.string.issue_short,()->{
            String name=customer.getText().toString(),req=request.getText().toString();
            try{AdminRegistry.label(name);}catch(IllegalArgumentException failure){customer.setError(getString(R.string.invalid_customer));return;}
            try{com.libellaro.admin.issuer.IssuerLicense.parseRequest(req);}catch(Exception failure){request.setError(getString(R.string.invalid_request));return;}
            ask(R.string.issue_short,0,p->issue(req,name,null,p));
        });

        historyPanel=panel(form);
        filter=field(historyPanel,R.string.history_filter,120,InputType.TYPE_CLASS_TEXT);
        history=button(historyPanel,R.string.load_history,()->{
            before=Long.MAX_VALUE;historyFilter=filter.getText().toString();ask(R.string.load_history,0,this::loadHistory);
        });
        more=button(historyPanel,R.string.more_history,()->ask(R.string.more_history,0,this::loadHistory));

        backupPanel=panel(form);
        TextView help=new TextView(this);help.setText(R.string.backup_help);backupPanel.addView(help);
        backup=button(backupPanel,R.string.backup_registry,()->ask(R.string.backup_registry,0,p->makeBackup(p,false)));
        restore=button(backupPanel,R.string.restore_registry,()->{
            // This screen is reached only after setup; never replace the active registry.
            new AlertDialog.Builder(this).setMessage(R.string.restore_occupied)
                    .setPositiveButton(android.R.string.ok,null).show();
        });
        exportKey=button(backupPanel,R.string.export_key,()->ask(R.string.export_key,0,p->makeBackup(p,true)));

        resultPanel=panel(form);
        details=new TextView(this);details.setTextIsSelectable(true);resultPanel.addView(details);
        copy=button(resultPanel,R.string.copy_license,()->{
            if(selected==null)return;
            ClipboardManager manager=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if(manager!=null){
                manager.setPrimaryClip(ClipData.newPlainText("LBL1",selected.license().token()));
                status.setText(R.string.license_copied);
            }
        });
        save=button(resultPanel,R.string.save_license,()->{
            if(selected==null||busy||picking)return;
            pendingExport=selected.license().token().getBytes(StandardCharsets.US_ASCII);
            picking=true;buttons();
            try{
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,selected.license().id()+".lic"),SAVE_LICENSE);
            }catch(Exception failure){pendingExport=null;picking=false;status.setText(R.string.save_failure);buttons();}
        });
        reissue=button(resultPanel,R.string.reissue_short,()->{
            AdminRegistry.Entry previous=selected;
            if(previous==null||!previous.latest())return;
            // Bind immutable selected record to the same password/confirmation dialog.
            ask(R.string.reissue_short,R.string.reissue_confirm,
                p->issue(previous.license().request(),previous.customer(),previous.license().id(),p));
        });
        android.text.TextWatcher invalidate=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){clearSelection();buttons();}
            public void afterTextChanged(android.text.Editable e){}
        };
        customer.addTextChangedListener(invalidate);request.addTextChangedListener(invalidate);
        setContentView(scroll);buttons();
    }

    private LinearLayout panel(LinearLayout form){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);form.addView(l);return l;
    }
    private Button tab(LinearLayout nav,int label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->action.run());
        nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private void navigate(int page){
        if(busy||picking)return;
        section=page;clearSelection();before=Long.MAX_VALUE;status.setText("");buttons();
    }
    private void ask(int title,int message,java.util.function.Consumer<char[]> action){
        if(busy||picking||(passwordDialog!=null&&passwordDialog.isShowing()))return;
        passwordDialog=AdminPasswordPrompt.show(this,title,message,false,action);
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
    private void clearSelection(){selected=null;details.setText("");}
    private void buttons(){
        boolean idle=!busy&&!picking;
        issueTab.setEnabled(idle&&section!=0);historyTab.setEnabled(idle&&section!=1);backupTab.setEnabled(idle&&section!=2);
        issuePanel.setVisibility(section==0?View.VISIBLE:View.GONE);
        historyPanel.setVisibility(section==1?View.VISIBLE:View.GONE);
        backupPanel.setVisibility(section==2?View.VISIBLE:View.GONE);
        resultPanel.setVisibility(selected!=null&&section!=2?View.VISIBLE:View.GONE);
        customer.setEnabled(idle);request.setEnabled(idle);filter.setEnabled(idle);
        camera.setEnabled(idle);scan.setEnabled(idle);backup.setEnabled(idle);restore.setEnabled(idle);exportKey.setEnabled(idle);
        issue.setEnabled(idle);history.setEnabled(idle);more.setEnabled(idle&&before!=Long.MAX_VALUE&&before>0);
        more.setVisibility(before!=Long.MAX_VALUE&&before>0?View.VISIBLE:View.GONE);
        reissue.setVisibility(selected!=null&&selected.latest()?View.VISIBLE:View.GONE);
        reissue.setEnabled(idle&&selected!=null&&selected.latest());copy.setEnabled(idle&&selected!=null);save.setEnabled(idle&&selected!=null);
    }
    private void present(AdminRegistry.Entry value){
        if(section==0){customer.setText(value.customer());request.setText(value.license().request());}
        selected=value;
        details.setText(getString(R.string.license_info,value.customer(),value.license().id().toString(),
                value.license().deviceFingerprint(),value.license().token()));
        details.append("\n"+getString(value.latest()?R.string.latest_license:R.string.older_license));buttons();
    }
    private void issue(String req,String name,UUID previous,char[] p){
        if(busy||picking){Arrays.fill(p,'\0');return;}clearSelection();busy=true;buttons();status.setText(R.string.working);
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
            }catch(Exception failure){failed(epoch,problem(failure));}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private void loadHistory(char[] p){
        if(busy||picking){Arrays.fill(p,'\0');return;}clearSelection();busy=true;buttons();status.setText(R.string.working);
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
                                labels[i]=e.customer()+" — "+getString(e.latest()?R.string.latest_license:R.string.older_license)+"\n"+new java.util.Date(e.issuedAt())+"\n"+e.license().id();
                            }
                            historyDialog=new AlertDialog.Builder(this).setTitle(R.string.history).setItems(labels,(d,w)->{
                                if(epoch==generation)present(page.get(w));
                            }).setNegativeButton(android.R.string.cancel,null).create();
                            historyDialog.setOnDismissListener(d->historyDialog=null);historyDialog.show();
                        }
                    }
                    buttons();
                });
            }catch(Exception failure){failed(epoch,problem(failure));}
            finally{Arrays.fill(p,'\0');}
        });
    }
    private static int problem(Exception failure){
        if(failure instanceof AdminRegistry.Rejected rejected)return switch(rejected.problem){
            case NO_KEY->R.string.no_local_key;
            case PASSWORD->R.string.bad_password;
            case CUSTOMER_CONFLICT->R.string.customer_conflict;
            case STALE->R.string.stale_license;
            case CAPACITY->R.string.registry_capacity;
            case OCCUPIED->R.string.restore_occupied;
            case INVALID_REQUEST->R.string.invalid_request;
            case INVALID_CUSTOMER->R.string.invalid_customer;
        };
        return R.string.registry_failure;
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
    private void makeBackup(char[] p,boolean keyOnly){
        if(busy||picking){Arrays.fill(p,'\0');return;}clearSelection();busy=true;buttons();status.setText(R.string.working);
        int epoch=generation;
        io.execute(()->{
            try(AdminRegistry store=new AdminRegistry(this)){
                byte[] data=keyOnly?store.exportIssuer(p):store.backup(p);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    busy=false;
                    if(epoch==generation){
                        pendingExport=data;picking=true;
                        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,keyOnly?"libellaro-test.lbissuer":"libellaro-test.lbreg"),keyOnly?SAVE_KEY:SAVE_BACKUP);}
                        catch(Exception failure){picking=false;pendingExport=null;status.setText(R.string.save_failure);}
                    }
                    buttons();
                });
            }catch(Exception failure){failed(epoch,problem(failure));}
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
        if(code==QR_IMAGE){
            picking=false;Uri selectedUri=data==null?null:data.getData();
            if(result==RESULT_OK&&selectedUri!=null&&"content".equals(selectedUri.getScheme())){
                scanImage(selectedUri);return;
            }
            buttons();return;
        }
        if(code!=SAVE_LICENSE&&code!=SAVE_BACKUP&&code!=SAVE_KEY)return;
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
                    busy=false;if(epoch==generation)status.setText(code==SAVE_BACKUP?R.string.backup_saved:code==SAVE_KEY?R.string.saved:R.string.license_saved);buttons();
                });
            }catch(Exception failure){failed(epoch,R.string.save_failure);}
        });
    }
    @Override protected void onStop(){
        generation++;if(historyDialog!=null)historyDialog.dismiss();if(passwordDialog!=null)passwordDialog.dismiss();clearSelection();status.setText("");buttons();super.onStop();
    }
    @Override protected void onDestroy(){io.shutdown();pendingExport=null;super.onDestroy();}
}
