package com.libellaro.admin;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.libellaro.admin.issuer.IssuerLicense;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Dedicated offline QR scanner. No image file, network, or license issuance. */
public final class QrCameraActivity extends ComponentActivity {
    static final String REQUEST="validated_request";
    private static final int CAMERA_PERMISSION=41;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean delivered=new AtomicBoolean();
    private PreviewView view;
    private TextView status;
    private ProcessCameraProvider provider;
    private ImageAnalysis analysis;
    private Preview preview;
    private volatile int epoch;
    private boolean resumed,requesting;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
        status=new TextView(this);status.setText(R.string.camera_aim);form.addView(status);
        view=new PreviewView(this);
        view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        form.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        Button cancel=new Button(this);cancel.setText(android.R.string.cancel);cancel.setOnClickListener(v->finish());form.addView(cancel);
        setContentView(form);
    }
    @Override protected void onResume(){
        super.onResume();resumed=true;
        if(delivered.get())return;
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera();
        else if(!requesting){
            requesting=true;requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_PERMISSION);
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=CAMERA_PERMISSION)return;
        requesting=false;
        if(results.length==0||results[0]!=PackageManager.PERMISSION_GRANTED){
            status.setText(R.string.camera_unavailable);
            // Do not repeatedly prompt after denial; return to image/paste options.
            setResult(RESULT_CANCELED,new Intent().putExtra("camera_unavailable",true));finish();
        }else if(resumed)startCamera();
    }
    private void startCamera(){
        if(analysis!=null||isFinishing()||delivered.get())return;
        final int session=++epoch;
        var future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            if(!resumed||session!=epoch||isFinishing()||isDestroyed())return;
            try{
                provider=future.get();
                CameraSelector selector=provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                        ?CameraSelector.DEFAULT_BACK_CAMERA:CameraSelector.DEFAULT_FRONT_CAMERA;
                preview=new Preview.Builder().build();
                preview.setSurfaceProvider(view.getSurfaceProvider());
                analysis=new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();
                analysis.setAnalyzer(worker,image->analyze(image,session));
                provider.bindToLifecycle(this,selector,preview,analysis);
                status.setText(R.string.camera_aim);
            }catch(Exception failure){
                stopCamera();status.setText(R.string.camera_unavailable);
            }
        },ContextCompat.getMainExecutor(this));
    }
    private void analyze(ImageProxy image,int session){
        try{
            if(delivered.get()||session!=epoch)return;
            int w=image.getWidth(),h=image.getHeight();
            if(w<=0||h<=0||(long)w*h>6_000_000L||image.getPlanes().length==0)return;
            ImageProxy.PlaneProxy plane=image.getPlanes()[0];
            ByteBuffer input=plane.getBuffer().duplicate();
            int base=input.position(),stride=plane.getRowStride(),step=plane.getPixelStride();
            if(stride<=0||step<=0||(long)(h-1)*stride+(long)(w-1)*step>=input.remaining())return;
            byte[] y=new byte[w*h];
            for(int row=0;row<h;row++){
                int offset=base+row*stride;
                if(step==1){input.position(offset);input.get(y,row*w,w);}
                else for(int col=0;col<w;col++)y[row*w+col]=input.get(offset+col*step);
            }
            var source=new PlanarYUVLuminanceSource(y,w,h,0,0,w,h,false);
            var binary=new BinaryBitmap(new HybridBinarizer(source));
            String raw=new QRCodeReader().decode(binary,Collections.singletonMap(DecodeHintType.TRY_HARDER,Boolean.TRUE)).getText();
            String valid=IssuerLicense.parseRequest(raw).value();
            runOnUiThread(()->{
                if(!resumed||session!=epoch||isFinishing()||isDestroyed()||!delivered.compareAndSet(false,true))return;
                stopCamera();
                setResult(RESULT_OK,new Intent().putExtra(REQUEST,valid));finish();
            });
        }catch(Exception ignored){
            // Ordinary no-code, invalid LBR1, or malformed frame: continue scanning.
        }finally{image.close();}
    }
    private void stopCamera(){
        epoch++;
        if(analysis!=null)analysis.clearAnalyzer();
        if(provider!=null&&analysis!=null&&preview!=null)provider.unbind(preview,analysis);
        analysis=null;preview=null;provider=null;
    }
    @Override protected void onPause(){resumed=false;stopCamera();super.onPause();}
    @Override protected void onDestroy(){stopCamera();worker.shutdown();super.onDestroy();}
}
