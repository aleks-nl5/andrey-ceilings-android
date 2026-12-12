package com.libellaro.admin;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.libellaro.admin.issuer.IssuerLicense;
import java.util.Collections;

/** Offline image QR decoding only. Never open a decoded URL or issue automatically. */
final class QrImageRequest{
    private QrImageRequest(){}
    static String decode(ContentResolver resolver,Uri uri)throws Exception{
        if(uri==null||!"content".equals(uri.getScheme()))throw new IllegalArgumentException();
        Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri),(decoder,info,source)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            if(w<=0||h<=0||w>8192||h>8192||(long)w*h>32_000_000L)
                throw new IllegalArgumentException("Image too large");
            int sample=1;while(Math.max(w,h)/sample>2400)sample*=2;
            decoder.setTargetSampleSize(sample);decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        try{
            int w=bitmap.getWidth(),h=bitmap.getHeight();
            if(w<=0||h<=0||(long)w*h>6_000_000L)throw new IllegalArgumentException("Image too large");
            int[] pixels=new int[w*h];bitmap.getPixels(pixels,0,w,0,0,w,h);
            var image=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)));
            String request=new QRCodeReader().decode(image,Collections.singletonMap(DecodeHintType.TRY_HARDER,Boolean.TRUE)).getText();
            return IssuerLicense.parseRequest(request).value();
        }finally{bitmap.recycle();}
    }
}
