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
    @Test public void gpuRequestedClock(){
        assertEquals(650000000L,DeviceTiles.clock("650000000"));
        assertEquals("650.0 MHz",DeviceTiles.clockLabel(650000000));
    }
    @Test public void invalidClock(){
        for(String raw:new String[]{null,"0","1","3000000001","99999999999999999999999","-1000000","650 MHz","600000000\n12","Permission denied"})
            assertEquals(-1L,DeviceTiles.clock(raw));
    }
    @Test public void expiredTile(){
        var f=fixture(42);
        var s=new ShellSnapshot(42,0,f.pressure(),f.cpu(),null,650000000);
        assertEquals("650.0 MHz",DeviceTiles.gpu(s,60042));
        assertEquals("Inspect",DeviceTiles.gpu(s,60043));
        assertEquals("Inspect",DeviceTiles.cpu(s,41));
        assertEquals("Inspect",DeviceTiles.cpu(null,42));
    }
    @Test public void deniedTile()throws Exception{
        var s=fixture(5);
        assertFalse(s.json().has("gpuRequestedClockHz"));
        assertEquals("Unavailable",DeviceTiles.gpu(s,6));
        assertEquals("Unavailable",DeviceTiles.cpu(s,6));
    }
    @Test public void clockSeparateFromLoad()throws Exception{
        var f=fixture(1);
        var s=new ShellSnapshot(1,0,f.pressure(),f.cpu(),null,100000000L);
        assertEquals(100000000L,s.json().getLong("gpuRequestedClockHz"));
        assertFalse(s.json().getJSONObject("sources").has("GPU"));
        assertTrue(s.describe().contains("GPU utilization and FPS unverified"));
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
    private static AdaptiveScan.Input local(long t,long kib,boolean low){
        var memory=new Pressure.Memory(4194304000L,8000000000L,low,java.util.OptionalDouble.empty());
        return new AdaptiveScan.Input(t,t+10,memory,java.util.OptionalDouble.empty(),java.util.OptionalDouble.empty(),
                java.util.OptionalDouble.empty(),Session.Thermal.NORMAL,2000000,kib);
    }
    @Test public void monitorRejectsCancelledAndStale()throws Exception{
        var history=new MonitorHistory();
        var old=new MonitorRun(history,true,false,0);
        var current=new MonitorRun(history,true,false,10);
        assertNull(old.accept(local(20,1000,false),30,0,0,0,true));
        assertNull(current.accept(local(5,1000,false),15,0,0,0,true));
        current.stop("CANCELLED");
        assertNull(current.accept(local(50,1000,false),60,0,0,0,true));
        assertEquals(0,dump(history,100).getJSONArray("visibleAppPssKiB").length());
    }
    @Test public void quickCostSummary()throws Exception{
        var h=new MonitorHistory();
        var r=new MonitorRun(h,true,false,1);
        for(int i=0;i<3;i++){
            long t=10000L*i+1;
            assertNotNull(r.accept(local(t,40960,false),t+10,30*i,10000000L*i,1234,false));
        }
        assertTrue(r.complete());
        assertNull(r.accept(local(30001,1234,false),30011,0,0,0,true));
        r.stop("FINISHED");
        var data=dump(h,31000);
        assertEquals(0.1,data.getJSONArray("mainThreadCpuPercentOneCore").getDouble(0),0.00001);
        assertEquals(2000000,data.getJSONArray("sampleWorkerCpuNs").getLong(0));
        assertEquals(1234,data.getJSONArray("sampleGraphicsKiB").getLong(2));
        assertTrue(FieldReport.costSummary(data).contains("40.0 MiB"));
        assertTrue(FieldReport.costSummary(data).contains("0.30%"));
    }
    @Test public void noImpossibleThreadCost(){
        assertNull(MonitorHistory.threadPercent(-1,0,10000));
        assertNull(MonitorHistory.threadPercent(99,98,10000));
        assertNull(MonitorHistory.threadPercent(0,3000000000L,1000));
        assertNull(MonitorHistory.threadPercent(0,999,900));
        assertEquals(0.0,MonitorHistory.threadPercent(0,0,10000),0.0);
    }
    @Test public void quickRejectsPressureAndExpiry(){
        var run=new MonitorRun(new MonitorHistory(),true,false,0);
        assertNull(run.accept(local(0,40000,true),10,0,0,0,true));
        assertNull(run.accept(local(1000,-1,false),1010,0,0,0,true));
        assertTrue(run.expired(35000,15));
        assertNull(run.accept(local(36000,41000,false),36010,0,0,0,true));
    }
    @Test public void declaredServiceTypesProtectOnly()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var safety=new SafetySnapshot(AndroidIdentity.resolve(ctx,ctx.getPackageName()));
        LiveSafety.protectTypes(safety,0,1);
        assertTrue(safety.evidence(1,5).risks().isEmpty());
        int types=android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                |android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                |android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                |android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                |android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                |android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        LiveSafety.protectTypes(safety,types,2);
        var evidence=safety.evidence(2,5);
        assertEquals(6,evidence.risks().size());
        assertFalse(evidence.complete());
    }
    @Test public void hardwareComparison()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var prefs=ctx.getSharedPreferences("display-v1",0);
        assertTrue(prefs.edit().putBoolean("hardware",true).commit());
        try{checkRenderer(true);}
        finally{assertTrue(prefs.edit().remove("hardware").commit());}
    }
    @Test public void quickCheckSurvivesRecreationAndExport()throws Exception{checkRenderer(false);}
    private void checkRenderer(boolean requested)throws Exception{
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
            var modes=evidence.getJSONArray("sampleRenderer");
            for(int i=0;i<3;i++)assertEquals(requested?"HARDWARE":"SOFTWARE",modes.getString(i));
            assertEquals(3,evidence.getJSONArray("sampleGraphicsKiB").length());
            assertEquals(3,evidence.getJSONArray("sampleWorkerCpuNs").length());
            assertEquals(2,evidence.getJSONArray("mainThreadCpuPercentOneCore").length());
            var status=new android.os.Bundle();
            status.putString("f9_cost",evidence.toString());
            InstrumentationRegistry.getInstrumentation().sendStatus(2,status);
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
            assertFalse(raw.contains("com.brick.f7booster.cadencegpu.test"));
            assertFalse(raw.contains("serial"));
            Files.write(ctx.getFilesDir().toPath().resolve("field-control.json"),raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
    private static final String ROWS="2 (TOP)\n12 900 10 7\n13 999 1 1\nCOUNT 2";
    @Test public void stableProcessCpu(){
        var next="2 (TOP)\n13 999 2 1\n12 900 17 9\nCOUNT 2";
        assertEquals(10.0,AppProbe.cpu(ROWS,next,1000,100,8),0.001);
        assertEquals(0.0,AppProbe.cpu(ROWS,ROWS,500,100,8),0.001);
    }
    @Test public void processDiscontinuity(){
        for(String invalid:new String[]{ROWS.replace("900","901"),ROWS.replace("13 ","12 "),
            ROWS.replace("10 7","9 7"),ROWS.replace("COUNT 2","COUNT 1"),ROWS.replace("13 ","14 "),
            ROWS+"\n", "Access denied", "2 (TOP)\nCOUNT 0",null}){
            assertTrue(AppProbe.cpu(ROWS,invalid,650,100,8)<0);
        }
        assertTrue(AppProbe.cpu(ROWS,ROWS,100,100,8)<0);
        assertTrue(AppProbe.cpu(ROWS,ROWS,600,0,8)<0);
    }
    @Test public void advisoryState(){
        assertEquals(AppProbe.State.TOP,AppProbe.state("2 (TOP)"));
        assertEquals(AppProbe.State.ACTIVE_SERVICE,AppProbe.state("4 (FOREGROUND_SERVICE)"));
        assertEquals(AppProbe.State.CACHED_HINT,AppProbe.state("19 (CACHED_EMPTY)"));
        assertEquals(AppProbe.State.UNKNOWN,AppProbe.state("2 (TOP)\n19 (CACHED_EMPTY)"));
        assertEquals(AppProbe.State.UNKNOWN,AppProbe.state("permission denied"));
    }
    @Test public void previewPrivacy()throws Exception{
        var r=new AppProbe.Result(AppProbe.State.UNKNOWN,AppProbe.State.TOP,-1,650,0,true,"private.package");
        assertFalse(r.json().has("oneCorePercent"));
        assertFalse(r.json().getBoolean("wouldClose"));
        assertFalse(r.json().toString().contains("private.package"));
        assertTrue(r.describe().contains("protected"));
    }
    @Test public void uidBoundary(){
        for(int uid:new int[]{-1,0,2000,9999,20000,110001})try{
            AppProbe.command(uid);fail("uid accepted");
        }catch(SecurityException expected){}
        assertTrue(AppProbe.command(10000).contains("u=10000;"));
    }
    @Test(timeout=15000) public void ownProcessProbe()throws Exception{
        var inst=InstrumentationRegistry.getInstrumentation();
        var c=inst.getTargetContext();
        var id=AndroidIdentity.resolve(c,c.getPackageName());
        AppProbe.validate(c,id);
        var pipes=inst.getUiAutomation().executeShellCommandRw("sh");
        try(var source=new android.os.ParcelFileDescriptor.AutoCloseInputStream(pipes[0])){
            // Finish input before waiting for EOF on the automation output pipe.
            try(var sink=new android.os.ParcelFileDescriptor.AutoCloseOutputStream(pipes[1])){
                sink.write((WirelessReader.pairedCommand(id.uid())+"\nexit\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
            String raw=new String(source.readNBytes(2048),java.nio.charset.StandardCharsets.US_ASCII).strip();
            var pair=AppComparison.Reading.split(raw,1,51);
            assertNotNull(pair.system());
            assertTrue("own counters missing",AppProbe.parse(pair.raw()).containsKey(android.os.Process.myPid()));
        }
    }
    private static AppComparison.Reading sample(long time,int ticks){
        return new AppComparison.Reading("10 (SERVICE)\n22 100 "+ticks+" 0 512\nCOUNT 1",time);
    }
    private static AppComparison.Row example(int ticks){
        return AppComparison.measure("local.private",sample(1,0),sample(501,ticks),sample(1501,ticks+1),
            100,8,4096,false,"no clearance");
    }
    @Test public void rankingAndWeights(){
        var slow=example(0);var busy=example(2);
        var ordered=new AppComparison(java.util.List.of(slow,busy),Pressure.State.UNKNOWN);
        assertEquals(busy,ordered.rows().get(0));
        assertEquals(2.0,busy.score(),0.001);
        assertTrue(busy.repeated());assertFalse(slow.repeated());
        assertEquals(2048,busy.rssKiB());
    }
    @Test public void partialCountersNeverRank()throws Exception{
        var broken=AppComparison.measure("other.app",sample(1,0),sample(501,5),sample(1501,1),
            100,8,4096,false,"");
        assertFalse(broken.complete());
        assertFalse(broken.json().has("oneCorePercent"));
        assertFalse(broken.json().has("ticksInBoth"));
        assertEquals(-1,AppComparison.rss(ROWS,4096));
        assertEquals(-1,AppComparison.rss(sample(0,1).raw(),0));
        assertEquals(8192,AppComparison.rss(sample(0,1).raw(),16384));
    }
    @Test public void middleStateVeto()throws Exception{
        var middle=new AppComparison.Reading(sample(501,2).raw().replace("10 (SERVICE)","2 (TOP)"),501);
        var veto=AppComparison.measure("local.private",sample(1,0),middle,sample(1501,3),100,8,4096,false,"");
        assertEquals("PROTECTED",veto.decision());
        assertEquals("INSUFFICIENT_EVIDENCE",example(1).decision());
        var report=new AppComparison(java.util.List.of(veto,example(0)),Pressure.State.ELEVATED).json();
        assertEquals(0,report.getInt("closeCount"));
        assertFalse(report.toString().contains("local.private"));
        assertFalse(report.getJSONArray("ranked").getJSONObject(0).getBoolean("wouldClose"));
    }
    @Test public void comparisonLimits(){
        var id=new Identity("a.b",0,10123,1,"a".repeat(64));
        AppComparison.check(java.util.List.of(id));
        try{AppComparison.check(java.util.List.of(id,id));fail();}catch(SecurityException expected){}
        try{AppComparison.check(java.util.List.of());fail();}catch(IllegalArgumentException expected){}
        try{AppComparison.check(java.util.List.of(id,id,id,id));fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void zeroIsMeasured()throws Exception{
        var r=AppComparison.measure("a.b",sample(1,0),sample(501,0),sample(1601,0),100,8,4096,false,"");
        assertEquals("NO_TICKS",r.json().getString("quality"));
        assertTrue(r.complete());
        assertEquals(1100,ProbeQuality.delay(sample(1,0),sample(501,0)));
        assertEquals(550,ProbeQuality.delay(sample(1,0),sample(501,1)));
    }
    @Test public void missingAndHidden(){
        assertEquals(ProbeQuality.NO_PROCESS,ProbeQuality.missing(new AppComparison.Reading("20 (NONEXISTENT)\nCOUNT 0",1)));
        assertEquals(ProbeQuality.HIDDEN,ProbeQuality.missing(new AppComparison.Reading("10 (SERVICE)\nCOUNT 0",1)));
        assertEquals(ProbeQuality.UNREADABLE,ProbeQuality.missing(new AppComparison.Reading("UNREADABLE\nCOUNT 0",1)));
        assertEquals(ProbeQuality.LIMIT,ProbeQuality.missing(new AppComparison.Reading("LIMIT",1)));
        assertEquals(ProbeQuality.INVALID,ProbeQuality.missing(new AppComparison.Reading("unparsed",1)));
    }
    @Test public void retryEligibility()throws Exception{
        var lost=new AppComparison.Reading("UNREADABLE",1);
        var readings=new AppComparison.Reading[]{lost,sample(551,1),sample(1101,2)};
        assertTrue(ProbeQuality.recoverable(readings,100,8));
        var partial=AppComparison.measure("a.b",readings[0],readings[1],readings[2],100,8,4096,false,"");
        assertTrue(partial.json().has("partialPercent"));
        assertFalse(partial.json().has("oneCorePercent"));
        readings[0]=sample(1,0);
        assertFalse(ProbeQuality.recoverable(readings,100,8));
        readings[1]=lost;
        assertFalse(ProbeQuality.recoverable(readings,100,8));
    }
    @Test public void diagnosticReasons(){
        var a=sample(1,2);
        assertEquals(ProbeQuality.TIMING,ProbeQuality.interval(a,sample(2,3),-1));
        assertEquals(ProbeQuality.COUNTER,ProbeQuality.interval(a,sample(501,1),-1));
        var changed=new AppComparison.Reading(a.raw().replace("22 100","22 200"),501);
        assertEquals(ProbeQuality.CHURN,ProbeQuality.interval(a,changed,-1));
    }
    @Test public void failedRowDoesNotHidePeer()throws Exception{
        var id=new Identity("hidden.private",0,10123,1,"b".repeat(64));
        var bad=AppComparison.unavailable(id,ProbeQuality.IDENTITY);
        var result=new AppComparison(java.util.List.of(bad,example(3)),Pressure.State.UNKNOWN);
        assertEquals("PROTECTED",bad.decision());
        assertTrue(result.rows().get(0).complete());
        assertFalse(result.json().toString().contains("hidden.private"));
        assertEquals(0,result.json().getInt("closeCount"));
    }
    @Test public void boundedComparisonLog()throws Exception{
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var result=new AppComparison(java.util.List.of(example(2)),Pressure.State.UNKNOWN);
        ComparisonHistory.clear(c);
        try{
            ComparisonHistory.enable(c,true);
            for(int i=0;i<7;i++)assertTrue(ComparisonHistory.save(c,result));
            var rows=ComparisonHistory.read(c);
            assertEquals(5,rows.length());
            assertFalse(rows.toString().contains("local.private"));
            var copied=new org.json.JSONArray(ComparisonHistory.describe(c));
            assertEquals(5,copied.length());
            assertTrue(copied.getJSONObject(0).getLong("savedMs")>0);
            assertEquals("ACTIVITY",copied.getJSONObject(0).getJSONObject("appComparison")
                .getJSONArray("ranked").getJSONObject(0).getString("quality"));
            assertFalse(copied.toString().contains("local.private"));
            ComparisonHistory.enable(c,false);
            assertFalse(ComparisonHistory.save(c,result));
        }finally{ComparisonHistory.clear(c);ComparisonHistory.enable(c,true);}
        assertEquals(0,ComparisonHistory.read(c).length());
    }

    @Test public void repeatedRefreshStaysAvailable()throws Exception{
        var r=new SafetyRuntime(InstrumentationRegistry.getInstrumentation().getTargetContext());
        for(int n=0;n<1100;n++)r.invalidate("window");
        assertTrue(r.capabilityReport(null).contains("MODEL"));
    }
    @Test public void gameCheckDoesNotArm()throws Exception{
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var r=new SafetyRuntime(c);
        var preview=new SafetyRuntime.Preview(AndroidIdentity.resolve(c,c.getPackageName()),SystemClock.elapsedRealtime());
        r.visible(true);
        String before=r.status();
        assertTrue(r.preflight(preview).contains("No session started"));
        assertEquals(before,r.status());
    }
    @Test public void rolledBackMonitorTimeExpires()throws Exception{
        var h=new MonitorHistory();
        assertTrue(h.add(h.begin(),true,900,1,200));
        assertEquals(0,dump(h,899).getJSONArray("visibleAppPssKiB").length());
    }
    @Test public void quickGapBounds(){
        for(long gap:new long[]{9499,20001}){
            var r=new MonitorRun(new MonitorHistory(),true,false,0);
            assertNotNull(r.accept(local(0,1000,false),10,0,0,0,false));
            assertNull(r.accept(local(gap,1000,false),gap+10,0,0,0,false));
            assertEquals(1,r.count());
        }
    }
    @Test public void protectionSurvivesTextChange(){
        var row=AppComparison.measure("a.b",sample(1,0),sample(501,1),sample(1501,1),100,8,4096,false,"Translated",false,true);
        assertEquals("PROTECTED",row.decision());
    }
    @Test public void absentWithCountersCannotRank(){
        String raw=sample(1,0).raw().replace("10 (SERVICE)","20 (NONEXISTENT)");
        assertTrue(AppProbe.parse(raw).isEmpty());
        assertEquals(-1.0,AppProbe.cpu(raw,raw,550,100,8),0.0);
    }
    private void rejectLog(String raw){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        try{
            c.getSharedPreferences("comparison-log",android.content.Context.MODE_PRIVATE).edit().putString("entries",raw).apply();
            assertTrue(ComparisonHistory.describe(c).startsWith("Unreadable"));
        }finally{ComparisonHistory.clear(c);}
    }
    @Test public void rejectUnexpectedHistoryFields()throws Exception{
        var data=new AppComparison(java.util.List.of(example(2)),Pressure.State.UNKNOWN).json();
        data.getJSONArray("ranked").getJSONObject(0).put("pkg","local.private");
        rejectLog(new org.json.JSONArray().put(new org.json.JSONObject().put("savedMs",1).put("appComparison",data)).toString());
    }
    @Test public void rejectOversizedHistory()throws Exception{
        var data=new AppComparison(java.util.List.of(example(2)),Pressure.State.UNKNOWN).json();
        var entries=new org.json.JSONArray();
        for(int i=0;i<6;i++)entries.put(new org.json.JSONObject().put("savedMs",1).put("appComparison",data));
        rejectLog(entries.toString());
    }
    @Test public void digestLeadingZeros(){
        assertEquals("00010f80ff",FieldReport.hex(new byte[]{0,1,15,-128,-1}));
    }
    @Test public void sharedSnapshotUsesSuppliedSignals(){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var m=CapabilityMatrix.collect(c,100,101,0,-1,700);
        assertEquals(Capabilities.Status.UNVERIFIED,m.get(Capabilities.Key.MEMORY).status());
        assertEquals(Capabilities.Status.UNAVAILABLE,m.get(Capabilities.Key.THERMAL).status());
        assertEquals(Capabilities.Status.UNAVAILABLE,m.get(Capabilities.Key.STORAGE).status());
        assertEquals(700L,m.get(Capabilities.Key.MEMORY).at());
    }
    @Test public void adaptiveSkipsCategoryAllocation(){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var r=PressureMonitor.sample(c,new Budget(SystemClock.elapsedRealtime()),0);
        assertTrue(r.breakdown().isEmpty());
        assertTrue(r.input().memory().totalBytes()>0);
        if(!r.input().memory().lowMemory()&&r.input().memory().availableBytes()>=858993460L)
            assertTrue(r.input().pssKiB()>0);
    }
    @Test public void reportKeepsCategoriesWithoutLocalPressure(){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var r=PressureMonitor.measure(c,new Budget(SystemClock.elapsedRealtime()),0,PressureMonitor.Mode.REPORT);
        assertTrue(r.input().cpuStall().isEmpty());
        assertTrue(r.input().memory().stallPercent().isEmpty());
        assertTrue(r.input().ioStall().isEmpty());
        if(r.input().pssKiB()>0)assertTrue(r.breakdown().containsKey("java-heap"));
    }
    @Test public void unknownHeatSkipsPss(){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        for(var mode:PressureMonitor.Mode.values()){
            var r=PressureMonitor.measure(c,new Budget(SystemClock.elapsedRealtime()),-1,mode);
            assertEquals(-1,r.input().pssKiB());
            assertTrue(r.breakdown().isEmpty());
        }
    }
    private static int editors(android.view.View v){
        int n=v instanceof android.widget.EditText?1:0;
        if(v instanceof android.view.ViewGroup g)for(int i=0;i<g.getChildCount();i++)n+=editors(g.getChildAt(i));
        return n;
    }
    @Test public void manualPortsAllocatedOnlyWhileOpen(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{
                var root=a.getWindow().getDecorView();
                var b=quickButton(root,a.getString(R.string.ports));
                assertEquals(0,editors(root));
                for(int i=0;i<2;i++){
                    b.performClick();
                    assertEquals(3,editors(root));
                    b.performClick();
                    assertEquals(0,editors(root));
                }
            });
        }
    }
    @Test public void pairedMemoryReadCost(){
        var inst=InstrumentationRegistry.getInstrumentation();
        for(int pair=0;pair<8;pair++)for(int pos=0;pos<2;pos++){
            boolean lean=(pair+pos)%2==0;
            long start=SystemClock.elapsedRealtimeNanos(),cpu=android.os.Debug.threadCpuTimeNanos();
            long kib;
            if(lean)kib=android.os.Debug.getPss();
            else{
                var info=new android.os.Debug.MemoryInfo();
                android.os.Debug.getMemoryInfo(info);
                kib=info.getTotalPss();
            }
            long end=android.os.Debug.threadCpuTimeNanos(),wall=SystemClock.elapsedRealtimeNanos()-start;
            assertTrue(kib>0);
            var data=new android.os.Bundle();
            data.putString("f11_pss",pair+","+(lean?1:0)+","+wall+","+(cpu<0||end<cpu?-1:end-cpu)+","+kib);
            inst.sendStatus(2,data);
        }
    }
}
