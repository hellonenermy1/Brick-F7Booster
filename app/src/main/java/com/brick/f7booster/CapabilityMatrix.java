package com.brick.f7booster;

import android.app.*;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.*;
import f7.core.*;
import rikka.shizuku.Shizuku;
import java.util.*;

/** Complete status matrix. Unsupported sources have a reason, not an omitted field. */
public final class CapabilityMatrix {
    public static Map<Capabilities.Key,Capabilities.Observation> collect(Context context){
        long now=SystemClock.elapsedRealtime();var out=new EnumMap<Capabilities.Key,Capabilities.Observation>(Capabilities.Key.class);
        for(var key:Capabilities.Key.values())put(out,key,Capabilities.Status.UNVERIFIED,"No qualified adapter; no intervention authorized",now);
        put(out,Capabilities.Key.MODEL,Capabilities.Status.SUPPORTED,Build.MODEL,now);
        put(out,Capabilities.Key.BUILD,Capabilities.Status.SUPPORTED,"Build fingerprint available locally; refresh invalidates old evidence",now);
        put(out,Capabilities.Key.API,Build.VERSION.SDK_INT>=33?Capabilities.Status.SUPPORTED:Capabilities.Status.UNAVAILABLE,"API "+Build.VERSION.SDK_INT+"; Phase A min API 33",now);
        boolean primary=android.os.Process.myUid()/100000==0;
        put(out,Capabilities.Key.PRIMARY_USER,primary?Capabilities.Status.SUPPORTED:Capabilities.Status.DENIED,"Only primary-user identity accepted; managed/dual profiles not qualified",now);
        put(out,Capabilities.Key.INVENTORY,context.checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")==PackageManager.PERMISSION_GRANTED?Capabilities.Status.SUPPORTED:Capabilities.Status.DENIED,"Installed-package visibility; live roles remain separate",now);
        put(out,Capabilities.Key.PACKAGE_STATE,Capabilities.Status.SUPPORTED,"PackageManager install/signer/static state only; cached-only state not qualified",now);
        var memory=new ActivityManager.MemoryInfo();context.getSystemService(ActivityManager.class).getMemoryInfo(memory);
        put(out,Capabilities.Key.MEMORY,memory.totalMem>0&&memory.availMem>=0&&memory.availMem<=memory.totalMem?Capabilities.Status.SUPPORTED:Capabilities.Status.UNVERIFIED,"ActivityManager bytes; threshold/lowMemory provided separately",now);
        put(out,Capabilities.Key.STORAGE,context.getNoBackupFilesDir().getUsableSpace()>0?Capabilities.Status.SUPPORTED:Capabilities.Status.UNAVAILABLE,"Private-storage free bytes; no IO benchmark or tuning",now);
        put(out,Capabilities.Key.SCREEN_LOCK,Capabilities.Status.SUPPORTED,"Keyguard and interactive screen queried per observation",now);
        try{context.getSystemService(PowerManager.class).getCurrentThermalStatus();put(out,Capabilities.Key.THERMAL,Capabilities.Status.SUPPORTED,"Platform thermal status; battery temperature is separate",now);}catch(RuntimeException unavailable){put(out,Capabilities.Key.THERMAL,Capabilities.Status.UNAVAILABLE,"Thermal API unavailable; never assumed cool",now);}
        try{
            boolean alive=Shizuku.pingBinder();
            put(out,Capabilities.Key.BINDER,alive?Capabilities.Status.SUPPORTED:Capabilities.Status.UNAVAILABLE,"Shizuku binder current snapshot",now);
            if(alive){
                boolean granted=Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;
                put(out,Capabilities.Key.SHIZUKU,granted&&Shizuku.getVersion()>=13?Capabilities.Status.SUPPORTED:granted?Capabilities.Status.UNAVAILABLE:Capabilities.Status.DENIED,"Requires Shizuku API 13+ and explicit permission",now);
                put(out,Capabilities.Key.SHELL_UID,Shizuku.getUid()==2000?Capabilities.Status.SUPPORTED:Capabilities.Status.DENIED,"Only shell UID 2000; root is rejected",now);
            }
        }catch(RuntimeException unavailable){put(out,Capabilities.Key.SHIZUKU,Capabilities.Status.UNAVAILABLE,"Binder/permission changed; refresh required",now);}
        put(out,Capabilities.Key.FOREGROUND,Capabilities.Status.UNVERIFIED,"Incremental UsageEvents are advisory; independent exclusive-window evidence unavailable",now);
        put(out,Capabilities.Key.MEDIA,Capabilities.Status.UNVERIFIED,"No media/notification privilege requested; unknown means protected",now);
        return Map.copyOf(out);
    }
    private static void put(Map<Capabilities.Key,Capabilities.Observation> map,Capabilities.Key key,Capabilities.Status status,String reason,long now){map.put(key,new Capabilities.Observation(status,now,reason.length()>200?reason.substring(0,200):reason));}
    private CapabilityMatrix(){}
}
