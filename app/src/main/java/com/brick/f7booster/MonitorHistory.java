package com.brick.f7booster;

import java.util.*;
import org.json.*;

/** Process-local diagnostic samples. No activity, package, socket or permission references. */
final class MonitorHistory {
    static final long TTL=600000;
    record Cost(long uiNs,long workerNs,long graphicsKiB,boolean hardware){}
    private record Point(long at,long cpu,long kib,Cost cost){}
    static Double threadPercent(long before,long after,long ms){
        if(before<0||after<before||ms<1000||ms>210000)return null;
        double value=(after-before)/(ms*10000.0);
        return value<=100.0?value:null;
    }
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
        return add(id,quick,at,cpu,kib,null);
    }
    synchronized boolean add(long id,boolean quick,long at,long cpu,long kib,Cost cost){
        if(id!=active||at<0||(!state.equals("WAITING")&&!state.equals("RUNNING")))return false;
        if(recorded!=id){
            points.clear();
            recorded=id;
            kind=quick?"QUICK":"ADAPTIVE";
        }
        if(!points.isEmpty()&&at<=points.getLast().at())return false;
        if(points.size()==12)points.removeFirst();
        points.addLast(new Point(at,cpu,kib,cost));
        state="RUNNING";
        return true;
    }
    private void expire(long now){
        if(!points.isEmpty()&&(now<points.getLast().at()||now-points.getLast().at()>TTL)){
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
        var ui=new JSONArray();
        var worker=new JSONArray();
        var graphics=new JSONArray();
        var render=new JSONArray();
        Point previous=null;
        for(var p:points){
            values.put(p.kib()>0?p.kib():JSONObject.NULL);
            times.put(p.at());
            Cost cost=p.cost();
            graphics.put(cost==null||cost.graphicsKiB()<0?JSONObject.NULL:cost.graphicsKiB());
            worker.put(cost==null||cost.workerNs()<0?JSONObject.NULL:cost.workerNs());
            render.put(cost==null?"UNKNOWN":cost.hardware()?"HARDWARE":"SOFTWARE");
            if(previous!=null){
                long ms=p.at()-previous.at();
                Double main=previous.cost()==null||cost==null?null:threadPercent(previous.cost().uiNs(),cost.uiNs(),ms);
                ui.put(main==null?JSONObject.NULL:main);
                if(previous.cpu()<0||p.cpu()<previous.cpu()||ms<1000||ms>210000)cpu.put(JSONObject.NULL);
                else cpu.put(100.0*(p.cpu()-previous.cpu())/ms);
            }
            previous=p;
        }
        report.put("visibleAppPssKiB",values).put("monitorAtMs",times)
            .put("monitorStopReason",reason).put("monitorPackageEvents",packageEvents)
            .put("monitorState",state).put("monitorKind",kind)
            .put("appProcessCpuPercentOneCore",cpu)
            .put("mainThreadCpuPercentOneCore",ui).put("sampleWorkerCpuNs",worker)
            .put("sampleGraphicsKiB",graphics).put("sampleRenderer",render);
    }
}
