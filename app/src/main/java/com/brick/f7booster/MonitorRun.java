package com.brick.f7booster;

import f7.core.*;

/** Single-owner measurement logic. No Activity, View, shell or persistent storage. */
final class MonitorRun {
    private final AdaptiveScan scan;
    private final MonitorHistory history;
    private final long token,start;
    private final boolean quick;
    private int count;
    private long previous;
    private boolean stopped;

    MonitorRun(MonitorHistory history,boolean quick,boolean slow,long start){
        this.history=history;
        this.quick=quick;
        this.start=start;
        scan=new AdaptiveScan(slow);
        token=history.begin();
    }
    boolean quick(){return quick;}
    int count(){return count;}
    boolean complete(){return quick&&count==3;}
    boolean expired(long now,int minutes){
        return stopped||now<start||now-start>=(quick?35000L:Math.min(120,Math.max(15,minutes))*60000L);
    }
    void packageChanged(){history.packageChanged(token);}
    void stop(String reason){
        if(!stopped)history.stop(token,complete(),reason);
        stopped=true;
    }
    AdaptiveScan.Plan accept(AdaptiveScan.Input input,long now,long processMs,long uiNs,long graphicsKiB,boolean hardware){
        if(stopped||complete()||input==null||input.start()<start||expired(now,120))return null;
        if(quick&&count>0&&(now-previous<9500||now-previous>20000))return null;
        var plan=scan.accept(input,now);
        if(plan.reason()==AdaptiveScan.Reason.EXPIRED)return null;
        if(quick&&(plan.seconds()==0||input.thermal()!=Session.Thermal.NORMAL||
                input.memory().lowMemory()||input.pssKiB()<=0))return null;
        var cost=new MonitorHistory.Cost(uiNs,input.workerNanos(),graphicsKiB,hardware);
        if(!history.add(token,quick,now,processMs,input.pssKiB(),cost))return null;
        previous=now;
        count++;
        return plan;
    }
}
