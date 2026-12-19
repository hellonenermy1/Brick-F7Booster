package f7.core;
import java.util.*;
public final class FoundationTest {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("check "+(count+1));count++;}
    private static void reject(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException|IllegalStateException expected){count++;}}
    public static void main(String[] args) throws Exception {
        String cert="a".repeat(64);
        Identity game=new Identity("test.game",0,10001,1,cert), app=new Identity("test.app",0,10002,1,cert);
        for(int i=0;i<1000;i++){final int n=i;reject(()->new Identity("test.app;"+n,0,10002,1,cert));}
        for(var risk:Protection.Risk.values())check(Protection.evaluate(new Protection.Evidence(app,Set.of(risk),true,1),new Protection.Approval(app,true,true),Set.of(),2,5)==Protection.Verdict.PROTECTED);
        for(var op:ReleaseGate.Operation.values())check(ReleaseGate.permits(op)==(op==ReleaseGate.Operation.INSPECT));
        check(!ReleaseGate.permits(null));
        var psi=PsiParser.parse("some avg10=5.00 avg60=1.25 avg300=0.10 total=1234\nfull avg10=0.00 avg60=0.00 avg300=0.00 total=1\n");
        check(psi.isPresent());check(psi.orElseThrow().some().avg10()==5);check(psi.orElseThrow().full().isPresent());
        for(String bad:new String[]{"","some avg10=NaN avg60=1 avg300=0 total=1","some avg10=101 avg60=1 avg300=0 total=1","some avg10=1 avg60=1 avg300=0 total=-1","some avg10=1 avg60=1 avg300=0 total=9999999999999999999","full avg10=1 avg60=1 avg300=0 total=1","x".repeat(1025),"some avg10=1 avg60=1 avg300=0 total=1\nsome avg10=1 avg60=1 avg300=0 total=2"})check(PsiParser.parse(bad).isEmpty());
        check(PsiParser.parse(null).isEmpty());
        check(Pressure.cpu(OptionalDouble.empty(),OptionalDouble.empty())==Pressure.State.UNKNOWN);
        check(Pressure.cpu(OptionalDouble.of(75),OptionalDouble.empty())==Pressure.State.ELEVATED);
        check(Pressure.cpu(OptionalDouble.of(Double.NaN),OptionalDouble.of(5))==Pressure.State.UNKNOWN);
        check(Pressure.cpu(OptionalDouble.of(10),OptionalDouble.of(1))==Pressure.State.HEALTHY);
        check(Pressure.memory(new Pressure.Memory(800000000,12000000000L,false,OptionalDouble.empty()))==Pressure.State.CRITICAL);
        check(Pressure.memory(new Pressure.Memory(1200000000,12000000000L,false,OptionalDouble.empty()))==Pressure.State.UNKNOWN);
        check(Pressure.memory(new Pressure.Memory(1200000000,12000000000L,false,OptionalDouble.of(2)))==Pressure.State.ELEVATED);
        check(Pressure.memory(new Pressure.Memory(4000000000L,12000000000L,false,OptionalDouble.empty()))==Pressure.State.HEALTHY);
        var rot=new Rotation(List.of(game,app));check(rot.next(1).equals(List.of(game)));check(rot.next(1).equals(List.of(app)));check(rot.next(2).equals(List.of(game,app)));check(new Rotation(List.of()).next(2).isEmpty());reject(()->new Rotation(List.of(game,game)));
        var ring=new AuditRing(2);for(int i=0;i<3;i++)check(ring.add(new AuditRing.Entry(i,AuditRing.Event.PAUSED)));check(ring.snapshot().size()==2);check(ring.snapshot().get(0).at()==1);check(!ring.add(new AuditRing.Entry(0,AuditRing.Event.PAUSED)));
        var budget=new Budget(0);var c=new ReadContract.Caller(10002,0,cert,true);
        check(ReadContract.permits(c,10002,cert,2000,ReadContract.Query.MEMORY,budget,1,100));
        check(!ReadContract.permits(c,10002,cert,0,ReadContract.Query.MEMORY,budget,1,100));
        check(!ReadContract.permits(c,10001,cert,2000,ReadContract.Query.MEMORY,budget,1,100));
        check(!ReadContract.permits(c,10002,cert,2000,ReadContract.Query.MEMORY,budget,4999,2));
        budget.cancel();check(!ReadContract.permits(c,10002,cert,2000,ReadContract.Query.MEMORY,budget,1,100));
        var cap=new Capabilities("a");check(cap.put("a",Capabilities.Key.CPU,new Capabilities.Observation(Capabilities.Status.SUPPORTED,1,"fixture")));reject(()->cap.invalidate("a"));cap.invalidate("b");reject(()->cap.invalidate("a"));check(cap.status(Capabilities.Key.CPU,2,10)==Capabilities.Status.UNVERIFIED);
        var o=new PresenceResolver.Observation(game,true,true,true,5);var obscured=new PresenceResolver.Observation(game,true,true,false,5);
        check(PresenceResolver.combine(game,o,o,true,Session.Thermal.NORMAL,6).exclusiveGame());
        check(!PresenceResolver.combine(game,o,obscured,true,Session.Thermal.NORMAL,6).exclusiveGame());
        check(!PresenceResolver.combine(game,o,o,true,Session.Thermal.NORMAL,6000).verified());
        check(!PresenceResolver.combine(app,o,o,true,Session.Thermal.NORMAL,6).verified());
        Session s=new Session();var t=s.begin(0);check(s.arm(t,game,List.of(new Protection.Approval(app,true,true)),Set.of(),1));
        check(s.observe(t,PresenceResolver.combine(game,o,o,true,Session.Thermal.NORMAL,6),6));check(s.state()==Session.State.ACTIVE);
        check(s.preview(t,new Protection.Evidence(app,Set.of(),true,7),7,10)==Protection.Verdict.PREVIEW_ONLY);
        check(s.preview(t,new Protection.Evidence(app,Set.of(),true,6000),6000,10)==Protection.Verdict.UNKNOWN);
        check(s.observe(t,PresenceResolver.combine(game,o,obscured,true,Session.Thermal.NORMAL,7),7));check(s.state()==Session.State.PAUSED);
        // Replay cannot reactivate, and a missing observation is not an explicit lock.
        check(s.observe(t,PresenceResolver.combine(game,o,o,true,Session.Thermal.NORMAL,8),8));check(s.state()==Session.State.PAUSED);
        var fresh=new PresenceResolver.Observation(game,true,true,true,9);
        check(s.observe(t,PresenceResolver.combine(game,fresh,fresh,true,Session.Thermal.NORMAL,9),9));check(s.state()==Session.State.ACTIVE);
        check(s.tick(t,5010));check(s.state()==Session.State.PAUSED);
        check(s.observe(t,PresenceResolver.combine(game,null,null,true,Session.Thermal.NORMAL,5011),5011));check(s.state()==Session.State.PAUSED);
        check(s.tick(t,90009));check(s.state()==Session.State.RESTORING);
        s.finishReadOnly();check(s.state()==Session.State.IDLE);
        var tx=new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),app,Recovery.Mode.ALLOW,Recovery.Mode.IGNORE,Recovery.Phase.APPLIED_VERIFIED,1);
        check(Recovery.assess(tx,app,Recovery.Mode.IGNORE,true,false,true)==Recovery.Decision.REVIEW_REQUIRED);
        check(Recovery.assess(tx,app,Recovery.Mode.IGNORE,true,false,false)==Recovery.Decision.RESTORE_CANDIDATE_DISABLED);
        var w=new Metrics.Window();var sample=new Metrics.Sample("fixture",1,0,10,Metrics.Unit.PERCENT_ONE_CORE,8d,true,app);
        check(w.accept(sample,10,10,10,8,Metrics.Unit.PERCENT_ONE_CORE,app));check(!w.accept(sample,11,10,10,8,Metrics.Unit.PERCENT_ONE_CORE,app));check(w.count()==0);
        count+=JournalTest.run();
        count+=IntegrationTest.run();
        count+=CompletionTest.run();
        count+=InitialCleanupTest.run();
        System.out.println("PASS: "+count+" assertions");
    }
}

