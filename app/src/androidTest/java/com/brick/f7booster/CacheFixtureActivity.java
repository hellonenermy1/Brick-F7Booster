package com.brick.f7booster;

import android.app.Activity;
import android.app.ActivityManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.system.Os;
import android.system.OsConstants;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicBoolean;

/** One bounded emulator-only CPU fixture. Never compiled into the diagnostics APK. */
public final class CacheFixtureActivity extends Activity {
    private static final AtomicBoolean busy=new AtomicBoolean();
    private static volatile long sink;
    private volatile boolean stopped;
    private volatile long epoch;
    @Override protected void onStart(){
        super.onStart();
        stopped=false;
        epoch++;
    }
    @Override protected void onStop(){
        super.onStop();
        stopped=true;
        long current=epoch;
        boolean load=getIntent().getBooleanExtra("load",false);
        if(Build.HARDWARE.startsWith("ranchu") && "x86_64".equals(Build.SUPPORTED_ABIS[0])
                && busy.compareAndSet(false,true)){
            new Thread(()->measure(current,load),"fixture-observer").start();
        }
        finish();
    }
    private boolean safe(long current,long end){
        return stopped && current==epoch && SystemClock.elapsedRealtime()<end
            && getSystemService(PowerManager.class).getCurrentThermalStatus()<PowerManager.THERMAL_STATUS_MODERATE;
    }
    private void work(long current,long end){
        long x=1;
        while(stopped && current==epoch && SystemClock.elapsedRealtime()<end){
            for(int i=0;i<8192;i++)x=x*1664525+1013904223;
            sink=x;
        }
    }
    private void measure(long current,boolean load){
        long end=SystemClock.elapsedRealtime()+7000;
        try{
            if(!safe(current,end))return;
            if(load)for(int i=0;i<2;i++)new Thread(()->work(current,end),"bounded-fixture-"+i).start();
            var audio=getSystemService(AudioManager.class);
            long cores=Os.sysconf(OsConstants._SC_NPROCESSORS_CONF);
            long last=SystemClock.elapsedRealtime(),cpu=Process.getElapsedCpuTime();
            File temp=new File(getFilesDir(),"next"),out=new File(getFilesDir(),load?"load":"idle");
            while(safe(current,end)){
                SystemClock.sleep(320);
                long now=SystemClock.elapsedRealtime(),total=Process.getElapsedCpuTime();
                var mem=new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(mem);
                boolean quiet=!audio.isMusicActive() && audio.getMode()==AudioManager.MODE_NORMAL;
                String line=Process.myPid()+" "+last+" "+now+" "+(total-cpu)+" "+cores+" "+mem.availMem+" "+(quiet?1:0)+" "+(safe(current,end)?1:0);
                Files.write(temp.toPath(),line.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                Files.move(temp.toPath(),out.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
                last=now;
                cpu=total;
            }
        }catch(Exception unavailable){
            // No new sample. The host rejects missing, repeated or stale intervals.
        }finally{epoch++;busy.set(false);}
    }
}
