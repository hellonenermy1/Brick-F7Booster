package f7.core;
import java.util.*;
/** In-memory bounded, structured diagnostics. No arbitrary messages or package/process names. */
public final class AuditRing {
    public enum Event { SESSION_STARTED, SESSION_STOPPED, PAUSED, CAPABILITY_UNKNOWN, METRIC_REJECTED, RECOVERY_REQUIRED, BUDGET_EXPIRED, INSPECTION_DENIED }
    public record Entry(long at,Event event) { public Entry{Objects.requireNonNull(event);if(at<0)throw new IllegalArgumentException();} }
    private final ArrayDeque<Entry> entries=new ArrayDeque<>();
    private final int limit;
    private long last=-1;
    public AuditRing(int limit){if(limit<1||limit>4096)throw new IllegalArgumentException();this.limit=limit;}
    public synchronized boolean add(Entry e){Objects.requireNonNull(e);if(e.at()<last)return false;last=e.at();if(entries.size()==limit)entries.removeFirst();entries.addLast(e);return true;}
    public synchronized List<Entry> snapshot(){return List.copyOf(entries);}
}
