package com.brick.f7booster;

import java.util.*;
import org.json.*;

/** Process-local diagnostic samples. No activity, package, socket or permission references. */
final class MonitorHistory {
    static final long TTL=600000;
    private record Point(long at,long cpu,long kib){}
    private final ArrayDeque<Point> points=new ArrayDeque<>(12);
    private long active,recorded;
    private String reason="NONE";
    private int packageEvents;
    synchronized void packageChanged(long id){
        if(id==active&&packageEvents<1000)packageEvents++;
    }
    private String state="NO_RUN",kind="NONE";
    synchronized long begin(){
        state="WAITING";reason="NONE";packageEvents=0;
        return ++active;
    }
    synchronized void stop(long id,boolean complete){stop(id,complete,"CANCELLED");}
    synchronized void stop(long id,boolean complete,String why){
        if(id!=active)return;
        active++;
        reason=complete?"FINISHED":why;
        state=recorded==id?(complete?"COMPLETE":"STOPPED"):"NO_NEW_SAMPLE";
    }
    synchronized void clear(){
        active++;
        points.clear();
        state="CLEARED";reason="NONE";packageEvents=0;
        kind="NONE";
    }
    synchronized boolean add(long id,boolean quick,long at,long cpu,long kib){
        if(id!=active||at<0||(!state.equals("WAITING")&&!state.equals("RUNNING")))return false;
        if(recorded!=id){
            points.clear();
            recorded=id;
            kind=quick?"QUICK":"ADAPTIVE";
        }
        if(!points.isEmpty()&&at<=points.getLast().at())return false;
        if(points.size()==12)points.removeFirst();
        points.addLast(new Point(at,cpu,kib));
        state="RUNNING";
        return true;
    }
    private void expire(long now){
        if(!points.isEmpty()&&now-points.getLast().at()>TTL){
            points.clear();
            kind="NONE";
            if(!state.equals("WAITING"))state="EXPIRED";
        }
    }
    synchronized String describe(long now){
        expire(now);
        if(points.isEmpty())return "No retained monitor samples · "+state;
        var w=new PssWindow();
        for(var point:points)w.add(point.kib());
        return w.describe()+"\n"+kind+" · "+state+(state.equals("STOPPED")?" · "+reason:"")+" · last reading "+(now-points.getLast().at())/1000+" s ago";
    }
    synchronized void attach(JSONObject report,long now)throws JSONException{
        expire(now);
        var values=new JSONArray();
        var times=new JSONArray();
        var cpu=new JSONArray();
        Point previous=null;
        for(var p:points){
            values.put(p.kib()>0?p.kib():JSONObject.NULL);
            times.put(p.at());
            if(previous!=null){
                long ms=p.at()-previous.at();
                if(previous.cpu()<0||p.cpu()<previous.cpu()||ms<1000||ms>210000)cpu.put(JSONObject.NULL);
                else cpu.put(100.0*(p.cpu()-previous.cpu())/ms);
            }
            previous=p;
        }
        report.put("visibleAppPssKiB",values).put("monitorAtMs",times)
            .put("monitorStopReason",reason).put("monitorPackageEvents",packageEvents)
            .put("monitorState",state).put("monitorKind",kind)
            .put("appProcessCpuPercentOneCore",cpu);
    }
}
