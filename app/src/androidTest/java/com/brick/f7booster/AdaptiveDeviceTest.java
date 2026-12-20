package com.brick.f7booster;

import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;

public final class AdaptiveDeviceTest {
    @Test public void heatAndBudget(){
        assertEquals(Session.Thermal.UNKNOWN,PressureMonitor.thermal(-1));
        assertEquals(Session.Thermal.SEVERE,PressureMonitor.thermal(PowerManager.THERMAL_STATUS_SEVERE));
        var budget=new Budget(SystemClock.elapsedRealtime());
        budget.cancel();
        try{
            PressureMonitor.sample(InstrumentationRegistry.getInstrumentation().getTargetContext(),budget,0);
            fail("canceled scan started");
        }catch(java.util.concurrent.CancellationException expected){assertEquals(0,budget.remaining(SystemClock.elapsedRealtime()));}
    }
    private static TextView find(View v,String prefix){
        if(v instanceof TextView t&&t.getText().toString().startsWith(prefix))return t;
        if(v instanceof ViewGroup group)for(int k=0;k<group.getChildCount();k++){
            var found=find(group.getChildAt(k),prefix);
            if(found!=null)return found;
        }
        return null;
    }
    @Test public void visibleOnly(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            var control=new AtomicReference<TextView>();
            long until=SystemClock.elapsedRealtime()+15000;
            do{
                scenario.onActivity(a->{if(a.hasWindowFocus())control.set(find(a.getWindow().getDecorView(),"Start or stop adaptive"));});
                if(control.get()!=null)break;
                SystemClock.sleep(80);
            }while(SystemClock.elapsedRealtime()<until);
            assertNotNull(control.get());
            scenario.onActivity(a->{control.get().performClick();a.onWindowFocusChanged(false);
                assertNotNull(find(a.getWindow().getDecorView(),"Monitoring stopped."));});
        }
    }
    @Test public void pairedCost(){
        var inst=InstrumentationRegistry.getInstrumentation();
        var ctx=inst.getTargetContext();
        var power=ctx.getSystemService(PowerManager.class);
        for(int pair=0;pair<5;pair++)for(int pos=0;pos<2;pos++){
            boolean enabled=(pair+pos)%2==1;
            long start=SystemClock.elapsedRealtimeNanos(),cpu=Debug.threadCpuTimeNanos();
            int heat=power.getCurrentThermalStatus();
            long pss=-1;
            if(enabled){
                var result=PressureMonitor.sample(ctx,new Budget(SystemClock.elapsedRealtime()),heat);
                pss=result.input().pssKiB();
                assertTrue(result.input().memory().totalBytes()>0);
                assertTrue(result.describe(new AdaptiveScan(false).accept(result.input(),SystemClock.elapsedRealtime())).contains("unmeasured"));
            }
            long finish=Debug.threadCpuTimeNanos(),wall=SystemClock.elapsedRealtimeNanos()-start;
            assertTrue(wall>=0&&wall<5000000000L);
            Bundle evidence=new Bundle();
            evidence.putString("f7_cost",pair+","+pos+","+(enabled?1:0)+","+wall+","+(cpu<0||finish<cpu?-1:finish-cpu)+","+pss+","+heat);
            inst.sendStatus(2,evidence);
            SystemClock.sleep(100);
        }
    }
}
