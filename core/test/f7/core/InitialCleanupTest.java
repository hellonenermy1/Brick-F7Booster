package f7.core;

import java.util.*;
import static f7.core.InitialCleanup.*;

final class InitialCleanupTest {
    private static final Identity OWNER=id(0), GAME=id(1), APP=id(2);
    private static final CallerGuard.Peer PEER=peer(2000);
    private static int count;
    private static Identity id(int n){return new Identity("example.app"+n,0,10000+n,1,"a".repeat(64));}
    private static CallerGuard.Peer peer(int uid){return new CallerGuard.Peer(uid,OWNER.uid(),OWNER.uid(),List.of(OWNER.pkg()),OWNER);}
    private static void check(boolean ok){if(!ok)throw new AssertionError("B check "+count);count++;}
    private static InitialCleanup plan(boolean initial){
        List<Protection.Approval> list=new ArrayList<>();
        for(int n=2;n<6;n++)list.add(new Protection.Approval(id(n),initial,!initial));
        var plan=new InitialCleanup(OWNER,GAME,list,Set.of(),0);
        list.clear();
        return plan;
    }
    private static Frame frame(Identity app,int t,String fault,Window window,Media media,Set<Protection.Risk> risks){
        var presence=new Session.Presence(fault.equals("game")?OWNER:GAME,t,!fault.equals("visible"),
            !fault.equals("keyguard"),!fault.equals("locked"),!fault.equals("binder"),!fault.equals("usage"),
            fault.equals("hot")?Session.Thermal.MODERATE:Session.Thermal.NORMAL);
        var evidence=new Protection.Evidence(fault.equals("identity")?OWNER:app,risks,!fault.equals("unknown"),fault.equals("stale")?0:t);
        var key=new ProcessKey(app,123,fault.equals("reuse")?2:1);
        int start=t-(fault.equals("overlap")?201:200);
        var cpu=new Metrics.Sample(fault.equals("source")?"other":"cpu",fault.equals("duplicate")?200:t,start,t,
            fault.equals("unit")?Metrics.Unit.MIB:Metrics.Unit.PERCENT_ONE_CORE,fault.equals("idle")?7.99:8.0,!fault.equals("coverage"),fault.equals("wrong")?GAME:app);
        var all=new Metrics.Sample("system",fault.equals("repeat")?200:t,start,t,Metrics.Unit.PERCENT_ALL_CORES,
            fault.equals("healthy")?74.99:75.0,true,null);
        return new Frame(presence,window,media,!fault.equals("live"),!fault.equals("journal"),!fault.equals("permission"),
            evidence,key,cpu,all,fault.equals("critical")?800000000L:3000000000L);
    }
    private static Frame ok(Identity app,int t){return frame(app,t,"",Window.SINGLE_GAME,Media.CLEAR,Set.of());}
    private static Result submit(InitialCleanup p,Frame f){return p.observe(p.token(),PEER,f,f.presence().observedAt());}
    private static void denied(Frame next){
        var p=plan(true);
        check(submit(p,ok(APP,200))==Result.NEED_SECOND_SAMPLE);
        check(submit(p,next)==Result.BLOCKED);
        check(submit(p,ok(APP,800))==Result.BLOCKED && p.slotsUsed()==0);
    }
    static int run(){
        for(var w:Window.values())if(w!=Window.SINGLE_GAME)denied(frame(APP,400,"",w,Media.CLEAR,Set.of()));
        for(var m:Media.values())if(m!=Media.CLEAR)denied(frame(APP,400,"",Window.SINGLE_GAME,m,Set.of()));
        for(var risk:Protection.Risk.values())denied(frame(APP,400,"",Window.SINGLE_GAME,Media.CLEAR,Set.of(risk)));
        for(String fault:"game visible keyguard locked binder usage hot identity unknown stale reuse overlap source duplicate unit idle coverage wrong repeat healthy live journal permission critical".split(" "))
            denied(frame(APP,fault.equals("stale")?1400:400,fault,Window.SINGLE_GAME,Media.CLEAR,Set.of()));
        denied(ok(APP,5000));denied(ok(APP,2300));denied(ok(APP,200));denied(ok(id(8),400));
        var p=plan(true);
        for(int n=2;n<5;n++){
            check(submit(p,ok(id(n),400*n))==Result.NEED_SECOND_SAMPLE);
            check(submit(p,ok(id(n),400*n+200))==Result.WOULD_ATTEMPT);
        }
        check(submit(p,ok(id(5),2000))==Result.BLOCKED && p.slotsUsed()==3);
        p=plan(true);
        check(submit(p,ok(APP,200))==Result.NEED_SECOND_SAMPLE);
        check(submit(p,ok(APP,400))==Result.WOULD_ATTEMPT);
        check(submit(p,ok(APP,600))==Result.BLOCKED && p.slotsUsed()==1);
        check(submit(plan(false),ok(APP,200))==Result.BLOCKED);
        p=plan(true);p.cancel();check(submit(p,ok(APP,200))==Result.BLOCKED);
        p=plan(true);check(p.observe(plan(true).token(),PEER,ok(APP,200),200)==Result.BLOCKED);
        p=plan(true);check(p.observe(p.token(),peer(0),ok(APP,200),200)==Result.BLOCKED);
        p=plan(true);check(p.observe(p.token(),PEER,null,200)==Result.BLOCKED);
        for(var blocked:List.of(GAME,OWNER,APP,new Identity("other.app",0,APP.uid(),1,APP.cert()))){
            try{
                new InitialCleanup(OWNER,GAME,List.of(new Protection.Approval(blocked,true,false)),Set.of(APP),0);
                throw new AssertionError("protected snapshot");
            }catch(IllegalArgumentException expected){count++;}
        }
        var before=ok(APP,200).process();
        check(effect(before,APP,300,400,true,List.of())==Effect.ORIGINAL_ABSENT);
        check(effect(before,APP,300,400,false,List.of())==Effect.UNKNOWN);
        check(effect(before,APP,300,400,true,List.of(before))==Effect.STILL_PRESENT);
        check(effect(before,APP,300,400,true,List.of(new ProcessKey(APP,123,2)))==Effect.REPLACEMENT);
        check(effect(before,GAME,300,400,true,List.of())==Effect.UNKNOWN);
        check(effect(before,APP,300,400,true,List.of(before,before))==Effect.UNKNOWN);
        check(effect(before,APP,300,300,true,List.of())==Effect.UNKNOWN);
        check(effect(before,APP,300,5301,true,List.of())==Effect.UNKNOWN);
        return count;
    }
}
