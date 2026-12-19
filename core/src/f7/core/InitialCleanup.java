package f7.core;

import java.util.*;

/**
 * Session-local decision model. No executable operation, no IPC and no grant
 * transferable to the product. A qualifying decision consumes a simulated slot.
 */
public final class InitialCleanup {
    public enum Window { SINGLE_GAME, SPLIT, PICTURE_IN_PICTURE, SHADE, OVERLAY, OTHER, UNKNOWN }
    public enum Media { CLEAR, PLAYING, BUFFERING, CONNECTING, REMOTE, PAUSED, UNKNOWN }
    public enum Result { BLOCKED, NEED_SECOND_SAMPLE, WOULD_ATTEMPT }
    public record ProcessKey(Identity install, int pid, long startTicks) {
        public ProcessKey {
            Objects.requireNonNull(install);
            if (pid<=0 || startTicks<=0) throw new IllegalArgumentException();
        }
    }
    public record Frame(Session.Presence presence, Window window, Media media,
                        boolean cachedOnly, boolean journalClear, boolean permissionsValid,
                        Protection.Evidence safety, ProcessKey process, Metrics.Sample targetCpu,
                        Metrics.Sample systemCpu, long availableBytes) {}

    private final Session session = new Session();
    private final Session.Token token;
    private final Identity client;
    private final long start;
    private final int processors;
    private long last;
    private final Set<Identity> approved = new HashSet<>();
    private final Set<Identity> used = new HashSet<>();
    private final Map<Identity,Frame> first = new HashMap<>();
    private boolean closed;

    public InitialCleanup(Identity owner, Identity game, Collection<Protection.Approval> approvals,
                          Set<Identity> exclusions, long now) {
        this(owner,game,approvals,exclusions,now,1);
    }
    /** Process CPU is in one-core units and can exceed 100 for multiple threads. */
    public InitialCleanup(Identity owner, Identity game, Collection<Protection.Approval> approvals,
                          Set<Identity> exclusions, long now, int processors) {
        if(processors<1 || processors>64)throw new IllegalArgumentException("CPU count");
        this.processors=processors;
        client=Objects.requireNonNull(owner);
        if (game==null || game.uid()==owner.uid() || approvals.size()>128) throw new IllegalArgumentException();
        start=last=now;
        token=session.begin(now);
        Set<Identity> blocked=new HashSet<>(exclusions);
        blocked.add(owner);
        var uids=new HashSet<Integer>();
        for (var id:blocked) uids.add(id.uid());
        uids.add(game.uid());
        for (var approval:approvals) {
            if (!uids.add(approval.identity().uid())) throw new IllegalArgumentException("ambiguous UID");
            if (approval.initialCleanup()) approved.add(approval.identity());
        }
        if (!session.arm(token,game,approvals,blocked,now)) throw new IllegalArgumentException("snapshot");
    }
    public Session.Token token(){return token;}
    public synchronized void cancel(){closed=true;first.clear();}
    public synchronized int slotsUsed(){return used.size();}

    private static boolean pressure(Metrics.Sample s,long now){
        // PSI is a rolling contention signal, not a utilization percentage.
        if(s.valid(now,1000,Metrics.Unit.PERCENT_ALL_CORES,null))return s.value()>=75;
        return s.valid(now,1000,Metrics.Unit.PERCENT_STALL_TIME,null)
            && s.source().equals("cpu PSI some avg10") && s.value()>=5;
    }
    private boolean qualifies(Frame f,long now) {
        if (f==null || f.process()==null || f.safety()==null || f.presence()==null
                || !f.cachedOnly() || !f.journalClear() || !f.permissionsValid()
                || f.window()!=Window.SINGLE_GAME || f.media()!=Media.CLEAR
                || f.availableBytes()<858993460L) return false;
        var id=f.process().install();
        var app=f.targetCpu();
        var system=f.systemCpu();
        if (!id.equals(f.safety().identity()) || !approved.contains(id) || used.contains(id)
                || app==null || system==null || app.start()<start || app.end()-app.start()<100
                || !app.valid(now,1000,Metrics.Unit.PERCENT_ONE_CORE,id)
                || !pressure(system,now)
                || app.start()!=system.start() || app.end()!=system.end()
                || app.value()<8 || app.value()>100.0*processors
                || f.safety().observedAt()<app.end() || f.presence().observedAt()<app.end()) return false;
        return session.observe(token,f.presence(),now) && session.state()==Session.State.ACTIVE
            && session.preview(token,f.safety(),now,1000)==Protection.Verdict.PREVIEW_ONLY;
    }
    public synchronized Result observe(Session.Token supplied, CallerGuard.Peer peer, Frame f, long now) {
        if (closed || !token.equals(supplied) || !CallerGuard.permits(peer,client)
                || now<last || now-start>=5000 || used.size()>=3 || !qualifies(f,now)) {
            cancel();
            return Result.BLOCKED;
        }
        last=now;
        Identity id=f.process().install();
        Frame previous=first.put(id,f);
        if (previous==null) return Result.NEED_SECOND_SAMPLE;
        if (!previous.process().equals(f.process())
                || previous.targetCpu().end()>f.targetCpu().start()
                || now-previous.targetCpu().end()>2000
                || !advances(previous.targetCpu(),f.targetCpu())
                || !advances(previous.systemCpu(),f.systemCpu())) {
            cancel();
            return Result.BLOCKED;
        }
        used.add(id);
        first.remove(id);
        return Result.WOULD_ATTEMPT;
    }
    private static boolean advances(Metrics.Sample a,Metrics.Sample b) {
        return a.source().equals(b.source()) && a.id()<b.id();
    }

    public enum Effect { UNKNOWN, STILL_PRESENT, ORIGINAL_ABSENT, REPLACEMENT }
    /** Absence is observational. It cannot establish cause or resource benefit. */
    public static Effect effect(ProcessKey before, Identity current, long attemptedAt,
                                long observedAt, boolean complete, List<ProcessKey> after) {
        if (before==null || !before.install().equals(current) || !complete || after==null
                || attemptedAt<0 || observedAt<=attemptedAt || observedAt-attemptedAt>5000
                || after.size()>128) return Effect.UNKNOWN;
        Set<Integer> pids=new HashSet<>();
        for (var p:after) {
            if (p==null || !current.equals(p.install()) || !pids.add(p.pid())) return Effect.UNKNOWN;
        }
        if (after.contains(before)) return Effect.STILL_PRESENT;
        return after.isEmpty()?Effect.ORIGINAL_ABSENT:Effect.REPLACEMENT;
    }
}
