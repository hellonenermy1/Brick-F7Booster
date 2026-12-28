package com.brick.f7booster;

import android.content.Context;
import android.content.pm.*;
import f7.core.Identity;
import java.security.*;

/** Resolve installation identity from PackageManager, never a UI-supplied signer or UID. */
public final class AndroidIdentity {
    public static boolean primaryReader(Context context){
        try{var users=context.getSystemService(android.os.UserManager.class);return android.os.Process.myUid()/100000==0&&users!=null&&!users.isManagedProfile();}catch(RuntimeException unavailable){return false;}
    }
    public static boolean primaryProfile(Context context){
        try{var users=context.getSystemService(android.os.UserManager.class);return android.os.Process.myUid()/100000==0&&users!=null&&!users.isManagedProfile()&&users.getUserProfiles().size()==1;}catch(RuntimeException unavailable){return false;}
    }
    public static Identity resolve(Context context,String pkg)throws PackageManager.NameNotFoundException {
        if(android.os.Process.myUid()/100000!=0)throw new SecurityException("Primary user required");
        var p=context.getPackageManager().getPackageInfo(pkg,PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
        if(p.applicationInfo==null||p.signingInfo==null||p.signingInfo.hasMultipleSigners()||p.signingInfo.getApkContentsSigners()==null||p.signingInfo.getApkContentsSigners().length!=1)throw new SecurityException("Unverified install identity");
        String cert=certificate(p);
        return new Identity(pkg,0,p.applicationInfo.uid,p.firstInstallTime,cert);
    }
    public static String certificate(PackageInfo p){
        try{
            byte[] raw=MessageDigest.getInstance("SHA-256").digest(p.signingInfo.getApkContentsSigners()[0].toByteArray());
            StringBuilder hex=new StringBuilder();for(byte value:raw){hex.append(Character.forDigit((value>>>4)&15,16));hex.append(Character.forDigit(value&15,16));}return hex.toString();
        }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private AndroidIdentity(){}
}
