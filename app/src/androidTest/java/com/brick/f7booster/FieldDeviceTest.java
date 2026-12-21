package com.brick.f7booster;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FieldDeviceTest {
    private static final String VALID="some avg10=0.00 avg60=1.00 avg300=0.25 total=900";
    private static ShellSnapshot fixture(long at){
        return new ShellSnapshot(at,0,java.util.Map.of(
            Capabilities.Key.IO_PSI,ShellSnapshot.Reading.read(VALID),
            Capabilities.Key.CPU_PSI,ShellSnapshot.Reading.read("cat: /proc/pressure/cpu: Permission denied"),
            Capabilities.Key.MEMORY_PSI,ShellSnapshot.Reading.read("cat: /proc/pressure/memory: No such file or directory")));
    }
    @Test public void shellRejectsMissingAndStale(){
        var shell=fixture(5);
        assertTrue(ShellSnapshot.fresh(shell,60005));
        assertFalse(ShellSnapshot.fresh(shell,60006));
        assertFalse(ShellSnapshot.fresh(shell,4));
        assertFalse(ShellSnapshot.fresh(null,4));
        try{new ShellSnapshot(1,0,java.util.Map.of());fail("missing");}catch(IllegalArgumentException expected){}
    }
    @Test public void pressureExportMatchesDisplay()throws Exception{
        var shell=fixture(11);
        var display=new java.util.EnumMap<Capabilities.Key,Capabilities.Observation>(Capabilities.Key.class);
        shell.overlay(display);
        var json=shell.json();
        for(var key:ShellSnapshot.PSI){
            assertEquals(display.get(key).status().name(),json.getJSONObject("sources").getString(key.name()));
            assertEquals(11,display.get(key).at());
        }
        assertEquals(Capabilities.Status.DENIED,display.get(Capabilities.Key.CPU_PSI).status());
        assertEquals(Capabilities.Status.UNAVAILABLE,display.get(Capabilities.Key.MEMORY_PSI).status());
        var rows=json.getJSONObject("pressure");
        assertEquals(0,rows.getJSONObject("IO_PSI").getDouble("someAvg10Percent"),0);
        assertFalse(rows.getJSONObject("CPU_PSI").has("someAvg10Percent"));
        assertFalse(json.toString().contains("/proc"));
    }
    @Test public void unknownNeverBecomesZero(){
        for(String raw:new String[]{"",VALID+" extra",VALID.replace("0.00","100.1"),"x".repeat(1025),"arbitrary output"}){
            var result=ShellSnapshot.Reading.read(raw);
            assertNull(result.value());
            assertEquals(Capabilities.Status.UNVERIFIED,result.status());
        }
    }
    @Test public void hintExpires(){
        assertTrue(LocalDiscovery.reusable(42000,1,300001));
        assertFalse(LocalDiscovery.reusable(42000,1,300002));
        assertFalse(LocalDiscovery.reusable(42000,5,4));
        assertFalse(LocalDiscovery.reusable(0,1,1));
        assertFalse(LocalDiscovery.reusable(65536,1,1));
    }
    @Test public void boundedMemory(){
        var samples=new PssWindow();
        samples.add(0);
        assertTrue(samples.describe().contains("unknown"));
        samples.add(35840);
        assertTrue(samples.describe().contains("at or above"));
        for(int i=0;i<12;i++)samples.add(100+i);
        assertTrue(samples.describe().contains("12/12 valid · 100–111 KiB"));
        samples.clear();
        assertTrue(samples.describe().contains("0/0"));
    }
    private static final String FIRST="cpu  10 10 10 10 10 10 10 10 0 0";
    private static final String SECOND="cpu  30 20 20 50 20 15 15 10 10 2";
    @Test public void systemTicksExcludeGuestDuplication(){
        var cpu=CpuWindow.measure(FIRST,SECOND,300);
        assertEquals(Capabilities.Status.SUPPORTED,cpu.status());
        assertEquals(50,cpu.busy().orElseThrow(),0.00001);
        assertEquals(300,cpu.windowMs());
    }
    @Test public void invalidCountersHaveNoEstimate(){
        for(String value:new String[]{null,FIRST,"cpu0 1",SECOND+" extra",SECOND+"\nother",
                SECOND.replace("30","0"),SECOND.replace("30","999999999999999999999999")})
            assertFalse(CpuWindow.measure(FIRST,value,300).busy().isPresent());
        for(long ms:new long[]{-1,0,249,2001})assertFalse(CpuWindow.measure(FIRST,SECOND,ms).busy().isPresent());
    }
    @Test public void systemCpuAndStallsAreIndependent()throws Exception{
        var cpu=CpuWindow.measure("head: /proc/stat: Permission denied",null,0);
        var shell=new ShellSnapshot(55,1,fixture(55).pressure(),cpu);
        assertEquals("DENIED",shell.json().getJSONObject("sources").getString("CPU"));
        assertFalse(shell.json().getJSONObject("cpu").has("busyPercent"));
        var measured=new ShellSnapshot(56,1,fixture(56).pressure(),CpuWindow.measure(FIRST,SECOND,300));
        var map=new java.util.EnumMap<Capabilities.Key,Capabilities.Observation>(Capabilities.Key.class);
        measured.overlay(map);
        assertEquals(Capabilities.Status.SUPPORTED,map.get(Capabilities.Key.CPU).status());
        assertEquals(Capabilities.Status.DENIED,map.get(Capabilities.Key.CPU_PSI).status());
        assertEquals(50,measured.json().getJSONObject("cpu").getDouble("busyPercent"),0);
    }
    @Test public void androidMemoryThreshold(){
        long gib=1073741824L;
        assertEquals("CRITICAL",PressureMonitor.fallback(0,gib,false));
        assertEquals("OS_LOW",PressureMonitor.fallback(2*gib,gib,true));
        assertEquals("UNKNOWN",PressureMonitor.fallback(gib,0,false));
        assertEquals("AT_OR_BELOW_THRESHOLD",PressureMonitor.fallback(gib,gib,false));
        assertEquals("ABOVE_THRESHOLD",PressureMonitor.fallback(gib+1,gib,false));
    }
    @Test public void recentSamplesAreOrderedAndDetached(){
        var w=new PssWindow();
        for(int i=0;i<15;i++)w.add(i);
        long[] values=w.snapshot();
        assertEquals(12,values.length);
        assertEquals(3,values[0]);
        assertEquals(14,values[11]);
        values[0]=0;
        assertEquals(3,w.snapshot()[0]);
        w.clear();
        assertEquals(0,w.snapshot().length);
    }
    @Test public void foregroundServicesStayProtected()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var safety=new SafetySnapshot(AndroidIdentity.resolve(ctx,ctx.getPackageName()));
        LiveSafety.protectImportance(safety,android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE,1);
        LiveSafety.protectImportance(safety,android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED,2);
        assertTrue(safety.evidence(2,5).risks().contains(Protection.Risk.FOREGROUND_SERVICE));
        assertFalse(safety.evidence(2,5).complete());
        LiveSafety.protectImportance(safety,android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE,3);
        assertTrue(safety.evidence(3,5).risks().contains(Protection.Risk.DEPENDENCY));
    }
    private static org.json.JSONObject dump(MonitorHistory h,long now)throws Exception{
        var data=new org.json.JSONObject();
        h.attach(data,now);
        return data;
    }
    @Test public void interruptedRestartPreservesPrevious()throws Exception{
        var h=new MonitorHistory();
        long first=h.begin();
        assertTrue(h.add(first,false,100,0,456));
        h.stop(first,false);
        long other=h.begin();
        h.stop(other,false);
        assertFalse(h.add(first,false,200,1,999));
        var data=dump(h,300);
        assertEquals("NO_NEW_SAMPLE",data.getString("monitorState"));
        assertEquals(456,data.getJSONArray("visibleAppPssKiB").getLong(0));
        assertTrue(h.add(h.begin(),true,301,4,123));
        assertEquals("[123]",dump(h,302).getJSONArray("visibleAppPssKiB").toString());
    }
    @Test public void memoryHistoryExpiresAndClears()throws Exception{
        var h=new MonitorHistory();
        long run=h.begin();
        h.add(run,false,100,10,1);
        assertEquals(1,dump(h,600100).getJSONArray("monitorAtMs").length());
        assertEquals("EXPIRED",dump(h,600101).getString("monitorState"));
        h.clear();
        assertFalse(h.add(run,false,700000,100,2));
        assertEquals(0,dump(h,700000).getJSONArray("monitorAtMs").length());
    }
    @Test public void processCpuWindow()throws Exception{
        var h=new MonitorHistory();
        long run=h.begin();
        for(int i=0;i<3;i++)assertTrue(h.add(run,true,10+i*10000,20+i*30,50000));
        h.stop(run,true);
        var data=dump(h,20100);
        assertEquals("COMPLETE",data.getString("monitorState"));
        var cpu=data.getJSONArray("appProcessCpuPercentOneCore");
        assertEquals(2,cpu.length());
        assertEquals(0.3,cpu.getDouble(0),0.00001);
    }
    @Test public void invalidProcessTiming()throws Exception{
        var h=new MonitorHistory();
        long run=h.begin();
        assertTrue(h.add(run,false,1,20,0));
        assertFalse(h.add(run,false,1,21,0));
        h.add(run,false,2000,19,200);
        h.add(run,false,2001,20,201);
        var data=dump(h,2002);
        assertTrue(data.getJSONArray("visibleAppPssKiB").isNull(0));
        var cpu=data.getJSONArray("appProcessCpuPercentOneCore");
        assertTrue(cpu.isNull(0)&&cpu.isNull(1));
    }
    @Test public void serviceRolesOnlyVeto()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var safety=new SafetySnapshot(AndroidIdentity.resolve(ctx,ctx.getPackageName()));
        for(String s:new String[]{"VPN_SERVICE","NOTIFICATION_LISTENER_SERVICE","ACCESSIBILITY_SERVICE",
                "INPUT_METHOD","AUTOFILL_SERVICE","INCALL_SERVICE"})
            LiveSafety.protectService(safety,"android.permission.BIND_"+s,1);
        LiveSafety.protectService(safety,null,2);
        assertEquals(6,safety.evidence(2,5).risks().size());
        assertFalse(safety.evidence(2,5).complete());
    }
    @Test public void monitorBoundedAndOrdered()throws Exception{
        var h=new MonitorHistory();
        var id=h.begin();
        for(int i=0;i<20;i++)h.add(id,false,i*10000,i*12,200+i);
        var data=dump(h,200000);
        assertEquals(12,data.getJSONArray("monitorAtMs").length());
        assertEquals(208,data.getJSONArray("visibleAppPssKiB").getInt(0));
        assertEquals(11,data.getJSONArray("appProcessCpuPercentOneCore").length());
    }
    private static android.view.View quickButton(android.view.View view,String name){
        if(view instanceof android.widget.Button b&&name.contentEquals(b.getText()))return b;
        if(view instanceof android.view.ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            var found=quickButton(group.getChildAt(i),name);
            if(found!=null)return found;
        }
        return null;
    }
    @Test public void quickCheckSurvivesRecreationAndExport()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var app=(App)ctx.getApplicationContext();
        app.readings.clear();
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            var clicked=new java.util.concurrent.atomic.AtomicBoolean();
            long limit=SystemClock.elapsedRealtime()+15000;
            do{
                scenario.onActivity(a->{
                    if(a.hasWindowFocus())clicked.set(quickButton(a.getWindow().getDecorView(),a.getString(R.string.quick_memory)).performClick());
                });
                if(clicked.get())break;
                SystemClock.sleep(100);
            }while(SystemClock.elapsedRealtime()<limit);
            assertTrue(clicked.get());
            // Exercise the real invalidation path without installing or modifying any package.
            scenario.onActivity(a->a.changes.onReceive(a,new android.content.Intent(
                android.content.Intent.ACTION_PACKAGE_CHANGED,android.net.Uri.parse("package:com.example.fixture"))));
            limit=SystemClock.elapsedRealtime()+35000;
            String state;
            do{
                SystemClock.sleep(250);
                state=dump(app.readings,SystemClock.elapsedRealtime()).getString("monitorState");
                if(!state.equals("WAITING")&&!state.equals("RUNNING"))break;
            }while(SystemClock.elapsedRealtime()<limit);
            var evidence=dump(app.readings,SystemClock.elapsedRealtime());
            assertEquals(evidence.toString(),"COMPLETE",state);
            assertTrue(evidence.getInt("monitorPackageEvents")>=1);
            assertEquals("FINISHED",evidence.getString("monitorStopReason"));
            scenario.recreate();
            var ref=new AtomicReference<MainActivity>();
            scenario.onActivity(ref::set);
            var now=SystemClock.elapsedRealtime();
            var data=FieldReport.capture(ref.get(),app.runtime(),fixture(now),new int[20],new Budget(now));
            assertTrue(data.has("shell"));
            assertEquals(3,data.getJSONArray("visibleAppPssKiB").length());
            assertEquals(2,data.getJSONArray("appProcessCpuPercentOneCore").length());
            assertEquals("COMPLETE",data.getString("monitorState"));
            assertTrue(FieldReport.summary(data).contains("3 samples"));
        }finally{app.readings.clear();}
    }
    @Test public void neverEnables(){
        assertEquals(20,FieldReport.CASES.size());
        for(var op:ReleaseGate.Operation.values())assertEquals(op==ReleaseGate.Operation.INSPECT,ReleaseGate.permits(op));
        assertEquals("Untested",FieldReport.STATES[0]);
    }
    @Test public void cancellation(){
        var b=new Budget(SystemClock.elapsedRealtime());b.cancel();
        try{FieldReport.capture(null,null,null,new int[20],b);fail("canceled");}
        catch(java.util.concurrent.CancellationException expected){assertEquals(0,b.remaining(SystemClock.elapsedRealtime()));}
        catch(Exception unexpected){throw new AssertionError(unexpected);}
    }
    @Test public void realDeviceSnapshot()throws Exception{
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            var ref=new AtomicReference<MainActivity>();
            scenario.onActivity(ref::set);
            var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
            var app=(App)ctx.getApplicationContext();
            var data=FieldReport.capture(ref.get(),app.runtime(),null,new int[20],new Budget(SystemClock.elapsedRealtime()));
            assertEquals(23,data.getJSONObject("capabilities").length());
            assertEquals("BLOCKED",data.getString("release"));
            assertFalse(data.has("shell"));
            for(var name:FieldReport.CASES)assertEquals("Untested",data.getJSONObject("manual").getString(name));
            assertEquals(64,data.getString("apkSha256").length());
            assertTrue(FieldReport.summary(data).contains("20 pending"));
            String raw=data.toString(2);
            assertFalse(raw.contains("com.brick.f7booster.scope.test"));
            assertFalse(raw.contains("serial"));
            Files.write(ctx.getFilesDir().toPath().resolve("field-control.json"),raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
