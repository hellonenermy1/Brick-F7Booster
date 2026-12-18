package com.brick.f7booster;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.os.Process;
import android.view.*;
import android.widget.*;
import f7.core.*;
import rikka.shizuku.Shizuku;
import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** User-triggered, offline diagnostics; no FGS, boot receiver, overlay or polling. */
public final class MainActivity extends Activity {
    private TextView report;
    private AndroidInventory.Snapshot inventory;
    private int inventoryOffset;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicLong generation=new AtomicLong();
    private Future<?> task;
    private volatile IReadService remote;
    private boolean bound;
    private boolean started;
    private PowerManager power;
    private volatile int thermal=PowerManager.THERMAL_STATUS_NONE;
    private boolean thermalKnown;
    private final PowerManager.OnThermalStatusChangedListener thermalListener=status->{thermal=status;thermalKnown=true;};
    private final Shizuku.OnBinderDeadListener dead=()->runOnUiThread(()->{
        cancelWork();remote=null;bound=false;report.setText(R.string.disconnected);
    });
    private final Shizuku.OnRequestPermissionResultListener permission=(code,result)->{
        if(code==7&&result==PackageManager.PERMISSION_GRANTED)connect();
        else report.setText(R.string.shizuku_denied);
    };
    private final Shizuku.UserServiceArgs serviceArgs=new Shizuku.UserServiceArgs(new ComponentName(BuildConfig.APPLICATION_ID,ReadService.class.getName())).daemon(false).processNameSuffix("diagnostics").tag("phase-a-read-only").version(BuildConfig.VERSION_CODE);
    private ServiceConnection connection;
    private ServiceConnection connectionFor(long expected){return new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder service){
            if(expected!=generation.get()||!started||!bound||isFinishing()||isDestroyed())return;
            remote=IReadService.Stub.asInterface(service);
            task=worker.submit(()->{
                try{
                    IReadService endpoint=remote;if(endpoint==null)return;
                    String token=endpoint.open();
                    if(expected!=generation.get()){endpoint.cancel(token);return;}
                    String text=endpoint.snapshot(token);
                    endpoint.cancel(token);
                    display(expected,text);
                }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
            });
        }
        @Override public void onServiceDisconnected(ComponentName name){if(expected==generation.get()){remote=null;bound=false;report.setText(R.string.disconnected);generation.incrementAndGet();}}
    };}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        power=getSystemService(PowerManager.class);
        var column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*getResources().getDisplayMetrics().density);column.setPadding(pad,pad,pad,pad);
        column.setOnApplyWindowInsetsListener((view,insets)->{var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());view.setPadding(pad+bars.left,pad+bars.top,pad+bars.right,pad+bars.bottom);return insets;});
        var title=new TextView(this);title.setText(R.string.title);title.setTextSize(24);column.addView(title);
        var scope=new TextView(this);scope.setText(R.string.scope);column.addView(scope);
        button(column,R.string.inspect,this::local);
        button(column,R.string.connect,this::connect);
        var reason=new TextView(this);reason.setText(R.string.inventory_reason);column.addView(reason);
        button(column,R.string.inventory,this::inventory);
        button(column,R.string.next_page,()->{if(inventory!=null&&!inventory.rows().isEmpty()){cancelWork();unbind();inventoryOffset=(inventoryOffset+50>=inventory.rows().size())?0:inventoryOffset+50;report.setText(AndroidInventory.page(inventory,inventoryOffset));}});
        button(column,R.string.cancel,()->{cancelWork();unbind();report.setText(R.string.canceled);});
        report=new TextView(this);report.setText(R.string.initial);report.setTextIsSelectable(true);report.setTextSize(16);column.addView(report);
        var scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(column);setContentView(scroll);
        Shizuku.addBinderDeadListener(dead);Shizuku.addRequestPermissionResultListener(permission);
    }
    private void button(LinearLayout column,int text,Runnable action){var b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());column.addView(b);}
    @Override protected void onStart(){super.onStart();started=true;try{power.addThermalStatusListener(getMainExecutor(),thermalListener);thermal=power.getCurrentThermalStatus();thermalKnown=true;}catch(RuntimeException e){thermalKnown=false;}}
    private void inventory(){
        cancelWork();unbind();long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var snapshot=AndroidInventory.collect(this);
                runOnUiThread(()->{if(expected==generation.get()&&started){inventory=snapshot;inventoryOffset=0;report.setText(AndroidInventory.page(snapshot,0));}});
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    private void local(){
        cancelWork();unbind();long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var memory=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(memory);
                File directory=new File(getNoBackupFilesDir(),"phase-a-journal");
                boolean fresh=directory.mkdir();
                var store=new Journal.Store(directory.toPath());if(fresh)store.initialize();
                var recovery=RecoveryStartup.inspect(store);
                String text=getString(R.string.local_report,Build.MODEL,Build.VERSION.SDK_INT,Boolean.toString(Process.myUid()/100000==0),memory.availMem/1048576,memory.totalMem/1048576,Boolean.toString(memory.lowMemory),thermalKnown?Integer.toString(thermal):"UNKNOWN",Boolean.toString(getSystemService(KeyguardManager.class).isKeyguardLocked()),recovery.status().name());
                display(expected,text);
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    private void connect(){
        cancelWork();unbind();
        try{
            if(!Shizuku.pingBinder()){report.setText(R.string.shizuku_unavailable);return;}
            if(Process.myUid()/100000!=0||Shizuku.getUid()!=2000||Shizuku.getVersion()<13){report.setText(R.string.shizuku_root);return;}
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){Shizuku.requestPermission(7);return;}
            report.setText(R.string.connecting);bound=true;connection=connectionFor(generation.get());Shizuku.bindUserService(serviceArgs,connection);
        }catch(RuntimeException e){bound=false;report.setText(getString(R.string.error_report,e.getClass().getSimpleName()));}
    }
    private void display(long expected,String text){runOnUiThread(()->{if(generation.get()==expected&&!isFinishing()&&!isDestroyed())report.setText(text);});}
    private void cancelWork(){
        generation.incrementAndGet();if(task!=null)task.cancel(true);
        // Removing the service closes its lane; no Binder wait on the UI thread.
    }
    private void unbind(){ServiceConnection old=connection;connection=null;if(bound&&old!=null){bound=false;try{Shizuku.unbindUserService(serviceArgs,old,true);}catch(RuntimeException ignored){/* binder may be dead */}}remote=null;}
    @Override protected void onStop(){started=false;cancelWork();unbind();try{power.removeThermalStatusListener(thermalListener);}catch(RuntimeException ignored){/* unavailable */}thermalKnown=false;super.onStop();}
    @Override protected void onDestroy(){Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(permission);worker.shutdownNow();super.onDestroy();}
}
