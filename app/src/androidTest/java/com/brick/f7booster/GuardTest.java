package com.brick.f7booster;

import android.media.AudioAttributes;
import android.media.AudioManager;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.brick.f7booster.DeviceGuard.*;

public final class GuardTest {
    static class Quiet implements AudioSource {
        public int mode(){return AudioManager.MODE_NORMAL;}
        public boolean music(){return false;}
        public boolean recording(){return false;}
        public void players(Set<Hint> out){}
    }
    private static SafetySnapshot snapshot(){
        return new SafetySnapshot(new Identity("fixture.app",0,10101,1,"a".repeat(64)));
    }
    @Test public void quietNeverClears(){
        var r=read(new Quiet(),1);
        var s=snapshot();
        new Review(r,r,Traffic.INCONCLUSIVE).apply(s);
        assertTrue(s.evidence(1,1000).risks().isEmpty());
        assertFalse(s.evidence(1,1000).complete());
        for(var v:s.signals(1).values())assertEquals(SafetySnapshot.State.UNKNOWN,v.state());
    }
    @Test public void failureIsolation(){
        var r=read(new Quiet(){
            public boolean music(){throw new SecurityException();}
            public int mode(){return AudioManager.MODE_IN_COMMUNICATION;}
            public boolean recording(){return true;}
            public void players(Set<Hint> out){throw new IllegalStateException();}
        },1);
        assertTrue(r.incomplete());
        assertEquals(Set.of(Hint.COMMUNICATION,Hint.RECORDING),r.hints());
    }
    @Test public void unknownModeKeepsMusic(){
        var r=read(new Quiet(){
            public int mode(){return -1;}
            public boolean music(){return true;}
        },1);
        assertTrue(r.incomplete());
        assertEquals(Set.of(Hint.PLAYBACK),r.hints());
    }
    @Test public void transientSignalsSurvive(){
        var s=snapshot();
        new Review(new Reading(Set.of(Hint.COMMUNICATION),false,1),
            new Reading(Set.of(Hint.RECORDING),false,901),Traffic.BURST).apply(s);
        assertEquals(Set.of(Protection.Risk.CALL,Protection.Risk.DEPENDENCY,Protection.Risk.TRANSFER),
            s.evidence(901,1000).risks());
        assertFalse(s.evidence(3000,1000).complete());
    }
    @Test public void playbackKinds(){
        var hints=EnumSet.noneOf(Hint.class);
        usage(hints,AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE);
        usage(hints,AudioAttributes.USAGE_NOTIFICATION_RINGTONE);
        usage(hints,AudioAttributes.USAGE_ALARM);
        assertEquals(Set.of(Hint.PLAYBACK,Hint.GUIDANCE,Hint.COMMUNICATION,Hint.ALARM),hints);
    }
    @Test public void transferBoundary(){
        var a=new Totals(0,0,1);
        assertEquals(Traffic.BURST,traffic(a,new Totals(262144,0,1001)));
        assertEquals(Traffic.INCONCLUSIVE,traffic(a,new Totals(262143,262143,1001)));
        assertEquals(Traffic.BURST,traffic(a,new Totals(-1,524288,2001)));
    }
    @Test public void badCounters(){
        var a=new Totals(200,20,10);
        for(var b:List.of(new Totals(100,20,1010),new Totals(-1,-1,1010),
            new Totals(999999,20,759),new Totals(999999,20,2011),new Totals(999999,20,9)))
            assertEquals(Traffic.UNKNOWN,traffic(a,b));
    }
    @Test public void foregroundTransitions(){
        for(String state:List.of("IMPORTANT_FOREGROUND","RECEIVER","TOP_SLEEPING","BACKUP","HOME"))
            assertTrue(AppProbe.sensitiveState("7 ("+state+")"));
        assertFalse(AppProbe.sensitiveState("10 (SERVICE)"));
        assertFalse(AppProbe.sensitiveState("7 (BACKUP)\n2 (TOP)"));
    }
    @Test public void essentialServices(){
        var s=snapshot();
        for(String permission:List.of("TELECOM_CONNECTION_SERVICE","CREDENTIAL_PROVIDER_SERVICE","VOICE_INTERACTION"))
            LiveSafety.protectService(s,"android.permission.BIND_"+permission,1);
        assertEquals(Set.of(Protection.Risk.CALL,Protection.Risk.CREDENTIAL,Protection.Risk.DEPENDENCY),
            s.evidence(1,1).risks());
    }
    @Test public void realCheckNoAuthority()throws Exception{
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var r=check(c);
        assertTrue(r.describe().contains("No app is cleared"));
        assertFalse(r.describe().contains(c.getPackageName()));
        for(var op:ReleaseGate.Operation.values())assertEquals(op==ReleaseGate.Operation.INSPECT,ReleaseGate.permits(op));
    }
    @Test public void cancelledCheck()throws Exception{
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Thread.currentThread().interrupt();
        try{check(c);fail("cancelled check accepted");}
        catch(InterruptedException expected){/* cancelled */}
        finally{Thread.interrupted();}
    }
}
