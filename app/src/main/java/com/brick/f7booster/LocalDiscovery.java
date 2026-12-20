package com.brick.f7booster;

import android.content.Context;
import android.net.nsd.*;
import android.os.SystemClock;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Discover only the requested TLS service. Never connect to an advertised address. */
@SuppressWarnings("deprecation")
final class LocalDiscovery {
    private LocalDiscovery(){}
    static boolean local(InetAddress address,int port){
        if(address==null||address.isAnyLocalAddress()||address.isMulticastAddress()||port<1024||port>65535)return false;
        try{return NetworkInterface.getByInetAddress(address)!=null;}
        catch(SocketException|SecurityException unavailable){return false;}
    }
    static int find(Context context,boolean pairing)throws InterruptedException,IOException{
        var manager=context.getSystemService(NsdManager.class);
        var queue=new ArrayBlockingQueue<NsdServiceInfo>(16);
        Set<String> lost=ConcurrentHashMap.newKeySet();
        String type=pairing?"_adb-tls-pairing._tcp":"_adb-tls-connect._tcp";
        var events=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String t){}
            public void onDiscoveryStopped(String t){}
            public void onStartDiscoveryFailed(String t,int reason){}
            public void onStopDiscoveryFailed(String t,int reason){}
            public void onServiceFound(NsdServiceInfo item){
                if(!type.equalsIgnoreCase(item.getServiceType().replaceAll("^[.]|[.]$","")))return;
                lost.remove(item.getServiceName());queue.offer(item);
            }
            public void onServiceLost(NsdServiceInfo item){lost.add(item.getServiceName());}
        };
        long end=SystemClock.elapsedRealtime()+3400;
        manager.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,events);
        try{
            while(SystemClock.elapsedRealtime()<end){
                var item=queue.poll(end-SystemClock.elapsedRealtime(),TimeUnit.MILLISECONDS);
                if(item==null)break;
                if(lost.contains(item.getServiceName()))continue;
                var result=new CompletableFuture<NsdServiceInfo>();
                manager.resolveService(item,new NsdManager.ResolveListener(){
                    public void onResolveFailed(NsdServiceInfo info,int error){result.complete(null);}
                    public void onServiceResolved(NsdServiceInfo info){result.complete(info);}
                });
                try{
                    var info=result.get(end-SystemClock.elapsedRealtime(),TimeUnit.MILLISECONDS);
                    if(info==null||lost.contains(item.getServiceName()))continue;
                    if(android.os.Build.VERSION.SDK_INT>=34){
                        for(var address:info.getHostAddresses())if(local(address,info.getPort()))return info.getPort();
                    }else if(local(info.getHost(),info.getPort()))return info.getPort();
                }catch(TimeoutException|ExecutionException failed){break;}
            }
        }finally{try{manager.stopServiceDiscovery(events);}catch(RuntimeException ignored){}}
        throw new EndpointMissing();
    }
    static final class EndpointMissing extends IOException {}
}
