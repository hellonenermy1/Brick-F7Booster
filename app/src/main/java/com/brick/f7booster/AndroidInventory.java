package com.brick.f7booster;

import android.content.Context;
import android.content.pm.*;
import android.os.SystemClock;
import f7.core.Identity;
import java.security.*;
import java.util.*;

/** User-requested, primary-user inventory. No approval or eligibility is inferred. */
public final class AndroidInventory {
    public record Row(String pkg,int uid,Optional<Identity> identity,List<String> reasons){public Row{reasons=List.copyOf(reasons);}}
    public record Snapshot(List<Row> rows,int installedCount,boolean complete,long observedAt){public Snapshot{rows=List.copyOf(rows);}}
    public static Snapshot collect(Context context)throws PackageManager.NameNotFoundException,NoSuchAlgorithmException {
        if(android.os.Process.myUid()/100000!=0)throw new SecurityException("Primary user required");
        long start=SystemClock.elapsedRealtime();PackageManager pm=context.getPackageManager();
        var installed=pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
        var sorted=new ArrayList<>(installed);sorted.sort(Comparator.comparing(p->p.packageName));
        var rows=new ArrayList<Row>();
        for(var p:sorted){
            if(Thread.currentThread().isInterrupted()||SystemClock.elapsedRealtime()-start>=5000||rows.size()>=4096)break;
            var reasons=new ArrayList<String>();var app=p.applicationInfo;Optional<Identity> identity=Optional.empty();
            int uid=app==null?-1:app.uid;
            if(app==null)reasons.add("Application identity unavailable");
            else{
                if((app.flags&ApplicationInfo.FLAG_SYSTEM)!=0)reasons.add("System app: protected");
                if((app.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0)reasons.add("Updated system app: protected");
                if((app.flags&ApplicationInfo.FLAG_PERSISTENT)!=0)reasons.add("Persistent app: protected");
                if(app.category==ApplicationInfo.CATEGORY_GAME)reasons.add("Platform game category: protected");
                if(p.packageName.equals(BuildConfig.APPLICATION_ID))reasons.add("This coordinator: protected");
                String[] peers=pm.getPackagesForUid(uid);
                if(peers==null||peers.length!=1)reasons.add("Shared or unknown UID: protected");
                if(uid<10000||uid>19999)reasons.add("Unsupported UID: protected");
                else if(p.signingInfo==null||p.signingInfo.hasMultipleSigners()||p.signingInfo.getApkContentsSigners()==null||p.signingInfo.getApkContentsSigners().length!=1)reasons.add("Unknown or multiple signers: protected");
                else{
                    byte[] digest=MessageDigest.getInstance("SHA-256").digest(p.signingInfo.getApkContentsSigners()[0].toByteArray());
                    StringBuilder hex=new StringBuilder();for(byte value:digest)hex.append(String.format(Locale.ROOT,"%02x",value&255));
                    try{identity=Optional.of(new Identity(p.packageName,0,uid,p.firstInstallTime,hex.toString()));}
                    catch(IllegalArgumentException e){reasons.add("Identity format unsupported: protected");}
                }
            }
            // Static flags cannot establish all roles, media/call/transfer/dependencies or visibility.
            reasons.add("Live safety evidence incomplete: no intervention approved");
            rows.add(new Row(p.packageName,uid,identity,reasons));
        }
        return new Snapshot(rows,installed.size(),rows.size()==installed.size(),SystemClock.elapsedRealtime());
    }
    public static String page(Snapshot snapshot,int offset){
        if(offset<0||offset>snapshot.rows().size())throw new IllegalArgumentException();
        StringBuilder out=new StringBuilder("Installed package preview: ").append(snapshot.rows().size()).append(" / ").append(snapshot.installedCount()).append(" entries; complete=").append(snapshot.complete()).append("\nObserved at monotonic ").append(snapshot.observedAt()).append(" ms\nAll entries blocked from intervention; static flags are not proof of inactivity.\n\n");
        for(int i=offset;i<Math.min(offset+50,snapshot.rows().size());i++){
            var row=snapshot.rows().get(i);out.append(row.pkg()).append(" · UID ").append(row.uid()).append('\n');
            for(String reason:row.reasons())out.append("• ").append(reason).append('\n');
            out.append('\n');
        }
        return out.toString();
    }
    private AndroidInventory(){}
}
