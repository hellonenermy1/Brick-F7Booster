package f7.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Only the private in-memory fixture changes mode. No app, shell or live store input. */
public final class RecoveryRehearsal {
    private RecoveryRehearsal(){}
    private static final Identity FIXTURE=new Identity("fixture.recovery",0,10001,1,"a".repeat(64));

    private static final class Fixture implements TransactionAuthority.Backend {
        private Recovery.Mode mode;
        private int writes;
        Fixture(Recovery.Mode mode){this.mode=mode;}
        public RecoveryReview.Observation inspect(Identity id){
            return new RecoveryReview.Observation(FIXTURE,mode,true,false,false);
        }
        public void applyIgnore(Identity id){mode=Recovery.Mode.IGNORE;}
        public void restoreRecorded(Identity id,Recovery.Mode original){mode=original;writes++;}
    }

    public static void run(Path cache)throws IOException {
        for(var original:new Recovery.Mode[]{Recovery.Mode.ALLOW,Recovery.Mode.DEFAULT}){
            Path dir=Files.createTempDirectory(cache,"recovery-rehearsal-");
            try{exercise(dir,original);}
            finally{
                try(var files=Files.list(dir)){
                    for(Path file:files.toArray(Path[]::new))Files.delete(file);
                }
                Files.delete(dir);
            }
        }
    }
    private static void check(boolean ok)throws IOException{
        if(!ok)throw new IOException("Recovery rehearsal failed");
    }
    private static void exercise(Path dir,Recovery.Mode original)throws IOException{
        var fixture=new Fixture(original);
        var store=new Journal.Store(dir);
        store.initialize();
        var writer=TransactionAuthority.simulation(store,fixture);
        check(writer.apply(UUID.randomUUID(),FIXTURE,1)==TransactionAuthority.Outcome.APPLIED_VERIFIED);
        var before=store.load();
        var tx=before.records().get(0);
        check(tx.original()==original && fixture.mode==Recovery.Mode.IGNORE);
        store.advance(before.revision(),tx.transaction(),Recovery.Phase.RESTORE_PENDING);
        // Simulate interruption on either side of the restore write.
        if(original==Recovery.Mode.ALLOW)fixture.restoreRecorded(FIXTURE,original);
        var reopened=new Journal.Store(dir);
        var coordinator=new Coordinator(reopened);
        check(coordinator.begin(2).isEmpty());
        check(RecoveryReview.inspect(reopened,id->new RecoveryReview.Observation(
            id,fixture.mode,true,true,false)).get(0).decision()==Recovery.Decision.REVIEW_REQUIRED);
        var reader=TransactionAuthority.readOnly(reopened);
        check(!reader.writable() && reader.restore(tx.transaction())==TransactionAuthority.Outcome.DISABLED);
        var recovery=TransactionAuthority.simulation(reopened,fixture);
        check(recovery.restore(tx.transaction())==TransactionAuthority.Outcome.RESTORED_VERIFIED);
        check(recovery.restore(tx.transaction())==TransactionAuthority.Outcome.REVIEW_REQUIRED);
        check(fixture.mode==original && fixture.writes==1 && coordinator.begin(3).isEmpty());
        var verified=reopened.load();
        check(verified.records().get(0).phase()==Recovery.Phase.RESTORED_VERIFIED);
        reopened.archiveRestored(verified.revision());
        check(coordinator.acknowledgeResolved() && coordinator.begin(4).isPresent());
    }
}
