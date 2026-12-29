package com.brick.f7booster;

import java.util.*;
import static com.brick.f7booster.AppComparison.Reading;

/** A zero delta is meaningful only when coverage is complete. */
enum ProbeQuality {
    ACTIVITY("CPU time observed"),
    NO_TICKS("No CPU ticks measured · idle or below resolution"),
    NO_PROCESS("Android reported no running process"),
    HIDDEN("No process visible to shell"),
    UNREADABLE("Process disappeared or access was unavailable"),
    LIMIT("More than 12 processes · scan capped"),
    CHURN("Process set changed or a process restarted"),
    INVALID("Incomplete or unrecognized counters"),
    TIMING("Measurement interval outside 400–2500 ms"),
    COUNTER("Counters reversed or exceeded device capacity"),
    IDENTITY("Installation changed or UID ownership uncertain"),
    REVIEW("Protection check unavailable");
    final String text;
    ProbeQuality(String text){this.text=text;}

    static ProbeQuality missing(Reading r){
        String raw=r.raw();
        if(raw.contains("UNREADABLE")||raw.contains("Permission denied"))return UNREADABLE;
        if(raw.contains("LIMIT"))return LIMIT;
        if(raw.contains("CHANGED"))return CHURN;
        if(raw.endsWith("\nCOUNT 0")&&raw.indexOf('\n')==raw.lastIndexOf('\n'))
            return AppComparison.label(r)==AppProbe.State.ABSENT?NO_PROCESS:HIDDEN;
        return INVALID;
    }
    static ProbeQuality interval(Reading a,Reading b,double cpu){
        if(cpu>=0)return cpu==0?NO_TICKS:ACTIVITY;
        var x=AppProbe.parse(a.raw());var y=AppProbe.parse(b.raw());
        if(y.isEmpty())return missing(b);
        if(x.isEmpty())return missing(a);
        if(!x.keySet().equals(y.keySet()))return CHURN;
        for(int pid:x.keySet())if(x.get(pid).start()!=y.get(pid).start())return CHURN;
        long dt=b.at()-a.at();
        return dt<400||dt>2500?TIMING:COUNTER;
    }
    static long delay(Reading a,Reading b){
        var x=AppProbe.parse(a.raw());var y=AppProbe.parse(b.raw());
        if(x.isEmpty()||y.isEmpty()||!x.keySet().equals(y.keySet()))return 550;
        for(int pid:x.keySet()){
            var left=x.get(pid);var right=y.get(pid);
            if(left.start()!=right.start()||left.user()!=right.user()||left.kernel()!=right.kernel())return 550;
        }
        return 1100;
    }
    static boolean recoverable(Reading[] r,long hz,int cores){
        return AppProbe.cpu(r[0].raw(),r[1].raw(),r[1].at()-r[0].at(),hz,cores)<0
            &&AppProbe.cpu(r[1].raw(),r[2].raw(),r[2].at()-r[1].at(),hz,cores)>=0;
    }
}
