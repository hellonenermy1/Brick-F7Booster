package com.brick.f7booster;

import android.app.*;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.*;
import f7.core.*;
import java.util.*;

/** Complete status matrix. Unsupported sources have a reason, not an omitted field. */
public final class CapabilityMatrix {
    public static Map<Capabilities.Key,Capabilities.Observation> collect(Context context){
        var memory=new ActivityManager.MemoryInfo();context.getSystemService(ActivityManager.class).getMemoryInfo(memory);
        long storage=new StatFs(context.getNoBackupFilesDir().getAbsolutePath()).getAvailableBytes();
        int heat=-1;
        try{heat=context.getSystemService(PowerManager.class).getCurrentThermalStatus();}
        catch(RuntimeException unavailable){/* unknown */}
        return collect(context,memory.totalMem,memory.availMem,storage,heat,SystemClock.elapsedRealtime());
    }
    static Map<Capabilities.Key,Capabilities.Observation> collect(Context context,long total,long available,long storage,int heat,long now){
        var out=new EnumMap<Capabilities.Key,Capabilities.Observation>(Capabilities.Key.class);
        for(var key:Capabilities.Key.values())put(out,key,Capabilities.Status.UNVERIFIED,"No qualified adapter; no intervention authorized",now);
        put(out,Capabilities.Key.MODEL,Capabilities.Status.SUPPORTED,Build.MODEL,now);
        put(out,Capabilities.Key.BUILD,Capabilities.Status.SUPPORTED,"Build fingerprint available locally; refresh invalidates old evidence",now);
        put(out,Capabilities.Key.API,Capabilities.Status.SUPPORTED,"API "+Build.VERSION.SDK_INT+"; Phase B min API 33",now);
        boolean primary=AndroidIdentity.primaryReader(context);
        put(out,Capabilities.Key.PRIMARY_USER,primary?Capabilities.Status.SUPPORTED:Capabilities.Status.DENIED,"User 0 reader only. Secondary spaces and clones remain excluded",now);
        put(out,Capabilities.Key.INVENTORY,context.checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")==PackageManager.PERMISSION_GRANTED?Capabilities.Status.SUPPORTED:Capabilities.Status.DENIED,"Installed-package visibility; live roles remain separate",now);
        put(out,Capabilities.Key.PACKAGE_STATE,Capabilities.Status.SUPPORTED,"PackageManager install/signer/static state only; cached-only state not qualified",now);
        put(out,Capabilities.Key.MEMORY,total>0&&available>=0&&available<=total?Capabilities.Status.SUPPORTED:Capabilities.Status.UNVERIFIED,"ActivityManager bytes; threshold/lowMemory provided separately",now);
        put(out,Capabilities.Key.STORAGE,storage>0?Capabilities.Status.SUPPORTED:Capabilities.Status.UNAVAILABLE,"Private-storage free bytes; no IO benchmark or tuning",now);
        put(out,Capabilities.Key.SCREEN_LOCK,Capabilities.Status.SUPPORTED,"Keyguard and interactive screen queried per observation",now);
        if(PressureMonitor.thermal(heat)!=Session.Thermal.UNKNOWN){put(out,Capabilities.Key.THERMAL,Capabilities.Status.SUPPORTED,"Platform thermal status; battery temperature is separate",now);}else{put(out,Capabilities.Key.THERMAL,Capabilities.Status.UNAVAILABLE,"Thermal API unavailable; never assumed cool",now);}
        put(out,Capabilities.Key.FOREGROUND,Capabilities.Status.UNVERIFIED,"Incremental UsageEvents are advisory; independent exclusive-window evidence unavailable",now);
        put(out,Capabilities.Key.MEDIA,Capabilities.Status.UNVERIFIED,"No media/notification privilege requested; unknown means protected",now);
        return Map.copyOf(out);
    }
    private static void put(Map<Capabilities.Key,Capabilities.Observation> map,Capabilities.Key key,Capabilities.Status status,String reason,long now){map.put(key,new Capabilities.Observation(status,now,reason.length()>200?reason.substring(0,200):reason));}
    private CapabilityMatrix(){}
}
