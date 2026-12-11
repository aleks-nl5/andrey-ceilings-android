package com.libellaro.d0bprobe;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.os.Build;

public final class InstallResultReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        synchronized (ProbeActivity.GUARD) {
            SharedPreferences p=ProbeActivity.prefs(c);
            if(!p.getBoolean("locked",false) || !("com.libellaro.d0bprobe.RESULT."+p.getString("nonce","")).equals(i.getAction())
                || i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1)!=p.getInt("session",-2)) return;
            int old=p.getInt("callback",Integer.MIN_VALUE);
            if(old==PackageInstaller.STATUS_SUCCESS || ProbeActivity.failure(old)) return;
            int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,Integer.MIN_VALUE);
            if(status==PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirmation;
                if(Build.VERSION.SDK_INT>=33) confirmation=i.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class);
                else confirmation=i.getParcelableExtra(Intent.EXTRA_INTENT);
                ProbeActivity.confirmation=confirmation;
            } else ProbeActivity.confirmation=null;
            p.edit().putInt("callback",status).putString("event","CALLBACK "+status).commit();
        }
    }
}
