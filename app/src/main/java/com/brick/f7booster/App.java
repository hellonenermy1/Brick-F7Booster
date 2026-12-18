package com.brick.f7booster;
import android.app.Application;
import android.content.Context;
import rikka.shizuku.ShizukuProvider;
public final class App extends Application {
    @Override protected void attachBaseContext(Context base){
        ShizukuProvider.disableAutomaticSuiInitialization();
        super.attachBaseContext(base);
    }
}
