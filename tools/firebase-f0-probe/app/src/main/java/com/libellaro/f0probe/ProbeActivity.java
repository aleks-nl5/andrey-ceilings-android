package com.libellaro.f0probe;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Intent;
import android.os.Process;
import android.net.Uri;
import android.provider.Settings;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.firebase.appdistribution.AppDistributionRelease;
import com.google.firebase.appdistribution.FirebaseAppDistribution;
import com.google.firebase.appdistribution.FirebaseAppDistributionException;
import com.google.firebase.appdistribution.UpdateStatus;

/** Disposable observation harness, never a production update/recovery policy. */
public final class ProbeActivity extends Activity {
    // All accesses are on the main thread. Prevent a second check from replacing the
    // SDK's cached release during an explicit update, including Activity recreation.
    private static boolean busy;
    private static boolean diagnosticsInstalled;
    private static final Object diagnosticLock = new Object();
    private static final String DIAG = "f0_diagnostics";
    private static AppDistributionRelease selected;
    private SharedPreferences journal;
    private FirebaseAppDistribution sdk;
    private TextView status;
    private Button signIn, signOut, check, update, increment, next;
    private final SharedPreferences.OnSharedPreferenceChangeListener observer =
            (prefs, key) -> runOnUiThread(this::render);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        journal = getSharedPreferences("f0_observation", MODE_PRIVATE);
        installDiagnostics(getApplication());
        observeProcessExit();
        sdk = FirebaseAppDistribution.getInstance();
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        column.setPadding(p, p, p, p);
        status = new TextView(this);
        status.setTextIsSelectable(true);
        column.addView(status);
        signIn = button(column, "Sign in tester", () -> {
            if (busy || pending()) return;
            busy = true; selected = null; render();
            sdk.signInTester().addOnCompleteListener(t -> {
                busy = false; record(t.isSuccessful() ? "SIGN_IN_OK" : error(t.getException()));
            });
        });
        signOut = button(column, "Sign out tester", () -> {
            if (busy || pending()) return;
            selected = null; sdk.signOutTester(); record("SIGNED_OUT");
        });
        button(column, "Allow APK installation (Android settings)", () -> {
            if (busy || pending()) return;
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
        });
        check = button(column, "Check release", this::checkRelease);
        update = button(column, "Confirm SDK update", this::confirmUpdate);
        increment = button(column, "Increment synthetic record", () -> {
            if (!busy && !pending()) {
                persist(journal.edit().putInt("counter", counter() + 1));
                record("SYNTHETIC_WRITE");
            }
        });
        next = button(column, "Acknowledge terminal observation (test only)", this::acknowledge);
        button(column, "Allow progress notifications (optional)", () -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4);
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);
        observeInstalled();
        journal.registerOnSharedPreferenceChangeListener(observer);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (journal != null) { observeInstalled(); render(); }
    }

    @Override protected void onDestroy() {
        if (journal != null) journal.unregisterOnSharedPreferenceChangeListener(observer);
        super.onDestroy();
    }

    private static void diagnostic(Context context, String event) {
        synchronized (diagnosticLock) {
            SharedPreferences p = context.getSharedPreferences(DIAG, MODE_PRIVATE);
            String log = p.getString("log", "") + "\n" + System.currentTimeMillis()
                    + " pid=" + Process.myPid() + " " + event;
            if (log.length() > 9000) log = log.substring(log.length() - 9000);
            p.edit().putString("log", log).commit();
        }
    }

    private static void installDiagnostics(Application app) {
        if (diagnosticsInstalled) return;
        diagnosticsInstalled = true;
        diagnostic(app, "PROCESS_START api=" + Build.VERSION.SDK_INT
                + " targetSdk=" + app.getApplicationInfo().targetSdkVersion);
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        if (previous != null) Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                // Class and method names only: never record exception messages or URLs.
                Throwable cause = error;
                StringBuilder details = new StringBuilder("UNCAUGHT");
                for (int c = 0; cause != null && c < 3; c++, cause = cause.getCause()) {
                    details.append(" ").append(cause.getClass().getName());
                    StackTraceElement[] frames = cause.getStackTrace();
                    for (int i = 0; i < Math.min(12, frames.length); i++) {
                        details.append("\n  ").append(frames[i].getClassName())
                                .append(".").append(frames[i].getMethodName())
                                .append(":").append(frames[i].getLineNumber());
                    }
                }
                diagnostic(app, details.toString());
            } catch (Throwable ignored) {
                // Diagnostics must not prevent the original crash handler from running.
            } finally { previous.uncaughtException(thread, error); }
        });
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            private void event(Activity a, String state) {
                diagnostic(app, state + ":" + a.getClass().getName());
            }
            public void onActivityCreated(Activity a, Bundle b) { event(a, "CREATE"); }
            public void onActivityStarted(Activity a) { event(a, "START"); }
            public void onActivityResumed(Activity a) { event(a, "RESUME"); }
            public void onActivityPaused(Activity a) { event(a, "PAUSE"); }
            public void onActivityStopped(Activity a) { event(a, "STOP"); }
            public void onActivitySaveInstanceState(Activity a, Bundle b) { event(a, "SAVE"); }
            public void onActivityDestroyed(Activity a) { event(a, "DESTROY"); }
        });
    }

    private void observeProcessExit() {
        int pid = journal.getInt("updatePid", 0);
        long started = journal.getLong("updateStartedAt", 0);
        if (!pending() || pid == 0 || started == 0) return;
        ActivityManager am = getSystemService(ActivityManager.class);
        if (am == null) return;
        try {
            for (ApplicationExitInfo exit : am.getHistoricalProcessExitReasons(getPackageName(), pid, 5)) {
                if (exit.getTimestamp() < started || exit.getTimestamp() == journal.getLong("exitObservedAt", 0))
                    continue;
                diagnostic(this, "UPDATE_PROCESS_EXIT pid=" + exit.getPid()
                        + " reason=" + exit.getReason() + " status=" + exit.getStatus()
                        + " at=" + exit.getTimestamp());
                persist(journal.edit().putLong("exitObservedAt", exit.getTimestamp()));
                break;
            }
        } catch (RuntimeException e) {
            diagnostic(this, "EXIT_QUERY_FAILED:" + e.getClass().getName());
        }
    }

    private Button button(LinearLayout column, String title, Runnable action) {
        Button b = new Button(this); b.setText(title); b.setOnClickListener(v -> action.run());
        column.addView(b); return b;
    }

    private long installed() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode(); }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
    }

    private long target() { return journal.getLong("target", 0); }
    private int counter() { return journal.getInt("counter", 0); }
    private boolean pending() { return target() != 0; }

    private void persist(SharedPreferences.Editor editor) {
        if (!editor.commit()) throw new IllegalStateException("Probe journal write failed");
    }

    private void record(String event) {
        String history = journal.getString("history", "") + "\n" + event;
        if (history.length() > 6000) history = history.substring(history.length() - 6000);
        persist(journal.edit().putString("history", history));
        if (!isDestroyed()) render();
    }

    private String error(Exception e) {
        if (e instanceof FirebaseAppDistributionException)
            return "SDK_ERROR:" + ((FirebaseAppDistributionException) e).getErrorCode().name();
        // Never log arbitrary exception text, email, credentials or URLs.
        return e == null ? "SDK_CANCELLED_OR_UNKNOWN" : "SDK_ERROR_OTHER";
    }

    private void checkRelease() {
        if (busy || pending() || !sdk.isTesterSignedIn()) return;
        busy = true; selected = null; render();
        sdk.checkForNewRelease().addOnCompleteListener(t -> {
            busy = false;
            if (t.isSuccessful()) {
                selected = t.getResult();
                record(selected == null ? "NO_RELEASE" :
                        "CHECK_RELEASE:" + selected.getVersionCode() + ":" + selected.getBinaryType());
            } else record(error(t.getException()));
        });
    }

    private void confirmUpdate() {
        final AppDistributionRelease release = selected;
        if (busy || pending() || release == null || !sdk.isTesterSignedIn()) return;
        // Only APKs; no Play/AAB path in this test.
        if (!"APK".equals(release.getBinaryType().name()) || release.getVersionCode() <= installed()) {
            record("REJECT_UNEXPECTED_RELEASE"); return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            record("PREFLIGHT_INSTALL_PERMISSION_MISSING"); return;
        }
        new AlertDialog.Builder(this).setTitle("Run disposable update?")
                .setMessage("Target version " + release.getVersionCode() + ". Network: " + network()
                        + ". The synthetic record will be locked before SDK download. Mobile data may be used.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Start", (d, w) -> startUpdate(release)).show();
    }

    private void startUpdate(AppDistributionRelease release) {
        if (busy || pending() || selected != release || !sdk.isTesterSignedIn()) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            record("PREFLIGHT_INSTALL_PERMISSION_MISSING"); return;
        }
        busy = true;
        final String transaction = java.util.UUID.randomUUID().toString();
        // Atomic synthetic snapshot and lock, NOT real SQLite/SQLCipher backup.
        persist(journal.edit().putString("transaction", transaction).putLong("source", installed()).putLong("target", release.getVersionCode())
                .putInt("snapshot", counter()).putString("progress", "STARTING")
                .putString("task", "IN_FLIGHT").putInt("updatePid", Process.myPid())
                .putLong("updateStartedAt", System.currentTimeMillis()).remove("exitObservedAt")
                .remove("verified"));
        selected = null;
        record("START_UPDATE:" + target());
        diagnostic(this, "SDK_UPDATE_START target=" + target());
        try {
            sdk.updateApp().addOnProgressListener(getMainExecutor(), p -> {
                if (!transaction.equals(journal.getString("transaction", ""))) return;
                String s = p.getUpdateStatus().name();
                if (!s.equals(journal.getString("progress", ""))) {
                    diagnostic(this, "SDK_PROGRESS:" + s);
                    record("PROGRESS:" + s);
                }
                persist(journal.edit().putString("progress", s)
                        .putLong("bytes", p.getApkBytesDownloaded()).putLong("total", p.getApkFileTotalBytes()));
            }).addOnCompleteListener(getMainExecutor(), t -> {
                if (!transaction.equals(journal.getString("transaction", ""))) return;
                // Neither success callback nor DOWNLOADED proves a completed install.
                busy = false;
                String result = t.isSuccessful() ? "SUCCESS_CALLBACK" : error(t.getException());
                persist(journal.edit().putString("task", result));
                diagnostic(this, "SDK_COMPLETE:" + result);
                record(result);
            });
        } catch (RuntimeException e) {
            busy = false;
            persist(journal.edit().putString("task", "SDK_START_EXCEPTION_UNKNOWN"));
            diagnostic(this, "SDK_START_EXCEPTION:" + e.getClass().getName());
            record("SDK_START_EXCEPTION_UNKNOWN");
        }
    }

    private void observeInstalled() {
        if (!pending()) return;
        long source = journal.getLong("source", 0);
        String result = installed() == target() ?
                (counter() == journal.getInt("snapshot", -1) ? "EXPECTED_VERSION_FIXTURE_OK" : "FIXTURE_MISMATCH")
                : installed() == source ? "SOURCE_VERSION_STILL_INSTALLED" : "UNEXPECTED_VERSION";
        if (!result.equals(journal.getString("verified", ""))) {
            persist(journal.edit().putString("verified", result));
            record("OBSERVED:" + result);
        }
    }

    private boolean knownTerminal() {
        if (!pending() || busy) return false;
        if ("EXPECTED_VERSION_FIXTURE_OK".equals(journal.getString("verified", ""))) return true;
        if (installed() != journal.getLong("source", 0) || counter() != journal.getInt("snapshot", -1))
            return false;
        String s = journal.getString("progress", "");
        // An observation only; user must separately verify system installer is closed.
        return s.equals(UpdateStatus.INSTALL_CANCELED.name()) || s.equals(UpdateStatus.INSTALL_FAILED.name())
                || s.equals(UpdateStatus.DOWNLOAD_FAILED.name()) || s.equals(UpdateStatus.UPDATE_CANCELED.name());
    }

    private void acknowledge() {
        if (!knownTerminal()) return;
        new AlertDialog.Builder(this).setTitle("Test-only acknowledgement")
                .setMessage("Only after manually verifying no installer remains pending. This does not prove a production-safe recovery path.")
                .setNegativeButton("Cancel", null).setPositiveButton("Acknowledge", (d, w) -> {
                    if (!knownTerminal()) return;
                    record("MANUAL_ACKNOWLEDGEMENT:" + target());
                    persist(journal.edit().remove("transaction").remove("target").remove("source").remove("snapshot")
                            .remove("verified").remove("progress").remove("task").remove("bytes").remove("total")
                            .remove("updatePid").remove("updateStartedAt").remove("exitObservedAt"));
                }).show();
    }

    private String network() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return "unknown";
        NetworkCapabilities cap = manager.getNetworkCapabilities(manager.getActiveNetwork());
        if (cap == null) return "offline/unknown";
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "cellular";
        return "other";
    }

    private void render() {
        if (status == null || isDestroyed()) return;
        boolean locked = pending(), signed = sdk.isTesterSignedIn();
        status.setText("F0 ONLY — synthetic data\nInstalled code: " + installed()
                + " | signed in: " + signed + "\nNetwork: " + network()
                + " | unknown sources allowed: " + getPackageManager().canRequestPackageInstalls()
                + "\nCounter: " + counter() + " | locked: " + locked
                + "\nSelected: " + (selected == null ? "-" : selected.getVersionCode())
                + "\nTarget: " + target() + " | snapshot: " + journal.getInt("snapshot", -1)
                + "\nProgress: " + journal.getString("progress", "-") + " "
                + journal.getLong("bytes", 0) + "/" + journal.getLong("total", 0)
                + "\nTask: " + journal.getString("task", "-")
                + "\nStartup observation: " + journal.getString("verified", "-")
                + "\n" + journal.getString("history", "")
                + "\n\nDIAGNOSTICS (local only):\n"
                + getSharedPreferences(DIAG, MODE_PRIVATE).getString("log", ""));
        signIn.setEnabled(!locked && !busy && !signed);
        signOut.setEnabled(!locked && !busy && signed);
        check.setEnabled(!locked && !busy && signed);
        update.setEnabled(!locked && !busy && signed && selected != null);
        increment.setEnabled(!locked && !busy);
        next.setEnabled(knownTerminal());
    }
}
