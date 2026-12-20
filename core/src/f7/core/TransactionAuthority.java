package f7.core;

import java.io.*;
import java.util.*;

/** Executor-owned transaction engine. Production factory has no write backend.
 * Simulation factory is package-private, absent from all Android/Binder APIs.
 * Phase B/C must qualify and independently review a real backend before connecting it.
 */
public final class TransactionAuthority {
    interface Backend {
        RecoveryReview.Observation inspect(Identity identity)throws IOException;
        void applyIgnore(Identity identity)throws IOException;
        void restoreRecorded(Identity identity,Recovery.Mode original)throws IOException;
    }
    public enum Outcome { DISABLED, APPLIED_VERIFIED, RESTORED_VERIFIED, REVIEW_REQUIRED }
    private final Journal.Store store;
    private final Backend backend;
    private boolean uncertain;
    private TransactionAuthority(Journal.Store store,Backend backend){this.store=Objects.requireNonNull(store);this.backend=backend;}
    public static TransactionAuthority readOnly(Journal.Store store){return new TransactionAuthority(store,null);}
    static TransactionAuthority simulation(Journal.Store store,Backend backend){return new TransactionAuthority(store,Objects.requireNonNull(backend));}
    public synchronized boolean writable(){return backend!=null&&!uncertain;}
    public synchronized Outcome apply(UUID session,Identity approved,long now)throws IOException {
        if(backend==null)return Outcome.DISABLED;
        if(uncertain)throw new IOException("Reconciliation required");
        Objects.requireNonNull(session);Objects.requireNonNull(approved);if(now<0)throw new IllegalArgumentException();
        var current=backend.inspect(approved);
        if(!safe(approved,current)||current.mode()==Recovery.Mode.IGNORE)return Outcome.REVIEW_REQUIRED;
        var snapshot=store.load();
        if(snapshot.records().size()>=Journal.MAX_RECORDS)throw new IOException("Journal capacity");
        for(var prior:snapshot.records()){
            if(!session.equals(prior.session())||prior.phase()!=Recovery.Phase.APPLIED_VERIFIED
                    ||prior.identity().uid()==approved.uid()||prior.identity().pkg().equals(approved.pkg()))
                throw new IOException("Unresolved transaction");
            var observed=backend.inspect(prior.identity());
            if(!safe(prior.identity(),observed)||observed.mode()!=prior.requested()){
                uncertain=true;
                return Outcome.REVIEW_REQUIRED;
            }
        }
        var tx=new Recovery.Record(1,session,UUID.randomUUID(),approved,current.mode(),Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,now);
        try{
            snapshot=store.prepare(snapshot.revision(),tx);
            snapshot=store.advance(snapshot.revision(),tx.transaction(),Recovery.Phase.APPLYING);
            var latest=backend.inspect(approved);
            if(!safe(approved,latest)||latest.mode()!=current.mode()){
                store.advance(snapshot.revision(),tx.transaction(),Recovery.Phase.REVIEW_REQUIRED);
                uncertain=true;
                return Outcome.REVIEW_REQUIRED;
            }
            try{backend.applyIgnore(approved);}catch(IOException timeout){/* may have written; read back */}
            var observed=backend.inspect(approved);
            if(!safe(approved,observed))return review(snapshot,tx.transaction());
            if(observed.mode()!=Recovery.Mode.IGNORE){uncertain=true;return Outcome.REVIEW_REQUIRED;}
            store.advance(snapshot.revision(),tx.transaction(),Recovery.Phase.APPLIED_VERIFIED);
            return Outcome.APPLIED_VERIFIED;
        }catch(IOException|RuntimeException failure){uncertain=true;throw failure;}
    }
    /** Only a persisted transaction ID is accepted; restoration never takes a mode. */
    public synchronized Outcome restore(UUID transaction)throws IOException {
        if(backend==null)return Outcome.DISABLED;
        var snapshot=store.load();var tx=snapshot.records().stream().filter(r->r.transaction().equals(transaction)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown transaction"));
        if(tx.phase()==Recovery.Phase.REVIEW_REQUIRED||tx.phase()==Recovery.Phase.RESTORED_VERIFIED)return Outcome.REVIEW_REQUIRED;
        try{
            var current=backend.inspect(tx.identity());
            if(!safe(tx.identity(),current))return review(snapshot,transaction);
            if(tx.phase()==Recovery.Phase.PREPARED&&current.mode()!=tx.original())return review(snapshot,transaction);
            if(current.mode()!=tx.original()&&current.mode()!=tx.requested())return review(snapshot,transaction);
            if(tx.phase()!=Recovery.Phase.RESTORE_PENDING)snapshot=store.advance(snapshot.revision(),transaction,Recovery.Phase.RESTORE_PENDING);
            if(current.mode()!=tx.original()){
                var latest=backend.inspect(tx.identity());
                if(!safe(tx.identity(),latest)||latest.mode()!=tx.requested())return review(snapshot,transaction);
                try{backend.restoreRecorded(tx.identity(),tx.original());}catch(IOException timeout){/* reconcile by exact readback */}
            }
            var verified=backend.inspect(tx.identity());
            if(!safe(tx.identity(),verified)||verified.mode()!=tx.original()){uncertain=true;return Outcome.REVIEW_REQUIRED;}
            store.advance(snapshot.revision(),transaction,Recovery.Phase.RESTORED_VERIFIED);uncertain=false;
            return Outcome.RESTORED_VERIFIED;
        }catch(IOException|RuntimeException failure){uncertain=true;throw failure;}
    }
    private Outcome review(Journal.Snapshot snapshot,UUID transaction)throws IOException{
        uncertain=true;
        store.advance(snapshot.revision(),transaction,Recovery.Phase.REVIEW_REQUIRED);
        return Outcome.REVIEW_REQUIRED;
    }
    private static boolean safe(Identity expected,RecoveryReview.Observation observation){return observation!=null&&expected.equals(observation.identity())&&observation.mode()!=null&&observation.packageScope()&&!observation.externalConflict()&&!observation.ownershipUncertain();}
}
