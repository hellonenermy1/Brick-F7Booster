package com.brick.f7booster;

import android.content.Context;
import android.os.SystemClock;
import f7.core.Identity;
import f7.core.Protection;
import f7.core.SafetySnapshot;
import java.util.Locale;
import java.util.StringJoiner;

/** One requested local observation. No stored selection, approval or command. */
final class CleanupReview {
    static String inspect(Context context,SafetyRuntime owner,Identity target,Identity game) throws Exception {
        long start=SystemClock.elapsedRealtime();
        if(!AndroidIdentity.primaryReader(context))return "Blocked · unresolved profile";
        requireSame(context,target);
        var guard=DeviceGuard.check(context);
        var snapshot=owner.safety(target);
        guard.apply(snapshot);
        if(game!=null && (game.pkg().equals(target.pkg()) || game.uid()==target.uid()))
            snapshot.record(Protection.Risk.GAME,SafetySnapshot.State.PROTECTED,"Selected game or same UID",start);
        requireSame(context,target);
        return describe(target,snapshot,start,SystemClock.elapsedRealtime())+"\n\n"+guard.describe();
    }
    static void requireSame(Context context,Identity pinned) throws Exception {
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        if(!pinned.equals(AndroidIdentity.resolve(context,pinned.pkg())))
            throw new SecurityException("Installation changed. Refresh the list.");
    }
    static String describe(Identity target,SafetySnapshot snapshot,long start,long now) {
        if(start<0 || now<start || now-start>=5000)return "Blocked · expired snapshot. Check again.";
        var evidence=snapshot.evidence(now,1000);
        if(!target.equals(evidence.identity()))return "Blocked · installation changed";
        var signals=snapshot.signals(now);
        var reasons=new StringBuilder();
        var missing=new StringJoiner(", ");
        int unknown=0;
        for(var risk:Protection.Risk.values()){
            var signal=signals.get(risk);
            String label=risk.name().toLowerCase(Locale.ROOT).replace('_',' ');
            if(signal.state()==SafetySnapshot.State.PROTECTED)
                reasons.append("• ").append(label).append(" — ").append(signal.source()).append('\n');
            else if(signal.state()==SafetySnapshot.State.UNKNOWN || signal.at()>now || now-signal.at()>1000){
                missing.add(label);
                unknown++;
            }
        }
        String headline=reasons.length()>0?"Protected":unknown>0?"Blocked · incomplete evidence":"Blocked · no approval";
        return headline+"\n"+target.pkg()+" · UID "+target.uid()+"\n"
            +"Signer SHA-256 prefix "+target.cert().substring(0,16)+"\n"
            +"Snapshot at "+now+" ms since boot · "+(now-start)+" ms to collect\n\n"
            +reasons+(unknown==0?"":"\nUnverified or stale ("+unknown+")\n"+missing+"\n")
            +"\nNo cleanup approval saved. Exclusive foreground, cached state and two pressure samples are required. This build cannot close apps.";
    }
    private CleanupReview(){}
}
