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
    record Reading(String raw,long at){}
    record Row(String pkg,AppProbe.Result summary,double early,double late,long rssKiB,
               long firstMs,long secondMs,AppProbe.State middle){
        boolean complete(){return early>=0&&late>=0&&summary.percent()>=0;}
        double score(){return complete()?summary.percent():-1;}
        boolean repeated(){return complete()&&early>0&&late>0;}
        String decision(){
            if(summary.focus()||summary.review().startsWith("Protected")||
                active(summary.first())||active(middle)||active(summary.last()))return "PROTECTED";
            return "INSUFFICIENT_EVIDENCE";
        }
        JSONObject json()throws JSONException{
            var item=summary.json().put("middle",middle.name()).put("decision",decision());
            if(rssKiB>0)item.put("rssKiB",rssKiB);
            if(complete())item.put("earlyPercent",early).put("latePercent",late)
                .put("firstMs",firstMs).put("secondMs",secondMs).put("ticksInBoth",repeated());
            return item;
        }
        String describe(){
            String cpu=complete()?String.format(Locale.ROOT,"%.2f%% of one core · %.2f%% → %.2f%%",score(),early,late)
                :"CPU unknown · incomplete or changing process set";
            String ram=rssKiB>0?String.format(Locale.ROOT,"%.1f MiB RSS",rssKiB/1024.0):"RSS unknown";
            return pkg+"\n"+cpu+"\n"+ram+" · "+(decision().equals("PROTECTED")?"Protected":"Safety unverified")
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
        long x=b.at-a.at,y=c.at-b.at;
        double first=AppProbe.cpu(a.raw,b.raw,x,hz,cores);
        double second=AppProbe.cpu(b.raw,c.raw,y,hz,cores);
        double average=first>=0&&second>=0?(first*x+second*y)/(x+y):-1;
        var result=new AppProbe.Result(label(a),label(c),average,x+y,AppProbe.parse(c.raw).size(),focus,review);
        return new Row(pkg,result,first,second,rss(c.raw,page),x,y,label(b));
    }
    static AppProbe.State label(Reading r){return AppProbe.state(r.raw.split("\\n",2)[0]);}
    static Row finish(Context context,Identity id,Reading[] samples,boolean focus)throws Exception{
        AppProbe.validate(context,id);
        long start=SystemClock.elapsedRealtime();
        var snapshot=((App)context.getApplicationContext()).runtime().safety(id);
        for(var sample:samples){
            var state=label(sample);
            if(state==AppProbe.State.ACTIVE_SERVICE)
                snapshot.record(f7.core.Protection.Risk.FOREGROUND_SERVICE,f7.core.SafetySnapshot.State.PROTECTED,"Service hint",start);
            if(focus||state==AppProbe.State.TOP)
                snapshot.record(f7.core.Protection.Risk.VISIBLE,f7.core.SafetySnapshot.State.PROTECTED,"Focus or top state",start);
        }
        AppProbe.validate(context,id);
        return measure(id.pkg(),samples[0],samples[1],samples[2],Os.sysconf(OsConstants._SC_CLK_TCK),
            Runtime.getRuntime().availableProcessors(),Os.sysconf(OsConstants._SC_PAGESIZE),focus,
            CleanupReview.describe(id,snapshot,start,SystemClock.elapsedRealtime()));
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
        var out=new StringBuilder("Cleanup preview · 0 apps would close\nSystem CPU pressure · ").append(pressure)
            .append("\nRSS includes shared pages. It cannot predict freed RAM.\n");
        if(pressure==Pressure.State.ELEVATED)out.append("Repeat later to confirm sustained pressure.\n");
        int rank=1;
        for(var row:rows)out.append("\n").append(row.complete()?rank+++". ":"— ").append(row.describe());
        out.append("\nProtection details\n");
        for(var row:rows)out.append("\n").append(row.summary.review()).append("\n");
        return out.toString();
    }
}
