package com.brick.f7booster;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.os.Process;
import android.view.*;
import android.widget.*;
import f7.core.*;
import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** User-triggered, offline diagnostics; short pairing and frame tests only. */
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
    final BroadcastReceiver changes=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent intent){SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.invalidate("Package/profile/screen changed");recentShell=null;refreshMetrics();pendingField=null;selected=null;current=null;refreshHero();inventory=null;dismissPicker();
        // Package invalidation still clears identity and wireless evidence above.
        // A visible, process-only short check has no package selection or write authority.
        boolean packageChange="package".equals(intent.getScheme());
        if(packageChange&&monitor!=null&&monitor.quick()){
            monitor.packageChanged();
        }else if(!localSnapshot||!packageChange){
            stopPressure(R.string.pressure_stopped,"DEVICE_CHANGE");
            cancelWork();report.setText(R.string.invalidated);
        }
        if(page==1)reloadGames();
        updateStatus();}};
    private AndroidInventory.Snapshot inventory;
    private int inventoryOffset;
    private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8),r->new Thread(r,"f7-ui-worker"),new ThreadPoolExecutor.DiscardOldestPolicy());
    private final AtomicLong generation=new AtomicLong();
    private Future<?> task;
    private volatile boolean started;
    private PowerManager power;
    private volatile int thermal=PowerManager.THERMAL_STATUS_NONE;
    private volatile boolean thermalKnown;
    private final PowerManager.OnThermalStatusChangedListener thermalListener=status->{thermal=status;thermalKnown=true;if(status>=PowerManager.THERMAL_STATUS_MODERATE)stopPressure(R.string.pressure_thermal);SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.observe();updateStatus();};
    private volatile ShellSnapshot recentShell;
    private final int[] observations=new int[FieldReport.CASES.size()];
    private String pendingField;
    private long fieldTime;
    private boolean choosingDestination;
    private void observeCases(){
        String[] choices=new String[observations.length];
        for(int k=0;k<choices.length;k++)choices[k]=FieldReport.CASES.get(k)+"  ·  "+FieldReport.STATES[observations[k]];
        appPicker=new AlertDialog.Builder(this).setTitle(R.string.field_manual)
            .setItems(choices,(dialog,index)->{
                appPicker=new AlertDialog.Builder(this).setTitle(FieldReport.CASES.get(index))
                    .setSingleChoiceItems(FieldReport.STATES,observations[index],(d,which)->{
                        observations[index]=which;
                        pendingField=null;
                        d.dismiss();
                        observeCases();
                    }).setNegativeButton(android.R.string.cancel,null).show();
            }).setPositiveButton(android.R.string.ok,null).show();
    }
    private void captureField(){
        cancelWork();
        pendingField=null;
        long expected=generation.get();
        var budget=new Budget(SystemClock.elapsedRealtime());
        int[] answers=observations.clone();
        var shell=recentShell;

        var window=InterruptionGuard.window(this);
        report.setText(R.string.field_busy);
        task=worker.submit(()->{
            try{
                var runtime=((App)getApplication()).runtime();
                var data=FieldReport.capture(this,runtime,shell,answers,budget);
                data.put("diagnosticWindowAtTap",window.name());
                String summary=FieldReport.summary(data);
                String json=data.toString(2);
                runOnUiThread(()->{
                    if(!started||expected!=generation.get())return;
                    if(budget.remaining(SystemClock.elapsedRealtime())==0){report.setText(R.string.field_again);return;}
                    pendingField=json;fieldTime=SystemClock.elapsedRealtime();
                    report.setText(summary);
                    appPicker=new AlertDialog.Builder(this).setTitle(R.string.field_preview)
                        .setMessage(summary+"\n\n"+getString(R.string.field_notice))
                        .setNegativeButton(android.R.string.cancel,null)
                        .setNeutralButton(R.string.field_view,(d,i)->display(expected,json))
                        .setPositiveButton(R.string.field_save,(d,i)->saveField()).show();
                });
            }catch(Exception failure){display(expected,getString(R.string.error_report,failure.getClass().getSimpleName()));}
        });
    }
    @SuppressWarnings("deprecation")
    private void saveField(){
        if(pendingField==null||SystemClock.elapsedRealtime()-fieldTime>300000){
            pendingField=null;report.setText(R.string.field_again);return;
        }
        try{
            choosingDestination=true;
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE,"Brick-F7-field.json"),62);
        }catch(ActivityNotFoundException missing){choosingDestination=false;report.setText(R.string.export_failed);}
    }
    private GameBook book;
    private SharedPreferences preferences;
    private volatile GameBook.Entry current;
    private final LinearLayout[] pages=new LinearLayout[5];
    private final Button[] nav=new Button[5];
    private TextView hero,bridge;
    private int page,ink,muted,base,panel,accent,contrast;
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private android.graphics.drawable.GradientDrawable surface(int color,int radius){
        var shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(dp(radius));return shape;
    }
    private LinearLayout stack(){
        var layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView line(LinearLayout parent,String text,int size,int color){
        var v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(dp(4),dp(9),dp(4),dp(9));v.setLineSpacing(dp(2),1);
        parent.addView(v);return v;
    }
    private void heading(LinearLayout parent,String text){
        var t=line(parent,text,19,ink);t.setPadding(dp(3),dp(18),0,dp(11));t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setAccessibilityHeading(true);
    }
    private Button control(String label,Runnable action){
        var b=new Button(this);
        b.setStateListAnimator(null);b.setText(label);b.setTextColor(ink);b.setTextSize(15);b.setAllCaps(false);
        b.setMinHeight(dp(50));b.setMinimumHeight(dp(50));b.setPadding(dp(14),dp(10),dp(14),dp(10));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x4464abbd),surface(panel,14),null));
        b.setOnClickListener(v->action.run());return b;
    }
    private void button(LinearLayout parent,@androidx.annotation.StringRes int text,Runnable action){
        var params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(8);
        var b=control(getString(text),action);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setCompoundDrawablesRelative(null,null,icon(R.drawable.orbit_arrow,muted,17),null);
        b.setCompoundDrawablePadding(dp(8));
        parent.addView(b,params);
    }
    private TextView systemCpu,gpuClock,batteryLevel,metricHint;
    private TextView metric(LinearLayout strip,String label){
        var slot=stack();
        slot.setPadding(dp(3),dp(4),dp(3),dp(4));
        var params=new LinearLayout.LayoutParams(0,-2,1);
        strip.addView(slot,params);
        var title=line(slot,label,11,muted);
        title.setGravity(Gravity.CENTER);title.setPadding(0,dp(4),0,dp(3));
        var value=line(slot,"—",14,ink);
        value.setGravity(Gravity.CENTER);value.setPadding(0,0,0,dp(4));
        value.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return value;
    }
    private void refreshMetrics(){
        if(systemCpu==null)return;
        long now=SystemClock.elapsedRealtime();
        systemCpu.setText(DeviceTiles.cpu(recentShell,now));
        gpuClock.setText(DeviceTiles.gpu(recentShell,now));
        if(ShellSnapshot.fresh(recentShell,now)&&!recentShell.gpu().busy().isEmpty())
            metricHint.setText(getString(R.string.gpu_busy_hint,recentShell.gpu().busy()));
        else metricHint.setText(!ShellSnapshot.fresh(recentShell,now)?R.string.metric_help:
            recentShell.preview()!=null?R.string.metric_compare:recentShell.gpu().source()==GpuClock.Source.DEVFREQ?R.string.metric_driver:R.string.metric_fresh);
    }
    private OrbitDial dial;
    private TextView freeRam,ramContext,heat;
    private long sampleId;
    private final int[] symbols={R.drawable.orbit_home,R.drawable.orbit_games,R.drawable.orbit_protect,R.drawable.orbit_history,R.drawable.orbit_settings};
    private android.graphics.drawable.Drawable icon(@androidx.annotation.DrawableRes int id,int color,int size){
        var image=java.util.Objects.requireNonNull(getDrawable(id)).mutate();
        image.setTint(color);image.setBounds(0,0,dp(size),dp(size));return image;
    }
    private LinearLayout row(LinearLayout parent){
        var r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBaselineAligned(false);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
    }
    private void header(LinearLayout outer){
        var top=row(outer);
        var brand=line(top,getString(R.string.title),18,ink);
        brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        brand.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_brick,0,0,0);
        brand.setCompoundDrawablePadding(dp(10));
        brand.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        var badge=line(top,"READ ONLY",10,accent);
        badge.setLetterSpacing(.09f);badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(10),dp(6),dp(10),dp(6));
        badge.setBackground(surface(panel,20));
    }
    private void dashboard(LinearLayout home){
        var card=row(home);
        card.setPadding(dp(14),dp(12),dp(12),dp(12));
        var gradient=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xffe4e0ff,0xffb6adff});
        gradient.setCornerRadius(dp(25));card.setBackground(gradient);
        var details=stack();card.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        var label=line(details,"AVAILABLE RAM",11,0xff353155);
        label.setLetterSpacing(.10f);label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        freeRam=line(details,"—",32,0xff18172d);
        freeRam.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);freeRam.setPadding(dp(3),0,0,0);
        ramContext=line(details,getString(R.string.reading_device),12,0xff393651);
        heat=line(details,"",13,0xff252245);
        heat.setPadding(dp(4),0,0,dp(5));
        dial=new OrbitDial(this);
        card.addView(dial,new LinearLayout.LayoutParams(dp(98),dp(98)));
        card.setOnClickListener(v->readDashboard());
        card.setFocusable(true);
        card.setContentDescription("Refresh device snapshot");
        var metrics=row(home);metrics.setBackground(surface(panel,17));
        ((LinearLayout.LayoutParams)metrics.getLayoutParams()).topMargin=dp(10);
        systemCpu=metric(metrics,"System CPU");gpuClock=metric(metrics,"GPU clock");batteryLevel=metric(metrics,"Battery");
        metricHint=line(home,"",12,muted);
        metricHint.setPadding(dp(4),dp(7),dp(4),0);
        metricHint.setOnClickListener(v->{
            var snap=recentShell;
            if(ShellSnapshot.fresh(snap,SystemClock.elapsedRealtime())&&!snap.gpu().audit().isEmpty()){
                var dialog=new AlertDialog.Builder(this).setTitle("GPU diagnostics").setMessage(snap.gpu().details())
                    .setPositiveButton(android.R.string.ok,null).show();
                TextView message=dialog.findViewById(android.R.id.message);
                if(message!=null)message.setTextIsSelectable(true);
            }
        });
        metrics.setFocusable(true);
        metrics.setOnClickListener(v->{
            if(!pairedHere()){scroll.smoothScrollTo(0,bridge.getTop());bridge.setText(R.string.not_paired);}
            else inspectAuto();
        });
        var actions=row(home);actions.setPadding(0,dp(12),0,dp(6));
        tile(actions,R.string.field_run,R.drawable.orbit_phone,this::captureField,true);
        tile(actions,R.string.quick_memory,R.drawable.orbit_pulse,()->startMonitor(true),false);
    }
    private void tile(LinearLayout parent,@androidx.annotation.StringRes int label,@androidx.annotation.DrawableRes int image,Runnable action,boolean main){
        var b=control(getString(label),action);
        b.setMinHeight(dp(80));b.setTextSize(14);
        b.setPadding(dp(6),dp(12),dp(6),dp(12));
        b.setCompoundDrawables(null,icon(image,main?contrast:accent,23),null,null);
        b.setCompoundDrawablePadding(dp(6));
        if(main){b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33555555),surface(accent,19),null));b.setTextColor(contrast);}
        var params=new LinearLayout.LayoutParams(0,-1,1);
        if(main)params.setMarginEnd(dp(10));
        parent.addView(b,params);
    }
    private void readDashboard(){
        long id=++sampleId;
        dial.reading(-1);freeRam.setText(R.string.empty_ram);ramContext.setText(getString(R.string.reading_device));heat.setText("");
        worker.execute(()->{
            var m=new ActivityManager.MemoryInfo();
            try{getSystemService(ActivityManager.class).getMemoryInfo(m);}catch(RuntimeException unavailable){m.totalMem=0;}
            int percent=OrbitDial.percentage(m.availMem,m.totalMem);
            String time=android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date());
            String level;
            try{level=switch(power.getCurrentThermalStatus()){
                case PowerManager.THERMAL_STATUS_NONE->"Normal";case PowerManager.THERMAL_STATUS_LIGHT->"Light";case PowerManager.THERMAL_STATUS_MODERATE->"Moderate";case PowerManager.THERMAL_STATUS_SEVERE->"Severe";
                case PowerManager.THERMAL_STATUS_CRITICAL->"Critical";case PowerManager.THERMAL_STATUS_EMERGENCY->"Emergency";case PowerManager.THERMAL_STATUS_SHUTDOWN->"Shutdown";default->"Unknown";};
            }catch(RuntimeException unavailable){level="Unknown";}
            String charge=DeviceTiles.battery(this);
            String thermalText="Thermal · "+level;
            String value=percent<0?"—":String.format(java.util.Locale.getDefault(),"%.2f GiB",m.availMem/1073741824.0);
            runOnUiThread(()->{
                if(!started||id!=sampleId||isDestroyed())return;
                batteryLevel.setText(charge);freeRam.setText(value);dial.reading(percent);
                String detail=percent<0?"RAM unavailable · Retry":time+"  ·  Tap to refresh";
                ramContext.setText(detail);heat.setText(thermalText);
                ((View)dial.getParent()).setContentDescription("Available RAM "+value+(percent<0?"":", "+percent+" percent")+", "+thermalText+", "+detail);
            });
        });
    }
    private void choosePage(int which){
        if(which!=page){showPorts(false);cancelWork();report.setText("");}
        if(which<0||which>=pages.length)which=0;
        if(which!=2)inventory=null;
        if(page!=0&&which!=page)pages[page].removeAllViews();
        if(which!=0&&pages[which].getChildCount()==0)buildTab(which);
        page=which;
        for(int i=0;i<pages.length;i++){
            boolean active=i==page;
            pages[i].setVisibility(active?View.VISIBLE:View.GONE);
            nav[i].setSelected(active);
            nav[i].setTextColor(active?accent:muted);
            nav[i].setCompoundDrawables(null,icon(symbols[i],active?accent:muted,21),null,null);
            nav[i].setBackground(surface(active?panel:base,16));
        }
        scroll.scrollTo(0,0);
        refreshHero();
    }
    private boolean pairedHere(){
        return getSharedPreferences("local-adb",MODE_PRIVATE).getBoolean("paired",false);
    }
    private void refreshHero(){
        if(hero==null)return;
        refreshMetrics();
        var entry=current;
        play.setText(entry==null?R.string.readiness:R.string.check_open);
        String text=entry==null?"Choose a game":entry.line();
        if(!android.text.TextUtils.equals(hero.getText(),text))hero.setText(text);
        String link=ShellSnapshot.fresh(recentShell,SystemClock.elapsedRealtime())?"Snapshot ready · Connection closed":(pairedHere()?"Pairing saved here • Tap Find connection and inspect to verify":"No pairing saved in CadenceGPU");
        String status=link;
        if(!android.text.TextUtils.equals(bridge.getText(),status))bridge.setText(status);
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("page",page);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        historyBuffer=((App)getApplication()).readings;
        preferences=getSharedPreferences("display-v1",MODE_PRIVATE);
        if(preferences.getBoolean("hardware",false)){
            int flag=WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
            getWindow().setFlags(flag,flag);
        }
        boolean dark=preferences.getBoolean("dark",true);
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        ink=dark?0xfff3f7fa:0xff122335;muted=dark?0xffb6c9d7:0xff45576a;
        base=dark?0xff101115:0xfff4f5f8;panel=dark?0xff202228:0xffffffff;
        accent=dark?0xffbdfa72:0xff236538;contrast=dark?0xff16240e:0xffffffff;
        book=new GameBook(this);
        power=getSystemService(PowerManager.class);
        var outer=stack();outer.setBackgroundColor(base);
        int pad=dp(16);
        outer.setPadding(pad,0,pad,0);
        outer.setOnApplyWindowInsetsListener((view,insets)->{var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());view.setPadding(pad+bars.left,bars.top,pad+bars.right,bars.bottom);return insets;});
        header(outer);
        var bar=new LinearLayout(this);
        bar.setBaselineAligned(false);bar.setPadding(0,dp(6),0,dp(6));
        String[] names={"Home","Games","Protect","History","Settings"};
        for(int i=0;i<names.length;i++){
            final int tab=i;
            var item=control(names[i],()->choosePage(tab));nav[i]=item;
            item.setMinWidth(0);item.setMinimumWidth(0);item.setMinHeight(dp(60));
            item.setPadding(0,dp(7),0,dp(7));item.setTextSize(11);item.setLetterSpacing(0);
            item.setCompoundDrawablePadding(dp(4));item.setGravity(Gravity.CENTER);
            item.setContentDescription(names[i]);
            if(getResources().getConfiguration().fontScale>1.2f||getResources().getConfiguration().screenWidthDp<350)
                item.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            bar.addView(item,new LinearLayout.LayoutParams(0,-2,1));pages[i]=stack();
        }
        recoveryStatus=line(outer,getString(R.string.recovery_checking),13,muted);
        recoveryStatus.setMinHeight(dp(48));recoveryStatus.setGravity(Gravity.CENTER_VERTICAL);
        recoveryStatus.setCompoundDrawablesRelative(icon(R.drawable.orbit_protect,accent,18),null,icon(R.drawable.orbit_arrow,muted,16),null);
        recoveryStatus.setCompoundDrawablePadding(dp(8));
        recoveryStatus.setOnClickListener(v->runtimeTask(r->r.review()));
        recoveryStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        var column=stack();
        for(var section:pages)column.addView(section);
        var home=pages[0];
        dashboard(home);
        memorySummary=line(home,"",14,muted);
        memorySummary.setPadding(0,0,0,dp(6));memorySummary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hero=line(home,"",16,ink);hero.setBackground(surface(panel,16));
        hero.setPadding(pad,pad,pad,pad);hero.setOnClickListener(v->choosePage(1));
        hero.setCompoundDrawablesRelative(icon(R.drawable.orbit_games,accent,22),null,icon(R.drawable.orbit_arrow,muted,18),null);
        hero.setCompoundDrawablePadding(dp(12));
        play=control(getString(R.string.readiness),this::checkPlay);
        play.setCompoundDrawablesRelative(icon(R.drawable.orbit_pulse,accent,20),null,icon(R.drawable.orbit_arrow,muted,17),null);
        play.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);play.setCompoundDrawablePadding(dp(12));
        var playParams=new LinearLayout.LayoutParams(-1,-2);playParams.topMargin=dp(8);home.addView(play,playParams);
        frameResult=line(home,"",15,ink);
        frameResult.setTextIsSelectable(true);
        frameResult.setBackground(surface(panel,16));
        frameResult.setPadding(pad,pad,pad,pad);
        frameResult.setOnClickListener(v->showFrames());
        showFrames();
        comparison=line(home,"",14,ink);comparison.setVisibility(View.GONE);
        comparison.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        heading(home,"Wireless debugging");
        bridge=line(home,"",14,muted);
        bridge.setCompoundDrawablesRelative(icon(R.drawable.orbit_wifi,muted,18),null,null,null);
        bridge.setCompoundDrawablePadding(dp(8));
        button(home,R.string.quick_pair,this::quickPair);
        button(home,R.string.quick_check,this::inspectAuto);
        line(home,"In Wireless debugging, tap Pair device with pairing code. Keep it open and enter the six digits in the notification. If discovery stalls, use Port + code.",14,muted);
        heading(home,"Background apps");
        line(home,getString(R.string.preview_hint),14,muted);
        button(home,R.string.preview_app,()->{
            if(!pairedHere()){bridge.setText(R.string.not_paired);return;}
            pick(R.string.preview_app);
        });
        button(home,R.string.compare_apps,()->{
            if(!pairedHere()){bridge.setText(R.string.not_paired);return;}
            pick(R.string.compare_apps);
        });
        fallback=stack();
        button(home,R.string.ports,()->showPorts(fallback.getVisibility()==View.GONE));
        home.addView(fallback);fallback.setVisibility(View.GONE);
        heading(home,"Reports");
        button(home,R.string.field_save,this::saveField);
        line(home,"Only record tests you observed on this phone. Answers start untested and stay in memory until the activity is recreated.",14,muted);
        button(home,R.string.field_manual,this::observeCases);
        heading(home,"Pressure monitor");
        button(home,R.string.clear_samples,()->{
            cancelWork();historyBuffer.clear();pendingField=null;report.setText("");
            pressureStatus.setText(R.string.pressure_hint);refreshMemory();
        });
        button(home,R.string.pressure_toggle,this::togglePressure);
        pressureStatus=line(home,getString(R.string.pressure_hint),14,muted);
        pressureStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        heading(home,"Session & recovery");
        button(home,R.string.start_session,this::startSession);
        button(home,R.string.end_session,()->{
            cancelWork();current=null;selected=null;pendingField=null;recentShell=null;
            refreshHero();report.setText(R.string.selection_cleared);
        });
        button(home,R.string.recovery_review,()->runtimeTask(r->r.review()));
        button(home,R.string.rehearse,()->runtimeTask(SafetyRuntime::rehearse));
        heading(home,"Device signals");
        button(home,R.string.inspect,this::local);
        button(home,R.string.capability_matrix,()->runtimeTask(r->r.capabilityReport(recentShell)));
        windowStatus=line(home,getString(R.string.window_explain),14,muted);
        windowStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        button(home,R.string.window_check,()->{if(windows.active())endReview();else beginReview();});
        heading(column,"Results");
        button(column,R.string.cancel,()->{cancelWork();report.setText(R.string.canceled);});
        report=line(column,"",15,ink);report.setTextIsSelectable(true);report.setFreezesText(false);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(column);
        outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));outer.addView(bar,new LinearLayout.LayoutParams(-1,-2));setContentView(outer);
        var systemBars=getWindow().getInsetsController();
        int light=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(systemBars!=null)systemBars.setSystemBarsAppearance(dark?0:light,light);
        choosePage(state==null?0:state.getInt("page",0));
    }
    private void buildTab(int which){
        boolean dark=preferences.getBoolean("dark",true);
        if(which==1){
            var games=pages[which];
            heading(games,"Your games");
            line(games,"Max closes Brick after launch. Game Turbo and WildBoost stay under HyperOS control. Tap a game to launch or hold to edit.",14,muted);
            button(games,R.string.refresh_games,this::reloadGames);
            button(games,R.string.choose_game,()->gameList(false));
            button(games,R.string.saved_games,()->gameList(true));
            discoverGames(games);
            button(games,R.string.game_hints,()->display(generation.get(),String.join("  •  ",GameBook.HINTS)));
            line(games,"Detected by package, Android category or title. Verify the package before launch. Monitoring profiles only affect sampling. Removed games stay protected.",14,muted);
        }
        if(which==2){
            var protect=pages[which];
            heading(protect,"Protected apps");
            button(protect,R.string.guard_check,()->{
                report.setText(R.string.guard_wait);
                runtimeTask(r->DeviceGuard.check(this).describe());
            });
            line(protect,"Add Hush, AdGuard, App Finder, Truecaller, and personal exceptions individually. Check each package and signer. Games stay protected. Chat and media cleanup is off.",15,muted);
            button(protect,R.string.protect_app,()->pick(R.string.protect_app));
            button(protect,R.string.my_protections,()->runtimeTask(r->{
                var out=new StringBuilder("Saved protections  ·  "+r.permanent().size()+"\n");
                for(var id:r.permanent())out.append("\n").append(id.pkg()).append("\nSigner  ").append(id.cert()).append("\n");
                return out.toString();
            }));
            button(protect,R.string.live_safety,()->runtimeTask(r->{var game=current;if(game==null)return getString(R.string.choose_first);CleanupReview.requireSame(this,game.id());var snapshot=r.safety(game.id());StringBuilder out=new StringBuilder();for(var item:snapshot.signals(SystemClock.elapsedRealtime()).entrySet())out.append(item.getKey()).append(" · ").append(item.getValue().state()).append(" · ").append(item.getValue().source()).append('\n');return out.toString();}));
            button(protect,R.string.cleanup_check,()->{var window=InterruptionGuard.window(this);runtimeTask(r->InterruptionGuard.report(this,window));});
            button(protect,R.string.review_candidate,()->pick(R.string.review_candidate));
            line(protect,getString(R.string.inventory_reason),14,muted);
            button(protect,R.string.inventory,this::inventory);
            button(protect,R.string.next_page,()->{if(inventory!=null&&!inventory.rows().isEmpty()){cancelWork();inventoryOffset=(inventoryOffset+50>=inventory.rows().size())?0:inventoryOffset+50;report.setText(AndroidInventory.page(inventory,inventoryOffset));}});
        }
        if(which==3){
            var history=pages[which];
            heading(history,"Comparison history");
            line(history,"Newest first. Tap View saved comparisons, then hold the text to select and copy the JSON. Saved checks cannot authorize cleanup.",14,muted);
            var keep=new CheckBox(this);
            keep.setText(R.string.keep_checks);keep.setTextColor(ink);keep.setMinHeight(dp(48));
            keep.setChecked(ComparisonHistory.enabled(this));history.addView(keep);
            keep.setOnCheckedChangeListener((v,on)->ComparisonHistory.enable(this,on));
            button(history,R.string.saved_checks,()->{cancelWork();display(generation.get(),ComparisonHistory.describe(this));});
            button(history,R.string.clear_checks,()->new AlertDialog.Builder(this).setMessage(R.string.clear_confirm)
                .setPositiveButton(R.string.clear_checks,(dialog,w)->{
                    cancelWork();ComparisonHistory.clear(this);report.setText(R.string.cleared_checks);
                }).setNegativeButton(android.R.string.cancel,null).show());
            heading(history,"Monitor history");
            line(history,"Optional. Keep up to 96 recent monitor samples on this device. Trends use up to 12 matching readings for the same installation, version, profile and thermal state. These are diagnostics while this screen is open.",15,muted);
            var save=new CheckBox(this);save.setText(R.string.remember);save.setTextColor(ink);save.setMinHeight(dp(48));
            save.setChecked(preferences.getBoolean("save",false));history.addView(save);
            save.setOnCheckedChangeListener((v,on)->preferences.edit().putBoolean("save",on).apply());
            button(history,R.string.trends,()->runtimeTask(r->book.trends(current)));
            button(history,R.string.export_history,this::exportHistory);
            button(history,R.string.erase,()->new AlertDialog.Builder(this).setMessage(R.string.erase_confirm)
                .setPositiveButton(R.string.erase,(d,w)->runtimeTask(r->{book.clear();return getString(R.string.erased);}))
                .setNegativeButton(android.R.string.cancel,null).show());
        }
        if(which==4){
            var settings=pages[which];
            heading(settings,"Display and privacy");
            line(settings,"This screen uses "+(scroll.isHardwareAccelerated()?"hardware":"software")+" rendering. Switching clears monitor samples and reloads this screen. Only Brick is affected.",14,muted);
            button(settings,R.string.renderer,()->{
                cancelWork();
                historyBuffer.clear();
                pendingField=null;
                preferences.edit().putBoolean("hardware",!preferences.getBoolean("hardware",false)).apply();
                recreate();
            });
            button(settings,R.string.theme,()->{preferences.edit().putBoolean("dark",!dark).apply();recreate();});
            button(settings,R.string.duration,()->new AlertDialog.Builder(this).setTitle(R.string.duration)
                .setItems(new String[]{"15 minutes","30 minutes","60 minutes","120 minutes"},(d,i)->preferences.edit().putInt("minutes",15<<i).apply()).show());
            button(settings,R.string.acknowledge,()->runtimeTask(r->{r.acknowledgeInterrupted();return r.review();}));
            line(settings,getString(R.string.scope),15,muted);
            line(settings,"No automatic actions. Aggressive modes and chat or media cleanup remain unavailable. Keep old data and verify recovery in the original app before migrating. A different signing certificate prevents an in-place update.",15,muted);
        }
    }
    @Override protected void onStart(){super.onStart();started=true;refreshHero();refreshMemory();readDashboard();showReturn();showFrames();
        if(page==1)reloadGames();
        var packages=new IntentFilter();packages.addAction(Intent.ACTION_PACKAGE_ADDED);packages.addAction(Intent.ACTION_PACKAGE_REMOVED);packages.addAction(Intent.ACTION_PACKAGE_CHANGED);packages.addAction(Intent.ACTION_PACKAGE_REPLACED);packages.addDataScheme("package");registerReceiver(changes,packages,Context.RECEIVER_NOT_EXPORTED);
        var screen=new IntentFilter(Intent.ACTION_SCREEN_OFF);screen.addAction(Intent.ACTION_MANAGED_PROFILE_ADDED);screen.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);registerReceiver(changes,screen,Context.RECEIVER_NOT_EXPORTED);receivers=true;
        worker.submit(()->{try{SafetyRuntime r=((App)getApplication()).runtime();r.observer(started?this::updateStatus:null);r.visible(started);updateStatus();}catch(Exception e){runOnUiThread(()->recoveryStatus.setText(getString(R.string.error_report,e.getClass().getSimpleName())));}});try{power.addThermalStatusListener(getMainExecutor(),thermalListener);thermal=power.getCurrentThermalStatus();thermalKnown=true;}catch(RuntimeException e){thermalKnown=false;}}
    private void inventory(){
        cancelWork();long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var snapshot=AndroidInventory.collect(this);
                runOnUiThread(()->{if(expected==generation.get()&&started){inventory=snapshot;inventoryOffset=0;report.setText(AndroidInventory.page(snapshot,0));}});
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    interface RuntimeAction {String run(SafetyRuntime runtime)throws Exception;}
    private void runtimeTask(RuntimeAction action){
        cancelWork();long expected=generation.incrementAndGet();
        task=worker.submit(()->{try{SafetyRuntime r=((App)getApplication()).runtime();display(expected,action.run(r));updateStatus();}catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));updateStatus();}});
    }
    private void updateStatus(){
        if(!started||worker.isShutdown())return;
        worker.execute(()->{
            SafetyRuntime r=((App)getApplication()).existingRuntime();
            if(!started||r==null)return;
            String status=r.summaryBar();
            runOnUiThread(()->{
                if(started&&recoveryStatus!=null&&!isDestroyed())recoveryStatus.setText(status);
            });
        });
    }
    private void pick(@androidx.annotation.StringRes int action){
        cancelWork();long expected=generation.incrementAndGet();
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
                for(int i=0;i<list.length;i++){
                    String pkg=list[i].pkg();
                    if(action==R.string.preview_app||action==R.string.compare_apps){
                        labels[i]=pkg;
                    }else labels[i]=pkg+"\nSHA-256 "+list[i].identity().orElseThrow().cert();
                }
                runOnUiThread(()->{
                    if(!started||expected!=generation.get())return;
                    if(list.length==0){report.setText(R.string.no_candidates);return;}
                    dismissPicker();
                    if(action==R.string.compare_apps){
                        var chosen=new java.util.LinkedHashSet<Identity>();
                        appPicker=new AlertDialog.Builder(this).setTitle(R.string.select_three)
                            .setMultiChoiceItems(labels,null,(dialog,index,checked)->{
                                var id=list[index].identity().orElseThrow();
                                var box=(AlertDialog)dialog;
                                if(!checked)chosen.remove(id);
                                else if(chosen.size()<3)chosen.add(id);
                                else{
                                    box.getListView().setItemChecked(index,false);
                                    Toast.makeText(this,R.string.select_three,Toast.LENGTH_SHORT).show();
                                }
                                box.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(chosen.size()>=2);
                            }).setPositiveButton(R.string.compare_now,(dialog,which)->{
                                if(started&&expected==generation.get()&&chosen.size()>=2)
                                    inspectAuto(java.util.List.copyOf(chosen));
                            }).setNegativeButton(android.R.string.cancel,null).show();
                        appPicker.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                        return;
                    }
                    appPicker=new AlertDialog.Builder(this).setTitle(action).setItems(labels,(dialog,index)->{
                        if(!started || expected!=generation.get())return;
                        var pinned=list[index].identity().orElseThrow();
                        if(action==R.string.preview_app){inspectAuto(java.util.List.of(pinned));return;}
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
                            throw new SecurityException();
                        });
                    }).setNegativeButton(android.R.string.cancel,null).show();
                    if(partial)appPicker.setTitle(getString(R.string.partial_list,getString(action)));
                });
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    private void discoverGames(LinearLayout games){
        var list=stack();games.addView(list);
        long expected=generation.get();
        var status=line(list,"Finding installed games…",14,muted);
        task=worker.submit(()->{
            try{
                var scan=book.discover(((App)getApplication()).runtime());
                runOnUiThread(()->{
                    if(!started||page!=1||generation.get()!=expected||list.getParent()!=games)return;
                    String count=scan.games().size()+" games  ·  "+scan.added()+" added"
                        +(scan.review()==0?"":"  ·  "+scan.review()+" need review")
                        +(scan.partial()?"  ·  Partial scan. Refresh to retry.":"");
                    status.setText(count);
                    for(var e:scan.games()){
                        var item=control(e.label()+"  ·  Max\n"+e.id().pkg(),()->selectGame(e));
                        item.setTextSize(14);item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                        item.setCompoundDrawablesRelative(icon(R.drawable.orbit_games,accent,22),null,icon(R.drawable.orbit_arrow,muted,16),null);
                        item.setCompoundDrawablePadding(dp(10));
                        item.setOnLongClickListener(v->{confirmGame(e,true);return true;});
                        var margins=new LinearLayout.LayoutParams(-1,-2);margins.bottomMargin=dp(8);
                        list.addView(item,margins);
                    }
                });
            }catch(Exception unavailable){
                runOnUiThread(()->{if(started&&generation.get()==expected)status.setText(R.string.scan_failed);});
            }
        });
    }
    private void selectGame(GameBook.Entry entry){
        cancelWork();
        long expected=generation.get();
        task=worker.submit(()->{
            try{
                var e=book.saved(entry.id().pkg());
                if(!e.equals(entry))throw new SecurityException();
                var preview=((App)getApplication()).runtime().preview(e.id().pkg());
                if(!preview.game().equals(e.id()))throw new SecurityException();
                runOnUiThread(()->{
                    if(!started||page!=1||expected!=generation.get())return;
                    current=e;selected=preview;choosePage(0);checkPlay();
                });
            }catch(Exception changed){display(expected,getString(R.string.play_failed));}
        });
    }
    private void reloadGames(){
        if(page!=1||!started)return;
        cancelWork();pages[1].removeAllViews();buildTab(1);
    }
    private void gameList(boolean savedOnly){
        cancelWork();
        long expected=generation.get();
        report.setText(R.string.loading);
        task=worker.submit(()->{
            try{
                var budget=new Budget(SystemClock.elapsedRealtime());
                var entries=new java.util.ArrayList<GameBook.Entry>();
                var labels=new java.util.ArrayList<String>();
                var packages=new java.util.ArrayList<String>();
                if(savedOnly)packages.addAll(book.packages());
                else{
                    var query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                    var found=new java.util.TreeSet<String>();
                    for(var r:getPackageManager().queryIntentActivities(query,PackageManager.ResolveInfoFlags.of(0)))
                        if(r.activityInfo!=null)found.add(r.activityInfo.packageName);
                    packages.addAll(found);
                }
                int scanned=0;
                for(String pkg:packages){
                    if(Thread.currentThread().isInterrupted())return;
                    if(scanned>=4096||budget.remaining(SystemClock.elapsedRealtime())==0)break;
                    scanned++;
                    try{
                        var e=savedOnly?book.saved(pkg):book.inspect(AndroidIdentity.resolve(this,pkg));
                        entries.add(e);
                    }catch(Exception changed){
                        if(savedOnly)labels.add(pkg);
                    }
                }
                entries.sort(java.util.Comparator.comparing(GameBook.Entry::suggested).reversed()
                    .thenComparing(GameBook.Entry::label,String.CASE_INSENSITIVE_ORDER));
                String[] options=new String[entries.size()+labels.size()];
                for(int i=0;i<entries.size();i++){
                    var e=entries.get(i);
                    options[i]=savedOnly?e.line():(e.suggested()?"Suggested  ·  ":"")+e.label()+"\n"+e.id().pkg();
                }
                for(int i=0;i<labels.size();i++)options[entries.size()+i]="Unavailable or changed  ·  "+labels.get(i);
                boolean partial=scanned<packages.size();
                runOnUiThread(()->{
                    if(expected!=generation.get()||!started)return;
                    String title=getString(savedOnly?R.string.saved_games:R.string.choose_game);
                    report.setText(options.length==0?getString(R.string.no_candidates):"");
                    if(options.length==0)return;
                    dismissPicker();
                    appPicker=new AlertDialog.Builder(this).setTitle(partial?getString(R.string.partial_list,title):title)
                        .setItems(options,(d,i)->{
                            if(!started||expected!=generation.get())return;
                            if(i>=entries.size()){removeGame(labels.get(i-entries.size()));return;}
                            confirmGame(entries.get(i),savedOnly);
                        }).setNegativeButton(android.R.string.cancel,null).show();
                });
            }catch(Exception failure){display(expected,getString(R.string.error_report,failure.getClass().getSimpleName()));}
        });
    }
    private void removeGame(String pkg){
        appPicker=new AlertDialog.Builder(this).setTitle(pkg).setMessage(R.string.remove_note)
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton(R.string.remove_game,(d,w)->{
                if(current!=null&&current.id().pkg().equals(pkg)){current=null;selected=null;refreshHero();}
                runtimeTask(r->{book.forget(pkg);runOnUiThread(this::reloadGames);return getString(R.string.removed);});
            }).show();
    }
    void confirmGame(GameBook.Entry entry,boolean saved){
        var id=entry.id();
        String details=entry.label()+"\n"+id.pkg()+"\nVersion "+entry.version()+" · UID "+id.uid()+"\nSHA-256 "+id.cert();
        var dialog=new AlertDialog.Builder(this).setTitle(R.string.verify_game)
            .setSingleChoiceItems(new String[]{"Safe","Endurance"},entry.slow()?1:0,null)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.save_game,(d,w)->{
                boolean slow=((AlertDialog)d).getListView().getCheckedItemPosition()==1;
                cancelWork();
                long expected=generation.get();
                task=worker.submit(()->{
                    try{
                        var r=((App)getApplication()).runtime();
                        book.confirm(entry,slow,r);
                        var savedGame=book.saved(id.pkg());
                        var preview=r.preview(id.pkg());
                        if(!preview.game().equals(id)||!savedGame.key().equals(entry.key()))throw new SecurityException();
                        runOnUiThread(()->{
                            if(started&&expected==generation.get()){
                                current=savedGame;selected=preview;choosePage(0);
                                report.setText(getString(R.string.game_selected,id.pkg()));
                            }
                        });
                    }catch(Exception failure){display(expected,getString(R.string.error_report,failure.getClass().getSimpleName()));}
                });
            });
        if(saved)dialog.setNeutralButton(R.string.remove_game,(d,w)->removeGame(id.pkg()));
        var info=new TextView(this);info.setText(details);info.setTextIsSelectable(true);
        info.setPadding(dp(22),dp(6),dp(22),dp(6));
        var container=new ScrollView(this);container.addView(info);
        dialog.setView(container);
        appPicker=dialog.show();
    }
    @SuppressWarnings("deprecation")
    private void exportHistory(){
        new AlertDialog.Builder(this).setMessage(R.string.export_notice).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.export_history,(d,w)->{
                try{
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE,"Brick-F7-scans.json"),61);
                }catch(ActivityNotFoundException missing){report.setText(R.string.export_failed);}
            }).show();
    }
    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=61&&request!=62)return;
        if(request==62)choosingDestination=false;
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        final String snapshot=pendingField;
        if(request==62&&(snapshot==null||SystemClock.elapsedRealtime()-fieldTime>300000)){
            report.setText(R.string.field_again);return;
        }
        var uri=data.getData();
        if(!"content".equals(uri.getScheme())){report.setText(R.string.export_failed);return;}
        worker.submit(()->{
            try{
                byte[] bytes=(request==62?snapshot:book.export()).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try(var output=getContentResolver().openOutputStream(uri,"wt")){
                    if(output==null)throw new java.io.IOException();
                    output.write(bytes);
                }
                runOnUiThread(()->report.setText(request==62?R.string.field_done:R.string.exported));
            }catch(Exception failure){runOnUiThread(()->report.setText(R.string.export_failed));}
        });
    }
    private Button play;
    private TextView comparison,frameResult;
    private void showFrames(){
        if(frameResult==null)return;
        String result=FrameCheck.status();
        frameResult.setVisibility(result.isEmpty()?View.GONE:View.VISIBLE);
        frameResult.setText(result);
    }
    private PlayCheck.Sample departure;
    private void checkPlay(){
        if(FrameCheck.active()){
            new AlertDialog.Builder(this).setMessage("Frame check running. Stop it before launching again.")
                .setPositiveButton("Stop test",(dialog,which)->stopService(new Intent(this,FrameCheck.class)))
                .setNegativeButton(android.R.string.cancel,null).show();
            return;
        }
        cancelWork();
        var entry=current;
        long expected=generation.get();
        task=worker.submit(()->{
            try{
                var runtime=((App)getApplication()).runtime();
                var check=PlayCheck.sample(this);
                boolean clear=runtime.fieldRecovery().status()==RecoveryStartup.Status.EMPTY&&!runtime.fieldInterrupted();
                if(entry!=null&&clear)PlayCheck.launcher(this,entry,book,runtime);
                runOnUiThread(()->{
                    if(!started||isFinishing()||generation.get()!=expected||current!=entry||!hasWindowFocus())return;
                    var snapshot=recentShell;
                    boolean overlap=ShellSnapshot.fresh(snapshot,SystemClock.elapsedRealtime())&&snapshot.preview()!=null
                        &&snapshot.preview().rows().stream().anyMatch(row->row.pattern()==CleanupAssessment.Pattern.TWO_OVERLAPS);
                    String detail=check.summary()+(overlap?"\nTwo recent CPU overlaps. Let optional tasks finish before comparing. Cause unknown.":"")+"\n\n"+(!clear?"Review recovery before launch.":
                        entry==null?"Choose and confirm a game to open it here.":
                        entry.label()+"\n"+entry.id().pkg()+"\n\nMax closes Brick after launch. Compare run keeps a return snapshot. Neither changes hardware speeds or closes other apps.");
                    var builder=new AlertDialog.Builder(this).setTitle(R.string.readiness)
                        .setMessage(detail).setNegativeButton(android.R.string.cancel,null);
                    var frames=new CheckBox(this);
                    if(clear&&entry!=null&&check.eligible()){
                        boolean ready=PairReply.permitted(this)&&LocalDiscovery.reusable(lastPort,lastVerified,SystemClock.elapsedRealtime());
                        frames.setText(ready?R.string.frame_option:R.string.frame_help);
                        frames.setEnabled(ready);
                        frames.setPadding(dp(8),dp(8),dp(16),dp(8));
                        builder.setView(frames);
                    }
                    if(clear&&entry==null)builder.setPositiveButton(R.string.choose_game,(d,w)->choosePage(1));
                    else if(clear&&check.eligible())builder
                        .setPositiveButton(R.string.gaming_mode,(d,w)->play.postDelayed(
                            ()->launchConfirmed(entry,expected,check.at(),true,false),180))
                        .setNeutralButton(R.string.launch_game,(d,w)->{
                        // Wait for the confirmation window to yield focus. Never launch on a later resume.
                        play.postDelayed(()->launchConfirmed(entry,expected,check.at(),false,frames.isChecked()),180);
                    });
                    appPicker=builder.show();
                });
            }catch(Exception unavailable){display(expected,getString(R.string.play_failed));}
        });
    }
    private boolean readyToOpen(GameBook.Entry entry,long expected,long at){
        return started&&!isFinishing()&&!isDestroyed()&&page==0&&current==entry&&generation.get()==expected
            &&hasWindowFocus()&&!isInMultiWindowMode()&&!isInPictureInPictureMode()
            &&PlayCheck.fresh(at,SystemClock.elapsedRealtime(),30000);
    }
    private void launchConfirmed(GameBook.Entry entry,long expected,long at,boolean lean,boolean test){
        if(!readyToOpen(entry,expected,at)){display(expected,getString(R.string.play_failed));return;}
        task=worker.submit(()->{
            try{
                var runtime=((App)getApplication()).runtime();
                var target=PlayCheck.launcher(this,entry,book,runtime);
                var check=PlayCheck.sample(this);
                runOnUiThread(()->{
                    if(!readyToOpen(entry,expected,at)||!check.eligible()||
                        !PlayCheck.fresh(check.at(),SystemClock.elapsedRealtime(),1500)){
                        display(expected,getString(R.string.play_failed));return;
                    }
                    try{
                        if(FrameCheck.active())throw new IllegalStateException();
                        if(test){
                            if(!LocalDiscovery.reusable(lastPort,lastVerified,SystemClock.elapsedRealtime()))throw new SecurityException();
                            FrameCheck.begin(this,entry,lastPort);
                        }
                        departure=lean?null:check;
                        comparison.setVisibility(View.GONE);
                        startActivity(target);
                        if(lean){
                            bridge.removeCallbacks(expireSnapshot);
                            recentShell=null;pendingField=null;inventory=null;
                            worker.getQueue().clear();
                            finish();
                        }
                    }catch(RuntimeException refused){
                        if(test&&FrameCheck.active())stopService(new Intent(this,FrameCheck.class));
                        departure=null;display(expected,getString(R.string.play_failed));
                    }
                });
            }catch(Exception unavailable){display(expected,getString(R.string.play_failed));}
        });
    }
    private void showReturn(){
        var before=departure;departure=null;
        if(before==null)return;
        long expected=generation.get();
        worker.execute(()->{
            String result;
            try{result=PlayCheck.compare(before,PlayCheck.sample(this));}
            catch(RuntimeException unavailable){result=getString(R.string.return_failed);}
            String summary=result;
            runOnUiThread(()->{
                if(!started||generation.get()!=expected||isDestroyed())return;
                comparison.setText(summary);comparison.setVisibility(View.VISIBLE);
                scroll.scrollTo(0,0);
            });
        });
    }
    private void startSession(){
        var entry=current;
        if(entry==null){report.setText(R.string.choose_first);return;}
        new AlertDialog.Builder(this).setTitle(R.string.start_session)
            .setMessage(getString(R.string.confirm_session,entry.id().pkg(),entry.slow()?"Endurance":"Safe"))
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok,(d,w)->runtimeTask(r->{
                if(!entry.equals(book.saved(entry.id().pkg())))throw new SecurityException("Changed game");
                var preview=r.preview(entry.id().pkg());
                if(!preview.game().equals(entry.id()))throw new SecurityException();
                return r.preflight(preview);
            })).show();
    }
    private TextView pressureStatus;
    private MonitorHistory historyBuffer;
    private TextView memorySummary;

    private void refreshMemory(){
        String summary=historyBuffer.describe(SystemClock.elapsedRealtime());
        memorySummary.setText(summary.startsWith("No retained monitor samples")?"":summary);
    }
    private MonitorRun monitor;
    private final Runnable nextSample=this::samplePressure;
    private final Runnable timeoutSample=()->stopPressure(R.string.pressure_timeout);
    private void stopPressure(int message){
        stopPressure(message,message==R.string.pressure_timeout?"TIMEOUT_OR_READ_ERROR":
            message==R.string.pressure_thermal?"THERMAL":"CANCELLED");
    }
    private void stopPressure(int message,String reason){
        if(monitor==null)return;
        monitor.stop(reason);
        monitor=null;
        if(message!=0||!"FINISHED".equals(reason))refreshMemory();
        pressureStatus.removeCallbacks(nextSample);
        pressureStatus.removeCallbacks(timeoutSample);
        generation.incrementAndGet();
        if(task!=null)task.cancel(true);
        if(message!=0)pressureStatus.setText(message);
    }
    private void togglePressure(){
        if(monitor!=null){stopPressure(R.string.pressure_stopped);return;}
        startMonitor(false);
    }
    private void startMonitor(boolean shortCheck){
        if(monitor!=null&&monitor.quick()&&shortCheck){stopPressure(R.string.pressure_stopped);return;}
        cancelWork();
        pendingField=null;
        monitor=new MonitorRun(historyBuffer,shortCheck,current!=null&&current.slow(),SystemClock.elapsedRealtime());
        if(!shortCheck)refreshMemory();
        pressureStatus.setText(R.string.pressure_starting);
        if(shortCheck)memorySummary.setText(R.string.measuring);
        samplePressure();
    }
    private void samplePressure(){
        if(monitor==null)return;
        long now=SystemClock.elapsedRealtime();
        if(!started||!hasWindowFocus()||isInMultiWindowMode()||isInPictureInPictureMode()
                ||monitor.expired(now,preferences.getInt("minutes",120))||getSystemService(KeyguardManager.class).isKeyguardLocked()){
            stopPressure(R.string.pressure_stopped,"WINDOW_OR_EXPIRY");return;
        }
        var run=monitor;
        var budget=new Budget(now);
        long expected=generation.get();
        pressureStatus.postDelayed(timeoutSample,5000);
        task=worker.submit(()->{
            try{
                var sample=PressureMonitor.sample(getApplicationContext(),budget,thermalKnown?thermal:-1,run.quick());
                runOnUiThread(()->{
                    if(!started||expected!=generation.get()||run!=monitor)return;
                    pressureStatus.removeCallbacks(timeoutSample);
                    long end=SystemClock.elapsedRealtime();
                    if(budget.remaining(end)==0){stopPressure(R.string.pressure_timeout);return;}
                    var plan=run.accept(sample.input(),end,Process.getElapsedCpuTime(),Debug.threadCpuTimeNanos(),
                        sample.breakdown().getOrDefault("graphics",-1L),scroll.isHardwareAccelerated());
                    if(plan==null){stopPressure(R.string.pressure_stopped,"SAMPLE_UNAVAILABLE");return;}
                    if(run.quick()){
                        if(run.complete()){
                            stopPressure(0,"FINISHED");
                            pressureStatus.setText(R.string.quick_done);
                            memorySummary.setText(getString(R.string.pressure_summary,getString(R.string.quick_done),historyBuffer.describe(end)));
                        }else{
                            // Leave the visible layout unchanged between samples.
                            pressureStatus.postDelayed(nextSample,10000);
                        }
                        return;
                    }
                    String summary=historyBuffer.describe(end);
                    memorySummary.setText(summary);
                    pressureStatus.setText(getString(R.string.pressure_summary,sample.describe(plan),summary));
                    if(preferences.getBoolean("save",false)){
                        var entry=current;
                        worker.submit(()->{
                            try{
                                if(preferences.getBoolean("save",false))book.record(entry,sample.input(),plan);
                            }catch(Exception failure){
                                runOnUiThread(()->{if(run==monitor)stopPressure(R.string.save_failed);});
                            }
                        });
                    }
                    if(plan.seconds()>0)pressureStatus.postDelayed(nextSample,plan.seconds()*1000L);
                    else stopPressure(0);
                });
            }catch(RuntimeException failure){
                runOnUiThread(()->{if(run==monitor)stopPressure(R.string.pressure_timeout);});
            }
        });
    }
    private void local(){
        cancelWork();localSnapshot=true;long expected=generation.incrementAndGet();
        task=worker.submit(()->{
            try{
                var memory=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(memory);
                SafetyRuntime owner=((App)getApplication()).runtime();
                String recovery=owner.status();
                String text=getString(R.string.local_report,Build.MODEL,Build.VERSION.SDK_INT,Boolean.toString(AndroidIdentity.primaryReader(this)),memory.availMem/1048576,memory.totalMem/1048576,Boolean.toString(memory.lowMemory),thermalKnown?Integer.toString(thermal):"UNKNOWN",Boolean.toString(getSystemService(KeyguardManager.class).isKeyguardLocked()),recovery);
                display(expected,text);
            }catch(Exception e){display(expected,getString(R.string.error_report,e.getClass().getSimpleName()));}
        });
    }
    private void quickPair(){
        if(checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},730);
            return;
        }
        cancelWork();recentShell=null;refreshMetrics();pendingField=null;report.setText("");
        try{
            PairReply.begin(this);
            bridge.setText(R.string.reply_wait);
            try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));}
            catch(ActivityNotFoundException|SecurityException unavailable){bridge.setText(R.string.reply_wait);}
        }catch(RuntimeException unavailable){bridge.setText(R.string.reply_disabled);}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==730&&started&&!isFinishing()&&!isDestroyed()){
            if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)quickPair();
            else bridge.setText(R.string.reply_disabled);
        }
    }
    @Override protected void onResume(){
        super.onResume();
        var prefs=PairReply.prefs(this);
        long ready=prefs.getLong(PairReply.READY,-1);
        String message=prefs.getString(PairReply.STATE,null);
        if(message!=null){
            prefs.edit().remove(PairReply.STATE).remove(PairReply.READY).apply();
            bridge.setText(message);
            if(PairReply.fresh(ready,SystemClock.elapsedRealtime())){lastPort=0;inspectAuto();}
        }else if(prefs.contains("start")&&PairReply.fresh(prefs.getLong("start",-1),SystemClock.elapsedRealtime())){
            bridge.setText(R.string.reply_wait);
        }
    }
    private static int connectionError(Throwable failure){
        if(failure instanceof CleanupAssessment.Paused)return R.string.comparison_paused;
        if(failure instanceof java.net.SocketTimeoutException||failure instanceof InterruptedException)return R.string.check_timeout;
        if(failure instanceof LocalDiscovery.EndpointMissing)return R.string.no_port;
        if(failure instanceof SecurityException)return R.string.wireless_scope;
        if(failure instanceof java.security.KeyStoreException)return R.string.not_paired;
        if(failure instanceof java.security.cert.CertificateException)return R.string.key_changed;
        if(failure instanceof java.net.ConnectException)return R.string.closed_port;
        if(failure instanceof javax.net.ssl.SSLException)return R.string.connection_tls;
        return R.string.inspect_failed;
    }
    private final Runnable expireSnapshot=()->{
        if(started&&recentShell!=null&&!ShellSnapshot.fresh(recentShell,SystemClock.elapsedRealtime())){
            if(recentShell.preview()!=null&&report.getText().toString().startsWith("Cleanup preview"))report.setText(R.string.invalidated);
            recentShell=null;
            refreshHero();
        }
    };
    private int lastPort;
    private long lastVerified;
    private void showSnapshot(ShellSnapshot snapshot,int port){
        recentShell=snapshot;refreshMetrics();
        lastPort=port;
        lastVerified=snapshot.at();
        bridge.setText(R.string.inspected);
        if(snapshot.preview()!=null){
            boolean saved=ComparisonHistory.save(this,snapshot.preview());
            String notice=getString(saved?R.string.comparison_saved:ComparisonHistory.enabled(this)?R.string.comparison_failed:R.string.log_disabled);
            display(generation.get(),snapshot.describe()+"\n"+notice);
            bridge.setText(notice);
        }
        else display(generation.get(),snapshot.describe());
        bridge.removeCallbacks(expireSnapshot);
        bridge.postDelayed(expireSnapshot,60001);
    }
    private void inspectAuto(){inspectAuto(null);}
    private void inspectAuto(java.util.List<Identity> target){
        report.setText("");
        recentShell=null;refreshMetrics();pendingField=null;cancelWork();
        if(!pairedHere()){bridge.setText(R.string.not_paired);return;}
        long expected=generation.get();
        int hint=LocalDiscovery.reusable(lastPort,lastVerified,SystemClock.elapsedRealtime())?lastPort:0;
        lastPort=0;
        bridge.setText(R.string.discovering);
        task=worker.submit(()->{
            try{
                var context=getApplicationContext();
                boolean tried=hint!=0&&LocalDiscovery.occupied(hint);
                if(tried){
                    if(!started||generation.get()!=expected)return;
                    try{
                        var cached=WirelessReader.run(context,hint,null,target);
                        runOnUiThread(()->{
                            if(started&&generation.get()==expected)showSnapshot(cached,hint);
                        });
                        return;
                    }catch(java.net.ConnectException refused){
                        if(!started||generation.get()!=expected||Thread.currentThread().isInterrupted())return;
                    }
                }
                int port=LocalDiscovery.find(context,false);
                if(tried&&hint==port)throw new java.net.ConnectException();
                if(!started||generation.get()!=expected)return;
                var snapshot=WirelessReader.run(context,port,null,target);
                runOnUiThread(()->{
                    if(started&&generation.get()==expected)showSnapshot(snapshot,port);
                });
            }catch(Exception|LinkageError unavailable){
                int reason=connectionError(unavailable);
                runOnUiThread(()->{if(started&&generation.get()==expected){bridge.setText(reason);if(reason!=R.string.comparison_paused){showPorts(true);portInput.requestFocus();}}});
            }
        });
    }
    private void showPorts(boolean show){
        if(!show){
            if(codeInput!=null){
                codeInput.getText().clear();
                fallback.removeAllViews();
                pairPort=codeInput=portInput=null;
            }
            fallback.setVisibility(View.GONE);
            return;
        }
        fallback.setVisibility(View.VISIBLE);
        if(codeInput!=null)return;
        line(fallback,"1. Pairing dialog · Use split screen. Enter this phone’s full IP:port or just the number after the colon, then the six digits.",14,muted);
        pairPort=digits(fallback,"Pairing IP:port or port",false);
        codeInput=digits(fallback,"Six-digit code",true);
        button(fallback,R.string.pair,()->wireless(true));
        line(fallback,"2. Already paired? Use IP address and port from the main Wireless debugging page. This is a different port.",14,muted);
        portInput=digits(fallback,"Connection IP:port or port",false);
        button(fallback,R.string.connect,()->wireless(false));
    }
    private LinearLayout fallback;
    private EditText portInput,codeInput,pairPort;
    private EditText digits(LinearLayout parent,String hint,boolean secret){
        EditText field=new EditText(this);
        field.setHint(hint);
        field.setInputType(secret?android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD:
            android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setSaveEnabled(false);field.setSingleLine(true);
        field.setTextColor(ink);field.setHintTextColor(muted);
        field.setMinHeight(dp(48));
        parent.addView(field);
        return field;
    }
    private void wireless(boolean pair){
        int port=LocalDiscovery.endpoint((pair?pairPort:portInput).getText().toString());
        String code=pair?codeInput.getText().toString():null;
        codeInput.getText().clear();
        recentShell=null;refreshMetrics();pendingField=null;cancelWork();report.setText("");
        if(port<0||(pair&&!WirelessReader.validCode(code))){
            bridge.setText(R.string.wireless_invalid);return;
        }
        long expected=generation.get();
        bridge.setText(R.string.connecting);
        task=worker.submit(()->{
            try{
                var snapshot=WirelessReader.run(getApplicationContext(),port,code);
                if(!pair&&snapshot==null)throw new java.io.IOException();
                runOnUiThread(()->{
                    if(!started||expected!=generation.get())return;
                    if(pair){lastPort=0;bridge.setText(R.string.paired);inspectAuto();}
                    else showSnapshot(snapshot,port);
                });
            }catch(Exception|LinkageError failure){
                String message=pair?PairFailure.message(failure):getString(connectionError(failure));
                runOnUiThread(()->{if(started&&expected==generation.get())bridge.setText(message);});
            }
        });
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
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus){windows.focusLost(SystemClock.elapsedRealtime());interruptSession();}}
    @Override public void onMultiWindowModeChanged(boolean active,android.content.res.Configuration config){super.onMultiWindowModeChanged(active,config);if(active){windows.multiWindow(SystemClock.elapsedRealtime());interruptSession();}}
    @Override public void onPictureInPictureModeChanged(boolean active,android.content.res.Configuration config){super.onPictureInPictureModeChanged(active,config);if(active){windows.picture(SystemClock.elapsedRealtime());interruptSession();}}
    private void interruptSession(){stopPressure(R.string.pressure_stopped,"FOCUS_OR_WINDOW");if(windows.active())windowStatus.setText(windows.summary());SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null)r.invalidate("Window interrupted");}
    @Override protected void onStop(){started=false;comparison.setVisibility(View.GONE);comparison.setText("");stopPressure(R.string.pressure_stopped,"ACTIVITY_STOP");report.setText("");bridge.removeCallbacks(expireSnapshot);inventory=null;showPorts(false);recentShell=null;if(!choosingDestination)pendingField=null;current=null;selected=null;if(windows.active())endReview();dismissPicker();SafetyRuntime r=((App)getApplication()).existingRuntime();if(r!=null){r.observer(null);r.visible(false);}if(receivers){unregisterReceiver(changes);receivers=false;}cancelWork();try{power.removeThermalStatusListener(thermalListener);}catch(RuntimeException ignored){/* unavailable */}thermalKnown=false;super.onStop();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
