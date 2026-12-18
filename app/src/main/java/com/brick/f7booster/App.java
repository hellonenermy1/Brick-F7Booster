package com.brick.f7booster;
import android.app.Application;
import android.content.Context;
import rikka.shizuku.ShizukuProvider;
public final class App extends Application {
    private SafetyRuntime runtime;
    public synchronized SafetyRuntime runtime() throws java.io.IOException {if(runtime==null)runtime=new SafetyRuntime(this);return runtime;}
    public synchronized SafetyRuntime existingRuntime(){return runtime;}
    @Override protected void attachBaseContext(Context base){
        ShizukuProvider.disableAutomaticSuiInitialization();
        super.attachBaseContext(base);
    }
}
