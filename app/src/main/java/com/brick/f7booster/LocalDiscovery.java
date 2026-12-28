package com.brick.f7booster;

import android.content.Context;
import android.net.InetAddresses;
import android.net.nsd.*;
import android.os.SystemClock;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.IntConsumer;

/** Event-driven local ADB service resolution. No connection probes or remote destinations. */
@SuppressWarnings("deprecation")
final class LocalDiscovery {
    private LocalDiscovery(){}
    static boolean local(InetAddress address,int port){
        if(address==null||address.isAnyLocalAddress()||address.isMulticastAddress()||port<1024||port>65535)return false;
        try{return NetworkInterface.getByInetAddress(address)!=null;}
        catch(SocketException|SecurityException unavailable){return false;}
    }
    static int endpoint(String input){
        if(input==null||input.length()>80)return -1;
        String value=input.trim();
        int cut=value.lastIndexOf(':');
        if(cut<0)return WirelessReader.port(value);
        String host=value.substring(0,cut);
        if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
        else if(host.indexOf(':')>=0)return -1;
        int port=WirelessReader.port(value.substring(cut+1));
        try{return local(InetAddresses.parseNumericAddress(host),port)?port:-1;}
        catch(IllegalArgumentException invalid){return -1;}
    }
    static boolean reusable(int port,long verified,long now){
        return port>=1024&&port<=65535&&verified>0&&now>=verified&&now-verified<=300000;
    }
    static boolean occupied(int port){
        if(port<1024||port>65535)return false;
        try(ServerSocket probe=new ServerSocket()){
            probe.setReuseAddress(false);
            probe.bind(new InetSocketAddress("127.0.0.1",port),1);
            return false;
        }catch(BindException busy){return true;}
        catch(IOException|SecurityException unavailable){return false;}
    }
    static int find(Context c,boolean pairing)throws InterruptedException,IOException{
        return observe(c,pairing,null,pairing?4500:9500);
    }
    static void watch(Context c,IntConsumer report)throws InterruptedException{
        while(!Thread.currentThread().isInterrupted()){
            try{observe(c,true,report,20000);}
            catch(IOException|RuntimeException ignored){/* manual input remains available */}
            report.accept(0);
            Thread.sleep(500);
        }
    }
    private record Event(NsdServiceInfo info,boolean gone){}
    private static int observe(Context c,boolean pairing,IntConsumer report,long timeout)throws InterruptedException,IOException{
        var manager=c.getSystemService(NsdManager.class);
        var events=new ArrayBlockingQueue<Event>(32);
        String type=pairing?"_adb-tls-pairing._tcp":"_adb-tls-connect._tcp";
        var listener=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String t){}
            public void onDiscoveryStopped(String t){}
            public void onStartDiscoveryFailed(String t,int reason){events.offer(new Event(null,true));}
            public void onStopDiscoveryFailed(String t,int reason){}
            public void onServiceFound(NsdServiceInfo item){events.offer(new Event(item,false));}
            public void onServiceLost(NsdServiceInfo item){events.offer(new Event(item,true));}
        };
        long end=SystemClock.elapsedRealtime()+timeout;
        String current=null;
        manager.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,listener);
        try{
            while(SystemClock.elapsedRealtime()<end){
                var event=events.poll(end-SystemClock.elapsedRealtime(),TimeUnit.MILLISECONDS);
                if(event==null||event.info()==null)break;
                var item=event.info();
                if(event.gone()){
                    if(report!=null&&item.getServiceName().equals(current)){current=null;report.accept(0);}
                    continue;
                }
                var result=new CompletableFuture<NsdServiceInfo>();
                try{
                    manager.resolveService(item,new NsdManager.ResolveListener(){
                        public void onResolveFailed(NsdServiceInfo info,int error){result.complete(null);}
                        public void onServiceResolved(NsdServiceInfo info){result.complete(info);}
                    });
                    long remaining=end-SystemClock.elapsedRealtime();
                    if(remaining<=0)break;
                    var info=result.get(Math.min(2200,remaining),TimeUnit.MILLISECONDS);
                    if(events.stream().anyMatch(e->e.gone()&&e.info()!=null&&item.getServiceName().equals(e.info().getServiceName())))continue;
                    if(info==null||SystemClock.elapsedRealtime()>=end)continue;
                    int port=info.getPort();
                    boolean own=false;
                    if(android.os.Build.VERSION.SDK_INT>=34){
                        for(var address:info.getHostAddresses())if(local(address,port)){own=true;break;}
                    }else own=local(info.getHost(),port);
                    if(!own)continue;
                    if(port<1024||port>65535)continue;
                    if(!occupied(port)){
                        Thread.sleep(500);
                        if(!events.stream().anyMatch(e->e.gone()&&e.info()!=null&&item.getServiceName().equals(e.info().getServiceName())))events.offer(event);
                        continue;
                    }
                    if(report==null)return port;
                    current=item.getServiceName();
                    report.accept(port);
                }catch(TimeoutException|ExecutionException|IllegalArgumentException ignored){}
            }
        }finally{try{manager.stopServiceDiscovery(listener);}catch(RuntimeException ignored){}}
        throw new EndpointMissing();
    }
    static final class EndpointMissing extends IOException {}
}
