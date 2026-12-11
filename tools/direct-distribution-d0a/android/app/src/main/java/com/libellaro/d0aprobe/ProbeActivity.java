package com.libellaro.d0aprobe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.widget.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

// Isolated observation only: the disposable issuer is NOT a production trust anchor.
public final class ProbeActivity extends Activity {
    private static final String ALIAS = "d0a-device-p256-v1";
    private static final byte[] DOMAIN = "LIBELLARO-D0A-LICENSE-V1\0".getBytes(StandardCharsets.US_ASCII);
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private final SecureRandom rng = new SecureRandom();
    private SharedPreferences prefs;
    private TextView status;
    private Button generate, issue, increment, lose, refresh;
    private boolean busy;

    interface Action { void run() throws Exception; }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("d0a_fixture", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(20 * getResources().getDisplayMetrics().density);
        column.setPadding(p,p,p,p);
        column.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(p + bars.left, p + bars.top, p + bars.right, p + bars.bottom);
            return insets;
        });
        scroll.addView(column);
        status = new TextView(this);
        status.setTextIsSelectable(true);
        status.setTextSize(15);
        column.addView(status);
        generate = button(column, "Generate / reuse device key", this::generate);
        issue = button(column, "Issue disposable test license", this::issue);
        increment = button(column, "Increment synthetic counter", () -> {
            if (!valid()) throw new IllegalStateException("LOCKED");
            save(prefs.edit().putInt("counter", prefs.getInt("counter",0)+1));
        });
        refresh = button(column, "Recheck", () -> {});
        lose = new Button(this);
        lose.setText("Simulate loss of TEST key");
        lose.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Delete only this probe key?")
            .setMessage("The saved test license and counter will remain.")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->run(() -> store().deleteEntry(ALIAS))).show());
        column.addView(lose);
        setContentView(scroll);
        run(() -> {});
    }
    private Button button(LinearLayout c,String label,Action action) {
        Button b=new Button(this);b.setText(label);b.setOnClickListener(v->run(action));c.addView(b);return b;
    }
    private void save(SharedPreferences.Editor editor) {
        if (!editor.commit()) throw new IllegalStateException("PERSIST_FAILED");
    }
    private KeyStore store() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;
    }
    private KeyStore.PrivateKeyEntry entry() throws Exception {
        return (KeyStore.PrivateKeyEntry)store().getEntry(ALIAS,null);
    }
    private static byte[] hash(byte[] b)throws Exception{return MessageDigest.getInstance("SHA-256").digest(b);}
    private static String b64(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    private static byte[] decode(String s) {
        byte[] b=Base64.getUrlDecoder().decode(s);
        if(!b64(b).equals(s))throw new IllegalArgumentException("base64");
        return b;
    }
    private static byte[] sign(PrivateKey k,byte[] b)throws Exception{
        Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(k);s.update(b);return s.sign();
    }
    private static boolean verify(PublicKey k,byte[] b,byte[] sig)throws Exception{
        Signature s=Signature.getInstance("SHA256withECDSA");s.initVerify(k);s.update(b);return s.verify(sig);
    }
    private static byte[] payload(byte[] i,byte[] d,byte[] id)throws Exception{
        if(id.length!=16)throw new IllegalArgumentException("id");
        return ByteBuffer.allocate(DOMAIN.length+80).put(DOMAIN).put(hash(i)).put(hash(d)).put(id).array();
    }
    private static boolean license(String token,byte[] issuer,byte[] device){
        try {
            if(token.length()>512)return false;
            String[] a=token.split("\\.",-1);
            if(a.length!=3||!a[0].equals("D0A1"))return false;
            byte[] data=decode(a[1]),sig=decode(a[2]);
            if(data.length!=DOMAIN.length+80||sig.length<8||sig.length>72)return false;
            if(!MessageDigest.isEqual(data,payload(issuer,device,Arrays.copyOfRange(data,data.length-16,data.length))))return false;
            PublicKey pub=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(issuer));
            return verify(pub,data,sig);
        }catch(Exception e){return false;}
    }
    private boolean possession(KeyStore.PrivateKeyEntry k)throws Exception{
        byte[] c=new byte[32];rng.nextBytes(c);
        return verify(k.getCertificate().getPublicKey(),c,sign(k.getPrivateKey(),c));
    }
    private void generate()throws Exception{
        if(entry()==null){
            KeyPairGenerator g=KeyPairGenerator.getInstance("EC","AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256).setUserAuthenticationRequired(false).build());
            g.generateKeyPair();
        }
    }
    private void issue()throws Exception{
        KeyStore.PrivateKeyEntry k=entry();
        if(k==null||!possession(k))throw new IllegalStateException("NO_DEVICE_KEY");
        KeyPairGenerator g=KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));KeyPair issuer=g.generateKeyPair();
        byte[] i=issuer.getPublic().getEncoded(),d=k.getCertificate().getPublicKey().getEncoded(),id=new byte[16];
        rng.nextBytes(id);
        byte[] data=payload(i,d,id);
        String token="D0A1."+b64(data)+"."+b64(sign(issuer.getPrivate(),data));
        if(!license(token,i,d))throw new IllegalStateException("ISSUE_FAILED");
        save(prefs.edit().putString("issuer",b64(i)).putString("token",token));
    }
    private boolean valid()throws Exception{
        KeyStore.PrivateKeyEntry k=entry();
        return k!=null&&possession(k)&&license(prefs.getString("token",""),
            decode(prefs.getString("issuer","")),k.getCertificate().getPublicKey().getEncoded());
    }
    private String fixture() {
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("pc-fixture.txt"),StandardCharsets.US_ASCII))){
            byte[] i=decode(r.readLine()),d=decode(r.readLine());String t=r.readLine();
            byte[] other=d.clone();other[other.length-1]^=1;
            return license(t,i,d)&&!license(t,i,other)&&!license(t+"=",i,d)&&r.readLine()==null?"PASS":"FAIL";
        }catch(Exception e){return "UNAVAILABLE:"+e.getClass().getSimpleName();}
    }
    private String level(PrivateKey k)throws Exception{
        KeyInfo info=KeyFactory.getInstance(k.getAlgorithm(),"AndroidKeyStore").getKeySpec(k,KeyInfo.class);
        if(Build.VERSION.SDK_INT>=31){
            switch(info.getSecurityLevel()){
                case KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT:return "TEE";
                case KeyProperties.SECURITY_LEVEL_STRONGBOX:return "STRONGBOX";
                case KeyProperties.SECURITY_LEVEL_SOFTWARE:return "SOFTWARE";
                case KeyProperties.SECURITY_LEVEL_UNKNOWN_SECURE:return "UNKNOWN_SECURE";
                default:return "UNKNOWN:"+info.getSecurityLevel();
            }
        }
        return info.isInsideSecureHardware()?"HARDWARE (API30)":"NOT_HARDWARE (API30)";
    }
    private void run(Action action){
        if(busy)return;
        busy=true;
        for(Button b:new Button[]{generate,issue,increment,lose,refresh})b.setEnabled(false);
        EXECUTOR.execute(()->{
            String error="";
            try{action.run();}catch(Exception e){error="\nAction failed: "+e.getClass().getSimpleName();}
            boolean active=false,hasKey=false;
            String report;
            try{
                KeyStore.PrivateKeyEntry k=entry();hasKey=k!=null;
                active=valid();
                report="D0A ONLY — synthetic data\nVersion: "+getPackageManager().getPackageInfo(getPackageName(),0).getLongVersionCode()+
                    "\nAPI: "+Build.VERSION.SDK_INT+"\nPC fixture: "+fixture()+
                    "\nKey: "+(k==null?"MISSING":"PRESENT")+
                    (k==null?"":"\nFingerprint: "+b64(hash(k.getCertificate().getPublicKey().getEncoded()))+
                        "\nPrivate encoding null: "+(k.getPrivateKey().getEncoded()==null)+
                        "\nSecurity level: "+level(k.getPrivateKey())+"\nPossession: "+(possession(k)?"PASS":"FAIL"))+
                    "\nSaved license: "+(!prefs.getString("token","").isEmpty())+
                    "\nActivation: "+(active?"VALID":"LOCKED")+"\nCounter: "+prefs.getInt("counter",0)+error;
            }catch(Exception e){report="D0A observation failed: "+e.getClass().getSimpleName()+error;active=false;}
            final String result=report;final boolean ready=active,present=hasKey;
            runOnUiThread(()->{
                if(isDestroyed())return;
                status.setText(result);busy=false;
                generate.setEnabled(true);issue.setEnabled(present);increment.setEnabled(ready);
                refresh.setEnabled(true);lose.setEnabled(present);
            });
        });
    }
}
