package f7.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static f7.core.InitialCleanup.*;
import static f7.core.RestrictionSession.*;

public final class RestrictionTest {
    private static int count;
    private static void check(boolean b){if(!b)throw new AssertionError("C check "+(count+1));count++;}
    private static Identity id(int i){return new Identity("test.app"+i,0,10000+i,1,"a".repeat(64));}
    private static final Identity OWNER=id(1),GAME=id(2),A=id(3),B=id(4),C=id(5),D=id(6);
    private static final CallerGuard.Peer PEER=new CallerGuard.Peer(2000,10001,10001,List.of(OWNER.pkg()),OWNER);
    private static final class Device implements TransactionAuthority.Backend {
        final Map<Identity,Recovery.Mode> modes=new HashMap<>();
        int writes,reads,conflictAt;
        Identity conflict;
        boolean timeout;
        Recovery.Mode mode(Identity i){return modes.getOrDefault(i,i.equals(B)?Recovery.Mode.ALLOW:Recovery.Mode.DEFAULT);}
        public RecoveryReview.Observation inspect(Identity i){
            return new RecoveryReview.Observation(i,mode(i),true,i.equals(conflict),++reads==conflictAt);
        }
        public void applyIgnore(Identity i)throws IOException{
            modes.put(i,Recovery.Mode.IGNORE);
            writes++;
            if(timeout)throw new IOException("accepted but interrupted");
        }
        public void restoreRecorded(Identity i,Recovery.Mode m){modes.put(i,m);writes++;}
    }
    private static final class Lab implements AutoCloseable {
        final Path path=Files.createTempDirectory("f7-c");
        final Journal.Store store=new Journal.Store(path);
        final Device device=new Device();
        Lab()throws IOException{store.initialize();}
        RestrictionSession create(Profile profile,boolean opt,boolean approve,Device backend)throws IOException{
            List<Protection.Approval> list=new ArrayList<>();
            for(var id:List.of(A,B,C,D))list.add(new Protection.Approval(id,true,approve));
            var r=new RestrictionSession(OWNER,GAME,list,Set.of(id(7)),profile,opt,0,2,store,backend);
            list.clear();
            return r;
        }
        RestrictionSession smart()throws IOException{return create(Profile.SMART_AGGRESSIVE,true,true,device);}
        public void close()throws IOException{
            try(var files=Files.list(path)){for(var file:files.toList())Files.delete(file);}
            Files.delete(path);
        }
    }
    private static Frame sample(Identity i,long end,Set<Protection.Risk> risks,double cpu,double busy){
        return new Frame(new Session.Presence(GAME,end,true,true,true,true,true,Session.Thermal.NORMAL),
            Window.SINGLE_GAME,Media.CLEAR,true,true,true,new Protection.Evidence(i,risks,true,end),
            new ProcessKey(i,i.uid(),42),
            new Metrics.Sample("app",end,end-250,end,Metrics.Unit.PERCENT_ONE_CORE,cpu,true,i),
            new Metrics.Sample("busy",end,end-250,end,Metrics.Unit.PERCENT_ALL_CORES,busy,true,null),1000000000);
    }
    private static RestrictionSession.Result observe(RestrictionSession r,Identity i,long scan,long t){
        return r.observe(r.token(),PEER,scan,sample(i,t,Set.of(),8,75),t);
    }
    private static void apply(RestrictionSession r,Identity i,long scan,long t){
        check(observe(r,i,scan,t)==RestrictionSession.Result.SAMPLING);
        check(observe(r,i,scan,t+250)==RestrictionSession.Result.SAMPLING);
        check(observe(r,i,scan,t+500)==RestrictionSession.Result.APPLIED);
    }
    private static void faults()throws Exception{
        for(var step:Journal.Step.values())for(int phase=1;phase<=5;phase++)try(var lab=new Lab()){
            final int fail=phase;
            int[] calls={0};
            var store=new Journal.Store(lab.path,s->{if(s==step&&++calls[0]==fail)throw new IOException("power loss");});
            var authority=TransactionAuthority.simulation(store,lab.device);
            try{
                authority.apply(UUID.randomUUID(),A,1);
                authority.restore(store.load().records().get(0).transaction());
                throw new AssertionError("fault not reached");
            }catch(IOException expected){check("power loss".equals(expected.getMessage()));}
            var fresh=new Journal.Store(lab.path);
            var recovery=TransactionAuthority.simulation(fresh,lab.device);
            if(phase<=2)check(lab.device.writes==0);
            for(var tx:fresh.load().records()){
                if(tx.phase()!=Recovery.Phase.RESTORED_VERIFIED)
                    check(recovery.restore(tx.transaction())==TransactionAuthority.Outcome.RESTORED_VERIFIED);
                check(fresh.load().records().get(0).phase()==Recovery.Phase.RESTORED_VERIFIED);
            }
            check(lab.device.mode(A)==Recovery.Mode.DEFAULT&&lab.device.writes<=2);
        }
    }
    public static void main(String[] args)throws Exception{
        for(var p:Profile.values())for(boolean opt:List.of(true,false))try(var l=new Lab()){
            var r=l.create(p,opt,true,l.device);
            int max=!opt?0:p==Profile.SMART_AGGRESSIVE?3:p==Profile.ENDURANCE?2:0;
            if(max==0)check(observe(r,A,1,250)==RestrictionSession.Result.DISABLED);
            else{
                r.initialAttempts(List.of(id(8),id(9),id(10)),10);
                apply(r,A,1,300);
                check(observe(r,B,1,1050)==RestrictionSession.Result.BLOCKED);
                apply(r,B,2,1300);
                if(max==3)apply(r,C,3,2050);
                check(observe(r,D,4,3000)==RestrictionSession.Result.BLOCKED);
                check(r.attempts()==3+max);
                try{l.smart();throw new AssertionError();}catch(IOException expected){check(true);}
                check(r.stop()==RestrictionSession.Result.RESTORED);
                check(l.device.mode(B)==Recovery.Mode.ALLOW&&l.device.mode(A)==Recovery.Mode.DEFAULT);
                check(r.stop()==RestrictionSession.Result.RESTORED);
                check(l.store.archiveRestored(l.store.load().revision()).records().isEmpty());
            }
            check(l.device.writes==2*max);
        }
        for(var risk:Protection.Risk.values())try(var l=new Lab()){
            var r=l.smart();
            check(r.observe(r.token(),PEER,1,sample(A,250,Set.of(risk),10,90),250)==RestrictionSession.Result.BLOCKED);
            check(l.device.writes==0);
        }
        try(var l=new Lab()){
            check(observe(l.create(Profile.ENDURANCE,true,true,null),A,1,250)==RestrictionSession.Result.DISABLED);
            check(observe(l.create(Profile.ENDURANCE,true,false,l.device),A,1,250)==RestrictionSession.Result.BLOCKED);
            var r=l.smart();
            r.initialAttempts(List.of(A),500);
            check(observe(r,A,1,120749)==RestrictionSession.Result.BLOCKED);
            apply(r,A,2,120750);
            check(r.monitor(A,121250,121500,121500,true,false)==RestrictionSession.Result.MONITORING);
            check(r.monitor(A,121500,121750,121750,true,false)==RestrictionSession.Result.RESTORED);
            check(l.device.writes==2);
        }
        try(var l=new Lab()){
            var r=l.smart();
            check(r.observe(null,PEER,1,sample(A,250,Set.of(),10,90),250)==RestrictionSession.Result.BLOCKED);
            check(r.observe(r.token(),null,1,sample(A,250,Set.of(),10,90),250)==RestrictionSession.Result.BLOCKED);
            check(observe(r,A,1,250)==RestrictionSession.Result.SAMPLING);
            check(observe(r,A,1,499)==RestrictionSession.Result.BLOCKED);
            check(r.observe(r.token(),PEER,1,sample(A,750,Set.of(),7.99,90),750)==RestrictionSession.Result.BLOCKED);
            check(r.observe(r.token(),PEER,1,sample(A,1000,Set.of(),10,74.99),1000)==RestrictionSession.Result.BLOCKED);
            check(observe(r,A,1,1250)==RestrictionSession.Result.SAMPLING);
            check(observe(r,A,1,1500)==RestrictionSession.Result.SAMPLING);
            check(l.device.writes==0);
        }
        try(var l=new Lab()){
            var r=l.smart();
            l.device.timeout=true;
            apply(r,A,1,250);
            check(r.tick(5751)==RestrictionSession.Result.RESTORED);
            check(observe(r,A,2,6000)==RestrictionSession.Result.BLOCKED);
        }
        try(var l=new Lab()){
            var r=l.smart();
            l.device.conflictAt=2;
            observe(r,A,1,250);observe(r,A,1,500);
            check(observe(r,A,1,750)==RestrictionSession.Result.REVIEW);
            check(l.device.writes==0&&l.store.load().blocksSession());
        }
        try(var l=new Lab()){
            var r=l.smart();
            apply(r,A,1,250);apply(r,B,2,1000);
            l.device.conflict=A;
            check(r.monitor(A,1500,1750,1750,false,false)==RestrictionSession.Result.REVIEW);
            check(l.device.mode(B)==Recovery.Mode.ALLOW&&l.device.mode(A)==Recovery.Mode.IGNORE);
            check(l.device.writes==3);
        }
        faults();
        System.out.println("PASS Phase C "+count+" checks including 35 journal interruptions");
    }
}
