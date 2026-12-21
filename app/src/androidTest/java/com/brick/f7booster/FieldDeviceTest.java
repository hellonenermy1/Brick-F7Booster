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
            assertFalse(raw.contains("com.brick.f7booster.meter.test"));
            assertFalse(raw.contains("serial"));
            Files.write(ctx.getFilesDir().toPath().resolve("field-control.json"),raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
