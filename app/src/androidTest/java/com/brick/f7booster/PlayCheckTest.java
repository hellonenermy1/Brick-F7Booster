package com.brick.f7booster;

import android.content.*;
import android.content.pm.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PlayCheckTest {
    private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
    private String fixture(){return InstrumentationRegistry.getInstrumentation().getContext().getPackageName();}
    private PlayCheck.Sample sample(long ms,long cpu,int heat,long ram,boolean low,boolean awake){
        return new PlayCheck.Sample(ms,cpu,ram,1000,50,low,heat,80,false,awake);
    }
    @Test public void thermalGate(){
        for(int i=-1;i<=7;i++)assertEquals(i==0||i==1,sample(0,0,i,500,false,true).eligible());
    }
    @Test public void memoryGate(){
        for(long ram:new long[]{-1,0,49,50,1001})assertFalse(sample(0,0,0,ram,false,true).eligible());
        assertFalse(sample(0,0,0,500,true,true).eligible());
        assertTrue(sample(0,0,0,51,false,true).eligible());
    }
    @Test public void locked(){assertFalse(sample(0,0,0,500,false,false).eligible());}
    @Test public void noFakeBattery(){
        assertEquals("Unknown",PlayCheck.charge(Integer.MIN_VALUE));
        assertEquals("Unknown",PlayCheck.charge(101));
        assertEquals("0%",PlayCheck.charge(0));
    }
    @Test public void expiry(){
        assertFalse(PlayCheck.fresh(-1,0,1));assertFalse(PlayCheck.fresh(1,0,1));
        assertTrue(PlayCheck.fresh(1,30001,30000));assertFalse(PlayCheck.fresh(1,30002,30000));
    }
    @Test public void processCost(){
        var start=sample(100,10,0,500,false,true);
        assertTrue(PlayCheck.compare(start,sample(10100,110,0,500,false,true)).contains("1.00% of one core"));
        assertTrue(PlayCheck.compare(start,sample(10000,110,0,500,false,true)).contains("Insufficient"));
        assertTrue(PlayCheck.compare(start,sample(10100,9,0,500,false,true)).contains("Insufficient"));
        assertTrue(PlayCheck.compare(start,sample(7200101,110,0,500,false,true)).contains("expired"));
    }
    @Test public void wrongUidOrTarget()throws Exception{
        var e=new GameBook(context()).inspect(AndroidIdentity.resolve(context(),fixture()));
        var a=new ActivityInfo();a.applicationInfo=new ApplicationInfo();
        a.name="fixture";a.exported=true;a.enabled=true;a.applicationInfo.enabled=true;
        a.packageName=fixture();a.applicationInfo.packageName=fixture();
        assertFalse(PlayCheck.valid(a,e));a.applicationInfo.uid=e.id().uid();
        assertTrue(PlayCheck.valid(a,e));a.exported=false;assertFalse(PlayCheck.valid(a,e));
        a.exported=true;a.packageName="other.app";assertFalse(PlayCheck.valid(a,e));
        a.packageName=fixture();a.applicationInfo.flags|=ApplicationInfo.FLAG_SUSPENDED;
        assertFalse(PlayCheck.valid(a,e));
    }
    @Test public void missingOrChangedSelection()throws Exception{
        var book=new GameBook(context());var owner=new SafetyRuntime(context());
        var e=book.inspect(AndroidIdentity.resolve(context(),fixture()));
        book.forget(fixture());
        try{PlayCheck.launcher(context(),e,book,owner);fail();}catch(SecurityException expected){}
        try{
            book.confirm(e,true,owner);
            try{PlayCheck.launcher(context(),e,book,owner);fail();}catch(SecurityException expected){}
            var open=PlayCheck.launcher(context(),book.saved(fixture()),book,owner);
            assertEquals(fixture(),open.getComponent().getPackageName());
            assertTrue(open.hasCategory(Intent.CATEGORY_LAUNCHER));
            assertNull(open.getExtras());assertNull(open.getData());
        }finally{book.forget(fixture());}
    }
    private static TextView lookup(View v,String label){
        if(v instanceof TextView t&&t.isShown()&&t.getText().toString().startsWith(label))return t;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            var hit=lookup(g.getChildAt(i),label);if(hit!=null)return hit;
        }
        return null;
    }
    private void await(String label,boolean click){
        long end=SystemClock.elapsedRealtime()+12000;
        var hit=new java.util.concurrent.atomic.AtomicBoolean();
        while(SystemClock.elapsedRealtime()<end){
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                for(var root:android.view.inspector.WindowInspector.getGlobalWindowViews()){
                    if(!root.hasWindowFocus())continue;
                    var t=lookup(root,label);
                    if(t!=null&&(!click||label.contentEquals(t.getText()))){hit.set(!click||t.performClick());return;}
                }
            });
            if(hit.get())return;
            SystemClock.sleep(100);
        }
        fail("Missing "+label);
    }
    @Test public void localDialogWithoutGame(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            await(context().getString(R.string.readiness),true);
            await(context().getString(R.string.choose_game),true);
            await("Your games",false);
        }
    }
    @Test public void launchAndReturn()throws Exception{launch(false);}
    @Test public void gamingModeDestroysActivity()throws Exception{launch(true);}
    private void launch(boolean lean)throws Exception{
        var original=new java.util.concurrent.atomic.AtomicReference<MainActivity>();
        var c=context();var book=new GameBook(c);
        var e=book.inspect(AndroidIdentity.resolve(c,fixture()));
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            await("READ ONLY",false);
            scenario.onActivity(a->{original.set(a);a.confirmGame(e,false);});
            await(c.getString(R.string.save_game),true);
            await(c.getString(R.string.check_open),true);
            await(c.getString(lean?R.string.gaming_mode:R.string.launch_game),true);
            var ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();
            long end=SystemClock.elapsedRealtime()+12000;
            boolean opened=false;
            while(SystemClock.elapsedRealtime()<end){
                var root=ui.getRootInActiveWindow();
                if(root!=null&&fixture().contentEquals(String.valueOf(root.getPackageName()))){opened=true;break;}
                SystemClock.sleep(150);
            }
            assertTrue("Fixture not opened",opened);
            SystemClock.sleep(1200);
            assertTrue(ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK));
            if(lean){
                long timeout=SystemClock.elapsedRealtime()+8000;
                while(!original.get().isDestroyed()&&SystemClock.elapsedRealtime()<timeout)SystemClock.sleep(100);
                assertTrue(original.get().isDestroyed());
            }else await("Before launch",false);
        }finally{book.forget(fixture());}
    }
}
