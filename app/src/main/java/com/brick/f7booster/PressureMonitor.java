package com.brick.f7booster;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Debug;
import android.os.PowerManager;
import android.os.SystemClock;
import f7.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CancellationException;

/** Local fixed-source reads on the existing serialized worker. No shell or app enumeration. */
final class PressureMonitor {
    private PressureMonitor(){}
    private static void guard(Budget b){
        if(Thread.currentThread().isInterrupted()||!b.canStart(SystemClock.elapsedRealtime(),1))
            throw new CancellationException();
    }
    private static Optional<PsiParser.Snapshot> psi(String path,Budget b){
        guard(b);
        try(var input=new FileInputStream(path)){
            byte[] bytes=input.readNBytes(1025);
            if(bytes.length>1024||bytes.length==0||bytes[bytes.length-1]!=10)return Optional.empty();
            return PsiParser.parse(new String(bytes,StandardCharsets.US_ASCII));
        }catch(IOException|SecurityException denied){return Optional.empty();}
    }
    private static OptionalDouble some(Optional<PsiParser.Snapshot> s){
        return s.isPresent()?OptionalDouble.of(s.get().some().avg10()):OptionalDouble.empty();
    }
    private static String fmt(Optional<PsiParser.Snapshot> s){
        return s.map(v->v.some().avg10()+"% / "+v.full().map(row->row.avg10()+"%").orElse("unknown")).orElse("unavailable");
    }
    static Session.Thermal thermal(int status){
        if(status<0||status>PowerManager.THERMAL_STATUS_SHUTDOWN)return Session.Thermal.UNKNOWN;
        if(status>=PowerManager.THERMAL_STATUS_SEVERE)return Session.Thermal.SEVERE;
        return status>=PowerManager.THERMAL_STATUS_MODERATE?Session.Thermal.MODERATE:Session.Thermal.NORMAL;
    }
    static String fallback(long available,long threshold,boolean low){
        if(available<0)return "UNKNOWN";
        if(available<858993460L)return "CRITICAL";
        if(low)return "OS_LOW";
        if(threshold<=0)return "UNKNOWN";
        return available<=threshold?"AT_OR_BELOW_THRESHOLD":"ABOVE_THRESHOLD";
    }
    record Result(AdaptiveScan.Input input,String details,long threshold,Map<String,Long> breakdown) {
        String describe(AdaptiveScan.Plan plan){
            return "Read-only • "+plan.reason()+" · "+(plan.seconds()==0?"stopped":"next sample in "+plan.seconds()+" s")
                +"\nUptime "+input.end()+" ms · scan "+(input.end()-input.start())+" ms · thermal "+input.thermal()
                +"\nCPU pressure "+plan.cpu()+" · memory "+plan.ram()
                +"\n"+details
                +"\nWorker CPU "+(input.workerNanos()<0?"unknown":input.workerNanos()/1000+" µs")
                +" · app PSS "+(input.pssKiB()>0?input.pssKiB()+" KiB":"unknown")
                +"\nApp only. Shell, system services, GPU and game FPS unmeasured."
                +(plan.ioStall()?"\nI/O stalls observed. Check transfers before gaming.":"")
                +(plan.overBudget()?"\nSampling slowed for overhead or missing cost data.":"")
                +(plan.cpu()==Pressure.State.ELEVATED?"\nSystem contention detected. No individual app identified.":"");
        }
    }
    static Result sample(Context context,Budget b,int status){
        return sample(context,b,status,false);
    }
    static Result sample(Context context,Budget b,int status,boolean localCostOnly){
        return measure(context,b,status,localCostOnly?Mode.QUICK:Mode.ADAPTIVE);
    }
    enum Mode { QUICK, ADAPTIVE, REPORT }
    static Result measure(Context context,Budget b,int status,Mode mode){
        guard(b);
        long start=SystemClock.elapsedRealtime(),cpu=Debug.threadCpuTimeNanos();
        var mem=new ActivityManager.MemoryInfo();
        context.getSystemService(ActivityManager.class).getMemoryInfo(mem);
        var heat=thermal(status);
        boolean safe=!mem.lowMemory&&mem.availMem>=858993460L&&heat==Session.Thermal.NORMAL;
        boolean pressure=safe&&mode==Mode.ADAPTIVE;
        Optional<PsiParser.Snapshot> c=pressure?psi("/proc/pressure/cpu",b):Optional.empty();
        Optional<PsiParser.Snapshot> m=pressure?psi("/proc/pressure/memory",b):Optional.empty();
        Optional<PsiParser.Snapshot> io=pressure?psi("/proc/pressure/io",b):Optional.empty();
        guard(b);
        long pss=-1;
        Map<String,Long> breakdown=Map.of();
        if(safe&&mode==Mode.ADAPTIVE){
            // No per-category attribution needed by the scheduler.
            pss=Debug.getPss();
        }else if(safe){
            breakdown=new HashMap<>(8);
            var info=new Debug.MemoryInfo();
            Debug.getMemoryInfo(info);
            pss=info.getTotalPss();
            for(String key:mode==Mode.QUICK?List.of("graphics"):List.of("java-heap","native-heap","code","stack","graphics","private-other","system")){
                try{
                    long value=Long.parseLong(info.getMemoryStat("summary."+key));
                    if(value>=0)breakdown.put(key,value);
                }catch(NumberFormatException ignored){/* unavailable */}
            }
        }
        guard(b);
        var memory=new Pressure.Memory(mem.availMem,mem.totalMem,mem.lowMemory,some(m));
        String detail=mode!=Mode.ADAPTIVE?"Visible app cost only":"Available "+mem.availMem/1048576+" MiB · OS threshold "+mem.threshold/1048576+" MiB · low "+mem.lowMemory
            +"\nAndroid RAM signal · "+fallback(mem.availMem,mem.threshold,mem.lowMemory)
            +"\nPSI avg10 · some / full · "+(safe?"local procfs":"skipped")
            +"\nCPU "+fmt(c)+" · RAM "+fmt(m)+" · I/O "+fmt(io);
        long done=Debug.threadCpuTimeNanos();
        guard(b);
        return new Result(new AdaptiveScan.Input(start,SystemClock.elapsedRealtime(),memory,OptionalDouble.empty(),
                some(c),some(io),heat,cpu<0||done<cpu?-1:done-cpu,pss),detail,mem.threshold,Map.copyOf(breakdown));
    }
}
