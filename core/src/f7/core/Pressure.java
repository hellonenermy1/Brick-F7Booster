package f7.core;
import java.util.*;
/** Diagnostic classifications only; no target attribution or mutation authorization. */
public final class Pressure {
    public enum State { UNKNOWN, HEALTHY, ELEVATED, CRITICAL }
    public record Memory(long availableBytes,long totalBytes,boolean lowMemory,OptionalDouble stallPercent) {
        public Memory { Objects.requireNonNull(stallPercent);if(availableBytes<0||totalBytes<=0||availableBytes>totalBytes||stallPercent.isPresent()&&(!Double.isFinite(stallPercent.getAsDouble())||stallPercent.getAsDouble()<0||stallPercent.getAsDouble()>100))throw new IllegalArgumentException(); }
    }
    public static State memory(Memory m){
        if(m==null)return State.UNKNOWN;
        if(m.availableBytes()<858993460L)return State.CRITICAL;
        if(m.lowMemory()||m.availableBytes()<1610612736L&&m.stallPercent().orElse(-1)>=2)return State.ELEVATED;
        if(m.availableBytes()>3221225472L)return State.HEALTHY;
        return State.UNKNOWN;
    }
    public static State cpu(OptionalDouble allCorePercent,OptionalDouble stallPercent){
        if(allCorePercent==null||stallPercent==null)return State.UNKNOWN;
        for(OptionalDouble v:List.of(allCorePercent,stallPercent))if(v.isPresent()&&(!Double.isFinite(v.getAsDouble())||v.getAsDouble()<0||v.getAsDouble()>100))return State.UNKNOWN;
        if(allCorePercent.orElse(-1)>=75||stallPercent.orElse(-1)>=5)return State.ELEVATED;
        return allCorePercent.isPresent()&&stallPercent.isPresent()?State.HEALTHY:State.UNKNOWN;
    }
    private Pressure(){}
}
