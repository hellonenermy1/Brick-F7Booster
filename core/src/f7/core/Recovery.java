package f7.core;
import java.util.*;
public final class Recovery {
    public enum Mode { ALLOW, DEFAULT, IGNORE }
    public enum Phase { PREPARED, APPLYING, APPLIED_VERIFIED, RESTORE_PENDING, RESTORED_VERIFIED, REVIEW_REQUIRED }
    public enum Decision { ALREADY_ORIGINAL, REVIEW_REQUIRED, RESTORE_CANDIDATE_DISABLED }
    public record Record(int schema,UUID session,UUID transaction,Identity identity,Mode original,Mode requested,Phase phase,long preparedAt) {
        public Record { Objects.requireNonNull(session);Objects.requireNonNull(transaction);Objects.requireNonNull(identity);Objects.requireNonNull(original);Objects.requireNonNull(requested);Objects.requireNonNull(phase);if(schema!=1||original==Mode.IGNORE||requested!=Mode.IGNORE||preparedAt<0)throw new IllegalArgumentException(); }
    }
    public static Decision assess(Record r,Identity observed,Mode current,boolean scopeVerified,boolean conflict,boolean ownershipUncertain){
        if(r==null||!r.identity().equals(observed)||current==null||!scopeVerified||conflict||r.phase()==Phase.REVIEW_REQUIRED)return Decision.REVIEW_REQUIRED;
        if(current==r.original())return Decision.ALREADY_ORIGINAL;
        if(ownershipUncertain||current!=r.requested()||r.phase()==Phase.PREPARED||r.phase()==Phase.RESTORED_VERIFIED)return Decision.REVIEW_REQUIRED;
        return Decision.RESTORE_CANDIDATE_DISABLED;
    }
    private Recovery(){}
}
