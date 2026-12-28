package f7.core;

import java.io.*;
import java.util.*;

/** Inspection-only recovery API: no supplied original mode, arbitrary restore or deletion. */
public final class RecoveryReview {
    public record Item(UUID transaction,Identity identity,Recovery.Mode original,Recovery.Phase phase,Recovery.Decision decision){}
    public record Observation(Identity identity,Recovery.Mode mode,boolean packageScope,boolean externalConflict,boolean ownershipUncertain){}
    public interface Observer { Observation inspect(Identity identity)throws IOException; }
    public static List<Item> inspect(Journal.Store store,Observer observer)throws IOException {
        var journal=store.load();var out=new ArrayList<Item>();
        for(var record:journal.records()){
            Recovery.Decision decision=Recovery.Decision.REVIEW_REQUIRED;
            try{
                var current=observer.inspect(record.identity());
                if(current!=null)decision=Recovery.assess(record,current.identity(),current.mode(),current.packageScope(),current.externalConflict(),current.ownershipUncertain());
            }catch(IOException|RuntimeException unavailable){/* retain unresolved record */}
            out.add(new Item(record.transaction(),record.identity(),record.original(),record.phase(),decision));
        }
        if(!journal.equals(store.load()))throw new IOException("Journal changed during review. Retry.");
        return List.copyOf(out);
    }
    private RecoveryReview(){}
}
