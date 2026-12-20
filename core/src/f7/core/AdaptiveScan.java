package f7.core;

import java.util.*;

/** Read-only scheduling. A positive signal never identifies an offender. */
public final class AdaptiveScan {
    public enum Reason { NORMAL, QUIET, CONTENTION, BACKOFF, PAUSED, EXPIRED }
    public record Input(long start,long end,Pressure.Memory memory,OptionalDouble utilization,
                        OptionalDouble cpuStall,OptionalDouble ioStall,Session.Thermal thermal,
                        long workerNanos,long pssKiB) {}
    public record Plan(Reason reason,int seconds,Pressure.State cpu,Pressure.State ram,
                       boolean ioStall,boolean overBudget) {}
    private final boolean endurance;
    private long previous=-1;
    private int busy,quiet;
    private Pressure.State priorCpu,priorMemory;
    public AdaptiveScan(boolean endurance){this.endurance=endurance;}
    private Plan pause(Reason reason){
        busy=quiet=0;
        return new Plan(reason,0,Pressure.State.UNKNOWN,Pressure.State.UNKNOWN,false,false);
    }
    public synchronized Plan accept(Input i,long now){
        if(i==null||i.start()<0||i.end()<i.start()||i.start()<=previous
                ||i.end()-i.start()>=5000||now<i.end()||now-i.end()>1000)
            return pause(Reason.EXPIRED);
        if(previous>=0&&i.start()-previous>190000)busy=quiet=0;
        previous=i.end();
        var cpu=Pressure.cpu(i.utilization(),i.cpuStall());
        var ram=Pressure.memory(i.memory());
        boolean io=i.ioStall()!=null&&i.ioStall().isPresent()&&i.ioStall().getAsDouble()>0&&i.ioStall().getAsDouble()<=100;
        if(i.thermal()==null||i.thermal()==Session.Thermal.UNKNOWN||i.thermal()==Session.Thermal.SEVERE
                ||i.memory()==null||ram==Pressure.State.CRITICAL){
            busy=quiet=0;
            return new Plan(Reason.PAUSED,0,cpu,ram,io,false);
        }
        boolean hot=i.thermal()==Session.Thermal.MODERATE;
        boolean high=cpu==Pressure.State.ELEVATED||ram==Pressure.State.ELEVATED;
        // Low measured stalls can justify less work without claiming low utilization.
        boolean lowStalls=i.utilization()!=null&&i.utilization().isEmpty()&&i.cpuStall()!=null
                &&i.cpuStall().orElse(-1)==0&&i.memory().stallPercent().orElse(-1)==0;
        boolean calm=(cpu==Pressure.State.HEALTHY||lowStalls)&&ram==Pressure.State.HEALTHY
                &&i.ioStall()!=null&&i.ioStall().orElse(-1)==0;
        boolean repeated=cpu==Pressure.State.ELEVATED&&priorCpu==cpu||ram==Pressure.State.ELEVATED&&priorMemory==ram;
        busy=high?(repeated?Math.min(2,busy+1):1):0;
        quiet=calm?Math.min(2,quiet+1):0;
        priorCpu=cpu;
        priorMemory=ram;
        int seconds=busy>=2?30:quiet>=2?120:60;
        if(endurance)seconds=Math.min(180,seconds*2);
        // Project this scan's worker cost over the next interval. This is
        // a conservative scheduling hint, never combined process CPU evidence.
        boolean over=i.end()-i.start()>2000||i.pssKiB()<=0||i.pssKiB()>=35*1024
                ||i.workerNanos()<0||i.workerNanos()>=seconds*1000000L;
        if(hot||over){
            busy=quiet=0;
            return new Plan(Reason.BACKOFF,180,cpu,ram,io,over);
        }
        return new Plan(busy>=2?Reason.CONTENTION:quiet>=2?Reason.QUIET:Reason.NORMAL,
                seconds,cpu,ram,io,false);
    }
}
