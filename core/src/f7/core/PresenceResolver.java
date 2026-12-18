package f7.core;
import java.util.*;
/** Independent observations must agree; no UsageEvents inference alone. */
public final class PresenceResolver {
    public record Observation(Identity game,boolean exclusive,boolean unlocked,boolean unobscured,long at) {}
    public static Session.Presence combine(Identity game,Observation usage,Observation window,boolean binder,Session.Thermal thermal,long now){
        Objects.requireNonNull(thermal);
        boolean valid=fresh(usage,now)&&fresh(window,now)&&game!=null&&game.equals(usage.game())&&game.equals(window.game());
        boolean bothFresh=fresh(usage,now)&&fresh(window,now);
        boolean unlocked=bothFresh&&usage.unlocked()&&window.unlocked();
        boolean exclusive=valid&&usage.exclusive()&&window.exclusive()&&usage.unobscured()&&window.unobscured();
        long observed=bothFresh?Math.min(usage.at(),window.at()):-1;
        return new Session.Presence(game,observed,exclusive,bothFresh,unlocked,binder,valid,thermal);
    }
    private static boolean fresh(Observation o,long now){return o!=null&&o.at()>=0&&now>=o.at()&&now-o.at()<=5000;}
    private PresenceResolver(){}
}
