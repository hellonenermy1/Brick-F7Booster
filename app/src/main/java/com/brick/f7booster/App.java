package com.brick.f7booster;
import android.app.Application;
import android.content.Context;
public final class App extends Application {
    private SafetyRuntime runtime;
    final MonitorHistory readings=new MonitorHistory();
    public synchronized SafetyRuntime runtime() throws java.io.IOException {if(runtime==null)runtime=new SafetyRuntime(this);return runtime;}
    public synchronized SafetyRuntime existingRuntime(){return runtime;}
}
