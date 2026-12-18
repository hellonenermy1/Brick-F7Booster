package com.brick.f7booster;

import android.app.*;
import android.app.usage.*;
import android.content.Context;
import android.os.SystemClock;
import f7.core.*;
import java.util.*;

/** Incremental per-activity usage events; wall-clock discontinuities invalidate history.
 * Public UsageEvents alone cannot prove exclusive foreground. Window authority stays
 * UNKNOWN until a firmware-qualified independent adapter is available.
 */
public final class ForegroundTracker {
    private final Map<String,String> resumed=new HashMap<>();
    private long cursor=-1,wall=-1,elapsed=-1;
    public synchronized void invalidate(){resumed.clear();cursor=wall=elapsed=-1;}
    public synchronized Session.Presence observe(Context context,Identity game,boolean binder,Session.Thermal thermal){
        long now=SystemClock.elapsedRealtime(),currentWall=System.currentTimeMillis();
        if(elapsed>=0&&(now<elapsed||Math.abs((currentWall-wall)-(now-elapsed))>2000))invalidate();
        long since=cursor<0?currentWall-Math.min(5000,now):cursor;
        wall=currentWall;elapsed=now;
        try{
            var events=context.getSystemService(UsageStatsManager.class).queryEvents(since,currentWall);
            var event=new UsageEvents.Event();int count=0;
            if(events!=null)while(events.hasNextEvent()&&count++<512){
                events.getNextEvent(event);if(event.getTimeStamp()<since||event.getTimeStamp()>currentWall)continue;
                String pkg=event.getPackageName(),activity=event.getClassName();if(pkg==null||activity==null)continue;
                String key=pkg+"/"+activity;
                if(event.getEventType()==UsageEvents.Event.ACTIVITY_RESUMED)resumed.put(key,pkg);
                if(event.getEventType()==UsageEvents.Event.ACTIVITY_PAUSED||event.getEventType()==UsageEvents.Event.ACTIVITY_STOPPED)resumed.remove(key);
                if(resumed.size()>128){resumed.clear();break;}
            }
            if(count>=512)resumed.clear();
        }catch(RuntimeException denied){resumed.clear();}
        cursor=currentWall; // no repeated two-hour history scan
        boolean unlocked=!context.getSystemService(KeyguardManager.class).isKeyguardLocked()&&context.getSystemService(android.os.PowerManager.class).isInteractive();
        // Deliberately no false exclusive=true from missing public evidence.
        return new Session.Presence(game,now,false,true,unlocked,binder,false,thermal);
    }
}
