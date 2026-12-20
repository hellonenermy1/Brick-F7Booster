package com.brick.f7booster;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import java.util.UUID;

/** Explicit, one-use inline reply. Persist a challenge and status only, never the digits. */
public final class PairReply extends BroadcastReceiver {
    static final String CHANNEL="quick_pair",INPUT="digits",STATE="pair_state",READY="paired_at";
    static final int ID=730;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("pair-reply",Context.MODE_PRIVATE);}
    static boolean fresh(long start,long now){return start>=0&&now>=start&&now-start<120000;}
    static boolean permitted(Context c){
        return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
            &&c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    private static Notification.Builder base(Context c,String title,String message){
        var open=PendingIntent.getActivity(c,ID,new Intent(c,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_brick)
            .setVisibility(Notification.VISIBILITY_SECRET).setLocalOnly(true).setTimeoutAfter(120000)
            .setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(open).setShowWhen(false);
    }
    static void begin(Context c){
        if(!permitted(c)||!AndroidIdentity.primaryReader(c))throw new SecurityException();
        var manager=c.getSystemService(NotificationManager.class);
        var channel=new NotificationChannel(CHANNEL,"Wireless pairing",NotificationManager.IMPORTANCE_HIGH);
        channel.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        manager.createNotificationChannel(channel);
        if(manager.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new SecurityException();
        String nonce=UUID.randomUUID().toString();
        var intent=new Intent(c,PairReply.class).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).setAction(c.getPackageName()+".PAIR").putExtra("challenge",nonce);
        var reply=PendingIntent.getBroadcast(c,ID,intent,PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_CANCEL_CURRENT);
        var input=new RemoteInput.Builder(INPUT).setLabel("Six-digit pairing code").setAllowFreeFormInput(true).build();
        var action=new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Enter code",reply)
            .addRemoteInput(input).setAllowGeneratedReplies(false).setAuthenticationRequired(true).build();
        String message="Keep the Android pairing dialog open. Tap Enter code and send the six digits within two minutes.";
        prefs(c).edit().clear().putString("active",nonce).putString("challenge",nonce).putLong("start",SystemClock.elapsedRealtime()).apply();
        manager.notify(ID,base(c,"Pair Brick with this phone",message).addAction(action).build());
    }
    static String extract(Intent intent){
        var inputs=RemoteInput.getResultsFromIntent(intent);
        CharSequence text=inputs==null?null:inputs.getCharSequence(INPUT);
        if(text==null||text.length()>16)return null;
        String code=text.toString().trim();
        return WirelessReader.validCode(code)?code:null;
    }
    private static void status(Context c,String title,String message,boolean success){
        var edit=prefs(c).edit().putString(STATE,message);
        if(success)edit.putLong(READY,SystemClock.elapsedRealtime());
        edit.apply();
        try{
            if(permitted(c))c.getSystemService(NotificationManager.class).notify(ID,
                base(c,title,message).setOnlyAlertOnce(true).setAutoCancel(true).build());
        }catch(SecurityException denied){/* Home retains the result. */}
    }
    @Override public void onReceive(Context c,Intent intent){
        if(!((c.getPackageName()+".PAIR").equals(intent.getAction())))return;
        var state=prefs(c);
        String expected=state.getString("challenge",null);
        if(expected==null||!expected.equals(intent.getStringExtra("challenge")))return;
        state.edit().remove("challenge").apply();
        c.getSystemService(NotificationManager.class).cancel(ID);
        String code=extract(intent);
        if(!fresh(state.getLong("start",-1),SystemClock.elapsedRealtime())||code==null
                ||!permitted(c)||c.getSystemService(KeyguardManager.class).isDeviceLocked()){
            status(c,"Pairing stopped","Start again in Brick and send exactly six digits while unlocked.",false);
            return;
        }
        var pending=goAsync();
        var app=c.getApplicationContext();
        new Thread(()->{
            String title="Pairing failed", message="Open a new pairing dialog and retry with its current code.";
            boolean success=false;
            try{
                if(!AndroidIdentity.primaryReader(app))throw new SecurityException();
                int port=LocalDiscovery.find(app,true);
                if(app.getSystemService(KeyguardManager.class).isDeviceLocked())throw new SecurityException();
                WirelessReader.run(app,port,code);
                success=true;title="Paired with Brick";message="Tap to open Brick and check the connection.";
            }catch(LocalDiscovery.EndpointMissing missing){
                message="No local pairing port found. Keep the code dialog open or use manual ports in Brick.";
            }catch(SecurityException denied){message="Unlock the main space and check permissions.";}
            catch(Exception|LinkageError unavailable){/* Never log pairing material. */}
            finally{
                try{if(expected.equals(state.getString("active",null))&&!state.contains("challenge"))
                    status(app,title,message,success);}
                finally{pending.finish();}
            }
        },"brick-pair").start();
    }
}
