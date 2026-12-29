package com.brick.f7booster;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.util.Locale;
import f7.core.RecoveryStartup;

/** Two user-visible snapshots. No game process inspection or background sampler. */
final class PlayCheck {
    private PlayCheck(){}
    record Sample(long at,long cpuMs,long available,long total,long threshold,boolean low,
                  int thermal,int battery,boolean saver,boolean interactive){
        String advice(){
            if(!interactive)return "Unlock the phone and return to the app.";
            if(thermal<0||thermal>6)return "Thermal reading unavailable. Retry.";
            if(thermal>=2)return "Let the phone cool before starting a game.";
            if(total<=0||available<0||available>total||threshold<=0||threshold>total)
                return "RAM readings incomplete. Retry.";
            if(low||available<=threshold)return "Android reports low memory. Save your work and review open apps.";
            if(thermal==1)return "Mild thermal limits. Consider a lower frame cap.";
            if(saver)return "Battery saver is on. Performance may be limited.";
            if(battery>=0&&battery<=15)return "Battery is low. Consider a shorter session.";
            return "No local heat or RAM warning.";
        }
        boolean eligible(){
            return interactive && thermal>=0 && thermal<2 && total>0 && threshold>0 &&
                available>threshold && available<=total && !low;
        }
        String summary(){
            return advice()+"\n\nAvailable RAM   "+ram(this)+"\nThermal   "+heat(thermal)+
                "\nBattery   "+charge(battery)+"\nBattery saver   "+(saver?"On":"Off");
        }
    }
    static String ram(Sample s){
        return s.available<0||s.total<=0||s.available>s.total?"Unknown":s.available/1048576+" MiB";
    }
    static String heat(int n){
        return switch(n){case 0->"Normal";case 1->"Light";case 2->"Moderate";case 3->"Severe";
            case 4->"Critical";case 5->"Emergency";case 6->"Shutdown";default->"Unknown";};
    }
    static String charge(int n){return n<0||n>100?"Unknown":n+"%";}
    static Sample sample(Context c){
        var m=new ActivityManager.MemoryInfo();
        c.getSystemService(ActivityManager.class).getMemoryInfo(m);
        var power=c.getSystemService(PowerManager.class);
        int battery=c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return new Sample(SystemClock.elapsedRealtime(),android.os.Process.getElapsedCpuTime(),
            m.availMem,m.totalMem,m.threshold,m.lowMemory,power.getCurrentThermalStatus(),battery,
            power.isPowerSaveMode(),power.isInteractive()&&!c.getSystemService(KeyguardManager.class).isKeyguardLocked());
    }
    static boolean fresh(long at,long now,long limit){return at>=0 && now>=at && now-at<=limit;}
    static String compare(Sample before,Sample after){
        if(!fresh(before.at,after.at,7200000)||before.total!=after.total||before.total<=0)
            return "Comparison expired or memory totals changed. Run a fresh check.";
        long elapsed=after.at-before.at;
        String cpu=elapsed<10000||before.cpuMs<0||after.cpuMs<before.cpuMs?"Insufficient interval":
            String.format(Locale.ROOT,"%.2f%% of one core",100.0*(after.cpuMs-before.cpuMs)/elapsed);
        return "Before launch → return · "+elapsed/1000+" s apart\nAvailable RAM   "+ram(before)+" → "+ram(after)
            +"\nThermal   "+heat(before.thermal)+" → "+heat(after.thermal)
            +"\nBattery   "+charge(before.battery)+" → "+charge(after.battery)
            +"\nBrick process CPU   "+cpu+"\n\n"+after.advice()
            +"\nTwo snapshots only. Time away may include other apps. See the separate FPS card if tested. No boost verified.";
    }
    static Intent launcher(Context c,GameBook.Entry e,GameBook book,SafetyRuntime owner)throws Exception{
        String pkg=e.id().pkg();
        if(GameBook.nativeComponent(pkg)||!AndroidIdentity.primaryReader(c)||pkg.equals(c.getPackageName())||!e.equals(book.saved(pkg))
                ||owner.fieldRecovery().status()!=RecoveryStartup.Status.EMPTY||owner.fieldInterrupted())
            throw new SecurityException("Review selection or recovery");
        var pm=c.getPackageManager();
        var query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
        var resolved=pm.resolveActivity(query,PackageManager.ResolveInfoFlags.of(0));
        if(resolved==null||!valid(resolved.activityInfo,e))throw new SecurityException("Launcher unavailable");
        var component=new ComponentName(pkg,resolved.activityInfo.name);
        if(!e.equals(book.saved(pkg)))throw new SecurityException("Installation changed");
        return Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
    static boolean valid(ActivityInfo a,GameBook.Entry e){
        return a!=null && a.applicationInfo!=null && a.name!=null && a.exported && a.enabled && a.applicationInfo.enabled
            && e.id().pkg().equals(a.packageName) && e.id().pkg().equals(a.applicationInfo.packageName)
            && e.id().uid()==a.applicationInfo.uid && (a.applicationInfo.flags&ApplicationInfo.FLAG_SUSPENDED)==0;
    }
}
