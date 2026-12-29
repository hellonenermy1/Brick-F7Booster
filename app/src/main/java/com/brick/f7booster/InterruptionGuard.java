package com.brick.f7booster;

import android.app.Activity;
import android.app.KeyguardManager;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.PowerManager;
import f7.core.InitialCleanup.Media;
import f7.core.InitialCleanup.Window;

/** Veto signals only. Neither focus in this activity nor absence of audio proves safety. */
final class InterruptionGuard {
    static Window window(Activity activity) {
        if (activity.isInPictureInPictureMode()) return Window.PICTURE_IN_PICTURE;
        if (activity.isInMultiWindowMode()) return Window.SPLIT;
        if (!activity.hasWindowFocus()) return Window.UNKNOWN;
        return Window.OTHER; // Diagnostics itself is visible, not an exclusive game.
    }
    static Media playback(int type, PlaybackState state) {
        if (type==MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) return Media.REMOTE;
        if (type!=MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL || state==null) return Media.UNKNOWN;
        return switch(state.getState()){
            case PlaybackState.STATE_BUFFERING -> Media.BUFFERING;
            case PlaybackState.STATE_CONNECTING -> Media.CONNECTING;
            case PlaybackState.STATE_PLAYING, PlaybackState.STATE_FAST_FORWARDING,
                 PlaybackState.STATE_REWINDING -> Media.PLAYING;
            case PlaybackState.STATE_PAUSED -> Media.PAUSED;
            case PlaybackState.STATE_ERROR, PlaybackState.STATE_NONE, PlaybackState.STATE_STOPPED,
                 PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
                 PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> Media.UNKNOWN;
            default -> Media.UNKNOWN;
        };
    }
    static String report(Activity activity, Window captured) {
        var audio=DeviceGuard.audio(activity);
        var keyguard=activity.getSystemService(KeyguardManager.class);
        var power=activity.getSystemService(PowerManager.class);
        boolean locked=keyguard.isKeyguardLocked() || keyguard.isDeviceLocked() || !power.isInteractive();
        return "Initial cleanup blocked · 0 approved targets\n"
            +"Diagnostics window at tap: "+captured+"\n"
            +"Screen: "+(locked?"locked or inactive":"interactive and unlocked")+"\n"
            +"Audio: "+(audio.hints().contains(DeviceGuard.Hint.PLAYBACK)?"active":"unverified")+"\n"
            +"Communication: "+(audio.hints().contains(DeviceGuard.Hint.COMMUNICATION)?"protected":"unverified")+"\n"
            +"Recording: "+(audio.hints().contains(DeviceGuard.Hint.RECORDING)?"protected":"unverified")+"\n"
            +"Exclusive game, split screen in other apps, floating windows, media idle and cached-only state are unverified.\n"
            +"No app will be closed. No restriction will be applied.";
    }
    private InterruptionGuard(){}
}
