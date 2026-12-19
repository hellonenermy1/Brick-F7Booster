package f7.core;
import java.util.*;
public final class Protection {
    public enum Risk { SYSTEM, UPDATED_SYSTEM, PERSISTENT, PRIVILEGED, VENDOR, ROLE, SHARED_UID, ISOLATED_UID, LAUNCHER, KEYBOARD, EMERGENCY, PHONE_SMS, ALARM_CALENDAR, ACCESSIBILITY, DEVICE_POLICY, CREDENTIAL, BANKING, AUTHENTICATOR, VPN_DNS_NETWORK, BLUETOOTH_WEARABLE, MEDIA, CALL, NAVIGATION, TRANSFER, SYNC_BACKUP, FOREGROUND_SERVICE, DEPENDENCY, VISIBLE, GAME, CHAT, PERSONAL_EXCEPTION }
    public enum Verdict { PROTECTED, UNKNOWN, NOT_APPROVED, PREVIEW_ONLY }
    public record Evidence(Identity identity,Set<Risk> risks,boolean complete,long observedAt) {
        public Evidence { Objects.requireNonNull(identity); risks=Set.copyOf(risks); if(observedAt<0) throw new IllegalArgumentException(); }
    }
    public record Approval(Identity identity, boolean initialCleanup,boolean ongoingRestriction) { public Approval { Objects.requireNonNull(identity); } }
    public static Verdict evaluate(Evidence e,Approval a,Set<Identity> exclusions,long now,long freshness) {
        Objects.requireNonNull(exclusions);
        if(e==null) return Verdict.UNKNOWN;
        if(!e.risks().isEmpty() || exclusions.stream().anyMatch(x->x.pkg().equals(e.identity().pkg()))) return Verdict.PROTECTED;
        if(!e.complete() || now<0 || freshness<0 || now<e.observedAt() || now-e.observedAt()>freshness) return Verdict.UNKNOWN;
        if(a==null || !e.identity().equals(a.identity()) || (!a.initialCleanup()&&!a.ongoingRestriction())) return Verdict.NOT_APPROVED;
        return Verdict.PREVIEW_ONLY;
    }
    private Protection(){}
}
