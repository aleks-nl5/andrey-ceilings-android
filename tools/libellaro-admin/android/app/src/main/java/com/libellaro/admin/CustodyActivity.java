package com.libellaro.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.method.PasswordTransformationMethod;
import android.widget.CheckBox;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.libellaro.admin.issuer.IssuerKey;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Real Admin custody UI candidate; no production provisioning or license issuance. */
public final class CustodyActivity extends Activity {
    private static final int OPEN = 10, SAVE = 11;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private EditText password;
    private CheckBox showPassword;
    private Button newKey, choose, submit, export, copy, saveLocal, registry;
    private AlertDialog confirmDialog;
    private boolean creating;
    private TextView status, publicInfo;
    private Uri selected;
    private byte[] encrypted;
    private String fingerprint;
    private boolean busy, picking;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        form.setPadding(p, p, p, p);
        scroll.addView(form);
        TextView title = new TextView(this);
        title.setText(R.string.admin_title);
        title.setTextSize(24);
        form.addView(title);
        TextView warning = new TextView(this);
        warning.setText(R.string.admin_warning);
        form.addView(warning);
        newKey = button(form, R.string.create, () -> {
            creating = true;
            selected = null;
            clearResult();
            resetPassword();
            status.setText(R.string.new_selected);
            updateButtons();
        });
        choose = button(form, R.string.choose, () -> picker(false));
        password = field(form, R.string.password);
        showPassword = new CheckBox(this);
        showPassword.setText(R.string.show_password);
        showPassword.setSaveEnabled(false);
        showPassword.setOnCheckedChangeListener((view, checked) -> {
            password.setTransformationMethod(checked ? null : PasswordTransformationMethod.getInstance());
            password.setSelection(password.length());
        });
        form.addView(showPassword);
        submit = button(form, R.string.inspect, () -> {
            if (creating) confirmNewPassword();
            else process(false, take(password));
        });
        export = button(form, R.string.export, () -> picker(true));
        copy = button(form, R.string.copy, () -> {
            if (fingerprint == null) return;
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.copy), fingerprint));
                status.setText(R.string.copied);
            }
        });
        saveLocal = button(form, R.string.save_local, () -> {
            if (busy || picking || encrypted == null) return;
            new AlertDialog.Builder(this).setMessage(R.string.save_local_confirm)
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(R.string.save_local,(d,w)->provisionLocal()).show();
        });
        registry = button(form, R.string.open_registry, () ->
                startActivity(new Intent(this,RegistryActivity.class)));
        status = new TextView(this);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(status);
        publicInfo = new TextView(this);
        publicInfo.setTextIsSelectable(true);
        form.addView(publicInfo);
        setContentView(scroll);
        updateButtons();
    }

    private EditText field(LinearLayout parent, int hint) {
        EditText text = new EditText(this);
        text.setHint(hint);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        text.setSingleLine(true);
        text.setSaveEnabled(false);
        text.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        text.setFilters(new InputFilter[]{(source,start,end,dest,dstart,dend)->{
            if(dest.length()-(dend-dstart)+(end-start)<=256)return null;
            android.widget.Toast.makeText(this,R.string.input_too_long,android.widget.Toast.LENGTH_SHORT).show();
            return dest.subSequence(dstart,dend);
        }});
        parent.addView(text);
        return text;
    }

    private Button button(LinearLayout parent, int label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        parent.addView(b);
        return b;
    }

    private void updateButtons() {
        boolean idle = !busy && !picking;
        boolean mode = creating || selected != null;
        newKey.setEnabled(idle);
        choose.setEnabled(idle);
        password.setVisibility(mode ? View.VISIBLE : View.GONE);
        showPassword.setVisibility(mode ? View.VISIBLE : View.GONE);
        submit.setVisibility(mode ? View.VISIBLE : View.GONE);
        password.setHint(creating ? R.string.new_password : R.string.password);
        submit.setText(creating ? R.string.create_confirm : R.string.inspect);
        submit.setEnabled(idle && mode);
        export.setEnabled(idle && encrypted != null);
        copy.setEnabled(idle && fingerprint != null);
        saveLocal.setEnabled(idle && encrypted != null);
        registry.setEnabled(idle);
        password.setEnabled(idle);
        showPassword.setEnabled(idle);
    }

    private static char[] take(EditText field) {
        char[] value = new char[field.length()];
        field.getText().getChars(0, value.length, value, 0);
        field.getText().clear();
        return value;
    }

    private void resetPassword() {
        password.getText().clear();
        showPassword.setChecked(false);
    }

    private void clearResult() {
        encrypted = null;
        fingerprint = null;
        publicInfo.setText("");
    }

    private void confirmNewPassword() {
        if (busy || picking || !creating || confirmDialog != null) return;
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        container.setPadding(p, 0, p, 0);
        EditText repeatField = field(container, R.string.confirmation);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.confirmation)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.create_confirm, (d, which) -> {
                    char[] secret = take(password);
                    char[] repeat = take(repeatField);
                    boolean matched = Arrays.equals(secret, repeat);
                    Arrays.fill(repeat, '\0');
                    if (!matched) {
                        Arrays.fill(secret, '\0');
                        resetPassword();
                        status.setText(R.string.mismatch);
                        return;
                    }
                    process(true, secret);
                }).create();
        confirmDialog = dialog;
        dialog.setOnDismissListener(d -> {
            repeatField.getText().clear();
            confirmDialog = null;
        });
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void process(boolean generate, char[] secret) {
        if (busy || picking || (!generate && selected == null)) {
            Arrays.fill(secret, '\0');
            return;
        }
        resetPassword();
        clearResult();
        Uri source = selected;
        busy = true;
        status.setText(R.string.working);
        updateButtons();
        io.execute(() -> {
            long start = SystemClock.elapsedRealtime();
            try {
                byte[] result;
                String pub, fp;
                try (IssuerKey key = generate ? IssuerKey.generate() : open(source, secret)) {
                    pub = key.publicSpki();
                    fp = key.fingerprint();
                    result = key.exportEncrypted(secret);
                    try (IssuerKey reopened = IssuerKey.importEncrypted(result, secret)) {
                        if (!pub.equals(reopened.publicSpki())) throw new IllegalStateException("Mismatch");
                    }
                }
                long elapsed = SystemClock.elapsedRealtime() - start;
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    encrypted = result;
                    fingerprint = fp;
                    publicInfo.setText(getString(R.string.public_info, pub, fp));
                    status.setText(getString(R.string.ready, elapsed));
                    busy = false;
                    updateButtons();
                });
            } catch (Exception failure) {
                finishFailure(R.string.failure);
            } finally {
                Arrays.fill(secret, '\0');
            }
        });
    }

    private void provisionLocal() {
        if (busy || picking || encrypted == null) return;
        char[] secret=take(password);
        resetPassword();
        byte[] snapshot=encrypted.clone();
        busy=true;
        updateButtons();
        status.setText(R.string.working);
        io.execute(() -> {
            try (AdminRegistry store=new AdminRegistry(this)) {
                store.provision(snapshot,secret);
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    busy=false;
                    status.setText(R.string.local_saved);
                    updateButtons();
                });
            } catch (Exception failure) { finishFailure(R.string.local_failure); }
            finally { Arrays.fill(secret,'\0'); }
        });
    }

    private IssuerKey open(Uri source, char[] secret) throws Exception {
        if (source == null || !"content".equals(source.getScheme())) throw new IllegalArgumentException();
        try (InputStream input = getContentResolver().openInputStream(source)) {
            if (input == null) throw new java.io.IOException();
            return IssuerKey.importEncrypted(input, secret);
        }
    }

    private void picker(boolean saving) {
        if (busy || picking || (saving && encrypted == null)) return;
        Intent intent = new Intent(saving ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(saving ? "application/octet-stream" : "*/*");
        if (saving) intent.putExtra(Intent.EXTRA_TITLE, "libellaro-test.lbissuer");
        picking = true;
        updateButtons();
        try {
            startActivityForResult(intent, saving ? SAVE : OPEN);
        } catch (Exception failure) {
            picking = false;
            status.setText(R.string.failure);
            updateButtons();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != OPEN && requestCode != SAVE) return;
        picking = false;
        Uri uri = data == null ? null : data.getData();
        if (resultCode != RESULT_OK || uri == null || !"content".equals(uri.getScheme())) {
            updateButtons();
            return;
        }
        if (requestCode == OPEN) {
            selected = uri;
            creating = false;
            resetPassword();
            clearResult();
            status.setText(R.string.selected);
            updateButtons();
            return;
        }
        if (encrypted == null) { updateButtons(); return; }
        byte[] snapshot = encrypted;
        busy = true;
        status.setText(R.string.working);
        updateButtons();
        io.execute(() -> {
            try {
                // ACTION_CREATE_DOCUMENT uses a user-chosen new file. Provider
                // durability is not guaranteed. Verify exact bytes after close.
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new java.io.IOException();
                    out.write(snapshot);
                    out.flush();
                }
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new java.io.IOException();
                    for (byte expected : snapshot) {
                        if (in.read() != (expected & 255)) throw new java.io.IOException("Readback mismatch");
                    }
                    if (in.read() != -1) throw new java.io.IOException("Trailing bytes");
                }
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    busy = false;
                    status.setText(R.string.saved);
                    updateButtons();
                });
            } catch (Exception failure) {
                finishFailure(R.string.save_failure);
            }
        });
    }

    private void finishFailure(int message) {
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            busy = false;
            status.setText(message);
            updateButtons();
        });
    }

    @Override protected void onStop() {
        if (confirmDialog != null) confirmDialog.dismiss();
        resetPassword();
        super.onStop();
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        encrypted = null;
        selected = null;
        fingerprint = null;
        super.onDestroy();
    }
}
