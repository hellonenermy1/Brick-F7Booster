package com.brick.f7booster;

/** UI-thread counters only. No package names, notification data or persistence. */
final class WindowReview {
    private long start=-1,last;
    private int losses,split,pip;
    private boolean active;
    void begin(long now,boolean multi,boolean picture){
        if(now<0)throw new IllegalArgumentException();
        start=last=now;
        losses=0;
        split=multi&&!picture?1:0;
        pip=picture?1:0;
        active=true;
    }
    boolean active(){return active;}
    void focusLost(long now){if(accept(now))losses=Math.min(losses+1,999);}
    void multiWindow(long now){if(accept(now))split=Math.min(split+1,999);}
    void picture(long now){if(accept(now))pip=Math.min(pip+1,999);}
    void end(long now){accept(now);active=false;}
    private boolean accept(long now){
        if(!active)return false;
        if(now<last || now-start>=60000){active=false;return false;}
        last=now;
        return true;
    }
    String summary(){
        if(start<0)return "No window check recorded.";
        return (active?"Window check running":"Window check ended")+" · focus losses "+losses
            +" · multi-window signals "+split+" · own PiP signals "+pip
            +"\nOnly this activity is observed. A zero count cannot prove exclusive foreground.";
    }
}
