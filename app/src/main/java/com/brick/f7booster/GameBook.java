package com.brick.f7booster;

import android.content.*;
import android.content.pm.*;
import f7.core.*;
import java.util.*;
import java.io.IOException;
import org.json.*;

/** Private, replaceable display preferences. No privileges, approval records or journal access. */
final class GameBook {
    static final int CAP=96;
    private static final List<String> PREFIX_HINTS=List.of("Call of Duty","Arena Breakout","Roblox","War Thunder Mobile",
        "Monoposto","ZG Survival","OWRC","Assoluto Racing","bloxd","Business Empire","FC Mobile",
        "Brawl Stars","Chess","PUBG MOBILE","Spaceflight Simulator","Asphalt","8 Ball Pool",
        "Subway Surfers","GeoFS","Ellipse","Casino Slots","RFS","Designer City 4","Among Us");
    static final List<String> HINTS;
    static {
        var names=new ArrayList<>(PREFIX_HINTS);
        names.addAll(List.of("Mobile Legends: Bang Bang","Clash Royale","Pokémon GO"));
        HINTS=List.copyOf(names);
    }
    // Package IDs are discovery hints only. Validate installation and launcher independently.
    static final Set<String> PLAY_IDS=Set.of("com.mobile.legends","com.supercell.clashroyale",
        "com.nianticlabs.pokemongo");
    private static final Set<String> NATIVE=Set.of("com.miui.securitycenter","com.miui.powerkeeper","com.xiaomi.joyose",
            "com.miui.securityadd","com.miui.gamebooster","com.xiaomi.gameboosterglobal");
    static boolean nativeComponent(String pkg){
        return NATIVE.contains(pkg);
    }
    record Entry(Identity id,long version,long updated,String label,boolean suggested,boolean slow){
        String key(){return id.pkg()+"|"+id.user()+"|"+id.uid()+"|"+id.cert()+"|"+id.installed()+"|"+version+"|"+updated;}
        String line(){return label+"  ·  "+(slow?"Endurance":"Safe")+"\n"+id.pkg();}
    }
    private final Context context;
    private final SharedPreferences library,history;
    GameBook(Context ctx){
        context=ctx.getApplicationContext();
        library=context.getSharedPreferences("game-book-v1",Context.MODE_PRIVATE);
        history=context.getSharedPreferences("scan-history-v1",Context.MODE_PRIVATE);
    }
    static String clean(String label){
        String s=label.replaceAll("[\\p{C}\\p{Z}]+"," ").trim();
        return s.substring(0,Math.min(64,s.length()));
    }
    static boolean matches(String label){
        String s=clean(label).toLowerCase(Locale.ROOT);
        String normalized=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").replaceAll("[®™]","").replaceAll("[: -]+"," ").trim();
        if(normalized.equals("mobile legends")||normalized.equals("mobile legends bang bang")
                ||normalized.equals("clash royale")||normalized.equals("pokemon go"))return true;
        if(s.equals("subway surf")||s.equals("subway surfers")||s.equals("bloxd.io"))return true;
        return PREFIX_HINTS.stream().anyMatch(h->s.equals(h.toLowerCase(Locale.ROOT))||
            s.startsWith(h.toLowerCase(Locale.ROOT)+" ")||s.startsWith(h.toLowerCase(Locale.ROOT)+":")||s.startsWith(h.toLowerCase(Locale.ROOT)+",")||s.startsWith(h.toLowerCase(Locale.ROOT)+"®")||s.startsWith(h.toLowerCase(Locale.ROOT)+"™"));
    }
    record Scan(List<Entry> games,int added,int review,boolean partial){}
    static boolean launcher(ActivityInfo a,String self){
        return a!=null && a.applicationInfo!=null && a.exported && a.enabled && a.applicationInfo.enabled
            && a.packageName!=null && a.packageName.equals(a.applicationInfo.packageName)
            && !nativeComponent(a.packageName) && !a.packageName.equals(self) && a.applicationInfo.uid>=10000 && a.applicationInfo.uid<=19999
            && (a.applicationInfo.flags&ApplicationInfo.FLAG_SUSPENDED)==0;
    }
    Scan discover(SafetyRuntime owner)throws Exception{
        if(!AndroidIdentity.primaryReader(context))throw new SecurityException("Main space only");
        var budget=new Budget(android.os.SystemClock.elapsedRealtime());
        var pm=context.getPackageManager();
        var query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        var known=new TreeSet<>(packages());
        var candidates=new TreeSet<String>();
        boolean partial=false;
        for(var row:pm.queryIntentActivities(query,PackageManager.ResolveInfoFlags.of(0))){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(budget.remaining(android.os.SystemClock.elapsedRealtime())==0){partial=true;break;}
            var a=row.activityInfo;
            if(!launcher(a,context.getPackageName())||known.contains(a.packageName)
                    ||library.getBoolean("hidden:"+a.packageName,false))continue;
            try{
                if(PLAY_IDS.contains(a.packageName)||a.applicationInfo.category==ApplicationInfo.CATEGORY_GAME||
                    matches(a.applicationInfo.loadLabel(pm).toString())||matches(row.loadLabel(pm).toString()))
                    candidates.add(a.packageName);
            }catch(RuntimeException unavailable){partial=true;}
        }
        var list=new ArrayList<Entry>();
        int added=0,review=0;
        var all=new LinkedHashSet<>(known);
        all.addAll(candidates);
        for(String pkg:all){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(budget.remaining(android.os.SystemClock.elapsedRealtime())==0){partial=true;break;}
            try{
                if(known.contains(pkg)){
                    list.add(saved(pkg));
                }else{
                    var entry=inspect(AndroidIdentity.resolve(context,pkg));
                    var resolved=pm.resolveActivity(new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg),PackageManager.ResolveInfoFlags.of(0));
                    if(resolved==null||!PlayCheck.valid(resolved.activityInfo,entry))
                        throw new SecurityException("Launcher changed");
                    confirm(entry,false,owner);
                    list.add(saved(pkg));added++;
                }
            }catch(InterruptedException cancelled){throw cancelled;}
            catch(Exception unavailable){review++;}
        }
        list.sort(Comparator.comparing(Entry::label,String.CASE_INSENSITIVE_ORDER));
        return new Scan(List.copyOf(list),added,review,partial);
    }
    Entry inspect(Identity id)throws Exception{
        CleanupReview.requireSame(context,id);
        PackageManager pm=context.getPackageManager();
        var p=pm.getPackageInfo(id.pkg(),PackageManager.PackageInfoFlags.of(0));
        if(nativeComponent(id.pkg())||p.applicationInfo==null||pm.getLaunchIntentForPackage(id.pkg())==null
                ||id.pkg().equals(context.getPackageName())||!AndroidIdentity.primaryReader(context))
            throw new SecurityException("Not launchable on primary profile");
        var app=p.applicationInfo;
        String label=clean(app.loadLabel(pm).toString());
        if(label.isBlank())label=id.pkg();
        var candidate=new Entry(id,p.getLongVersionCode(),p.lastUpdateTime,label,
            PLAY_IDS.contains(id.pkg())||app.category==ApplicationInfo.CATEGORY_GAME||matches(label),false);
        CleanupReview.requireSame(context,id);
        return candidate;
    }
    Entry saved(String pkg)throws Exception{
        var current=inspect(AndroidIdentity.resolve(context,pkg));
        String key=library.getString("id:"+pkg,"");
        if(!current.key().equals(key))throw new SecurityException("Changed installation. Confirm again.");
        return new Entry(current.id(),current.version(),current.updated(),current.label(),current.suggested(),
            library.getBoolean("slow:"+pkg,false));
    }
    List<String> packages(){
        return library.getAll().keySet().stream().filter(k->k.startsWith("id:")).map(k->k.substring(3))
            .sorted().collect(java.util.stream.Collectors.toList());
    }
    void confirm(Entry snapshot,boolean slow,SafetyRuntime runtime)throws Exception{
        var current=inspect(snapshot.id());
        if(!current.key().equals(snapshot.key()))throw new SecurityException("Changed version");
        String pkg=current.id().pkg();
        if(!library.contains("id:"+pkg)&&packages().size()>=128)throw new IOException("Library full");
        runtime.protect(current.id());
        if(!library.edit().remove("hidden:"+pkg).putString("id:"+pkg,current.key()).putBoolean("slow:"+pkg,slow).commit())
            throw new IOException("Library save failed");
    }
    void forget(String pkg)throws IOException{
        if(!library.edit().putBoolean("hidden:"+pkg,true).remove("id:"+pkg).remove("slow:"+pkg).commit())throw new IOException();
    }
    private JSONArray rows()throws JSONException{
        String raw=history.getString("rows","[]");
        if(raw.length()>262144)throw new JSONException("History bound");
        JSONArray array=new JSONArray(raw);
        if(array.length()>CAP)throw new JSONException("History capacity");
        return array;
    }
    void clear()throws IOException{
        if(!history.edit().clear().commit())throw new IOException("History deletion failed");
    }
    void record(Entry entry,AdaptiveScan.Input input,AdaptiveScan.Plan plan)throws Exception{
        if(entry!=null&&!saved(entry.id().pkg()).equals(entry))throw new SecurityException("Game changed");
        if(input.memory()==null||plan.reason()==AdaptiveScan.Reason.EXPIRED)return;
        var data=rows();
        if(data.length()==CAP)data.remove(0);
        JSONObject item=new JSONObject().put("key",entry==null?"local":entry.key())
            .put("profile",entry!=null&&entry.slow()?"Endurance":"Safe")
            .put("at",System.currentTimeMillis()).put("uptimeMs",input.end())
            .put("thermal",input.thermal().name()).put("availableMiB",input.memory().availableBytes()/1048576)
            .put("scanMs",input.end()-input.start()).put("state",plan.reason().name())
            .put("cpuPressure",plan.cpu().name()).put("memoryPressure",plan.ram().name())
            .put("workerNs",input.workerNanos()<0?JSONObject.NULL:input.workerNanos())
            .put("pssKiB",input.pssKiB()<=0?JSONObject.NULL:input.pssKiB());
        data.put(item);
        if(!history.edit().putString("rows",data.toString()).commit())throw new IOException("History save failed");
    }
    String export()throws JSONException{
        var data=rows();
        for(int i=0;i<data.length();i++){
            var item=data.getJSONObject(i);
            item.remove("key");
            item.remove("uptimeMs");
        }
        return new JSONObject().put("schema",1).put("scope","foreground diagnostics only")
            .put("interventions",0).put("samples",data).toString(2);
    }
    String trends(Entry entry)throws Exception{
        if(entry!=null&&!saved(entry.id().pkg()).equals(entry))throw new SecurityException("Reconfirm game");
        var data=rows();
        String key=entry==null?"local":entry.key();
        String profile=entry!=null&&entry.slow()?"Endurance":"Safe";
        StringBuilder out=new StringBuilder("Visible diagnostics  ·  "+profile+"\n")
            .append(entry==null?"No game selected":entry.label()+"  ·  v"+entry.version())
            .append("\nGame performance and intervention benefit are unmeasured.\n");
        String heat=null;
        int count=0;
        long sum=0,ram=0;
        for(int i=data.length()-1;i>=0&&count<12;i--){
            var item=data.getJSONObject(i);
            if(!key.equals(item.getString("key"))||!profile.equals(item.getString("profile")))continue;
            if(heat==null)heat=item.getString("thermal");
            if(!heat.equals(item.getString("thermal")))continue;
            sum+=item.getLong("scanMs");ram+=item.getLong("availableMiB");count++;
        }
        if(count==0)out.append("\nNo matching samples. Enable local history and start monitoring.");
        else out.append(String.format(Locale.ROOT,"\nLast %d at %s • mean scan %.1f ms • mean free %.0f MiB",
            count,heat,(double)sum/count,(double)ram/count));
        out.append("\n\nRecent device scans  ·  ").append(data.length()).append(" / ").append(CAP)
            .append("\nNo cleanup or restriction requested, accepted or verified. No restore attempted.\n");
        for(int i=data.length()-1;i>=0;i--){
            var item=data.getJSONObject(i);
            out.append("\n").append(java.text.DateFormat.getDateTimeInstance().format(new Date(item.getLong("at"))))
                .append("  ·  ").append(item.getString("state")).append("\n")
                .append(item.getLong("scanMs")).append(" ms  ·  ").append(item.getLong("availableMiB"))
                .append(" MiB available  ·  ").append(item.getString("thermal")).append("\n");
        }
        return out.toString();
    }
}
