package com.brick.f7booster;

import android.content.Context;
import android.os.BatteryManager;
import java.util.Locale;

/** Optional observations only. A requested KGSL clock is never treated as load. */
final class DeviceTiles {
    private DeviceTiles(){}
    static long clock(String raw){
        if(raw==null||!raw.matches("[1-9][0-9]{6,9}"))return -1;
        long hz=Long.parseLong(raw);
        return hz<=3000000000L?hz:-1;
    }
    static String clockLabel(long hz){
        if(hz<1000000||hz>3000000000L)return "Unavailable";
        return String.format(Locale.ROOT,"%.1f MHz",hz/1000000.0);
    }
    static String battery(Context context){
        try{
            var b=context.getSystemService(BatteryManager.class);
            return PlayCheck.charge(b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
                +(b.isCharging()?" · Charging":"");
        }catch(RuntimeException unavailable){return "Unknown";}
    }
    static String cpu(ShellSnapshot snapshot,long now){
        if(!ShellSnapshot.fresh(snapshot,now))return "Inspect";
        return snapshot.cpu().busy().isPresent()
            ?String.format(Locale.ROOT,"%.1f%%",snapshot.cpu().busy().getAsDouble()):"Unavailable";
    }
    static String gpu(ShellSnapshot snapshot,long now){
        if(!ShellSnapshot.fresh(snapshot,now))return "Inspect";
        return snapshot.preview()==null?clockLabel(snapshot.gpuHz()):"Inspect";
    }
}
