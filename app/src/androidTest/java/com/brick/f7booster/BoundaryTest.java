package com.brick.f7booster;

import android.app.AlertDialog;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.InitialCleanup.Media;
import f7.core.InitialCleanup.Window;
import f7.core.ReleaseGate;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real platform objects, no notification access, audio output or network traffic. */
@RunWith(AndroidJUnit4.class)
public final class BoundaryTest {
    @Test public void installedFixtureIdentity() throws Exception {
        var inst=InstrumentationRegistry.getInstrumentation();
        var ctx=inst.getTargetContext();
        var owner=AndroidIdentity.resolve(ctx,ctx.getPackageName());
        var target=AndroidIdentity.resolve(ctx,inst.getContext().getPackageName());
        assertEquals("com.brick.f7booster.diagnostics.test",target.pkg());
        assertNotEquals(owner.uid(),target.uid());
        assertEquals(owner.cert(),target.cert());
        assertArrayEquals(new String[]{target.pkg()},ctx.getPackageManager().getPackagesForUid(target.uid()));
        assertTrue(AndroidIdentity.primaryProfile(ctx));
        Bundle evidence=new Bundle();
        evidence.putString("f7_fixture",owner.uid()+","+owner.installed()+","+target.uid()+","+target.installed()+","+target.cert());
        inst.sendStatus(2,evidence);
    }

    @Test public void controllerReportsRemotePausedAsProtected() {
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var session=new MediaSession(ctx,"B5 disposable remote session");
        try {
            session.setPlaybackToRemote(new VolumeProvider(VolumeProvider.VOLUME_CONTROL_FIXED,1,1){});
            session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_PAUSED,0,0).build());
            session.setActive(true);
            var controller=session.getController();
            assertEquals(Media.REMOTE,InterruptionGuard.playback(controller.getPlaybackInfo().getPlaybackType(),
                    controller.getPlaybackState()));
        } finally {session.release();}
    }

    @Test public void localBufferingRemainsProtected() {
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var session=new MediaSession(ctx,"B5 disposable local session");
        try {
            session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_BUFFERING,0,0).build());
            session.setActive(true);
            var controller=session.getController();
            assertEquals(Media.BUFFERING,InterruptionGuard.playback(controller.getPlaybackInfo().getPlaybackType(),
                    controller.getPlaybackState()));
        } finally {session.release();}
    }

    private void awaitFocus(ActivityScenario<MainActivity> scenario,boolean expected) {
        var ok=new AtomicBoolean();
        long end=SystemClock.elapsedRealtime()+15000;
        while(SystemClock.elapsedRealtime()<end){
            scenario.onActivity(a->ok.set(a.hasWindowFocus()==expected));
            if(ok.get())return;
            SystemClock.sleep(50);
        }
        fail("window focus transition missing, expected focus=" + expected);
    }

    @Test public void realDialogObscuresDiagnostics(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            var dialog=new AtomicReference<AlertDialog>();
            awaitFocus(scenario,true);
            scenario.onActivity(a->dialog.set(new AlertDialog.Builder(a).setMessage("Fixture interruption").show()));
            try{
                awaitFocus(scenario,false);
                scenario.onActivity(a->assertNotEquals(Window.SINGLE_GAME,InterruptionGuard.window(a)));
            }finally{scenario.onActivity(a->dialog.get().dismiss());}
            awaitFocus(scenario,true);
            assertFalse(ReleaseGate.permits(ReleaseGate.Operation.CACHED_CLEANUP));
            assertFalse(ReleaseGate.permits(ReleaseGate.Operation.RESTRICT));
            assertFalse(ReleaseGate.permits(ReleaseGate.Operation.RESTORE));
        }
    }
}
