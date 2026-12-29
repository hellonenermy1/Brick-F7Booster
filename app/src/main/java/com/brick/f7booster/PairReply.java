package com.brick.f7booster;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.UUID;
import java.util.concurrent.*;

/** A visible, two-minute pairing window. Only the owner activity may start it. */
public final class PairReply extends Service {
    static final String CHANNEL="quick_pair",INPUT="digits",STATE="pair_state",READY="paired_at";
    static final int ID=730;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService lane=Executors.newSingleThreadExecutor();
    private Future<?> work;
    private String token;
    private int detected;
    private PendingIntent replyAction;
    private boolean busy;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("pair-reply",Context.MODE_PRIVATE);}
    static boolean fresh(long start,long now){return start>=0&&now>=start&&now-start<120000;}
    static boolean permitted(Context c){
        return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
            &&c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    static void begin(Context c){
        if(!permitted(c)||!AndroidIdentity.primaryReader(c))throw new SecurityException();
        var manager=c.getSystemService(NotificationManager.class);
        var channel=new NotificationChannel(CHANNEL,"Wireless pairing",NotificationManager.IMPORTANCE_HIGH);
        channel.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        manager.createNotificationChannel(channel);
        if(manager.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new SecurityException();
        c.startForegroundService(new Intent(c,PairReply.class).setAction("START"));
    }
    private Notification.Builder base(String title,String message){
        var open=PendingIntent.getActivity(this,ID,new Intent(this,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_brick)
            .setVisibility(Notification.VISIBILITY_SECRET).setLocalOnly(true).setOnlyAlertOnce(true)
            .setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(open).setShowWhen(false);
    }
    private PendingIntent action(String name,int flags){
        var intent=new Intent(this,PairReply.class).setAction(name).putExtra("challenge",token);
        return PendingIntent.getService(this,ID,intent,PendingIntent.FLAG_CANCEL_CURRENT|flags);
    }
    private boolean safeShow(){
        try{
            if(!permitted(this))throw new SecurityException();
            show();
            return true;
        }catch(RuntimeException unavailable){
            finish("Pairing stopped","Notifications unavailable. Use Manual ports.",false);
            return false;
        }
    }
    private void show(){
        String title=detected>0?"Pairing port found":"Looking for the pairing port";
        String message=detected>0?"Keep the dialog open and send the six digits.":"Tap Pair device with pairing code in Settings. If discovery stalls, enter the pairing port, a space and the code.";
        var input=new RemoteInput.Builder(INPUT).setLabel("Six-digit code").setAllowFreeFormInput(true).build();
        if(replyAction==null)replyAction=action("REPLY",PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_ONE_SHOT);
        var reply=new Notification.Action.Builder((android.graphics.drawable.Icon)null,detected>0?"Enter code":"Port + code",
            replyAction)
            .addRemoteInput(input).setAllowGeneratedReplies(false).setAuthenticationRequired(true).build();
        var stop=new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Cancel",action("STOP",PendingIntent.FLAG_IMMUTABLE)).build();
        startForeground(ID,base(title,message).addAction(reply).addAction(stop).setOngoing(true).build());
    }
    record Reply(int port,String code){
        @Override public String toString(){return "Private reply";}
    }
    static String extract(Intent intent){
        var reply=parse(intent);return reply==null?null:reply.code();
    }
    static Reply parse(Intent intent){
        var inputs=RemoteInput.getResultsFromIntent(intent);
        CharSequence text=inputs==null?null:inputs.getCharSequence(INPUT);
        if(text==null||text.length()>96)return null;
        String[] parts=text.toString().trim().split(" +");
        if(parts.length<1||parts.length>2)return null;
        String code=parts[parts.length-1];
        if(!WirelessReader.validCode(code))return null;
        if(parts.length==1)return new Reply(0,code);
        int port=LocalDiscovery.endpoint(parts[0]);
        return port<0?null:new Reply(port,code);
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        String command=intent.getAction();
        if("START".equals(command)){
            if(busy)return START_NOT_STICKY;
            reset();
            token=UUID.randomUUID().toString();
            String session=token;
            prefs(this).edit().clear().putLong("start",SystemClock.elapsedRealtime()).apply();
            getSystemService(NotificationManager.class).cancel(ID+1);
            if(!safeShow())return START_NOT_STICKY;
            main.postDelayed(()->finish("Pairing expired","Start again in Brick.",false),120000);
            work=lane.submit(()->{
                try{LocalDiscovery.watch(this,port->main.post(()->{
                    if(session.equals(token)&&!busy&&port!=detected){detected=port;safeShow();}
                }));}catch(InterruptedException ended){Thread.currentThread().interrupt();}
            });
        }else if(token==null){stopSelf();}
        else if(token.equals(intent.getStringExtra("challenge"))){
            if("STOP".equals(command)){reset();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
            else if(!busy&&"REPLY".equals(command))submit(parse(intent));
        }
        return START_NOT_STICKY;
    }
    private void submit(Reply reply){
        if(reply==null||!fresh(prefs(this).getLong("start",-1),SystemClock.elapsedRealtime())||
                !permitted(this)||getSystemService(KeyguardManager.class).isDeviceLocked()){
            finish("Pairing stopped","Start again in Brick and send exactly six digits while unlocked.",false);
            return;
        }
        busy=true;
        work.cancel(true);
        int saved=detected;
        String session=token;
        try{startForeground(ID,base("Pairing with Android","Keep the code dialog open.").setOngoing(true).build());}
        catch(RuntimeException unavailable){finish("Pairing stopped","Use Manual ports.",false);return;}
        work=lane.submit(()->{
            try{
                int port=reply.port();
                if(port==0)port=LocalDiscovery.occupied(saved)?saved:LocalDiscovery.find(this,true);
                if(!permitted(this)||!fresh(prefs(this).getLong("start",-1),SystemClock.elapsedRealtime())
                    ||getSystemService(KeyguardManager.class).isDeviceLocked())throw new SecurityException();
                WirelessReader.run(this,port,reply.code());
                main.post(()->{if(session.equals(token))finish("Paired with Brick","Tap to find the connection port and inspect.",true);});
            }catch(Exception|LinkageError failure){
                String message=PairFailure.message(failure);
                main.post(()->{if(session.equals(token))finish("Brick • "+message.substring(0,3),message,false);});
            }
        });
    }
    private void finish(String title,String message,boolean success){
        var edit=prefs(this).edit().remove("start").putString(STATE,message);
        if(success)edit.putLong(READY,SystemClock.elapsedRealtime());
        edit.apply();
        reset();
        stopForeground(STOP_FOREGROUND_REMOVE);
        try{if(permitted(this))getSystemService(NotificationManager.class).notify(ID+1,
            base(title,message).setAutoCancel(true).setTimeoutAfter(120000).build());}
        catch(RuntimeException ignored){}
        stopSelf();
    }
    private void reset(){
        if(replyAction!=null){replyAction.cancel();replyAction=null;}
        token=null;busy=false;detected=0;main.removeCallbacksAndMessages(null);
        if(work!=null)work.cancel(true);
        prefs(this).edit().remove("start").apply();
    }
    @Override public void onTimeout(int id){reset();stopSelf();}
    @Override public void onDestroy(){reset();lane.shutdownNow();super.onDestroy();}
}
