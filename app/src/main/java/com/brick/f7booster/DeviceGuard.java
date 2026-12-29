package com.brick.f7booster;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.net.TrafficStats;
import android.os.SystemClock;
import f7.core.Protection.Risk;
import f7.core.SafetySnapshot;
import java.util.EnumSet;
import java.util.Set;

/** Device-wide positive hints only. Never retain media objects, names or traffic counters. */
final class DeviceGuard {
    private DeviceGuard(){}
    enum Hint {
        COMMUNICATION(Risk.CALL,"Call, ringtone or communication audio"),
        PLAYBACK(Risk.MEDIA,"Playback or music activity"),
        RECORDING(Risk.DEPENDENCY,"Recording activity"),
        GUIDANCE(Risk.NAVIGATION,"Navigation guidance audio"),
        ALARM(Risk.ALARM_CALENDAR,"Alarm audio"),
        TRANSFER(Risk.TRANSFER,"Network burst, possible transfer");
        final Risk risk;
        final String title;
        Hint(Risk risk,String title){this.risk=risk;this.title=title;}
    }
    record Reading(Set<Hint> hints,boolean incomplete,long at){
        Reading{hints=Set.copyOf(hints);}
        void apply(SafetySnapshot snapshot){
            for(var hint:hints)snapshot.record(hint.risk,SafetySnapshot.State.PROTECTED,
                "Device-wide · "+hint.title+" · app unknown",at);
        }
    }
    static void usage(Set<Hint> out,int type){
        out.add(Hint.PLAYBACK);
        switch(type){
            case AudioAttributes.USAGE_VOICE_COMMUNICATION,AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
                 AudioAttributes.USAGE_NOTIFICATION_RINGTONE -> out.add(Hint.COMMUNICATION);
            case AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE -> out.add(Hint.GUIDANCE);
            case AudioAttributes.USAGE_ALARM -> out.add(Hint.ALARM);
            default -> { /* an unfamiliar player still protects playback */ }
        }
    }
    interface AudioSource {
        int mode();
        boolean music();
        boolean recording();
        void players(Set<Hint> out);
    }
    static Reading read(AudioSource audio,long now){
        var out=EnumSet.noneOf(Hint.class);
        boolean incomplete=false;
        try{
            int mode=audio.mode();
            if(mode<0)incomplete=true;
            else if(mode!=AudioManager.MODE_NORMAL)out.add(Hint.COMMUNICATION);
        }catch(RuntimeException denied){incomplete=true;}
        try{if(audio.music())out.add(Hint.PLAYBACK);}catch(RuntimeException denied){incomplete=true;}
        try{if(audio.recording())out.add(Hint.RECORDING);}catch(RuntimeException denied){incomplete=true;}
        try{audio.players(out);}catch(RuntimeException denied){incomplete=true;}
        return new Reading(out,incomplete,now);
    }
    static Reading audio(Context c){
        long now=SystemClock.elapsedRealtime();
        AudioManager manager;
        try{manager=c.getApplicationContext().getSystemService(AudioManager.class);}
        catch(RuntimeException unavailable){return new Reading(Set.of(),true,now);}
        if(manager==null)return new Reading(Set.of(),true,now);
        return read(new AudioSource(){
            public int mode(){return manager.getMode();}
            public boolean music(){return manager.isMusicActive();}
            public boolean recording(){return !manager.getActiveRecordingConfigurations().isEmpty();}
            public void players(Set<Hint> out){
                var active=manager.getActivePlaybackConfigurations();
                if(!active.isEmpty())out.add(Hint.PLAYBACK);
                for(var item:active)usage(out,item.getAudioAttributes().getUsage());
            }
        },now);
    }
    record Totals(long rx,long tx,long at){}
    private static Totals totals(){
        try{return new Totals(TrafficStats.getTotalRxBytes(),TrafficStats.getTotalTxBytes(),SystemClock.elapsedRealtime());}
        catch(RuntimeException unavailable){return new Totals(-1,-1,SystemClock.elapsedRealtime());}
    }
    enum Traffic { BURST, INCONCLUSIVE, UNKNOWN }
    static Traffic traffic(Totals a,Totals b){
        long dt=b.at-a.at;
        if(a.at<0||b.at<a.at||dt<750||dt>2000)return Traffic.UNKNOWN;
        boolean rx=a.rx>=0&&b.rx>=a.rx,tx=a.tx>=0&&b.tx>=a.tx;
        long threshold=(262144L*dt+999)/1000;
        if((rx&&b.rx-a.rx>=threshold)||(tx&&b.tx-a.tx>=threshold))return Traffic.BURST;
        return rx&&tx?Traffic.INCONCLUSIVE:Traffic.UNKNOWN;
    }
    record Review(Reading before,Reading after,Traffic network){
        void apply(SafetySnapshot s){
            before.apply(s);
            after.apply(s);
            if(network==Traffic.BURST)s.record(Risk.TRANSFER,SafetySnapshot.State.PROTECTED,
                "Device-wide network burst · owner and purpose unknown",after.at);
        }
        String describe(){
            StringBuilder out=new StringBuilder("Device protection check · snapshot only\n");
            for(var hint:Hint.values()){
                boolean observed=hint==Hint.TRANSFER?network==Traffic.BURST:
                    before.hints.contains(hint)||after.hints.contains(hint);
                out.append(observed?"Protected · ":"Unverified · ").append(hint.title).append('\n');
            }
            if(before.incomplete||after.incomplete)out.append("Some audio readings unavailable.\n");
            if(network==Traffic.UNKNOWN)out.append("Network counters or timing unavailable.\n");
            return out.append("Device-wide hints cannot identify the app. Short calls, casts and quiet transfers may be missed. No app is cleared for cleanup.").toString();
        }
    }
    static Review check(Context c)throws InterruptedException{
        if(!AndroidIdentity.primaryReader(c))throw new SecurityException();
        if(Thread.interrupted())throw new InterruptedException();
        var first=audio(c);
        var start=totals();
        Thread.sleep(900);
        var end=totals();
        var last=audio(c);
        if(Thread.interrupted())throw new InterruptedException();
        if(!AndroidIdentity.primaryReader(c)||SystemClock.elapsedRealtime()-first.at>=5000)throw new SecurityException();
        return new Review(first,last,traffic(start,end));
    }
}
