package com.brick.f7booster;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

/** Optional short test only. Nothing is written to history or restarted after process death. */
public final class FrameCheck extends Service {
    private static final String CHANNEL="frame_check";
    private static final int ID=739;
    private static volatile String status="";
    private static volatile boolean running;
    private static GameBook.Entry pending;
    private static String previousKey;
    private static FrameStats.Stats previous;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<FrameStats.Window> windows=new ArrayList<>();
    private long start;
    private boolean finished;
    private int attempt;
    private String detail="";
    static String status(){return status;}
    static boolean active(){return running;}
    static void begin(Context c,GameBook.Entry entry,int port){
        if(running||!PairReply.permitted(c)||!AndroidIdentity.primaryReader(c))throw new SecurityException();
        var nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Frame check",NotificationManager.IMPORTANCE_LOW));
        if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new SecurityException();
        pending=entry;
        running=true;
        status="Frame check starting";
        try{c.startForegroundService(new Intent(c,FrameCheck.class).putExtra("port",port));}
        catch(RuntimeException e){pending=null;running=false;status="Frame check could not start";throw e;}
    }
    private void show(String message){
        var stop=PendingIntent.getService(this,ID,new Intent(this,FrameCheck.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE);
        var n=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_brick)
            .setContentTitle("Brick · Frame check").setContentText(message).setLocalOnly(true)
            .setVisibility(Notification.VISIBILITY_SECRET).setOnlyAlertOnce(true).setOngoing(true)
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Stop",stop).build()).build();
        startForeground(ID,n);
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||pending==null||"STOP".equals(intent.getAction())){end("Frame check cancelled");return START_NOT_STICKY;}
        if(start!=0)return START_NOT_STICKY;
        try{
            show("Keep playing for 90 seconds. Return after this disappears.");
            start=System.nanoTime();
            var entry=pending;
            int port=intent.getIntExtra("port",0);
            main.postDelayed(()->end("Frame check expired"),92000);
            schedule(entry,port);
        }catch(RuntimeException denied){end("Frame check could not start");}
        return START_NOT_STICKY;
    }
    private void schedule(GameBook.Entry entry,int port){
        long delay=45000+attempt*20000L-(System.nanoTime()-start)/1000000;
        main.postDelayed(()->{
            if(finished)return;
            Runnable timeout=()->end("Wireless sample timed out. Inspect the connection and retry.");
            main.postDelayed(timeout,5000);
            worker.submit(()->{
                try{
                    var local=PlayCheck.sample(this);
                    if(!PairReply.permitted(this)||!local.eligible()){
                        main.post(()->end("Test stopped · "+(!local.eligible()?local.advice():"Notifications disabled")+detail));
                        return;
                    }
                    var capture=WirelessReader.capture(this,port,entry,start);
                    main.post(()->{
                        if(finished)return;
                        main.removeCallbacks(timeout);
                        if(capture.window()!=null)windows.add(capture.window());
                        detail+="\n"+(45+20*attempt)+"s · "+(capture.window()==null?capture.error():
                            String.format(Locale.ROOT,"%.1f FPS",FrameStats.stats(List.of(capture.window())).fps()))+" · "+PlayCheck.heat(local.thermal())+"\n"+capture.gpu();
                        if(++attempt<3)schedule(entry,port);
                        else complete(entry);
                    });
                }catch(Exception|LinkageError failure){
                    main.post(()->end("Stopped · Check game focus, heat, lock and wireless connection."+detail));
                }
            });
        },Math.max(0,delay));
    }
    private void complete(GameBook.Entry entry){
        String title="Last FPS test · "+entry.label()+" · "+windows.size()+"/3 frame samples\n";
        if(windows.isEmpty()){end(title+"FPS unavailable on this run."+detail);return;}
        FrameStats.Stats s;
        try{s=FrameStats.stats(windows);}catch(IllegalArgumentException overlap){end(title+"Overlapping histories. Retry.");return;}
        String delta=s.hitches()>0?"\nFor repeated long gaps, retest on the same route with one lower graphics preset.":"";
        if(windows.size()==3){
            if(previous!=null&&entry.key().equals(previousKey))
                delta+=String.format(Locale.ROOT,"\nVs previous complete run · %+.1f FPS · %+.1f ms p95 (lower is better)",s.fps()-previous.fps(),s.p95()-previous.p95());
            previousKey=entry.key();previous=s;
        }
        end(title+s.summary()+delta+"\nShort samples only. Menus and loading affect results."+detail);
    }
    private void end(String result){
        if(finished)return;
        finished=true;
        status=result;
        main.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    @Override public void onDestroy(){
        if(!finished)end("Frame check interrupted");
        pending=null;running=false;
        super.onDestroy();
    }
    @Override public void onTimeout(int id){end("Frame check expired");}
    @Override public IBinder onBind(Intent intent){return null;}
}
