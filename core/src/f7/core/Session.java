package f7.core;
import java.util.*;
public final class Session {
    public enum State { IDLE, PREFLIGHT, ARMED, ACTIVE, PAUSED, RESTORING, RECOVERY_PENDING }
    public enum Thermal { NORMAL, MODERATE, SEVERE, UNKNOWN }
    public record Token(UUID nonce,long generation) {}
    public record Presence(Identity game,long observedAt,boolean exclusiveGame,boolean lockKnown,boolean unlocked,boolean binderAlive,boolean verified,Thermal thermal) { public Presence{Objects.requireNonNull(thermal);} }
    private State state=State.IDLE;
    private Token token;
    private long generation,start,last,absentSince=-1,lastPresenceAt=-1;
    private static final long PRESENCE_FRESHNESS_MS=5000;
    private boolean unresolved;
    private Identity game;
    private Map<Identity,Protection.Approval> approved=Map.of();
    private Set<Identity> exclusions=Set.of();
    public synchronized State state(){return state;}
    public synchronized Token begin(long now){
        if(state!=State.IDLE || unresolved || now<0) throw new IllegalStateException();
        generation=Math.incrementExact(generation); token=new Token(UUID.randomUUID(),generation); start=last=now; absentSince=lastPresenceAt=-1; state=State.PREFLIGHT; return token;
    }
    private boolean current(Token t,long now){return t!=null && t.equals(token) && now>=last && now>=0;}
    public synchronized boolean arm(Token t,Identity g,Collection<Protection.Approval> list,Set<Identity> excluded,long now){
        if(!current(t,now)||state!=State.PREFLIGHT||g==null||list==null||excluded==null||list.size()>128||excluded.size()>512||now-start>=7200000) return false;
        Map<Identity,Protection.Approval> map=new HashMap<>();
        Set<Identity> protect=new HashSet<>(excluded); if(protect.contains(null))return false; protect.add(g);
        Set<String> names=new HashSet<>();
        for(var a:list){if(a==null||!names.add(a.identity().pkg())||protect.stream().anyMatch(x->x.pkg().equals(a.identity().pkg()))) return false; map.put(a.identity(),a);}
        game=g; approved=Map.copyOf(map); exclusions=Set.copyOf(protect); last=now;state=State.ARMED;return true;
    }
    public synchronized boolean observe(Token t,Presence p,long now){
        if(!current(t,now)||p==null||!(state==State.ARMED||state==State.ACTIVE||state==State.PAUSED)) return false;
        last=now;
        if(!p.binderAlive()||p.thermal()==Thermal.SEVERE||now-start>=7200000){stopInternal();return true;}
        boolean fresh=game.equals(p.game())&&p.observedAt()>=0&&p.observedAt()<=now&&now-p.observedAt()<=PRESENCE_FRESHNESS_MS&&p.observedAt()>lastPresenceAt;
        if(fresh&&p.lockKnown()&&!p.unlocked()){stopInternal();return true;}
        if(fresh)lastPresenceAt=p.observedAt();
        boolean active=fresh&&p.verified()&&p.exclusiveGame()&&p.lockKnown()&&p.unlocked();
        if(!active){
            if(absentSince<0) absentSince=now;
            if(now-absentSince>=90000){stopInternal();return true;}
        } else absentSince=-1;
        state=active&&p.thermal()==Thermal.NORMAL?State.ACTIVE:State.PAUSED;
        return true;
    }
    public synchronized Protection.Verdict preview(Token t,Protection.Evidence e,long now,long freshness){
        if(!current(t,now)||state!=State.ACTIVE||e==null||lastPresenceAt<0||now-lastPresenceAt>PRESENCE_FRESHNESS_MS||now-start>=7200000) return Protection.Verdict.UNKNOWN;
        last=now;
        return Protection.evaluate(e,approved.get(e.identity()),exclusions,now,freshness);
    }
    /** Scheduler hook; no background timer is implemented by the JVM core. */
    public synchronized boolean tick(Token t,long now){
        if(!current(t,now)||!(state==State.ARMED||state==State.ACTIVE||state==State.PAUSED))return false;
        last=now;
        if(now-start>=7200000){stopInternal();return true;}
        if(lastPresenceAt<0||now-lastPresenceAt>PRESENCE_FRESHNESS_MS){
            if(absentSince<0)absentSince=lastPresenceAt<0?start:lastPresenceAt;
            if(now-absentSince>=90000){stopInternal();return true;}
            state=State.PAUSED;
        }
        return true;
    }
    public synchronized boolean stop(Token t,long now){if(!current(t,now)||state==State.IDLE||state==State.RECOVERY_PENDING||state==State.RESTORING)return false;last=now;stopInternal();return true;}
    private void stopInternal(){state=State.RESTORING;approved=Map.of();exclusions=Set.of();game=null;}
    public synchronized void finishReadOnly(){if(state!=State.RESTORING)throw new IllegalStateException();state=unresolved?State.RECOVERY_PENDING:State.IDLE;token=null;}
    public synchronized void recoveryRequired(){unresolved=true;state=State.RECOVERY_PENDING;approved=Map.of();exclusions=Set.of();game=null;token=null;}
}
