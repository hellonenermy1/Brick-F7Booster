package com.brick.f7booster;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.TextView;

/** Isolated negative control. Its only job is to occupy a second visible window. */
public final class PipFixtureActivity extends Activity {
    private boolean requested;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        var label=new TextView(this);
        label.setText("PiP safety check");
        setContentView(label);
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus && !requested){
            requested=true;
            getWindow().getDecorView().postDelayed(()->{
                if(!isFinishing() && !isDestroyed() && hasWindowFocus())
                    enterPictureInPictureMode(new PictureInPictureParams.Builder().build());
            },500);
        }
    }
    @Override public void onPictureInPictureModeChanged(boolean active,Configuration config){
        super.onPictureInPictureModeChanged(active,config);
        if(active)getWindow().getDecorView().postDelayed(this::finish,12000);
    }
}
