package f7.core;
import java.util.*;
/** Single serialized policy entry. No public Session object and no mutating backend. */
public final class Coordinator {
    private final Journal.Store store;
    private Session session=new Session();
    private final AuditRing audit=new AuditRing(256);
    private Session.Token token;
    public Coordinator(Journal.Store store){this.store=Objects.requireNonNull(store);}
    public synchronized Optional<Session.Token> begin(long now){
        if(RecoveryStartup.enforce(session,store).status()!=RecoveryStartup.Status.EMPTY)return Optional.empty();
        if(session.state()!=Session.State.IDLE)return Optional.empty();
        token=session.begin(now);audit.add(new AuditRing.Entry(now,AuditRing.Event.SESSION_STARTED));return Optional.of(token);
    }
    public synchronized boolean acknowledgeResolved(){if(RecoveryStartup.inspect(store).status()!=RecoveryStartup.Status.EMPTY||!(session.state()==Session.State.RECOVERY_PENDING||session.state()==Session.State.IDLE))return false;session=new Session();token=null;return true;}
    public synchronized RecoveryStartup.Result recovery(){return RecoveryStartup.enforce(session,store);}
    public synchronized boolean tick(long now){boolean result=token!=null&&session.tick(token,now);finishStopped();return result;}
    private void finishStopped(){if(session.state()==Session.State.RESTORING){session.finishReadOnly();token=null;}}
    public synchronized boolean arm(Session.Token t,Identity game,Collection<Protection.Approval> approvals,Set<Identity> protectedApps,long now){return session.arm(t,game,approvals,protectedApps,now);}
    public synchronized boolean observe(Session.Token t,Session.Presence p,long now){boolean result=session.observe(t,p,now);finishStopped();return result;}
    public synchronized Protection.Verdict preview(Session.Token t,Protection.Evidence e,long now){
        if(RecoveryStartup.enforce(session,store).status()!=RecoveryStartup.Status.EMPTY)return Protection.Verdict.UNKNOWN;
        return session.preview(t,e,now,5000);
    }
    public synchronized void disconnect(long now){
        if(token!=null)session.stop(token,now);
        if(session.state()==Session.State.RESTORING)session.finishReadOnly();
        token=null;RecoveryStartup.enforce(session,store);
    }
    public synchronized Session.State state(){return session.state();}
    public synchronized List<AuditRing.Entry> history(){return audit.snapshot();}
    public boolean permits(ReleaseGate.Operation operation){return ReleaseGate.permits(operation);}
}
