package com.libellaro.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.Arrays;
import java.util.function.Consumer;

/** Password belongs to exactly one operation. No retained unlocked session. */
final class AdminPasswordPrompt {
    private AdminPasswordPrompt(){}
    static AlertDialog show(Activity activity,int title,int message,boolean creating,Consumer<char[]> action){
        LinearLayout form=new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(24*activity.getResources().getDisplayMetrics().density);
        form.setPadding(p,0,p,0);
        EditText first=field(activity,form,creating?R.string.new_password:R.string.local_password);
        EditText repeat=creating?field(activity,form,R.string.confirmation):null;
        CheckBox show=new CheckBox(activity);show.setText(R.string.show_password);show.setSaveEnabled(false);
        show.setOnCheckedChangeListener((v,checked)->{
            mask(first,checked);if(repeat!=null)mask(repeat,checked);
        });
        form.addView(show);
        AlertDialog.Builder builder=new AlertDialog.Builder(activity).setTitle(title).setView(form)
                .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,null);
        if(message!=0)builder.setMessage(message);
        AlertDialog dialog=builder.create();
        dialog.setOnDismissListener(d->{
            first.getText().clear();mask(first,false);
            if(repeat!=null){repeat.getText().clear();mask(repeat,false);}
        });
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        first.requestFocus();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            char[] password=read(first);
            if(password.length==0){first.setError(activity.getString(R.string.enter_password));return;}
            if(repeat!=null){
                char[] again=read(repeat);
                boolean same=Arrays.equals(password,again);Arrays.fill(again,'\0');
                if(!same){
                    Arrays.fill(password,'\0');repeat.getText().clear();
                    repeat.setError(activity.getString(R.string.mismatch));repeat.requestFocus();return;
                }
            }
            dialog.dismiss();action.accept(password);
        });
        return dialog;
    }
    private static EditText field(Activity activity,LinearLayout form,int hint){
        EditText e=new EditText(activity);
        e.setHint(hint);e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        // Apply transformation last, including the first display.
        mask(e,false);
        e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setFilters(new android.text.InputFilter[]{(src,start,end,dest,dstart,dend)->{
            if(dest.length()-(dend-dstart)+(end-start)<=256)return null;
            e.setError(activity.getString(R.string.input_too_long));
            return dest.subSequence(dstart,dend);
        }});
        form.addView(e);return e;
    }
    private static void mask(EditText e,boolean visible){
        e.setTransformationMethod(visible?null:PasswordTransformationMethod.getInstance());e.setSelection(e.length());
    }
    private static char[] read(EditText e){
        char[] result=new char[e.length()];e.getText().getChars(0,result.length,result,0);return result;
    }
}
