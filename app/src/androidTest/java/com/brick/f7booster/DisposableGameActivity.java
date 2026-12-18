package com.brick.f7booster;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
/** Separate test-APK package/UID; never included in the shipped application. */
public final class DisposableGameActivity extends Activity {
    @Override public void onCreate(Bundle state){super.onCreate(state);TextView view=new TextView(this);view.setText("Disposable game fixture");setContentView(view);}
}
