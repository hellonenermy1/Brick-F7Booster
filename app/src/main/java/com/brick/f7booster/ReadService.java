package com.brick.f7booster;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Process;
import android.os.SystemClock;
import f7.core.*;
import java.util.*;

/** Shizuku shell process. Only fixed read-only queries are reachable over Binder. */
public final class ReadService extends IReadService.Stub {
    private final int clientUid;
    private final Context context;
    private final Identity expected;
    private final long updatedAt;
    private final CallerGuard.Lease lease=new CallerGuard.Lease();
    private volatile ReadExecutor executor;
    public ReadService(Context context) throws PackageManager.NameNotFoundException {
        if(Process.myUid()!=2000)throw new SecurityException("Shell UID 2000 required");
        this.context=context;
        PackageInfo p=identity();
        clientUid=p.applicationInfo.uid;
        if(clientUid<10000||clientUid>19999||p.signingInfo==null||p.signingInfo.hasMultipleSigners()||p.signingInfo.getApkContentsSigners().length!=1)throw new SecurityException("Unsupported client identity");
        expected=AndroidIdentity.resolve(context,BuildConfig.APPLICATION_ID);updatedAt=p.lastUpdateTime;
    }
    private PackageInfo identity()throws PackageManager.NameNotFoundException {
        return context.getPackageManager().getPackageInfo(BuildConfig.APPLICATION_ID,PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
    }
    private void authenticate(){
        if(Binder.getCallingUid()!=clientUid||Process.myUid()!=2000)throw new SecurityException("Caller denied");
        try{
            PackageInfo p=identity();
            String[] names=context.getPackageManager().getPackagesForUid(clientUid);
            Identity installed=AndroidIdentity.resolve(context,BuildConfig.APPLICATION_ID);
            if(p.lastUpdateTime!=updatedAt||names==null||!CallerGuard.permits(new CallerGuard.Peer(Process.myUid(),Binder.getCallingUid(),p.applicationInfo.uid,Arrays.asList(names),installed),expected))throw new SecurityException("Identity changed");
        }catch(PackageManager.NameNotFoundException e){throw new SecurityException("Identity unavailable",e);}
    }
    @Override public synchronized String open(){
        authenticate();closeRead();return lease.open(SystemClock.elapsedRealtime());
    }
    private boolean current(String value){return lease.current(value,SystemClock.elapsedRealtime());}
    @Override public synchronized String snapshot(String value){
        authenticate();if(!lease.consume(value,SystemClock.elapsedRealtime()))throw new SecurityException("Expired or replayed diagnostics request");
        try(ReadExecutor lane=new ReadExecutor(SystemClock::elapsedRealtime,ReadExecutor.processes())){
            executor=lane;
            var snapshot=CapabilityDetector.collect(lane,new Budget(SystemClock.elapsedRealtime()));
            var results=snapshot.capabilities();
            if(!current(value))return "Diagnostics canceled";
            StringBuilder out=new StringBuilder("Shizuku read-only sources\n");
            for(var key:Capabilities.Key.values())if(results.containsKey(key))out.append(key).append(": ").append(results.get(key).status()).append('\n');
            snapshot.memory().ifPresent(m->out.append("Available memory: ").append(m.availableBytes()/1048576).append(" MiB / ").append(m.totalBytes()/1048576).append(" MiB (whole system, /proc/meminfo)\n"));
            for(var query:ReadExecutor.Query.values())if(snapshot.pressure().containsKey(query)){
                var psi=snapshot.pressure().get(query);
                out.append(query).append(" some avg10: ").append(psi.some().avg10()).append("% stalled time, 10 s window (whole system, Linux PSI)\n");
            }
            out.append("Observed at monotonic ").append(SystemClock.elapsedRealtime()).append(" ms; one snapshot, no continuous sampling\nCPU package attribution, GPU and actual FPS: UNVERIFIED\nMutations: DISABLED");
            return out.toString();
        }finally{executor=null;}
    }
    @Override public void cancel(String value){authenticate();if(lease.cancel(value,SystemClock.elapsedRealtime())){ReadExecutor lane=executor;if(lane!=null)lane.close();}}
    private void closeRead(){lease.invalidate();ReadExecutor lane=executor;if(lane!=null)lane.close();}
    @Override public void destroy(){
        int caller=Binder.getCallingUid();if(caller!=2000&&caller!=clientUid)throw new SecurityException("Caller denied");
        closeRead();System.exit(0);
    }
}
