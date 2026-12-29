package com.brick.f7booster;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.PowerManager;
import f7.core.CpuWindow;
import f7.core.Session;
import java.util.Locale;

/** Diagnostic only. Never constructs approval, a session token or an executable operation. */
final class CleanupAssessment {
    private CleanupAssessment(){}
    enum Pattern {
        INCOMPLETE("Incomplete measurements"),
        BELOW("App CPU below 8% in both intervals"),
        SPIKE("App CPU reached 8% only once"),
        SYSTEM_UNKNOWN("Repeated app activity · system coverage missing"),
        NO_OVERLAP("Repeated app activity · system CPU below 75% twice"),
        ONE_OVERLAP("App and system thresholds coincided once"),
        TWO_OVERLAPS("Both thresholds met twice · cause unproven");
        final String text;
        Pattern(String text){this.text=text;}
    }
    static final class Paused extends Exception {}
    static boolean safe(long available,boolean low,int heat,boolean interactive,boolean locked){
        return available>=858993460L&&!low&&PressureMonitor.thermal(heat)==Session.Thermal.NORMAL&&interactive&&!locked;
    }
    static void guard(Context c)throws Paused{
        try{
            var mem=new ActivityManager.MemoryInfo();
            c.getSystemService(ActivityManager.class).getMemoryInfo(mem);
            var power=c.getSystemService(PowerManager.class);
            var keyguard=c.getSystemService(KeyguardManager.class);
            if(safe(mem.availMem,mem.lowMemory,power.getCurrentThermalStatus(),power.isInteractive(),
                keyguard.isKeyguardLocked()||keyguard.isDeviceLocked()))return;
        }catch(RuntimeException unavailable){/* no reliable preflight */}
        throw new Paused();
    }
    record Pair(double first,double second){
        boolean known(){return first>=0&&first<=100&&second>=0&&second<=100;}
        String describe(){
            return known()?String.format(Locale.ROOT,"System CPU · %.1f%% → %.1f%%",first,second):
                "System CPU · paired readings unavailable";
        }
        Pattern pattern(double a,double b){
            if(!Double.isFinite(a)||!Double.isFinite(b)||a<0||b<0)return Pattern.INCOMPLETE;
            if(a<8&&b<8)return Pattern.BELOW;
            if(a<8||b<8)return Pattern.SPIKE;
            if(!known())return Pattern.SYSTEM_UNKNOWN;
            if(first>=75&&second>=75)return Pattern.TWO_OVERLAPS;
            return first>=75||second>=75?Pattern.ONE_OVERLAP:Pattern.NO_OVERLAP;
        }
    }
    static final Pair UNKNOWN=new Pair(-1,-1);
    static Pair paired(AppComparison.Reading a,AppComparison.Reading b,AppComparison.Reading c){
        if(a.system()==null||b.system()==null||c.system()==null||a.at()<0||b.at()<=a.at()||c.at()<=b.at()
                ||b.at()-a.at()<400||c.at()-b.at()<400)return UNKNOWN;
        var first=CpuWindow.measure(a.system(),b.system(),b.at()-a.at()).busy();
        var second=CpuWindow.measure(b.system(),c.system(),c.at()-b.at()).busy();
        return first.isPresent()&&second.isPresent()?new Pair(first.getAsDouble(),second.getAsDouble()):UNKNOWN;
    }
}
