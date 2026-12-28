package com.brick.f7booster;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.*;
import android.media.session.MediaSessionManager;
import android.os.SystemClock;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.InputMethodManager;
import f7.core.*;
import java.util.*;

/** Positive live protection signals. Missing visibility NEVER establishes safe inactivity. */
public final class LiveSafety {
    public static SafetySnapshot collect(Context context,Identity identity,Set<Identity> permanent)throws PackageManager.NameNotFoundException {
        long now=SystemClock.elapsedRealtime();var safety=new SafetySnapshot(identity);
        var current=AndroidIdentity.resolve(context,identity.pkg());
        if(!identity.equals(current))return safety.record(Protection.Risk.DEPENDENCY,SafetySnapshot.State.PROTECTED,"Installation changed",now);
        var pm=context.getPackageManager();var app=pm.getApplicationInfo(identity.pkg(),PackageManager.ApplicationInfoFlags.of(0));
        flag(safety,Protection.Risk.SYSTEM,(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0,"PackageManager flags",now);
        flag(safety,Protection.Risk.UPDATED_SYSTEM,(app.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0,"PackageManager flags",now);
        flag(safety,Protection.Risk.PERSISTENT,(app.flags&ApplicationInfo.FLAG_PERSISTENT)!=0,"PackageManager flags",now);
        String[] peers=pm.getPackagesForUid(identity.uid());
        if(peers!=null)flag(safety,Protection.Risk.SHARED_UID,peers.length!=1||!identity.pkg().equals(peers[0]),"UID package inventory",now);
        flag(safety,Protection.Risk.ISOLATED_UID,false,"Validated ordinary primary-user UID",now);
        if(app.category==ApplicationInfo.CATEGORY_GAME)safety.record(Protection.Risk.GAME,SafetySnapshot.State.PROTECTED,"Platform game category",now);
        if(permanent.stream().anyMatch(i->i.pkg().equals(identity.pkg())))safety.record(Protection.Risk.PERSONAL_EXCEPTION,SafetySnapshot.State.PROTECTED,"Explicit package/certificate protection",now);
        if(identity.pkg().equals(BuildConfig.APPLICATION_ID))safety.record(Protection.Risk.PERSONAL_EXCEPTION,SafetySnapshot.State.PROTECTED,"Owning coordinator",now);
        try{
            var home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY));
            if(home!=null&&home.activityInfo!=null&&identity.pkg().equals(home.activityInfo.packageName))safety.record(Protection.Risk.LAUNCHER,SafetySnapshot.State.PROTECTED,"Resolved HOME",now);
        }catch(RuntimeException unavailable){/* independent roles */}
        try{
            for(var ime:context.getSystemService(InputMethodManager.class).getEnabledInputMethodList())if(identity.pkg().equals(ime.getPackageName()))safety.record(Protection.Risk.KEYBOARD,SafetySnapshot.State.PROTECTED,"Enabled input method",now);
        }catch(RuntimeException unavailable){/* roles stay UNKNOWN */}
        try{
            String dialer=context.getSystemService(TelecomManager.class).getDefaultDialerPackage();
            if(identity.pkg().equals(dialer))safety.record(Protection.Risk.PHONE_SMS,SafetySnapshot.State.PROTECTED,"Default dialer",now);
        }catch(RuntimeException unavailable){/* other roles remain independent */}
        try{
            if(identity.pkg().equals(Telephony.Sms.getDefaultSmsPackage(context)))safety.record(Protection.Risk.PHONE_SMS,SafetySnapshot.State.PROTECTED,"Default dialer/SMS",now);
        }catch(RuntimeException unavailable){/* no phone-state permission requested */}
        try{
            for(var service:context.getSystemService(AccessibilityManager.class).getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK))if(identity.pkg().equals(service.getResolveInfo().serviceInfo.packageName))safety.record(Protection.Risk.ACCESSIBILITY,SafetySnapshot.State.PROTECTED,"Enabled accessibility service",now);
        }catch(RuntimeException unavailable){/* independent roles */}
        try{
            var admins=context.getSystemService(DevicePolicyManager.class).getActiveAdmins();
            if(admins!=null&&admins.stream().anyMatch(c->identity.pkg().equals(c.getPackageName())))safety.record(Protection.Risk.DEVICE_POLICY,SafetySnapshot.State.PROTECTED,"Active device admin",now);
        }catch(RuntimeException unavailable){/* unavailable policy visibility remains UNKNOWN */}
        DeviceGuard.audio(context).apply(safety);
        try{
            var sessions=context.getSystemService(MediaSessionManager.class).getActiveSessions(null);
            // Package only: no titles, notification text, accounts or music metadata are read.
            for(var controller:sessions)if(identity.pkg().equals(controller.getPackageName())){
                var info=controller.getPlaybackInfo();
                var state=InterruptionGuard.playback(info==null?-1:info.getPlaybackType(),controller.getPlaybackState());
                safety.record(Protection.Risk.MEDIA,SafetySnapshot.State.PROTECTED,"Media session "+state+" (idle not proven)",now);
            }
        }catch(RuntimeException denied){safety.record(Protection.Risk.MEDIA,SafetySnapshot.State.UNKNOWN,"Media visibility denied; protected fallback",now);}
        if(app.category==ApplicationInfo.CATEGORY_AUDIO||app.category==ApplicationInfo.CATEGORY_VIDEO)
            safety.record(Protection.Risk.MEDIA,SafetySnapshot.State.PROTECTED,"Media category, idle not verified",now);
        try{
            var running=context.getSystemService(ActivityManager.class).getRunningAppProcesses();
            if(running!=null)for(var process:running)
                if(process.uid==identity.uid())protectImportance(safety,process.importance,now);
        }catch(RuntimeException ignored){/* absence of process visibility never clears protection */}
        try{
            var info=pm.getPackageInfo(identity.pkg(),PackageManager.PackageInfoFlags.of(PackageManager.GET_SERVICES|PackageManager.GET_META_DATA));
            if(info.services!=null)for(var service:info.services){
                protectService(safety,service.permission,now);
                if(service.metaData!=null){
                    if(service.metaData.containsKey("android.content.SyncAdapter"))
                        safety.record(Protection.Risk.SYNC_BACKUP,SafetySnapshot.State.PROTECTED,"Declared sync adapter",now);
                    if(service.metaData.containsKey("android.accounts.AccountAuthenticator"))
                        safety.record(Protection.Risk.AUTHENTICATOR,SafetySnapshot.State.PROTECTED,"Declared account authenticator",now);
                }
                protectTypes(safety,service.getForegroundServiceType(),now);
            }
        }catch(RuntimeException unavailable){/* a missing declaration never proves safety */}
        if(app.category==ApplicationInfo.CATEGORY_SOCIAL)
            safety.record(Protection.Risk.CHAT,SafetySnapshot.State.PROTECTED,"Social app category",now);
        if(app.category==ApplicationInfo.CATEGORY_MAPS)
            safety.record(Protection.Risk.NAVIGATION,SafetySnapshot.State.PROTECTED,"Maps app category",now);
        // Vendor/privileged roles, calls/navigation/transfers/dependencies are not proven clear
        // by these public APIs. The complete flag remains false and intervention is denied.
        return safety;
    }
    static void protectTypes(SafetySnapshot safety,int types,long now){
        if(types<=0)return;
        String source="Declared service capability, current usage unknown";
        if((types&ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)!=0)
            safety.record(Protection.Risk.CALL,SafetySnapshot.State.PROTECTED,source,now);
        if((types&ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)!=0)
            safety.record(Protection.Risk.NAVIGATION,SafetySnapshot.State.PROTECTED,source,now);
        if((types&ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)!=0)
            safety.record(Protection.Risk.MEDIA,SafetySnapshot.State.PROTECTED,source,now);
        if((types&ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)!=0)
            safety.record(Protection.Risk.TRANSFER,SafetySnapshot.State.PROTECTED,source,now);
        if((types&ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)!=0)
            safety.record(Protection.Risk.BLUETOOTH_WEARABLE,SafetySnapshot.State.PROTECTED,source,now);
        if((types&(ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA|ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE|
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION))!=0)
            safety.record(Protection.Risk.DEPENDENCY,SafetySnapshot.State.PROTECTED,source,now);
    }
    static void protectService(SafetySnapshot safety,String permission,long now){
        if(permission==null)return;
        Protection.Risk risk=switch(permission){
            case "android.permission.BIND_VPN_SERVICE" -> Protection.Risk.VPN_DNS_NETWORK;
            case "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" -> Protection.Risk.DEPENDENCY;
            case "android.permission.BIND_ACCESSIBILITY_SERVICE" -> Protection.Risk.ACCESSIBILITY;
            case "android.permission.BIND_INPUT_METHOD" -> Protection.Risk.KEYBOARD;
            case "android.permission.BIND_AUTOFILL_SERVICE" -> Protection.Risk.CREDENTIAL;
            case "android.permission.BIND_INCALL_SERVICE","android.permission.BIND_TELECOM_CONNECTION_SERVICE",
                 "android.permission.BIND_SCREENING_SERVICE","android.permission.BIND_CALL_REDIRECTION_SERVICE" -> Protection.Risk.CALL;
            case "android.permission.BIND_CREDENTIAL_PROVIDER_SERVICE" -> Protection.Risk.CREDENTIAL;
            case "android.permission.BIND_NOTIFICATION_ASSISTANT_SERVICE","android.permission.BIND_VOICE_INTERACTION" -> Protection.Risk.DEPENDENCY;
            default -> null;
        };
        if(risk!=null)safety.record(risk,SafetySnapshot.State.PROTECTED,"Declared protected service, activity unknown",now);
    }
    static void protectImportance(SafetySnapshot safety,int importance,long now){
        if(importance==ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE)
            safety.record(Protection.Risk.FOREGROUND_SERVICE,SafetySnapshot.State.PROTECTED,"Foreground service observed",now);
        if(importance<=ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE)
            safety.record(Protection.Risk.VISIBLE,SafetySnapshot.State.PROTECTED,"Possibly visible UID",now);
        else if(importance<=ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE)
            safety.record(Protection.Risk.DEPENDENCY,SafetySnapshot.State.PROTECTED,"Perceptible UID",now);
    }
    private static void flag(SafetySnapshot s,Protection.Risk risk,boolean protectedValue,String source,long now){s.record(risk,protectedValue?SafetySnapshot.State.PROTECTED:SafetySnapshot.State.CLEAR,source,now);}
    private LiveSafety(){}
}
