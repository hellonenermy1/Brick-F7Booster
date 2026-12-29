package com.brick.f7booster;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.*;
import f7.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** One foreground observation. No inventory, raw shell output or persistent device identifier. */
final class FieldReport {
    static final List<String> CASES=List.of("WhatsApp","Instagram","Discord","Telegram","Snapchat","Gmail",
        "Hush","AdGuard","Spotify local","Spotify cast","Call","Download","Navigation","Screen lock",
        "Split screen","Picture in picture","Notification shade","Wireless revocation","Wireless restart","Recovery review");
    static final String[] STATES={"Untested","Observed OK","Problem","Unavailable"};
    private FieldReport(){}
    private static String hash(byte[] bytes)throws Exception{
        return hex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    static String hex(byte[] digest){
        char[] out=new char[digest.length*2];
        int i=0;
        for(byte value:digest){
            out[i++]=Character.forDigit((value>>>4)&15,16);
            out[i++]=Character.forDigit(value&15,16);
        }
        return new String(out);
    }
    private static void guard(Budget budget){
        if(Thread.currentThread().isInterrupted()||budget.remaining(SystemClock.elapsedRealtime())==0)
            throw new java.util.concurrent.CancellationException();
    }
    static JSONObject capture(Activity a,SafetyRuntime runtime,ShellSnapshot shell,int[] answers,Budget budget)throws Exception{
        guard(budget);
        var result=new JSONObject().put("schema",1).put("phase","F16.1").put("release","BLOCKED")
            .put("app",BuildConfig.APPLICATION_ID).put("version",BuildConfig.VERSION_CODE)
            .put("capturedUtcMs",System.currentTimeMillis()).put("model",Build.MODEL).put("brand",Build.BRAND)
            .put("device",Build.DEVICE).put("api",Build.VERSION.SDK_INT).put("incremental",Build.VERSION.INCREMENTAL)
            .put("firmwareHash",hash(Build.FINGERPRINT.getBytes(StandardCharsets.UTF_8)))
            .put("emulatorHint",Build.FINGERPRINT.contains("generic")||Build.HARDWARE.contains("ranchu")
                    ||Build.MODEL.contains("sdk_gphone")||Build.HARDWARE.contains("goldfish"));
        try(var input=new FileInputStream(a.getApplicationInfo().sourceDir)){
            var digest=MessageDigest.getInstance("SHA-256");
            byte[] bytes=new byte[32768];int total=0;
            for(int n;(n=input.read(bytes))!=-1;){guard(budget);total+=n;if(total>33554432)throw new IOException("APK size");digest.update(bytes,0,n);}
            if(total==0)throw new IOException("Empty APK");
            result.put("apkSha256",hex(digest.digest()));
        }
        result.put("signer",AndroidIdentity.resolve(a,BuildConfig.APPLICATION_ID).cert());
        guard(budget);
        var power=a.getSystemService(PowerManager.class);
        long storage=new StatFs(a.getNoBackupFilesDir().getAbsolutePath()).getAvailableBytes();
        int heat=-1;
        try{heat=power.getCurrentThermalStatus();}catch(RuntimeException unknown){/* unsupported */}
        var reading=PressureMonitor.measure(a,budget,heat,PressureMonitor.Mode.REPORT);
        var input=reading.input();
        var capabilities=new EnumMap<Capabilities.Key,Capabilities.Observation>(CapabilityMatrix.collect(a,
            input.memory().totalBytes(),input.memory().availableBytes(),storage,heat,input.start()));
        long sample=SystemClock.elapsedRealtime();
        if(ShellSnapshot.fresh(shell,sample)&&AndroidIdentity.primaryReader(a)){
            shell.overlay(capabilities);
            result.put("shell",shell.json());
        }
        try{result.put("visibleProfiles",a.getSystemService(UserManager.class).getUserProfiles().size());}catch(RuntimeException unavailable){result.put("visibleProfiles",-1);}
        result.put("crossProfileActions",false);
        var matrix=new JSONObject();
        for(var key:Capabilities.Key.values()){
            var o=capabilities.get(key);
            matrix.put(key.name(),new JSONObject().put("status",o.status().name()).put("atMs",o.at())
                .put("reason",o.reason()));
        }
        result.put("capabilities",matrix);
        var battery=a.getSystemService(BatteryManager.class);
        int percent=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        result.put("batteryPercent",percent>=0&&percent<=100?percent:JSONObject.NULL)
            .put("charging",battery.isCharging()).put("interactive",power.isInteractive())
            .put("locked",a.getSystemService(KeyguardManager.class).isKeyguardLocked())
            .put("storageAvailable",storage);
        var display=a.getDisplay();
        if(display!=null){
            var mode=display.getMode();
            result.put("displayHz",mode.getRefreshRate()).put("displayWidth",mode.getPhysicalWidth())
                .put("displayHeight",mode.getPhysicalHeight()).put("densityDpi",a.getResources().getDisplayMetrics().densityDpi);
        }
        result.put("appMemoryKiB",new JSONObject(reading.breakdown()))
            .put("osThresholdBytes",reading.threshold()>0?reading.threshold():JSONObject.NULL)
            .put("ramSignal",PressureMonitor.fallback(input.memory().availableBytes(),reading.threshold(),input.memory().lowMemory()));
        result.put("thermal",input.thermal().name()).put("availableBytes",input.memory().availableBytes())
            .put("totalBytes",input.memory().totalBytes()).put("lowMemory",input.memory().lowMemory())
            .put("scanMs",input.end()-input.start()).put("workerNs",input.workerNanos()<0?JSONObject.NULL:input.workerNanos())
            .put("appPssKiB",input.pssKiB()>0?input.pssKiB():JSONObject.NULL);
        var journal=runtime.fieldRecovery();
        result.put("recoveryRehearsal",runtime.rehearsalResult()).put("journalRevision",journal.revision()).put("journalRecords",journal.records()).put("journal",journal.status().name()).put("interrupted",runtime.fieldInterrupted());
        var checks=new JSONObject();
        if(answers.length!=CASES.size())throw new IllegalArgumentException();
        for(int k=0;k<answers.length;k++)checks.put(CASES.get(k),STATES[answers[k]]);
        result.put("manual",checks);
        var denied=new JSONArray();
        for(var op:ReleaseGate.Operation.values())if(!ReleaseGate.permits(op))denied.put(op.name());
        result.put("disabled",denied);
        if(result.has("shell")&&!ShellSnapshot.fresh(shell,SystemClock.elapsedRealtime()))throw new IOException("Expired read");
        guard(budget);
        long finished=SystemClock.elapsedRealtime();
        ((App)a.getApplication()).readings.attach(result,finished);
        result.put("elapsedMs",finished);
        if(result.toString().length()>32768)throw new IOException("oversize");
        return result;
    }
    static String costSummary(JSONObject report)throws JSONException{
        var pss=report.getJSONArray("visibleAppPssKiB");
        var ms=report.getJSONArray("monitorAtMs");
        var cpu=report.getJSONArray("appProcessCpuPercentOneCore");
        var renderer=report.getJSONArray("sampleRenderer");
        if(pss.length()==0)return "";
        long sum=0;
        int count=0;
        double weighted=0;
        long duration=0;
        for(int i=0;i<pss.length();i++){
            if(!pss.isNull(i)){count++;sum+=pss.getLong(i);}
            if(i>0&&!cpu.isNull(i-1)){
                long delta=ms.getLong(i)-ms.getLong(i-1);
                weighted+=delta*cpu.getDouble(i-1);
                duration+=delta;
            }
        }
        return "\n"+renderer.getString(0)+" · "+(count==0?"PSS unknown":String.format(Locale.ROOT,
            "mean PSS %.1f MiB",sum/(count*1024.0)))+
            (duration==0||duration!=ms.getLong(ms.length()-1)-ms.getLong(0)?" · CPU unknown":
            String.format(Locale.ROOT," · app CPU %.2f%% of one core",weighted/duration));
    }
    static String summary(JSONObject o)throws JSONException{
        int tested=0,failed=0;
        for(var name:CASES){
            String s=o.getJSONObject("manual").getString(name);
            if(s.equals(STATES[1]))tested++;
            if(s.equals(STATES[2]))failed++;
        }
        return "Read-only field check  ·  Release blocked\n"+o.getString("brand")+" "+o.getString("model")
            +"  ·  API "+o.getInt("api")+"\nBuild "+o.getString("incremental")
            +"\nWireless read "+(o.has("shell")?"included":"missing · Inspect and rerun within 60s")+"  ·  Journal "+o.getString("journal")
            +"\nThermal "+o.getString("thermal")+"  ·  Available RAM "+o.getLong("availableBytes")/1048576+" MiB"
            +"\nAndroid RAM · "+o.getString("ramSignal")
            +(o.has("shell")?"\n"+o.getJSONObject("capabilities").getJSONObject("CPU").getString("reason"):"")
            +"\nApp PSS  ·  "+(o.isNull("appPssKiB")?"unknown":o.getLong("appPssKiB")/1024+" MiB (single sample)")
            +"\nMonitor · "+o.getString("monitorKind")+" · "+o.getJSONArray("visibleAppPssKiB").length()+" samples · "+o.getString("monitorState")
            +costSummary(o)
            +"\nManual observations  ·  "+tested+" OK  ·  "+failed+" problems  ·  "+(CASES.size()-tested-failed)+" pending"
            +"\nThis check cannot verify real-game performance or authorize changes.";
    }
}
