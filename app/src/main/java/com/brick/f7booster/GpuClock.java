package com.brick.f7booster;

import java.util.Locale;

/** Only retain a bounded value and fixed source or error codes, never raw shell text. */
record GpuClock(long hz,Source source,String busy) {
    GpuClock(long hz,Source source){this(hz,source,"");}
    enum Source { REQUEST, DEVFREQ, DENIED, MISSING, IDLE, INVALID, UNKNOWN }
    GpuClock {
        if(source==null || (source==Source.REQUEST || source==Source.DEVFREQ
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
            case REQUEST->"GPU requested clock · "+label();
            case DEVFREQ->"GPU driver frequency · "+label()+" (may be target)";
            case DENIED->"GPU clock · Android denied access";
            case MISSING->"GPU clock · Driver file missing";
            case IDLE->"GPU clock · Zero reported, possibly idle";
            default->"GPU clock · No validated reading";
        };
    }
}
