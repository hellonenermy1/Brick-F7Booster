package f7.core;

import java.util.*;
import static f7.core.InitialCleanup.*;

/**
 * CI-only decision bridge. Real installed identities, measured process keys,
 * sample boundaries and cache states. The isolated emulator supplies no actual
 * game workload, so use declared test vectors for the other policy inputs.
 * Nothing here can execute an Android command.
 */
public final class FixturePolicy {
    private static final String APP="com.brick.f7booster.diagnostics";
    private static final Set<String> CACHED=Set.of("16 (CACHED_ACTIVITY)","18 (CACHED_RECENT)","19 (CACHED_EMPTY)");
    private final Identity owner, target, standIn;
    private final CallerGuard.Peer peer;
    private final ProcessKey process;
    private final long first,second;
    private final boolean cachedFirst,cachedSecond;

    private FixturePolicy(String[] a){
        if(a.length!=13)throw new IllegalArgumentException();
        owner=new Identity(APP,0,Integer.parseInt(a[0]),Long.parseLong(a[1]),a[4]);
        target=new Identity(APP+".test",0,Integer.parseInt(a[2]),Long.parseLong(a[3]),a[4]);
        if(target.uid()!=Integer.parseInt(a[5]))throw new IllegalArgumentException("UID mismatch");
        process=new ProcessKey(target,Integer.parseInt(a[6]),Long.parseLong(a[7]));
        first=Long.parseLong(a[8]);
        second=Long.parseLong(a[9]);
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
        return new Frame(new Session.Presence(standIn,end,true,true,true,true,true,Session.Thermal.NORMAL),
            window,media,cached,true,true,new Protection.Evidence(target,Set.of(),true,end),process,
            new Metrics.Sample("synthetic target",end,start,end,Metrics.Unit.PERCENT_ONE_CORE,cpu,true,target),
            new Metrics.Sample("synthetic system",end,start,end,Metrics.Unit.PERCENT_ALL_CORES,80.0,true,null),
            3000000000L);
    }
    private boolean exercise(boolean consent,Media media,Window window,double cpu){
        var gate=new InitialCleanup(owner,standIn,List.of(new Protection.Approval(target,consent,false)),Set.of(),0);
        var one=vector(0,first,cachedFirst,Media.CLEAR,Window.SINGLE_GAME,10.0);
        var two=vector(first,second,cachedSecond,media,window,cpu);
        var a=gate.observe(gate.token(),peer,one,first);
        var b=gate.observe(gate.token(),peer,two,second);
        var replay=gate.observe(gate.token(),peer,two,second);
        if(replay!=Result.BLOCKED)throw new IllegalStateException("replay");
        return a==Result.NEED_SECOND_SAMPLE && b==Result.WOULD_ATTEMPT && gate.slotsUsed()==1;
    }
    public static void main(String[] args){
        var p=new FixturePolicy(args);
        if(p.exercise(false,Media.CLEAR,Window.SINGLE_GAME,10)
                || p.exercise(true,Media.REMOTE,Window.SINGLE_GAME,10)
                || p.exercise(true,Media.CLEAR,Window.SPLIT,10)
                || p.exercise(true,Media.CLEAR,Window.SINGLE_GAME,0)
                || !p.exercise(true,Media.CLEAR,Window.SINGLE_GAME,10))
            throw new IllegalStateException("fixture policy refused");
        System.out.println("FIXTURE_ONLY "+p.target.uid()+" "+p.process.pid()+" "+p.process.startTicks());
    }
}
