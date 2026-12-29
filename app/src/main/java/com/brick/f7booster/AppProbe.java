package com.brick.f7booster;

import android.content.Context;

import f7.core.*;
import java.util.*;
import org.json.*;

/** Explicit single-UID observation. No selection or process identifiers in exports. */
final class AppProbe {
    private AppProbe(){}
    enum State { TOP, ACTIVE_SERVICE, BACKGROUND, CACHED_HINT, ABSENT, UNKNOWN }
    static State state(String value){
        if(!value.matches("[0-9]{1,2} \\([A-Z_]{2,32}\\)"))return State.UNKNOWN;
        return switch(value.substring(value.indexOf('(')+1,value.length()-1)){
            case "TOP" -> State.TOP;
            case "BOUND_TOP", "FOREGROUND_SERVICE", "BOUND_FOREGROUND_SERVICE" -> State.ACTIVE_SERVICE;
            case "SERVICE", "RECEIVER", "HEAVY_WEIGHT", "HOME", "LAST_ACTIVITY" -> State.BACKGROUND;
            case "CACHED_ACTIVITY", "CACHED_ACTIVITY_CLIENT", "CACHED_RECENT", "CACHED_EMPTY" -> State.CACHED_HINT;
            case "NONEXISTENT" -> State.ABSENT;
            default -> State.UNKNOWN;
        };
    }
    static boolean sensitiveState(String line){
        return line.matches("[0-9]{1,2} \\((IMPORTANT_FOREGROUND|TRANSIENT_BACKGROUND|TOP_SLEEPING|BACKUP|PERSISTENT|PERSISTENT_UI|RECEIVER|HEAVY_WEIGHT|HOME)\\)");
    }
    static void validate(Context c,Identity id)throws Exception{
        CleanupReview.requireSame(c,id);
        String[] peers=c.getPackageManager().getPackagesForUid(id.uid());
        if(!AndroidIdentity.primaryReader(c)||peers==null||peers.length!=1||!id.pkg().equals(peers[0]))
            throw new SecurityException();
    }
    // Only a validated decimal UID crosses the command boundary. Drop comm before output.
    static String command(int uid){
        if(uid<10000||uid>19999)throw new SecurityException();
        return "set -f; u="+uid+"; cmd activity get-uid-state $u; "
            +"pids=$(ps -u $u -o PID 2>/dev/null) || echo UNREADABLE; n=0; for p in $pids; do "
            +"case $p in PID) continue;; *[!0-9]*) echo INVALID; break;; esac; "
            +"n=$((n+1)); if [ $n -gt 12 ]; then echo LIMIT; break; fi; "
            +"d=/proc/$p; a=$(stat -c %u $d 2>/dev/null); "
            +"if [ \"$a\" != \"$u\" ] || ! IFS= read -r row < $d/stat; then echo UNREADABLE; break; fi; "
            +"set -- ${row##*) }; b=$(stat -c %u $d 2>/dev/null); "
            +"if [ \"$b\" != \"$u\" ] || [ $# -lt 20 ]; then echo CHANGED; break; fi; "
            +"echo $p ${20} ${12} ${13} ${22}; done; echo COUNT $n";
    }
    record Counters(long start,long user,long kernel,long pages){}
    static Map<Integer,Counters> parse(String raw){
        var result=new HashMap<Integer,Counters>();
        if(raw==null||raw.length()>2048)return Map.of();
        String[] rows=raw.split("\\n",-1);
        if(state(rows[0])==State.ABSENT||rows.length<3||rows.length>14||!rows[rows.length-1].equals("COUNT "+(rows.length-2)))return Map.of();
        try{
            for(int i=1;i<rows.length-1;i++){
                if(!rows[i].matches("[1-9][0-9]{0,6} [1-9][0-9]{0,17} [0-9]{1,18} [0-9]{1,18}(?: [0-9]{1,10})?"))return Map.of();
                var x=rows[i].split(" ");
                if(result.put(Integer.valueOf(x[0]),new Counters(Long.parseLong(x[1]),Long.parseLong(x[2]),Long.parseLong(x[3]),x.length==5?Long.parseLong(x[4]):-1))!=null)return Map.of();
            }
        }catch(NumberFormatException invalid){return Map.of();}
        return result;
    }
    static double cpu(String a,String b,long ms,long hz,int cores){
        if(ms<400||ms>2500||hz<=0||hz>100000||cores<1||cores>256)return -1;
        var before=parse(a);var after=parse(b);
        if(before.isEmpty()||!before.keySet().equals(after.keySet()))return -1;
        double ticks=0;
        for(int pid:before.keySet()){
            var x=before.get(pid);var y=after.get(pid);
            if(x.start!=y.start||y.user<x.user||y.kernel<x.kernel)return -1;
            ticks+=(y.user-x.user)+(y.kernel-x.kernel);
        }
        double pct=ticks*100000.0/hz/ms;
        return pct>100.0*cores?-1:pct;
    }
    record Result(State first,State last,double percent,long ms,int count,boolean focus,String review){
        JSONObject json()throws JSONException{
            var out=new JSONObject().put("first",first.name()).put("last",last.name())
                .put("focusObserved",focus).put("wouldClose",false);
            out.put("cpuStatus",percent>=0?"OBSERVED":"UNKNOWN");
            if(percent>=0)out.put("oneCorePercent",percent).put("windowMs",ms).put("stableProcesses",count);
            return out;
        }
        String describe(){
            String metric=percent<0?"CPU unavailable · no stable readable process set":
                String.format(Locale.ROOT,"%.2f%% of one core · %d ms · %d observed processes",percent,ms,count);
            return "Cleanup preview · keep open\n"+metric+"\nUID state · "+first+" → "+last
                +"\n"+(focus?"Focus observed · protected":"Exclusive foreground unverified")
                +"\nCached hints alone never qualify. No apps will close.\n\n"+review;
        }
    }
}
