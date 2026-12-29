package com.brick.f7booster;

import f7.core.*;
import f7.core.Capabilities.*;
import java.util.*;
import org.json.*;

/** One closed connection. Only the display and field export consume these observations. */
record ShellSnapshot(long at, long availableBytes, Map<Key,Reading> pressure,CpuWindow.Estimate cpu,AppComparison preview,GpuClock gpu) {
    ShellSnapshot(long at,long availableBytes,Map<Key,Reading> pressure,CpuWindow.Estimate cpu,AppComparison preview,long hz){
        this(at,availableBytes,pressure,cpu,preview,new GpuClock(hz,hz==-1?GpuClock.Source.UNKNOWN:GpuClock.Source.REQUEST));
    }
    ShellSnapshot(long at,long availableBytes,Map<Key,Reading> pressure,CpuWindow.Estimate cpu,AppComparison preview){
        this(at,availableBytes,pressure,cpu,preview,-1);
    }
    ShellSnapshot(long at,long availableBytes,Map<Key,Reading> pressure,CpuWindow.Estimate cpu){
        this(at,availableBytes,pressure,cpu,null);
    }
    ShellSnapshot(long at,long availableBytes,Map<Key,Reading> pressure){
        this(at,availableBytes,pressure,CpuWindow.measure(null,null,0));
    }
    static final List<Key> PSI=List.of(Key.CPU_PSI,Key.MEMORY_PSI,Key.IO_PSI);
    ShellSnapshot {
        if(gpu==null || (preview!=null&&gpu.source()!=GpuClock.Source.UNKNOWN))throw new IllegalArgumentException();
        pressure=Map.copyOf(pressure);
        if(at<0 || !pressure.keySet().equals(Set.copyOf(PSI)))throw new IllegalArgumentException();
    }
    record Reading(Status status,String reason,PsiParser.Snapshot value) {
        static Reading read(String raw){
            var parsed=PsiParser.parse(raw);
            if(parsed.isPresent())return new Reading(Status.SUPPORTED,"System pressure, some avg10",parsed.get());
            if(raw==null||raw.isBlank())return new Reading(Status.UNVERIFIED,"Empty response",null);
            if(raw.startsWith("cat: ")&&!raw.contains("\n")){
                if(raw.endsWith(": Permission denied")||raw.endsWith(": Operation not permitted"))
                    return new Reading(Status.DENIED,"Access denied",null);
                if(raw.endsWith(": No such file or directory"))
                    return new Reading(Status.UNAVAILABLE,"File missing",null);
            }
            return new Reading(Status.UNVERIFIED,raw.length()>1024?"Oversize response":"Unrecognized response",null);
        }
        String detail(){
            return value==null?reason:reason+" "+value.some().avg10()+"%";
        }
    }
    static boolean fresh(ShellSnapshot shell,long now){
        return shell!=null&&now>=shell.at&&now-shell.at<=60000;
    }
    String cpuSummary(){
        return cpu.busy().isPresent()?String.format(Locale.ROOT,"System CPU %.1f%% across cores over %d ms",cpu.busy().getAsDouble(),cpu.windowMs()):cpu.reason();
    }
    void overlay(Map<Key,Observation> display){
        for(var key:List.of(Key.WIRELESS_ADB,Key.ADB_TRANSPORT,Key.SHELL_UID))
            display.put(key,new Observation(Status.SUPPORTED,at,"Wireless snapshot. Connection closed, read only"));
        display.put(Key.CPU,new Observation(cpu.status(),at,cpuSummary()+". System sample only"));
        if(!gpu.audit().isEmpty()){
            String observed=gpu.description()+" · "+gpu.busy()+". Device-wide only. Calibration unverified.";
            display.put(Key.GPU,new Observation(Status.UNVERIFIED,at,observed.substring(0,Math.min(200,observed.length()))));
        }
        pressure.forEach((key,r)->display.put(key,new Observation(r.status,at,"Wireless snapshot. "+r.detail())));
    }
    JSONObject json()throws JSONException{
        var sources=new JSONObject().put("SHELL_UID","SUPPORTED").put("MEMORY",availableBytes>=0?"SUPPORTED":"UNVERIFIED");
        sources.put("CPU",cpu.status().name());
        var usage=new JSONObject().put("scope","system").put("reason",cpu.reason());
        if(cpu.busy().isPresent())usage.put("busyPercent",cpu.busy().getAsDouble()).put("windowMs",cpu.windowMs());
        var readings=new JSONObject();
        for(var key:PSI){
            var r=pressure.get(key);
            sources.put(key.name(),r.status.name());
            var item=new JSONObject().put("reason",r.reason);
            if(r.value!=null){
                item.put("someAvg10Percent",r.value.some().avg10());
                if(key!=Key.CPU_PSI&&r.value.full().isPresent())item.put("fullAvg10Percent",r.value.full().get().avg10());
            }
            readings.put(key.name(),item);
        }
        return new JSONObject().put("gpuRequestedClockHz",gpu.source()==GpuClock.Source.REQUEST?Long.valueOf(gpu.hz()):null)
            .put("gpuDriverClockHz",gpu.source()==GpuClock.Source.DEVFREQ?Long.valueOf(gpu.hz()):null)
            .put("gpuTraceClockHz",gpu.source()==GpuClock.Source.TRACE?Long.valueOf(gpu.hz()):null)
            .put("gpuBusyPercent",gpu.percent()>=0?Double.valueOf(gpu.percent()):null)
            .put("gpuBusyMethod",gpu.percent()>=0?gpu.usage():null)
            .put("gpuClockMethod",gpu.hz()>0?gpu.frequency():null)
            .put("gpuProbeLog",gpu.audit().isEmpty()?null:gpu.audit())
            .put("gpuClockSource",gpu.source().name()).put("appComparison",preview==null?null:preview.json()).put("transport","loopback-tls").put("user",0).put("uid",2000)
            .put("atMs",at).put("sources",sources).put("pressure",readings).put("cpu",usage)
            .put("availableBytes",availableBytes>=0?availableBytes:JSONObject.NULL);
    }
    String describe(){
        var out=new StringBuilder(preview==null?"":preview.describe()+"\n\n").append("Wireless read-only sources\nSHELL_UID: SUPPORTED\n");
        out.append(cpuSummary()).append("\n");
        if(preview==null)out.append(gpu.description())
            .append("\n").append(gpu.percent()<0?"GPU utilization and FPS unverified":gpu.busy()).append("\nGPU data is device-wide. FPS is separate.\n");
        out.append(availableBytes>=0?"Available MiB: "+availableBytes/1048576:"Memory unknown");
        for(var key:PSI){
            var r=pressure.get(key);
            out.append("\n").append(key).append(": ").append(r.status).append(" · ").append(r.detail());
        }
        return out.append("\nMutations: DISABLED").toString();
    }
}
