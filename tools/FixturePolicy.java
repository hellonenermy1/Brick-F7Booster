package f7.core;

import java.util.*;
import static f7.core.InitialCleanup.*;

/**
 * CI-only decision bridge. Real installed identities, measured process keys,
 * cache states, resource observations and sample boundaries. Synthetic inputs
 * are confined to explicit negative controls and the isolated safety context.
 * Nothing here can execute an Android command.
 */
public final class FixturePolicy {
    private static final String APP="com.brick.f7booster.diagnostics";
    private static final Set<String> CACHED=Set.of("16 (CACHED_ACTIVITY)","18 (CACHED_RECENT)","19 (CACHED_EMPTY)");
    private final Identity owner, target, standIn;
    private final CallerGuard.Peer peer;
    private final ProcessKey process;
    private final long first,second,origin;
    private final Reading left,right;
    private final double busyLeft,busyRight;
    private static double busy(String row){
        if(!row.matches("[0-9]{1,3} [0-9]{1,3}"))throw new IllegalArgumentException("uptime");
        String[] parts=row.split(" ");
        int dt=Integer.parseInt(parts[0]),idle=Integer.parseInt(parts[1]);
        if(dt<10 || dt>150 || idle>2*dt+4)throw new IllegalArgumentException("clock");
        // The emulator has two vCPUs. Penalize round-off on centisecond counters.
        return Math.max(0,100*(1-(idle+2.0)/(2*(dt-1))));
    }
    private record Reading(long start,long end,long cpu,int cores,long available){
        static Reading parse(String raw,int pid) {
            String[] f=raw.split(" ",-1);
            if(f.length!=8 || Integer.parseInt(f[0])!=pid || !"1".equals(f[6]) || !"1".equals(f[7]))
                throw new IllegalArgumentException("veto or wrong process");
            return new Reading(Long.parseLong(f[1]),Long.parseLong(f[2]),Long.parseLong(f[3]),
                Integer.parseInt(f[4]),Long.parseLong(f[5]));
        }
        Reading {
            if(start<0 || end<=start || end-start<250 || end-start>750 || cores!=2
                || cpu<0 || cpu>(end-start)*cores+20 || available<858993460L)
                throw new IllegalArgumentException("counter range");
        }
        // Subtract two 10 ms ticks to avoid crediting quantization as CPU time.
        double oneCore(){return Math.max(0,cpu-20)*100.0/(end-start);}
    }
    private final boolean cachedFirst,cachedSecond;

    private FixturePolicy(String[] a){
        if(a.length!=18)throw new IllegalArgumentException();
        owner=new Identity(APP,0,Integer.parseInt(a[0]),Long.parseLong(a[1]),a[4]);
        target=new Identity(APP+".test",0,Integer.parseInt(a[2]),Long.parseLong(a[3]),a[4]);
        if(target.uid()!=Integer.parseInt(a[5]))throw new IllegalArgumentException("UID mismatch");
        process=new ProcessKey(target,Integer.parseInt(a[6]),Long.parseLong(a[7]));
        left=Reading.parse(a[13],process.pid());
        right=Reading.parse(a[14],process.pid());
        busyLeft=busy(a[16]);
        busyRight=busy(a[17]);
        origin=left.start();
        first=left.end()-origin;
        second=right.end()-origin;
        long now=Long.parseLong(a[15]);
        if(left.end()>right.start() || now<right.end() || now-right.end()>1000 || second>2000)
            throw new IllegalArgumentException("sample order or age");
        long x=Long.parseLong(a[8]),y=Long.parseLong(a[9]);
        if(x<100 || y-x<100 || y>=5000)throw new IllegalArgumentException("host timing");
        cachedFirst=CACHED.contains(a[10]);
        cachedSecond=CACHED.contains(a[11]);
        if(!a[12].equals(target.pkg()) || first<100 || second-first<100 || second>=5000)
            throw new IllegalArgumentException("wrong scope or sample interval");
        int uid=19999;
        while(uid==owner.uid() || uid==target.uid())uid--;
        standIn=new Identity("test.synthetic.game",0,uid,1,"0".repeat(64));
        peer=new CallerGuard.Peer(2000,owner.uid(),owner.uid(),List.of(APP),owner);
    }
    private Frame vector(long start,long end,boolean cached,Media media,Window window,double cpu){
        Reading r=end==first?left:right;
        double utilization=end==first?busyLeft:busyRight;
        return new Frame(new Session.Presence(standIn,end,true,true,true,true,true,Session.Thermal.NORMAL),
            window,media,cached,true,true,new Protection.Evidence(target,Set.of(),true,end),process,
            new Metrics.Sample("elapsed process CPU lower bound",end,start,end,Metrics.Unit.PERCENT_ONE_CORE,cpu,true,target),
            new Metrics.Sample("paired uptime busy lower bound",end,start,end,Metrics.Unit.PERCENT_ALL_CORES,utilization,true,null),
            r.available());
    }
    private boolean exercise(boolean consent,Media media,Window window,double cpu){
        var gate=new InitialCleanup(owner,standIn,List.of(new Protection.Approval(target,consent,false)),Set.of(),0,left.cores());
        var one=vector(0,first,cachedFirst,Media.CLEAR,Window.SINGLE_GAME,left.oneCore());
        var two=vector(right.start()-origin,second,cachedSecond,media,window,cpu);
        var a=gate.observe(gate.token(),peer,one,first);
        var b=gate.observe(gate.token(),peer,two,second);
        var replay=gate.observe(gate.token(),peer,two,second);
        if(replay!=Result.BLOCKED)throw new IllegalStateException("replay");
        return a==Result.NEED_SECOND_SAMPLE && b==Result.WOULD_ATTEMPT && gate.slotsUsed()==1;
    }
    public static void main(String[] args){
        var p=new FixturePolicy(args);
        if(p.left.oneCore()<8 && p.right.oneCore()<8){
            if(p.exercise(true,Media.CLEAR,Window.SINGLE_GAME,0))throw new IllegalStateException();
            System.out.println("IDLE_BLOCKED");
            return;
        }
        if(p.exercise(false,Media.CLEAR,Window.SINGLE_GAME,p.right.oneCore())
                || p.exercise(true,Media.REMOTE,Window.SINGLE_GAME,p.right.oneCore())
                || p.exercise(true,Media.CLEAR,Window.SPLIT,p.right.oneCore())
                || p.exercise(true,Media.CLEAR,Window.SINGLE_GAME,0)
                || !p.exercise(true,Media.CLEAR,Window.SINGLE_GAME,p.right.oneCore()))
            throw new IllegalStateException("fixture policy refused");
        System.out.println("FIXTURE_ONLY "+p.target.uid()+" "+p.process.pid()+" "+p.process.startTicks());
    }
}
