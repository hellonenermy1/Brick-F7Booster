package f7.core;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Desktop fixtures; no AppOps or Android calls. */
public final class JournalTest {
    private static int count;
    interface Action {void run()throws Exception;}
    private static void check(boolean b){if(!b)throw new AssertionError("journal check "+(count+1));count++;}
    private static void reject(Action a)throws Exception{
        try{a.run();throw new AssertionError("accepted invalid journal operation");}
        catch(IOException|IllegalArgumentException|IllegalStateException expected){count++;}
    }
    public static int run()throws Exception{
        count=0;
        String cert="a".repeat(64);
        Identity app=new Identity("test.app",0,10002,1,cert);
        UUID session=UUID.randomUUID(),tx=UUID.randomUUID();
        var record=new Recovery.Record(1,session,tx,app,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);
        var empty=new Journal.Snapshot(0,List.of());
        check(!empty.blocksSession());check(Journal.decode(Journal.encode(empty)).equals(empty));
        var one=Journal.prepare(empty,record);
        check(one.blocksSession());check(one.revision()==1);check(Journal.decode(Journal.encode(one)).equals(one));
        reject(()->Journal.prepare(one,record));
        reject(()->Journal.prepare(one,new Recovery.Record(1,session,UUID.randomUUID(),app,Recovery.Mode.ALLOW,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1)));
        reject(()->Journal.prepare(one,new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),new Identity("test.other",0,10003,1,cert),Recovery.Mode.ALLOW,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1)));
        reject(()->Journal.advance(one,tx,Recovery.Phase.APPLIED_VERIFIED));
        reject(()->Journal.advance(one,UUID.randomUUID(),Recovery.Phase.APPLYING));
        var applying=Journal.advance(one,tx,Recovery.Phase.APPLYING);
        var applied=Journal.advance(applying,tx,Recovery.Phase.APPLIED_VERIFIED);
        var pending=Journal.advance(applied,tx,Recovery.Phase.RESTORE_PENDING);
        var restored=Journal.advance(pending,tx,Recovery.Phase.RESTORED_VERIFIED);
        check(restored.revision()==5);check(restored.blocksSession());
        check(restored.records().get(0).original()==Recovery.Mode.DEFAULT);
        reject(()->Journal.advance(restored,tx,Recovery.Phase.APPLYING));
        var review=Journal.advance(applying,tx,Recovery.Phase.REVIEW_REQUIRED);
        reject(()->Journal.advance(review,tx,Recovery.Phase.RESTORE_PENDING));
        byte[] raw=Journal.encode(one);
        for(int i=0;i<raw.length;i++){
            byte[] bad=raw.clone();bad[i]^=1;reject(()->Journal.decode(bad));
        }
        for(int i=0;i<raw.length;i++){
            byte[] truncated=Arrays.copyOf(raw,i);reject(()->Journal.decode(truncated));
        }
        reject(()->Journal.decode(new byte[Journal.MAX_BYTES+1]));
        reject(()->Journal.decode(null));
        Path dir=Files.createTempDirectory("f7-journal-test");
        try{
            var store=new Journal.Store(dir);
            reject(store::load);
            var missingSession=new Session();
            check(RecoveryStartup.enforce(missingSession,store).status()==RecoveryStartup.Status.UNAVAILABLE);
            check(missingSession.state()==Session.State.RECOVERY_PENDING);reject(()->missingSession.begin(1));
            store.initialize();check(store.load().equals(empty));reject(store::initialize);
            var clearSession=new Session();check(RecoveryStartup.enforce(clearSession,store).status()==RecoveryStartup.Status.EMPTY);
            check(clearSession.state()==Session.State.IDLE);
            check(store.prepare(0,record).equals(one));
            reject(()->store.advance(0,tx,Recovery.Phase.APPLYING));
            var reopened=new Journal.Store(dir);
            check(reopened.load().equals(one));
            var pendingSession=new Session();check(RecoveryStartup.enforce(pendingSession,reopened).status()==RecoveryStartup.Status.PENDING);
            check(pendingSession.state()==Session.State.RECOVERY_PENDING);reject(()->pendingSession.begin(1));
            check(reopened.advance(1,tx,Recovery.Phase.APPLYING).equals(applying));
            try(var lock=java.nio.channels.FileChannel.open(dir.resolve("journal.lock"),StandardOpenOption.WRITE);
                var held=lock.lock()){check(held.isValid());reject(reopened::load);}
            check(reopened.load().equals(applying));
            Files.write(dir.resolve("journal.bin"),new byte[]{1,2,3});
            check(RecoveryStartup.inspect(reopened).status()==RecoveryStartup.Status.UNAVAILABLE);
            reject(reopened::load);reject(()->reopened.advance(2,tx,Recovery.Phase.APPLIED_VERIFIED));
            reject(reopened::initialize);
            Files.delete(dir.resolve("journal.bin"));reject(reopened::load);
        }finally{
            try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
        }
        return count;
    }
}
