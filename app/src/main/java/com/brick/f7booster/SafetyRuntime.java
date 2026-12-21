package com.brick.f7booster;

import android.content.*;
import android.os.*;
import f7.core.*;
import java.io.*;
import java.util.*;

/** Application-owned serialized read-only coordinator. UI cannot supply original modes,
 * caller evidence, safety results or tokens. No persistent mutation backend is connected.
 */
public final class SafetyRuntime {
    public record Preview(Identity game,long at){}
    private final Context context;
    private final Journal.Store store;
    private final Coordinator coordinator;
    private final TransactionAuthority authority;
    private final ForegroundTracker foreground=new ForegroundTracker();
    private final SharedPreferences checkpoints;
    private final Capabilities capabilities=new Capabilities(UUID.randomUUID().toString());
    private final Handler expiry=new Handler(Looper.getMainLooper());
    private String epoch=UUID.randomUUID().toString();
    private Session.Token token;
    private Identity game;
    private long started;
    private boolean interrupted,visible;
    private Runnable observer;
    public synchronized void observer(Runnable callback){observer=callback;}
    private void changed(){Runnable callback=observer;if(callback!=null)expiry.post(callback);}
    private Set<Identity> permanent;
    private final Runnable deadline=this::deadlineTick;
    private synchronized void deadlineTick(){if(token==null)return;coordinator.tick(SystemClock.elapsedRealtime());if(coordinator.state()==Session.State.IDLE)clearSession();else expiry.postDelayed(deadline,85000);changed();}
    public SafetyRuntime(Context context)throws IOException {
        this.context=context.getApplicationContext();
        File directory=new File(context.getNoBackupFilesDir(),"phase-a-journal");boolean fresh=directory.mkdir();
        store=new Journal.Store(directory.toPath());if(fresh)store.initialize();
        coordinator=new Coordinator(store);authority=TransactionAuthority.readOnly(store);
        checkpoints=context.getSharedPreferences("phase-a-checkpoints",Context.MODE_PRIVATE);
        interrupted=checkpoints.getBoolean("active-read-only",false);
        permanent=loadPermanent();coordinator.recovery();refreshCapabilities();
    }
    private Set<Identity> loadPermanent()throws IOException {
        var result=new HashSet<Identity>();Set<String> stored=checkpoints.getStringSet("protected-identities",Set.of());
        if(stored.size()>512)throw new IOException("Protected identity capacity");
        for(String row:stored)try{
            String[] p=row.split("\\|",-1);if(p.length!=5)throw new IllegalArgumentException();
            result.add(new Identity(p[0],Integer.parseInt(p[1]),Integer.parseInt(p[2]),Long.parseLong(p[3]),p[4]));
        }catch(IllegalArgumentException bad){throw new IOException("Invalid protected identity; review required",bad);}
        return Set.copyOf(result);
    }
    public synchronized void protect(String pkg)throws Exception {
        protect(AndroidIdentity.resolve(context,pkg));
    }
    synchronized void protect(Identity identity)throws Exception {
        CleanupReview.requireSame(context,identity);
        var updated=new HashSet<>(permanent);updated.add(identity);
        if(updated.size()>512)throw new IOException("Protected identity capacity");
        var encoded=new HashSet<String>();for(var id:updated)encoded.add(id.pkg()+"|"+id.user()+"|"+id.uid()+"|"+id.installed()+"|"+id.cert());
        if(!checkpoints.edit().putStringSet("protected-identities",encoded).commit())throw new IOException("Protection persistence failed");
        permanent=Set.copyOf(updated);invalidate("Protected identity changed");
    }
    public synchronized Set<Identity> permanent(){return permanent;}
    public synchronized Preview preview(String pkg)throws Exception {
        Identity selected=AndroidIdentity.resolve(context,pkg);
        if(!AndroidIdentity.primaryProfile(context)||pkg.equals(BuildConfig.APPLICATION_ID)||context.getPackageManager().getLaunchIntentForPackage(pkg)==null)throw new SecurityException("Select a verified launchable game");
        return new Preview(selected,SystemClock.elapsedRealtime());
    }
    public synchronized void beginReadOnly(Preview preview)throws Exception {
        long now=SystemClock.elapsedRealtime();
        if(!AndroidIdentity.primaryProfile(context)||!visible||interrupted||preview==null||now<preview.at()||now-preview.at()>30000||!preview.game().equals(AndroidIdentity.resolve(context,preview.game().pkg())))throw new SecurityException("Stale game preview or pending recovery");
        if(coordinator.recovery().status()!=RecoveryStartup.Status.EMPTY)throw new IOException("Recovery blocks session");
        if(coordinator.state()!=Session.State.IDLE)throw new IllegalStateException("End the active session first");
        protect(preview.game());
        Session.Token next=coordinator.begin(now).orElseThrow(()->new IllegalStateException("Session already active"));
        if(!coordinator.arm(next,preview.game(),List.of(),permanent,now)){coordinator.disconnect(now);throw new IOException("Session preflight rejected");}
        if(!checkpoints.edit().putBoolean("active-read-only",true).commit()){coordinator.disconnect(now);throw new IOException("Cannot persist interrupted-session marker");}
        token=next;game=preview.game();started=now;foreground.invalidate();observe();
        expiry.removeCallbacks(deadline);expiry.postDelayed(deadline,5001);changed();
    }
    public synchronized void observe(){
        if(token==null)return;
        boolean connected=false; // A closed one-shot inspection never grants live session authority.
        Session.Thermal thermal=Session.Thermal.UNKNOWN;
        try{int status=context.getSystemService(PowerManager.class).getCurrentThermalStatus();thermal=status>=PowerManager.THERMAL_STATUS_SEVERE?Session.Thermal.SEVERE:status>=PowerManager.THERMAL_STATUS_MODERATE?Session.Thermal.MODERATE:Session.Thermal.NORMAL;}catch(RuntimeException unavailable){/* unknown */}
        if(!connected){end("Permission/binder unavailable");return;}
        coordinator.observe(token,foreground.observe(context,game,true,thermal),SystemClock.elapsedRealtime());
        if(coordinator.state()==Session.State.IDLE)clearSession();changed();
    }
    public synchronized void visible(boolean value){visible=value;if(!value)end("Activity not visible");}
    public synchronized void end(String reason){boolean active=token!=null;coordinator.disconnect(SystemClock.elapsedRealtime());expiry.removeCallbacks(deadline);if(active)clearSession();changed();}
    private void clearSession(){token=null;game=null;expiry.removeCallbacks(deadline);if(!checkpoints.edit().putBoolean("active-read-only",false).commit())interrupted=true;}
    public synchronized void invalidate(String reason){end(reason);foreground.invalidate();epoch=UUID.randomUUID().toString();capabilities.invalidate(epoch);}
    public synchronized void acknowledgeInterrupted()throws IOException {
        if(coordinator.recovery().status()!=RecoveryStartup.Status.EMPTY)throw new IOException("Journal unresolved; cannot acknowledge");
        if(!checkpoints.edit().putBoolean("active-read-only",false).commit())throw new IOException("Checkpoint persistence unavailable");
        interrupted=false;coordinator.acknowledgeResolved();changed();
    }
    public synchronized void refreshCapabilities(){epoch=UUID.randomUUID().toString();capabilities.invalidate(epoch);for(var item:CapabilityMatrix.collect(context).entrySet())capabilities.put(epoch,item.getKey(),item.getValue());}
    public synchronized String capabilityReport(ShellSnapshot shell){
        refreshCapabilities();
        var display=new java.util.EnumMap<Capabilities.Key,Capabilities.Observation>(capabilities.snapshot());
        if(ShellSnapshot.fresh(shell,android.os.SystemClock.elapsedRealtime())&&AndroidIdentity.primaryReader(context))
            shell.overlay(display);
        StringBuilder out=new StringBuilder();for(var key:Capabilities.Key.values()){var o=display.get(key);out.append(key).append(": ").append(o.status()).append(" · ").append(o.reason()).append(" · ").append(o.at()).append(" ms\n");}return out.toString();}
    public synchronized String status(){var recovery=coordinator.recovery();return "Session: "+coordinator.state()+" · journal: "+recovery.status()+" ("+recovery.records()+")\nInterrupted read-only session: "+interrupted+"\nTransaction write authority: "+(authority.writable()?"ERROR":"DISABLED")+(game==null?"":"\nSelected: "+game.pkg()+" · elapsed "+((SystemClock.elapsedRealtime()-started)/1000)+" s");}
    public synchronized String review()throws IOException {
        StringBuilder out=new StringBuilder(status()).append('\n');
        for(var item:RecoveryReview.inspect(store,id->{try{return new RecoveryReview.Observation(AndroidIdentity.resolve(context,id.pkg()),null,false,false,true);}catch(Exception unknown){return null;}}))out.append(item.identity().pkg()).append(" · ").append(item.phase()).append(" · original ").append(item.original()).append(" · ").append(item.decision()).append('\n');
        return out.append("No restore mode can be supplied by the UI. AppOps ownership and scope remain unverified. No setting is written.\nKeep the original app and its data until recovery is verified. Clearing data or uninstalling may erase the only recovery record. If another app changed the same setting, review it before restoring.\nLegacy app journals are outside this app's storage.").toString();
    }
    public synchronized SafetySnapshot safety(Identity identity)throws Exception{return LiveSafety.collect(context,identity,permanent);}
    synchronized RecoveryStartup.Result fieldRecovery(){return coordinator.recovery();}
    synchronized boolean fieldInterrupted(){return interrupted;}
    public synchronized Session.State state(){return coordinator.state();}
}
