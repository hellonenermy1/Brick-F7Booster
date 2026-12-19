package com.brick.f7booster;

import android.media.session.MediaController.PlaybackInfo;
import android.media.session.PlaybackState;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import f7.core.InitialCleanup.Media;
import f7.core.InitialCleanup.Window;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class InterruptionTest {
    @Test public void remoteEvenWithoutStateStaysProtected(){
        assertEquals(Media.REMOTE,InterruptionGuard.playback(PlaybackInfo.PLAYBACK_TYPE_REMOTE,null));
        assertEquals(Media.UNKNOWN,InterruptionGuard.playback(PlaybackInfo.PLAYBACK_TYPE_LOCAL,null));
    }
    @Test public void localSessionsNeverProveIdle(){
        int[] states={PlaybackState.STATE_CONNECTING,PlaybackState.STATE_BUFFERING,PlaybackState.STATE_PLAYING,
                PlaybackState.STATE_PAUSED,PlaybackState.STATE_STOPPED,PlaybackState.STATE_ERROR,PlaybackState.STATE_NONE,PlaybackState.STATE_SKIPPING_TO_NEXT,PlaybackState.STATE_SKIPPING_TO_PREVIOUS,PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM};
        Media[] expected={Media.CONNECTING,Media.BUFFERING,Media.PLAYING,Media.PAUSED,Media.UNKNOWN,Media.UNKNOWN,Media.UNKNOWN,Media.UNKNOWN,Media.UNKNOWN,Media.UNKNOWN};
        for(int i=0;i<states.length;i++){
            var playback=new PlaybackState.Builder().setState(states[i],0,1).build();
            assertEquals(expected[i],InterruptionGuard.playback(PlaybackInfo.PLAYBACK_TYPE_LOCAL,playback));
            assertEquals(Media.REMOTE,InterruptionGuard.playback(PlaybackInfo.PLAYBACK_TYPE_REMOTE,playback));
        }
    }
    @Test public void diagnosticsNeverProvidesExclusiveGameEvidence(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{
                Window window=InterruptionGuard.window(a);
                assertNotEquals(Window.SINGLE_GAME,window);
                assertTrue(InterruptionGuard.report(a,window).contains("0 approved targets"));
                a.onWindowFocusChanged(false);
                assertFalse(f7.core.ReleaseGate.permits(f7.core.ReleaseGate.Operation.CACHED_CLEANUP));
            });
        }
    }
}
