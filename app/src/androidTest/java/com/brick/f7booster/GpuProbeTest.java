package com.brick.f7booster;

import android.content.Context;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import static org.junit.Assert.*;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.nio.charset.StandardCharsets;

public final class GpuProbeTest {
    private Context c;
    private final List<String> calls=new ArrayList<>();
    private final Map<String,String> output=new HashMap<>();
    @Before public void reset(){
        c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        c.getSharedPreferences("gpu-methods",Context.MODE_PRIVATE).edit().clear().apply();
    }
    private String read(String command){
        calls.add(command);
        if(command.equals("command -v perfetto"))return "/system/bin/perfetto";
        if(command.contains("--query-raw"))return output.getOrDefault("query","");
        if(command.contains("perfetto --txt"))return output.getOrDefault("trace","");
        for(var key:output.keySet())if(command.endsWith("/"+key))return output.get(key);
        return "cat: Permission denied";
    }
    private GpuClock runProbe()throws Exception{return new GpuProbe(c,this::read,SystemClock.elapsedRealtime()+5000).inspect();}
    private static byte[] cat(byte[]... values){
        var out=new ByteArrayOutputStream();for(var v:values)out.write(v,0,v.length);return out.toByteArray();
    }
    private static byte[] integer(long v){
        var out=new ByteArrayOutputStream();
        while(v>=128){out.write((int)(v|128));v>>>=7;}
        out.write((int)v);return out.toByteArray();
    }
    private static byte[] n(int key,long v){return cat(integer(key*8L),integer(v));}
    private static byte[] m(int key,byte[]... args){
        byte[] v=cat(args);return cat(integer(key*8L+2),integer(v.length),v);
    }
    private static byte[] str(int k,String s){return m(k,s.getBytes(StandardCharsets.UTF_8));}
    private static String enc(byte[] b){return Base64.getEncoder().encodeToString(b);}
    private static byte[] registry(String name){
        return cat(m(2,m(1,str(1,"linux.ftrace"))),m(2,m(1,str(1,name),m(5,
            m(1,n(1,42),str(2,"GPU Utilization"),n(7,37)),m(1,n(1,99),str(2,"GPU Frequency"),n(7,15))))));
    }
    private static byte[] trace(int id,long khz){
        return m(1,m(1,m(2,n(1,5000000),m(332,n(1,id),n(2,khz)))));
    }
    @Test public void independent()throws Exception{
        output.put("cur_freq","700000000");output.put("gpubusy","1 4");var g=runProbe();
        assertEquals(700000000L,g.hz());assertEquals(25,g.percent(),0.01);assertEquals(2,calls.size());
    }
    @Test public void deniedBackoff()throws Exception{
        var g=runProbe();assertEquals(-1,g.hz());assertEquals(-1,g.percent(),0);
        assertTrue(g.audit().contains("access denied"));calls.clear();assertEquals(-1,runProbe().hz());assertTrue(calls.isEmpty());
    }
    @Test public void cacheFallback()throws Exception{
        output.put("gpuclk","500000000");output.put("gpubusy","1 5");runProbe();calls.clear();
        output.put("gpuclk","0");output.put("clock_mhz","625");output.put("gpubusy","0 0");output.put("gpu_busy_percentage","12 %");
        var g=runProbe();assertTrue(calls.get(0).endsWith("gpuclk"));assertEquals(625000000,g.hz());assertEquals(12,g.percent(),0);
    }
    @Test public void genuineZero()throws Exception{
        output.put("gpubusy","0 140");var g=runProbe();assertEquals(0,g.percent(),0);assertEquals(-1,g.hz());
    }
    @Test public void range(){
        for(String x:List.of("0 0","20 19","0","1 2 3","-1 2","cat: denied"))assertEquals(-1,GpuProbe.Node.BUSY.parse(x),0);
        for(String x:List.of("101%","-1","NaN","1 2",""))assertEquals(-1,GpuProbe.Node.LOAD.parse(x),0);
    }
    @Test public void timeBudget()throws Exception{
        assertEquals(-1,new GpuProbe(c,this::read,0).inspect().hz());assertTrue(calls.isEmpty());
    }
    @Test public void noTraceDuringGame()throws Exception{
        new GpuProbe(c,this::read,SystemClock.elapsedRealtime()+5000).game();
        assertEquals(1,calls.size());assertTrue(calls.get(0).endsWith("/gpubusy"));
    }
    @Test public void ftrace()throws Exception{
        output.put("query",enc(registry("gpu.counters.adreno")));output.put("trace",enc(trace(0,640000)));
        var g=runProbe();assertEquals(640000000,g.hz());assertEquals(-1,g.percent(),0);
        assertEquals(GpuClock.Source.TRACE,g.source());
        assertTrue(calls.stream().anyMatch(s->s.contains("counter_ids: 42")&&s.contains("power/gpu_frequency")));
    }
    @Test public void counter()throws Exception{
        output.put("query",enc(registry("gpu.counters")));
        output.put("trace",enc(m(1,m(52,m(2,n(1,42),n(2,38)),m(2,n(1,99),n(2,725))))));
        var g=runProbe();assertEquals(38,g.percent(),0);assertEquals(725000000L,g.hz());
        calls.clear();runProbe();assertTrue(calls.isEmpty());
    }
    @Test public void otherGpu(){
        var t=new GpuTrace();t.parse(trace(1,700000));assertEquals(-1,t.hz);
    }
    @Test public void maliciousName(){
        var t=GpuTrace.discover(registry("gpu.counters'; echo x"));
        assertTrue(t.config(false,true).isEmpty());
    }
    @Test public void concurrentTrace(){
        var t=GpuTrace.discover(cat(registry("gpu.counters"),n(4,1)));assertTrue(t.config(true,true).isEmpty());
    }
    @Test public void malformed(){
        for(byte[] b:List.of(new byte[0],new byte[]{10,8,12},new byte[GpuTrace.LIMIT+1],new byte[]{0})){
            try{new GpuTrace().parse(b);fail();}catch(RuntimeException expected){assertNotNull(expected);}
        }
    }
    @Test public void onlyBusyMissing()throws Exception{
        output.put("gpuclk","610000000");output.put("query",enc(registry("gpu.counters")));
        output.put("trace",enc(m(1,m(52,m(2,n(1,42),n(2,103))))));
        var g=runProbe();assertEquals(610000000,g.hz());assertEquals(-1,g.percent(),0);
        assertFalse(calls.stream().anyMatch(s->s.contains("power/gpu_frequency")));
    }
    @Test public void noEvent(){
        var t=new GpuTrace();t.parse(trace(0,0));assertEquals(-1,t.hz);assertFalse(GpuClock.busyLabel(-1,"").contains("0%"));
    }
}
