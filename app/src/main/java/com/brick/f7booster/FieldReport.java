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
import rikka.shizuku.Shizuku;

/** One foreground observation. No inventory, raw shell output or persistent device identifier. */
final class FieldReport {
    static final List<String> CASES=List.of("WhatsApp","Instagram","Discord","Telegram","Snapchat","Gmail",
        "Hush","AdGuard","Spotify local","Spotify cast","Call","Download","Navigation","Screen lock",
        "Split screen","Picture in picture","Notification shade","Shizuku revocation","Shizuku restart","Recovery review");
    static final String[] STATES={"Untested","Observed OK","Problem","Unavailable"};
    private FieldReport(){}
    private static String hash(byte[] bytes)throws Exception{
        var out=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    private static void guard(Budget budget){
        if(Thread.currentThread().isInterrupted()||budget.remaining(SystemClock.elapsedRealtime())==0)
            throw new java.util.concurrent.CancellationException();
    }
    record Shell(long at,Map<String,String> sources){}
    static Shell parse(String raw,long at){
        if(raw==null||raw.length()>4096||at<0||!raw.startsWith("Shizuku read-only sources\n")
                ||!raw.endsWith("\nMutations: DISABLED"))return null;
        var values=new TreeMap<String,String>();
        for(String row:raw.split("\n"))for(String name:List.of("SHELL_UID","MEMORY","CPU_PSI","MEMORY_PSI","IO_PSI")){
            if(!row.startsWith(name+": "))continue;
            String status=row.substring(name.length()+2);
            if(!Set.of("SUPPORTED","UNVERIFIED","UNAVAILABLE","DENIED").contains(status)
                    ||values.put(name,status)!=null)return null;
        }
        return values.size()==5&&"SUPPORTED".equals(values.get("SHELL_UID"))?new Shell(at,Map.copyOf(values)):null;
    }
    static boolean fresh(Shell shell,long now){
        return shell!=null&&now>=shell.at()&&now-shell.at()<=60000;
    }
    static JSONObject capture(Activity a,SafetyRuntime runtime,Shell shell,int[] answers,Budget budget)throws Exception{
        guard(budget);
        var result=new JSONObject().put("schema",1).put("phase","F1").put("release","BLOCKED")
            .put("app",BuildConfig.APPLICATION_ID).put("version",BuildConfig.VERSION_CODE)
            .put("capturedUtcMs",System.currentTimeMillis()).put("model",Build.MODEL).put("brand",Build.BRAND)
            .put("device",Build.DEVICE).put("api",Build.VERSION.SDK_INT).put("incremental",Build.VERSION.INCREMENTAL)
            .put("firmwareHash",hash(Build.FINGERPRINT.getBytes(StandardCharsets.UTF_8)))
            .put("emulatorHint",Build.FINGERPRINT.contains("generic")||Build.HARDWARE.contains("ranchu")
                    ||Build.MODEL.contains("sdk_gphone")||Build.HARDWARE.contains("goldfish"));
        try(var input=new FileInputStream(a.getApplicationInfo().sourceDir)){
            byte[] apk=input.readNBytes(3145729);
            if(apk.length==0||apk.length>=3145728)throw new IOException("unqualified package size");
            result.put("apkSha256",hash(apk));
        }
        result.put("signer",AndroidIdentity.resolve(a,BuildConfig.APPLICATION_ID).cert());
        guard(budget);
        var capabilities=CapabilityMatrix.collect(a);
        var matrix=new JSONObject();
        for(var key:Capabilities.Key.values()){
            var o=capabilities.get(key);
            matrix.put(key.name(),new JSONObject().put("status",o.status().name()).put("atMs",o.at())
                .put("reason",o.reason()));
        }
        result.put("capabilities",matrix);
        var power=a.getSystemService(PowerManager.class);
        var battery=a.getSystemService(BatteryManager.class);
        int percent=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        result.put("batteryPercent",percent>=0&&percent<=100?percent:JSONObject.NULL)
            .put("charging",battery.isCharging()).put("interactive",power.isInteractive())
            .put("locked",a.getSystemService(KeyguardManager.class).isKeyguardLocked())
            .put("storageAvailable",new StatFs(a.getNoBackupFilesDir().getAbsolutePath()).getAvailableBytes());
        var display=a.getDisplay();
        if(display!=null){
            var mode=display.getMode();
            result.put("displayHz",mode.getRefreshRate()).put("displayWidth",mode.getPhysicalWidth())
                .put("displayHeight",mode.getPhysicalHeight()).put("densityDpi",a.getResources().getDisplayMetrics().densityDpi);
        }
        int heat=-1;
        try{heat=power.getCurrentThermalStatus();}catch(RuntimeException unknown){/* unsupported */}
        var input=PressureMonitor.sample(a,budget,heat).input();
        result.put("thermal",input.thermal().name()).put("availableBytes",input.memory().availableBytes())
            .put("totalBytes",input.memory().totalBytes()).put("lowMemory",input.memory().lowMemory())
            .put("scanMs",input.end()-input.start()).put("workerNs",input.workerNanos()<0?JSONObject.NULL:input.workerNanos())
            .put("appPssKiB",input.pssKiB()>0?input.pssKiB():JSONObject.NULL);
        var journal=runtime.fieldRecovery();
        result.put("journal",journal.status().name()).put("interrupted",runtime.fieldInterrupted());
        var checks=new JSONObject();
        if(answers.length!=CASES.size())throw new IllegalArgumentException();
        for(int k=0;k<answers.length;k++)checks.put(CASES.get(k),STATES[answers[k]]);
        result.put("manual",checks);
        var denied=new JSONArray();
        for(var op:ReleaseGate.Operation.values())if(!ReleaseGate.permits(op))denied.put(op.name());
        result.put("disabled",denied);
        long now=SystemClock.elapsedRealtime();
        if(fresh(shell,now)&&capabilities.get(Capabilities.Key.SHIZUKU).status()==Capabilities.Status.SUPPORTED
                &&capabilities.get(Capabilities.Key.SHELL_UID).status()==Capabilities.Status.SUPPORTED){
            try{
                if(Shizuku.pingBinder()&&Shizuku.getUid()==2000&&Shizuku.getVersion()>=13)
                    result.put("shell",new JSONObject().put("api",Shizuku.getVersion()).put("uid",2000)
                        .put("atMs",shell.at()).put("sources",new JSONObject(shell.sources())));
            }catch(RuntimeException lost){/* no current service evidence */}
        }
        guard(budget);
        result.put("elapsedMs",SystemClock.elapsedRealtime());
        if(result.toString().length()>32768)throw new IOException("oversize");
        return result;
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
            +"\nShizuku read "+(o.has("shell")?"observed":"unverified")+"  ·  Journal "+o.getString("journal")
            +"\nThermal "+o.getString("thermal")+"  ·  Available RAM "+o.getLong("availableBytes")/1048576+" MiB"
            +"\nManual observations  ·  "+tested+" OK  ·  "+failed+" problems  ·  "+(CASES.size()-tested-failed)+" pending"
            +"\nThis check cannot verify real-game performance or authorize changes.";
    }
}
