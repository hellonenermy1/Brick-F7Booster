package com.brick.f7booster;

import android.content.Context;
import android.os.SystemClock;
import android.system.Os;
import android.system.OsConstants;
import f7.core.Identity;
import f7.core.Pressure;
import java.util.*;
import org.json.*;

/** One foreground request, three shared rounds. The ranking never authorizes an action. */
record AppComparison(List<Row> rows,Pressure.State pressure) {
    static void check(List<Identity> ids){
        if(ids.isEmpty()||ids.size()>3)throw new IllegalArgumentException();
        var unique=new HashSet<Integer>();
        for(var id:ids)if(!unique.add(id.uid()))throw new SecurityException();
    }
    record Reading(String raw,long at,String system){
        Reading(String raw,long at){this(raw,at,null);}
        static Reading split(String value,long start,long end){
            if(start<0||end<start||value==null)return new Reading("",-1);
            long mid=start+(end-start)/2;
            String separator="\n__BRICK_SYSTEM__\n";
            int i=value.indexOf(separator);
            if(i<0||i!=value.lastIndexOf(separator))return new Reading("",mid);
            String sys=value.substring(i+separator.length());
            // Slow requests cannot localize the two sequential reads accurately enough.
            return new Reading(value.substring(0,i),mid,end-start<=150?sys:null);
        }
    }
    record Row(String pkg,AppProbe.Result summary,double early,double late,long rssKiB,
               long firstMs,long secondMs,AppProbe.State middle,ProbeQuality quality,boolean retried,boolean protectedSignal,
               CleanupAssessment.Pair system){
        boolean complete(){return early>=0&&late>=0&&summary.percent()>=0;}
        double score(){return complete()?summary.percent():-1;}
        boolean repeated(){return complete()&&early>0&&late>0;}
        CleanupAssessment.Pattern pattern(){return system.pattern(early,late);}
        boolean allCachedHints(){
            return summary.first()==AppProbe.State.CACHED_HINT&&middle==AppProbe.State.CACHED_HINT
                &&summary.last()==AppProbe.State.CACHED_HINT;
        }
        String disposition(){
            if(decision().equals("PROTECTED"))return "Keep open · protection signal";
            if(!complete())return "No action · incomplete app data";
            if(!allCachedHints())return "No action · cached hints missing or mixed";
            if(pattern()!=CleanupAssessment.Pattern.TWO_OVERLAPS)return "No action · repeated contention unconfirmed";
            return "Keep open · cached hints cannot prove safety";
        }
        String decision(){
            if(summary.focus()||protectedSignal||
                active(summary.first())||active(middle)||active(summary.last()))return "PROTECTED";
            return "INSUFFICIENT_EVIDENCE";
        }
        JSONObject json()throws JSONException{
            var item=summary.json().put("middle",middle.name()).put("decision",decision());
            item.put("quality",quality.name()).put("retried",retried);
            if(!complete()&&(early>=0||late>=0)){
                boolean first=early>=0;
                item.put("partialPercent",first?early:late).put("partialMs",first?firstMs:secondMs);
            }
            if(rssKiB>0)item.put("rssKiB",rssKiB);
            if(complete())item.put("earlyPercent",early).put("latePercent",late)
                .put("firstMs",firstMs).put("secondMs",secondMs).put("ticksInBoth",repeated());
            item.put("cpuPattern",pattern().name());
            if(system.known())item.put("systemFirstPercent",system.first()).put("systemSecondPercent",system.second());
            return item;
        }
        String describe(){
            String cpu=complete()?String.format(Locale.ROOT,"%.2f%% of one core · %.2f%% → %.2f%%",score(),early,late)
                :"Unranked · "+quality.text;
            if(!complete()&&(early>=0||late>=0))
                cpu+=String.format(Locale.ROOT,"\nOne usable interval · %.2f%% of one core",Math.max(early,late));
            if(quality==ProbeQuality.NO_TICKS)cpu+="\n"+quality.text;
            if(retried)cpu+="\nOne extra reading taken";
            String ram=rssKiB>0?String.format(Locale.ROOT,"%.1f MiB RSS",rssKiB/1024.0):"RSS unknown";
            return pkg+"\n"+disposition()+"\n"+pattern().text+"\n"+system.describe()+"\n"+cpu+"\n"+ram+" · "+(decision().equals("PROTECTED")?"Protected":"Safety unverified")
                +"\n"+summary.first()+" → "+middle+" → "+summary.last()
                +(repeated()?"\nCPU ticks in both intervals":"")+"\n";
        }
    }
    static boolean active(AppProbe.State state){return state==AppProbe.State.TOP||state==AppProbe.State.ACTIVE_SERVICE;}
    static long rss(String raw,long page){
        if(page<1024||page>65536||Long.bitCount(page)!=1)return -1;
        var values=AppProbe.parse(raw);
        if(values.isEmpty())return -1;
        long total=0;
        for(var value:values.values()){
            if(value.pages()<=0||value.pages()>100000000)return -1;
            total+=value.pages()*(page/1024);
        }
        return total;
    }
    static Row measure(String pkg,Reading a,Reading b,Reading c,long hz,int cores,long page,
                       boolean focus,String review){
        return measure(pkg,a,b,c,hz,cores,page,focus,review,false,false);
    }
    static Row measure(String pkg,Reading a,Reading b,Reading c,long hz,int cores,long page,
                       boolean focus,String review,boolean retried,boolean protectedSignal){
        long x=b.at-a.at,y=c.at-b.at;
        double first=AppProbe.cpu(a.raw,b.raw,x,hz,cores);
        double second=AppProbe.cpu(b.raw,c.raw,y,hz,cores);
        double average=first>=0&&second>=0?(first*x+second*y)/(x+y):-1;
        var result=new AppProbe.Result(label(a),label(c),average,x+y,AppProbe.parse(c.raw).size(),focus,review);
        var quality=second<0?ProbeQuality.interval(b,c,second):first<0?ProbeQuality.interval(a,b,first):
            average==0?ProbeQuality.NO_TICKS:ProbeQuality.ACTIVITY;
        return new Row(pkg,result,first,second,rss(c.raw,page),x,y,label(b),quality,retried,protectedSignal,CleanupAssessment.paired(a,b,c));
    }
    static AppProbe.State label(Reading r){return AppProbe.state(r.raw.split("\\n",2)[0]);}
    static Row unavailable(Identity id,ProbeQuality reason){
        var unknown=AppProbe.State.UNKNOWN;
        var result=new AppProbe.Result(unknown,unknown,-1,0,0,false,"Protected · "+id.pkg()+" · "+reason.text);
        return new Row(id.pkg(),result,-1,-1,-1,0,0,unknown,reason,false,true,CleanupAssessment.UNKNOWN);
    }
    static Row finish(Context context,Identity id,Reading[] samples,boolean focus,DeviceGuard.Reading before)throws Exception{
        AppProbe.validate(context,id);
        long start=SystemClock.elapsedRealtime();
        var snapshot=((App)context.getApplicationContext()).runtime().safety(id);
        before.apply(snapshot);
        for(var sample:samples){
            if(sample==null)continue;
            var state=label(sample);
            if(AppProbe.sensitiveState(sample.raw().split("\n",2)[0]))
                snapshot.record(f7.core.Protection.Risk.DEPENDENCY,f7.core.SafetySnapshot.State.PROTECTED,
                    "Important, transitional or system UID state",start);
            if(state==AppProbe.State.ACTIVE_SERVICE)
                snapshot.record(f7.core.Protection.Risk.FOREGROUND_SERVICE,f7.core.SafetySnapshot.State.PROTECTED,"Service hint",start);
            if(focus||state==AppProbe.State.TOP)
                snapshot.record(f7.core.Protection.Risk.VISIBLE,f7.core.SafetySnapshot.State.PROTECTED,"Focus or top state",start);
        }
        AppProbe.validate(context,id);
        int offset=samples.length>3&&samples[3]!=null?1:0;
        return measure(id.pkg(),samples[offset],samples[offset+1],samples[offset+2],Os.sysconf(OsConstants._SC_CLK_TCK),
            Runtime.getRuntime().availableProcessors(),Os.sysconf(OsConstants._SC_PAGESIZE),focus,
            CleanupReview.describe(id,snapshot,start,SystemClock.elapsedRealtime()),offset==1,
            snapshot.signals(SystemClock.elapsedRealtime()).values().stream()
                .anyMatch(s->s.state()==f7.core.SafetySnapshot.State.PROTECTED));
    }
    AppComparison {
        if(rows.isEmpty()||rows.size()>3)throw new IllegalArgumentException();
        var sorted=new ArrayList<>(rows);
        sorted.sort(Comparator.comparingDouble(Row::score).reversed());
        rows=List.copyOf(sorted);
    }
    JSONObject json()throws JSONException{
        var list=new JSONArray();
        for(var row:rows)list.put(row.json());
        return new JSONObject().put("ranked",list).put("systemCpuPressure",pressure.name()).put("closeCount",0);
    }
    String describe(){
        var out=new StringBuilder("Cleanup preview · 0 apps would close\nSeparate system pressure sample · ").append(pressure)
            .append("\nThresholds per interval · app 8% of one core, system 75% across cores. RSS cannot predict freed RAM.\n");
        if(pressure==Pressure.State.ELEVATED)out.append("Repeat later to confirm sustained pressure.\n");
        long repeated=rows.stream().filter(row->row.pattern()==CleanupAssessment.Pattern.TWO_OVERLAPS).count();
        out.append("Both thresholds reached twice · ").append(repeated).append(" of ").append(rows.size())
            .append("\nNo approval or exclusive game window verified. CPU ranking only.\n");
        int rank=1;
        for(var row:rows)out.append("\n").append(row.complete()?rank+++". ":"— ").append(row.describe());
        out.append("\nProtection details\n");
        for(var row:rows)out.append("\n").append(row.summary.review()).append("\n");
        return out.toString();
    }
}
