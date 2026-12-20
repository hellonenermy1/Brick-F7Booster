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
    private final WindowReview windows=new WindowReview();
    private TextView windowStatus;
    private final Runnable stopReview=()->endReview();
    private void endReview(){
        windows.end(SystemClock.elapsedRealtime());
        windowStatus.removeCallbacks(stopReview);
        windowStatus.setText(windows.summary());
    }
    private void beginReview(){
        windowStatus.removeCallbacks(stopReview);
        windows.begin(SystemClock.elapsedRealtime(),isInMultiWindowMode(),isInPictureInPictureMode());
        windowStatus.setText(windows.summary());
        windowStatus.postDelayed(stopReview,60000);
    }
    private boolean localSnapshot;
    private TextView report;
    private ScrollView scroll;
    private AlertDialog appPicker;
    private void dismissPicker(){
        if(appPicker!=null){appPicker.dismiss();appPicker=null;}
    }
    private TextView recoveryStatus;
    private volatile SafetyRuntime.Preview selected;
    private boolean receivers;
    private final BroadcastReceiver changes=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent intent){SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.invalidate("Package/profile/screen changed");selected=null;inventory=null;dismissPicker();
        if(!localSnapshot || !"package".equals(intent.getScheme())){
            cancelWork();unbind();report.setText(R.string.invalidated);
        }
        updateStatus();}};
    private AndroidInventory.Snapshot inventory;
    private int inventoryOffset;
    private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8),r->new Thread(r,"f7-ui-worker"),new ThreadPoolExecutor.DiscardOldestPolicy());
    private final AtomicLong generation=new AtomicLong();
    private Future<?> task;
    private volatile IReadService remote;
    private boolean bound;
    private volatile boolean started;
    private PowerManager power;
    private volatile int thermal=PowerManager.THERMAL_STATUS_NONE;
    private boolean thermalKnown;
    private final PowerManager.OnThermalStatusChangedListener thermalListener=status->{thermal=status;thermalKnown=true;if(status>=PowerManager.THERMAL_STATUS_MODERATE)stopPressure(R.string.pressure_thermal);SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.observe();updateStatus();};
    private final Shizuku.OnBinderDeadListener dead=()->runOnUiThread(()->{
        cancelWork();remote=null;bound=false;SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.invalidate("Binder died");report.setText(R.string.disconnected);updateStatus();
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
        
        var title=new TextView(this);title.setText(R.string.title);title.setTextSize(24);column.addView(title);
        var scope=new TextView(this);scope.setText(R.string.scope);column.addView(scope);
        recoveryStatus=new TextView(this);recoveryStatus.setText(R.string.recovery_checking);
        button(column,R.string.pressure_toggle,this::togglePressure);
        pressureStatus=new TextView(this);
        pressureStatus.setText(R.string.pressure_hint);
        pressureStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(pressureStatus);
        windowStatus=new TextView(this);
        windowStatus.setText(R.string.window_explain);
        windowStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(windowStatus);
        button(column,R.string.window_check,()->{if(windows.active())endReview();else beginReview();});
        button(column,R.string.cleanup_check,()->{var window=InterruptionGuard.window(this);runtimeTask(r->InterruptionGuard.report(this,window));});
        button(column,R.string.review_candidate,()->pick(R.string.review_candidate));
        button(column,R.string.choose_game,()->pick(R.string.choose_game));
        button(column,R.string.start_session,this::startSession);
        button(column,R.string.end_session,()->{SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.end("User ended");updateStatus();});
        button(column,R.string.recovery_review,()->runtimeTask(r->r.review()));
        button(column,R.string.acknowledge,()->runtimeTask(r->{r.acknowledgeInterrupted();return r.review();}));
        button(column,R.string.protect_app,()->pick(R.string.protect_app));
        button(column,R.string.capability_matrix,()->runtimeTask(r->r.capabilityReport()));
        button(column,R.string.live_safety,()->runtimeTask(r->{if(selected==null)return getString(R.string.choose_first);var snapshot=r.safety(selected.game());StringBuilder out=new StringBuilder();for(var item:snapshot.signals(SystemClock.elapsedRealtime()).entrySet())out.append(item.getKey()).append(": ").append(item.getValue().state()).append(" · ").append(item.getValue().source()).append('\n');return out.toString();}));
        button(column,R.string.inspect,this::local);
        button(column,R.string.connect,this::connect);
        var reason=new TextView(this);reason.setText(R.string.inventory_reason);column.addView(reason);
        button(column,R.string.inventory,this::inventory);
        button(column,R.string.next_page,()->{if(inventory!=null&&!inventory.rows().isEmpty()){cancelWork();unbind();inventoryOffset=(inventoryOffset+50>=inventory.rows().size())?0:inventoryOffset+50;report.setText(AndroidInventory.page(inventory,inventoryOffset));}});
        button(column,R.string.cancel,()->{cancelWork();unbind();report.setText(R.string.canceled);});
        report=new TextView(this);report.setText(R.string.initial);report.setTextIsSelectable(true);report.setTextSize(16);column.addView(report);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(column);
        var outer=new LinearLayout(this);outer.setOrientation(LinearLayout.VERTICAL);outer.setPadding(pad,pad,pad,pad);
        outer.setOnApplyWindowInsetsListener((view,insets)->{var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());view.setPadding(pad+bars.left,pad+bars.top,pad+bars.right,pad+bars.bottom);return insets;});
        outer.addView(recoveryStatus,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));
        outer.addView(scroll,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,0,1f));setContentView(outer);
        Shizuku.addBinderDeadListener(dead);Shizuku.addRequestPermissionResultListener(permission);
    }
    private void button(LinearLayout column,int text,Runnable action){var b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());column.addView(b);}
    @Override protected void onStart(){super.onStart();started=true;
        var packages=new IntentFilter();packages.addAction(Intent.ACTION_PACKAGE_ADDED);packages.addAction(Intent.ACTION_PACKAGE_REMOVED);packages.addAction(Intent.ACTION_PACKAGE_CHANGED);packages.addAction(Intent.ACTION_PACKAGE_REPLACED);packages.addDataScheme("package");registerReceiver(changes,packages,Context.RECEIVER_NOT_EXPORTED);
        var screen=new IntentFilter(Intent.ACTION_SCREEN_OFF);screen.addAction(Intent.ACTION_MANAGED_PROFILE_ADDED);screen.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);registerReceiver(changes,screen,Context.RECEIVER_NOT_EXPORTED);receivers=true;
        worker.submit(()->{try{SafetyRuntime r=((App)getApplication()).runtime();r.observer(started?this::updateStatus:null);r.visible(started);updateStatus();}catch(Exception e){runOnUiThread(()->recoveryStatus.setText(getString(R.string.error_report,e.getClass().getSimpleName())));}});try{power.addThermalStatusListener(getMainExecutor(),thermalListener);thermal=power.getCurrentThermalStatus();thermalKnown=true;}catch(RuntimeException e){thermalKnown=false;}}
    private void inventory(){
        cancelWork();unbind();long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var snapshot=AndroidInventory.collect(this);
                runOnUiThread(()->{if(expected==generation.get()&&started){inventory=snapshot;inventoryOffset=0;report.setText(AndroidInventory.page(snapshot,0));}});
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    interface RuntimeAction {String run(SafetyRuntime runtime)throws Exception;}
    private void runtimeTask(RuntimeAction action){
        cancelWork();unbind();long expected=generation.incrementAndGet();
        task=worker.submit(()->{try{SafetyRuntime r=((App)getApplication()).runtime();display(expected,action.run(r));updateStatus();}catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));updateStatus();}});
    }
    private void updateStatus(){runOnUiThread(()->{SafetyRuntime r=((App)getApplication()).existingRuntime();if(recoveryStatus!=null&&r!=null&&!isDestroyed())recoveryStatus.setText(r.status());});}
    private void pick(@androidx.annotation.StringRes int action){
        cancelWork();unbind();long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var budget=new Budget(SystemClock.elapsedRealtime());
                var snapshot=AndroidInventory.collect(this);
                var list=snapshot.rows().stream().filter(row->!Thread.currentThread().isInterrupted()
                    && budget.remaining(SystemClock.elapsedRealtime())>0 && row.identity().isPresent()
                    && !row.pkg().equals(BuildConfig.APPLICATION_ID)
                    && (action==R.string.review_candidate || getPackageManager().getLaunchIntentForPackage(row.pkg())!=null))
                    .toArray(AndroidInventory.Row[]::new);
                boolean partial=!snapshot.complete() || budget.remaining(SystemClock.elapsedRealtime())==0;
                String[] labels=new String[list.length];
                for(int i=0;i<list.length;i++)labels[i]=list[i].pkg();
                runOnUiThread(()->{
                    if(!started||expected!=generation.get())return;
                    if(list.length==0){report.setText(R.string.no_candidates);return;}
                    dismissPicker();
                    appPicker=new AlertDialog.Builder(this).setTitle(action).setItems(labels,(dialog,index)->{
                        if(!started || expected!=generation.get())return;
                        var pinned=list[index].identity().orElseThrow();
                        runtimeTask(r->{
                            CleanupReview.requireSame(this,pinned);
                            if(action==R.string.review_candidate){
                                var current=selected;
                                return CleanupReview.inspect(this,r,pinned,current==null?null:current.game());
                            }
                            if(action==R.string.protect_app){
                                r.protect(pinned);
                                return getString(R.string.protected_saved,pinned.pkg());
                            }
                            if(action!=R.string.choose_game)throw new SecurityException();
                            var next=r.preview(pinned.pkg());
                            if(!next.game().equals(pinned))throw new SecurityException("Changed game");
                            selected=next;
                            return getString(R.string.game_selected,pinned.pkg());
                        });
                    }).setNegativeButton(android.R.string.cancel,null).show();
                    if(partial)appPicker.setTitle(getString(R.string.partial_list,getString(action)));
                });
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    private void startSession(){
        if(selected==null){report.setText(R.string.choose_first);return;}
        var preview=selected;
        new AlertDialog.Builder(this).setTitle(R.string.start_session).setMessage(getString(R.string.confirm_session,preview.game().pkg())).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(dialog,which)->runtimeTask(r->{r.beginReadOnly(preview);return r.status();})).show();
    }
    private TextView pressureStatus;
    private AdaptiveScan monitor;
    private long monitorStart;
    private final Runnable nextSample=this::samplePressure;
    private final Runnable timeoutSample=()->stopPressure(R.string.pressure_timeout);
    private void stopPressure(int message){
        if(monitor==null)return;
        monitor=null;
        pressureStatus.removeCallbacks(nextSample);
        pressureStatus.removeCallbacks(timeoutSample);
        generation.incrementAndGet();
        if(task!=null)task.cancel(true);
        if(message!=0)pressureStatus.setText(message);
    }
    private void togglePressure(){
        if(monitor!=null){stopPressure(R.string.pressure_stopped);return;}
        cancelWork();
        unbind();
        monitor=new AdaptiveScan(false);
        monitorStart=SystemClock.elapsedRealtime();
        pressureStatus.setText(R.string.pressure_starting);
        samplePressure();
    }
    private void samplePressure(){
        if(monitor==null)return;
        long now=SystemClock.elapsedRealtime();
        if(!started||!hasWindowFocus()||isInMultiWindowMode()||isInPictureInPictureMode()
                ||now-monitorStart>=7200000||getSystemService(KeyguardManager.class).isKeyguardLocked()){
            stopPressure(R.string.pressure_stopped);return;
        }
        var run=monitor;
        var budget=new Budget(now);
        long expected=generation.get();
        pressureStatus.postDelayed(timeoutSample,5000);
        task=worker.submit(()->{
            try{
                var sample=PressureMonitor.sample(this,budget,thermalKnown?thermal:-1);
                runOnUiThread(()->{
                    if(!started||expected!=generation.get()||run!=monitor)return;
                    pressureStatus.removeCallbacks(timeoutSample);
                    long end=SystemClock.elapsedRealtime();
                    if(budget.remaining(end)==0){stopPressure(R.string.pressure_timeout);return;}
                    var plan=run.accept(sample.input(),end);
                    pressureStatus.setText(sample.describe(plan));
                    if(plan.seconds()>0)pressureStatus.postDelayed(nextSample,plan.seconds()*1000L);
                    else stopPressure(0);
                });
            }catch(RuntimeException failure){
                runOnUiThread(()->{if(run==monitor)stopPressure(R.string.pressure_timeout);});
            }
        });
    }
    private void local(){
        cancelWork();unbind();localSnapshot=true;long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var memory=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(memory);
                SafetyRuntime owner=((App)getApplication()).runtime();
                String recovery=owner.status();
                String text=getString(R.string.local_report,Build.MODEL,Build.VERSION.SDK_INT,Boolean.toString(Process.myUid()/100000==0),memory.availMem/1048576,memory.totalMem/1048576,Boolean.toString(memory.lowMemory),thermalKnown?Integer.toString(thermal):"UNKNOWN",Boolean.toString(getSystemService(KeyguardManager.class).isKeyguardLocked()),recovery);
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
    private void display(long expected,String text){
        runOnUiThread(()->{
            if(expected!=generation.get() || !started || isFinishing() || isDestroyed())return;
            report.setText(text);
            report.post(()->{
                if(started && expected==generation.get())scroll.smoothScrollTo(0,report.getTop());
            });
        });
    }
    private void cancelWork(){
        stopPressure(R.string.pressure_stopped);
        localSnapshot=false;
        generation.incrementAndGet();if(task!=null)task.cancel(true);worker.purge();
        // Removing the service closes its lane; no Binder wait on the UI thread.
    }
    private void unbind(){ServiceConnection old=connection;connection=null;if(bound&&old!=null){bound=false;try{Shizuku.unbindUserService(serviceArgs,old,true);}catch(RuntimeException ignored){/* binder may be dead */}}remote=null;}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus){windows.focusLost(SystemClock.elapsedRealtime());interruptSession();}}
    @Override public void onMultiWindowModeChanged(boolean active,android.content.res.Configuration config){super.onMultiWindowModeChanged(active,config);if(active){windows.multiWindow(SystemClock.elapsedRealtime());interruptSession();}}
    @Override public void onPictureInPictureModeChanged(boolean active,android.content.res.Configuration config){super.onPictureInPictureModeChanged(active,config);if(active){windows.picture(SystemClock.elapsedRealtime());interruptSession();}}
    private void interruptSession(){stopPressure(R.string.pressure_stopped);if(windows.active())windowStatus.setText(windows.summary());SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.invalidate("Window interrupted");}
    @Override protected void onStop(){started=false;if(windows.active())endReview();dismissPicker();SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null){r.observer(null);r.visible(false);}if(receivers){unregisterReceiver(changes);receivers=false;}cancelWork();unbind();try{power.removeThermalStatusListener(thermalListener);}catch(RuntimeException ignored){/* unavailable */}thermalKnown=false;super.onStop();}
    @Override protected void onDestroy(){Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(permission);worker.shutdownNow();super.onDestroy();}
}
