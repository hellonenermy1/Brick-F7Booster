package f7.core;

import java.io.IOException;
import java.util.*;
import static f7.core.InitialCleanup.*;

/** Internal simulation. No Android backend, exported methods or IPC grants.
 * Inputs represent coordinator observations, never arguments from a UI. */
final class RestrictionSession {
    enum Profile { DIAGNOSTICS, SAFE, SMART_AGGRESSIVE, ENDURANCE, COMPETITIVE }
    enum Result { DISABLED, BLOCKED, SAMPLING, APPLIED, RESTORED, REVIEW, MONITORING }
    private final Session session=new Session();
    private final Session.Token token;
    private final Identity owner;
    private final Journal.Store store;
    private final TransactionAuthority authority;
    private final int limit,cores;
    private final Set<Identity> approved=new HashSet<>(), spent=new HashSet<>();
    private final Map<Identity,Long> cleanups=new HashMap<>();
    private final Map<Identity,Series> evidence=new HashMap<>();
    private final Map<Identity,FollowUp> active=new HashMap<>();
    private final long start;
    private long last, lastActionScan=-1, lastScan=-1;
    private int attempts;
    private boolean closed;
    private record Series(ProcessKey key, Metrics.Window app, Metrics.Window system,long first) {}
    private record FollowUp(long lastEnd,int misses) {}

    RestrictionSession(Identity owner,Identity game,List<Protection.Approval> snapshot,Set<Identity> excluded,
                       Profile profile,boolean optedIn,long now,int cores,Journal.Store store,
                       TransactionAuthority.Backend simulation) throws IOException {
        this.owner=Objects.requireNonNull(owner);
        if(owner.uid()==game.uid()||owner.pkg().equals(game.pkg())||cores<1||cores>64||snapshot.size()>128)
            throw new IllegalArgumentException();
        this.cores=cores;
        this.store=store;
        if(store.load().blocksSession())throw new IOException("Recover before starting");
        authority=simulation==null?TransactionAuthority.readOnly(store):TransactionAuthority.simulation(store,simulation);
        limit=!optedIn||!authority.writable()?0:switch(profile){
            case SMART_AGGRESSIVE -> 3;
            case ENDURANCE -> 2;
            default -> 0;
        };
        var blocked=new HashSet<>(excluded);
        blocked.add(owner);
        var uids=new HashSet<Integer>();
        blocked.forEach(i->uids.add(i.uid()));
        uids.add(game.uid());
        var copy=List.copyOf(snapshot);
        for(var a:copy){
            if(!uids.add(a.identity().uid()))throw new IllegalArgumentException("Ambiguous identity");
            if(a.ongoingRestriction())approved.add(a.identity());
        }
        last=start=now;
        token=session.begin(now);
        if(!session.arm(token,game,copy,blocked,now))throw new IllegalArgumentException("Invalid snapshot");
    }
    Session.Token token(){return token;}
    synchronized int attempts(){return attempts;}

    // Import actual Phase B attempts before the first restriction scan. Each
    // cleanup, including one on a cleanup-only target, consumes global budget.
    synchronized void initialAttempts(List<Identity> entries,long completed){
        if(closed||lastScan>=0||attempts!=0||completed<last||completed-start>=5000
                ||entries.size()>3||new HashSet<>(entries).size()!=entries.size())throw new IllegalStateException();
        for(var id:List.copyOf(entries))cleanups.put(id,completed);
        attempts=entries.size();
        last=completed;
    }

    synchronized Result observe(Session.Token supplied,CallerGuard.Peer peer,long scan,Frame f,long now){
        if(limit==0)return Result.DISABLED;
        if(closed||!token.equals(supplied)||!CallerGuard.permits(peer,owner))return Result.BLOCKED;
        if(now<last||scan<0||scan<lastScan||f==null||f.presence()==null||!f.permissionsValid()
                ||!f.journalClear()||f.window()!=Window.SINGLE_GAME||f.media()!=Media.CLEAR
                ||f.availableBytes()<858993460L||!session.observe(token,f.presence(),now)
                ||session.state()!=Session.State.ACTIVE)return stop();
        last=now;
        lastScan=scan;
        if(f.process()==null||!f.cachedOnly()||f.safety()==null||!f.process().install().equals(f.safety().identity())
                ||session.preview(token,f.safety(),now,1000)!=Protection.Verdict.PREVIEW_ONLY)return stop();
        var id=f.process().install();
        if(!approved.contains(id)||spent.contains(id)||attempts>=6||active.size()>=limit||scan==lastActionScan)
            return Result.BLOCKED;
        var a=f.targetCpu();
        var s=f.systemCpu();
        if(a==null||s==null||a.start()<start||a.end()-a.start()<100||a.end()-a.start()>2000
                ||(cleanups.containsKey(id)&&a.start()-cleanups.get(id)<120000)
                ||a.start()!=s.start()||a.end()!=s.end()||f.presence().observedAt()<a.end()
                ||f.safety().observedAt()<a.end()||!a.valid(now,1000,Metrics.Unit.PERCENT_ONE_CORE,id)
                ||a.value()<8||a.value()>100.0*cores||!InitialCleanup.pressure(s,now)){
            evidence.remove(id);
            return Result.BLOCKED;
        }
        var series=evidence.computeIfAbsent(id,k->new Series(f.process(),new Metrics.Window(),new Metrics.Window(),a.start()));
        if(!series.key().equals(f.process())||now-series.first()>=5000
                ||!series.app().accept(a,now,1000,1000,8,a.unit(),id)
                ||!series.system().accept(s,now,1000,1000,0,s.unit(),null)){
            evidence.remove(id);
            return Result.BLOCKED;
        }
        if(series.app().count()<3||series.system().count()<3)return Result.SAMPLING;
        evidence.clear();
        attempts++;
        spent.add(id);
        lastActionScan=scan;
        try{
            if(authority.apply(token.nonce(),id,now)==TransactionAuthority.Outcome.APPLIED_VERIFIED){
                active.put(id,new FollowUp(now,0));
                return Result.APPLIED;
            }
        }catch(IOException|RuntimeException uncertain){/* reconcile from disk */}
        stop();
        return Result.REVIEW;
    }

    /** Two distinct verified post-action windows without demonstrated benefit
     * end the session. Unknown safety or a needed target restores immediately. */
    synchronized Result monitor(Identity id,long from,long end,long now,boolean stillSafe,boolean improved){
        var prior=active.get(id);
        if(closed||prior==null)return Result.BLOCKED;
        if(!stillSafe||now<last||from<prior.lastEnd()||end<=from||end-from<100||now<end||now-end>1000
                ||now-start>=7200000)return stop();
        last=now;
        int misses=improved?0:prior.misses()+1;
        if(misses>=2)return stop();
        active.put(id,new FollowUp(end,misses));
        return Result.MONITORING;
    }

    synchronized Result tick(long now){
        if(closed)return Result.BLOCKED;
        if(now<last||!session.tick(token,now)||session.state()!=Session.State.ACTIVE)return stop();
        last=now;
        return Result.MONITORING;
    }

    synchronized Result stop(){
        closed=true;
        evidence.clear();
        active.clear();
        boolean ok=true, found=false;
        try{
            for(var tx:store.load().records()){
                if(!token.nonce().equals(tx.session()))return Result.REVIEW;
                found=true;
                if(tx.phase()==Recovery.Phase.RESTORED_VERIFIED)continue;
                try{
                    if(authority.restore(tx.transaction())!=TransactionAuthority.Outcome.RESTORED_VERIFIED)ok=false;
                }catch(IOException|RuntimeException failure){ok=false;}
            }
        }catch(IOException|RuntimeException failure){return Result.REVIEW;}
        return !ok?Result.REVIEW:found?Result.RESTORED:Result.BLOCKED;
    }
}
