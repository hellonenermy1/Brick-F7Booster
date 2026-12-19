package f7.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** New Phase A ownership, authentication, complete-coverage and transaction regressions. */
public final class CompletionTest {
    private static int count;
    private static final Identity APP=new Identity("test.candidate",0,10012,1,"a".repeat(64));
    private static final Identity OTHER=new Identity("test.candidate",0,10012,2,"a".repeat(64));
    private static void check(boolean condition){if(!condition)throw new AssertionError("completion check "+(count+1));count++;}
    private static void rejects(Checked action)throws Exception {try{action.run();throw new AssertionError("Unexpected acceptance");}catch(IOException|IllegalArgumentException|IllegalStateException expected){count++;}}
    interface Checked {void run()throws Exception;}
    private static final class Backend implements TransactionAuthority.Backend {
        Identity identity=APP;Recovery.Mode mode=Recovery.Mode.DEFAULT;int writes;
        boolean timeout,unavailable,conflict,ownership,scope=true;
        public RecoveryReview.Observation inspect(Identity requested)throws IOException {if(unavailable)throw new IOException("read failed");return new RecoveryReview.Observation(identity,mode,scope,conflict,ownership);}
        public void applyIgnore(Identity target)throws IOException {mode=Recovery.Mode.IGNORE;writes++;if(timeout)throw new IOException("timeout after successful write");}
        public void restoreRecorded(Identity target,Recovery.Mode original)throws IOException {mode=original;writes++;if(timeout)throw new IOException("timeout after successful restore");}
    }
    public static int run()throws Exception {
        count=0;
        var safety=new SafetySnapshot(APP);check(safety.signals(1).size()==Protection.Risk.values().length);check(!safety.evidence(1,5000).complete());
        for(var risk:Protection.Risk.values())safety.record(risk,SafetySnapshot.State.CLEAR,"fixture",1);
        check(safety.evidence(1,5000).complete());check(!safety.evidence(6000,5000).complete());
        safety.record(Protection.Risk.MEDIA,SafetySnapshot.State.PROTECTED,"active media",2).record(Protection.Risk.MEDIA,SafetySnapshot.State.CLEAR,"narrower observation",3);
        check(safety.evidence(3,5000).risks().contains(Protection.Risk.MEDIA));check(!safety.evidence(0,5000).complete());
        var peer=new CallerGuard.Peer(2000,APP.uid(),APP.uid(),List.of(APP.pkg()),APP);
        check(CallerGuard.permits(peer,APP));check(!CallerGuard.permits(peer,OTHER));check(!CallerGuard.permits(null,APP));
        for(int uid:new int[]{0,1000,10011,100000,110012})check(!CallerGuard.permits(new CallerGuard.Peer(2000,uid,APP.uid(),List.of(APP.pkg()),APP),APP));
        for(int uid:new int[]{0,1000,APP.uid()})check(!CallerGuard.permits(new CallerGuard.Peer(uid,APP.uid(),APP.uid(),List.of(APP.pkg()),APP),APP));
        check(!CallerGuard.permits(new CallerGuard.Peer(2000,APP.uid(),APP.uid(),List.of(APP.pkg(),"test.peer"),APP),APP));
        var lease=new CallerGuard.Lease();String token=lease.open(1);check(lease.consume(token,2));check(!lease.consume(token,3));check(lease.cancel(token,4));check(!lease.current(token,5));
        String next=lease.open(6);check(!lease.consume(token,7));check(!lease.consume(next,5));check(!lease.consume(next,60006));lease.invalidate();check(!lease.consume(next,8));
        for(boolean timeout:List.of(false,true)){
            Path dir=Files.createTempDirectory("f7-authority-");var store=new Journal.Store(dir);store.initialize();
            try{
                var disabled=TransactionAuthority.readOnly(store);check(!disabled.writable());check(disabled.apply(UUID.randomUUID(),APP,1)==TransactionAuthority.Outcome.DISABLED);check(disabled.restore(UUID.randomUUID())==TransactionAuthority.Outcome.DISABLED);check(store.load().records().isEmpty());
                var backend=new Backend();backend.timeout=timeout;var authority=TransactionAuthority.simulation(store,backend);
                check(authority.apply(UUID.randomUUID(),APP,1)==TransactionAuthority.Outcome.APPLIED_VERIFIED);check(backend.writes==1);check(store.load().records().get(0).original()==Recovery.Mode.DEFAULT);
                var transaction=store.load().records().get(0).transaction();
                check(authority.restore(transaction)==TransactionAuthority.Outcome.RESTORED_VERIFIED);check(backend.mode==Recovery.Mode.DEFAULT);check(backend.writes==2);
                var review=RecoveryReview.inspect(store,id->backend.inspect(id));check(review.get(0).decision()==Recovery.Decision.ALREADY_ORIGINAL);
                var persisted=store.load();check(persisted.blocksSession());store.archiveRestored(persisted.revision());check(!store.load().blocksSession());check(Files.exists(dir.resolve("restored-"+persisted.revision()+".bin")));
            }finally{delete(dir);}
        }
        for(String failure:List.of("identity","conflict","ownership","scope")){
            Path dir=Files.createTempDirectory("f7-conflict-");var store=new Journal.Store(dir);store.initialize();
            try{
                var backend=new Backend();var authority=TransactionAuthority.simulation(store,backend);check(authority.apply(UUID.randomUUID(),APP,1)==TransactionAuthority.Outcome.APPLIED_VERIFIED);
                if(failure.equals("identity"))backend.identity=OTHER;
                if(failure.equals("conflict"))backend.conflict=true;
                if(failure.equals("ownership"))backend.ownership=true;
                if(failure.equals("scope"))backend.scope=false;
                var snapshot=store.load();check(authority.restore(snapshot.records().get(0).transaction())==TransactionAuthority.Outcome.REVIEW_REQUIRED);check(backend.writes==1);check(store.load().blocksSession());rejects(()->store.archiveRestored(snapshot.revision()));
            }finally{delete(dir);}
        }
        // Disk-failure simulation at every persistence boundary: no backend call occurs
        // unless both PREPARED and APPLYING were durably saved and read back.
        for(var step:Journal.Step.values()){
            Path dir=Files.createTempDirectory("f7-authority-io-");var clean=new Journal.Store(dir);clean.initialize();
            try{
                var backend=new Backend();var broken=new Journal.Store(dir,s->{if(s==step)throw new IOException("storage fault");});var authority=TransactionAuthority.simulation(broken,backend);
                rejects(()->authority.apply(UUID.randomUUID(),APP,1));check(backend.writes==0);check(!authority.writable());
                if(clean.load().blocksSession()){var items=RecoveryReview.inspect(clean,id->null);check(items.get(0).decision()==Recovery.Decision.REVIEW_REQUIRED);rejects(()->clean.archiveRestored(clean.load().revision()));}
            }finally{delete(dir);}
        }
        // A PREPARED record cannot authorize undoing an external same-value change.
        Path dir=Files.createTempDirectory("f7-prepared-");var store=new Journal.Store(dir);store.initialize();
        try{
            var tx=new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),APP,Recovery.Mode.ALLOW,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);store.prepare(0,tx);
            var backend=new Backend();backend.mode=Recovery.Mode.IGNORE;var authority=TransactionAuthority.simulation(store,backend);
            check(authority.restore(tx.transaction())==TransactionAuthority.Outcome.REVIEW_REQUIRED);check(backend.writes==0);
            var coordinator=new Coordinator(store);check(coordinator.begin(1).isEmpty());check(!coordinator.acknowledgeResolved());
        }finally{delete(dir);}
        // Absence and absolute deadlines must expire even when the first tick is late.
        for(long end:List.of(90000L,7200000L)){
            var session=new Session();var t=session.begin(0);
            var game=new Identity("test.game",0,10013,1,"a".repeat(64));
            check(session.arm(t,game,List.of(),Set.of(),1));check(session.tick(t,end));check(session.state()==Session.State.RESTORING);session.finishReadOnly();check(session.state()==Session.State.IDLE);
        }
        var guard=new CallerGuard.Lease();String issued=guard.open(10);check(guard.current(issued,20));check(!guard.current(issued,19));check(guard.cancel(issued,21));rejects(()->guard.open(20));
        var session=new Session();var sessionToken=session.begin(0);var game=new Identity("test.game",0,10013,1,"a".repeat(64));
        check(session.arm(sessionToken,game,List.of(),Set.of(),1));
        check(session.observe(sessionToken,new Session.Presence(game,2,true,true,true,true,true,Session.Thermal.NORMAL),2));check(session.state()==Session.State.ACTIVE);
        check(session.preview(sessionToken,new Protection.Evidence(APP,Set.of(),true,4),4,5000)==Protection.Verdict.NOT_APPROVED);
        check(!session.tick(sessionToken,3));
        check(session.observe(sessionToken,new Session.Presence(game,5,false,true,true,true,false,Session.Thermal.UNKNOWN),5));check(session.state()==Session.State.PAUSED);
        check(session.observe(sessionToken,new Session.Presence(game,6,false,true,false,true,false,Session.Thermal.UNKNOWN),6));check(session.state()==Session.State.RESTORING);
        return count;
    }
    private static void delete(Path directory)throws IOException {try(var entries=Files.list(directory)){for(Path entry:entries.toList())Files.delete(entry);}Files.delete(directory);}
    private CompletionTest(){}
}
