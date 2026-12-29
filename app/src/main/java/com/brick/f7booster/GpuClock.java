package com.brick.f7booster;

import java.util.Locale;

/** Only retain a bounded value and fixed source or error codes, never raw shell text. */
record GpuClock(long hz,Source source,double percent,String frequency,String usage,String audit) {
    GpuClock(long hz,Source source){this(hz,source,-1,"","","");}
    enum Source { REQUEST, DEVFREQ, TRACE, DENIED, MISSING, IDLE, INVALID, UNKNOWN }
    GpuClock {
        if((percent!=-1&&!(percent>=0&&percent<=100))||source==null || (source==Source.REQUEST || source==Source.DEVFREQ || source==Source.TRACE
                ? hz<1000000 || hz>3000000000L : hz!=-1))throw new IllegalArgumentException();
    }
    static GpuClock pick(String request,String devfreq){
        long first=DeviceTiles.clock(request);
        if(first>0)return new GpuClock(first,Source.REQUEST);
        long second=DeviceTiles.clock(devfreq);
        if(second>0)return new GpuClock(second,Source.DEVFREQ);
        String message=(String.valueOf(request)+" "+devfreq).toLowerCase(Locale.ROOT);
        if(message.contains("permission denied")||message.contains("operation not permitted"))
            return new GpuClock(-1,Source.DENIED);
        if("0".equals(request)||"0".equals(devfreq))return new GpuClock(-1,Source.IDLE);
        if(message.contains("no such file"))return new GpuClock(-1,Source.MISSING);
        return new GpuClock(-1,Source.INVALID);
    }
    static String busyLabel(double p,String name){
        if(p<0)return "GPU busy unavailable";
        return "GPU busy "+(p>0&&p<0.05?"<0.1%":String.format(Locale.ROOT,"%.1f%%",p))+" · "+name;
    }
    String busy(){return audit.isEmpty()?"":busyLabel(percent,usage);}
    String details(){
        return description()+" "+frequency+"\n"+busy()+"\nDevice-wide sample. Clock may be a target. Driver averaging time unknown.\n\n"+audit
            +"\nAndroid System Tracing uses Perfetto. A steady clock may emit no transition. Xiaomi game controls and external profilers are not live sensors here.";
    }
    String label(){
        return switch(source){
            case DENIED->"Access denied";
            case MISSING->"No sensor";
            case IDLE->"No clock";
            case INVALID->"Unreadable";
            default->DeviceTiles.clockLabel(hz);
        };
    }
    String description(){
        return switch(source){
            case TRACE->"GPU trace sample · "+label();
            case REQUEST->"GPU requested clock · "+label();
            case DEVFREQ->"GPU driver frequency · "+label()+" (may be target)";
            case DENIED->"GPU clock · Android denied access";
            case MISSING->"GPU clock · Driver file missing";
            case IDLE->"GPU clock · Zero reported, possibly idle";
            default->"GPU clock · No validated reading";
        };
    }
}
