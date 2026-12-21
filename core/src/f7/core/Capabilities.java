package f7.core;
import java.util.*;
public final class Capabilities {
    public enum Key { MODEL, BUILD, API, PRIMARY_USER, INVENTORY, WIRELESS_ADB, SHELL_UID, ADB_TRANSPORT, FOREGROUND, PACKAGE_STATE, APPOPS_READ, CPU, MEMORY, CPU_PSI, MEMORY_PSI, IO_PSI, GPU, THERMAL, MEDIA, SCREEN_LOCK, GAME_MODE, FRAME_TRACE, STORAGE }
    public enum Status { SUPPORTED, UNAVAILABLE, DENIED, UNVERIFIED }
    public record Observation(Status status,long at,String reason) {
        public Observation { Objects.requireNonNull(status); Objects.requireNonNull(reason); if(at<0 || reason.length()>200) throw new IllegalArgumentException(); }
    }
    private final EnumMap<Key,Observation> entries=new EnumMap<>(Key.class);
    private String epoch;
    private final Set<String> usedEpochs=new HashSet<>();
    public Capabilities(String epoch) { invalidate(epoch); }
    public synchronized void invalidate(String next) { if(next==null || next.isBlank() || usedEpochs.contains(next)||usedEpochs.size()>=1024) throw new IllegalArgumentException(); usedEpochs.add(next); epoch=next; entries.clear(); }
    public synchronized boolean put(String token,Key k,Observation o) {
        Objects.requireNonNull(k); Objects.requireNonNull(o);
        if(!epoch.equals(token)) return false;
        Observation old=entries.get(k); if(old!=null && old.at()>=o.at()) return false;
        entries.put(k,o); return true;
    }
    public synchronized Status status(Key k,long now,long maxAge) {
        Observation o=entries.get(k);
        return o==null || now<0 || maxAge<0 || now<o.at() || now-o.at()>maxAge ? Status.UNVERIFIED:o.status();
    }
    public synchronized Map<Key,Observation> snapshot(){return Map.copyOf(entries);}
}
