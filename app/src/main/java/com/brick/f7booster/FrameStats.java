package com.brick.f7booster;

import java.util.*;
import java.util.regex.Pattern;

/** One SurfaceFlinger history. Keep intervals separate across snapshots. */
final class FrameStats {
    private FrameStats(){}
    static String layer(String pkg,String lines){
        if(!pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+"))throw new IllegalArgumentException();
        var match=Pattern.compile("(^|[ (\\[])"+Pattern.quote(pkg)+"/");
        String found=null;
        boolean blast=lines.contains("(BLAST)");
        for(String s:lines.split("\n")){
            if((blast&&!s.contains("(BLAST)"))||!s.contains("SurfaceView")||!match.matcher(s).find()||s.contains("Background for")
                    ||s.contains("InputSink")||s.contains("Bounds for"))continue;
            if(!s.matches("[a-zA-Z0-9_./$# :()@+\\[\\]-]{1,384}"))throw new IllegalArgumentException("Unsupported layer name");
            if(found!=null)throw new IllegalArgumentException("Multiple game surfaces");
            found=s;
        }
        if(found==null)throw new IllegalArgumentException("No matching SurfaceView");
        return found;
    }
    record Window(long first,long last,long[] gaps){}
    static Window parse(String raw,long now,long earliest){
        String[] rows=raw.strip().split("\n");
        long period=Long.parseLong(rows[0]);
        if(period<2000000||period>100000000||rows.length>130)throw new IllegalArgumentException();
        long first=0,last=0;
        long[] gaps=new long[rows.length];
        int n=0;
        boolean pending=false;
        for(int i=1;i<rows.length;i++){
            String[] cells=rows[i].trim().split("\\s+");
            if(cells.length!=3)throw new IllegalArgumentException();
            Long.parseLong(cells[0]);Long.parseLong(cells[2]);
            long t=Long.parseLong(cells[1]);
            if(t==Long.MAX_VALUE){pending=true;continue;}
            if(t==0&&last==0)continue;
            if(pending||t<=last||t>now)throw new IllegalArgumentException();
            if(t<earliest)continue;
            if(last!=0&&t-last<1000000L)throw new IllegalArgumentException();
            if(last!=0)gaps[n++]=t-last;
            else first=t;
            last=t;
        }
        if(n<30||now-last>1000000000L||last-first>10000000000L)throw new IllegalArgumentException();
        return new Window(first,last,Arrays.copyOf(gaps,n));
    }
    record Stats(int count,double seconds,double fps,double low,double median,double p95,double p99,int hitches){
        String summary(){
            return String.format(Locale.ROOT,"%.1f FPS  ·  %s\nMedian %.1f ms  ·  p95 %.1f  ·  p99 %.1f\n%d gaps over 33.3 ms  ·  %d intervals in %.2f s",
                fps,count>=100?String.format(Locale.ROOT,"1%% low %.1f FPS",low):"1% low needs 100 intervals",
                median,p95,p99,hitches,count,seconds);
        }
    }
    static Stats stats(List<Window> windows){
        long prior=0;
        if(windows.isEmpty()||windows.size()>3)throw new IllegalArgumentException();
        for(var w:windows){
            if(w.first<=prior)throw new IllegalArgumentException();
            prior=w.last;
        }
        long[] ns=windows.stream().flatMapToLong(w->Arrays.stream(w.gaps)).sorted().toArray();
        int n=ns.length,k=(n+99)/100;
        double seconds=Arrays.stream(ns).sum()/1e9;
        return new Stats(n,seconds,n/seconds,n<100?Double.NaN:k*1e9/Arrays.stream(ns,n-k,n).sum(),
            (ns[(n-1)/2]+ns[n/2])/2e6,ns[(95*n-1)/100]/1e6,ns[(99*n-1)/100]/1e6,
            (int)Arrays.stream(ns).filter(t->t>33333333).count());
    }
    static String busy(String raw){
        if(raw==null||!raw.trim().matches("[0-9]{1,15}\\s+[0-9]{1,15}"))return "GPU busy unavailable";
        String[] pair=raw.trim().split("\\s+");
        long used=Long.parseLong(pair[0]),total=Long.parseLong(pair[1]);
        return total==0||used>total?"GPU busy unavailable":
            String.format(Locale.ROOT,"GPU busy estimate %.1f%% (device, driver window unknown)",100.0*used/total);
    }
}
