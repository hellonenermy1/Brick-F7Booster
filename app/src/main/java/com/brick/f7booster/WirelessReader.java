package com.brick.f7booster;

import android.content.Context;
import android.os.Build;
import android.security.keystore.*;
import f7.core.*;
import io.github.muntashirakon.adb.*;
import java.io.*;
import java.util.List;
import android.os.SystemClock;
import f7.core.Identity;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.Certificate;
import java.util.concurrent.TimeUnit;

/** No exported service, shell text input, address input or idle connection. */
final class WirelessReader extends AbsAdbConnectionManager {
    private static final String HOST="127.0.0.1", ALIAS="brick.f7.local.adb";
    private final PrivateKey key;
    private final Certificate certificate;
    static int port(String raw){
        if(raw==null||!raw.matches("[1-9][0-9]{3,4}"))return -1;
        int value=Integer.parseInt(raw);
        return value>=1024&&value<=65535?value:-1;
    }
    static boolean validCode(String code){return code!=null&&code.matches("[0-9]{6}");}
    static boolean allowed(String uid,String user){return "2000".equals(uid)&&"0".equals(user);}
    WirelessReader(boolean pairing)throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(!store.containsAlias(ALIAS)){
            if(!pairing)throw new KeyStoreException("Pair first");
            KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN)
                .setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA384,KeyProperties.DIGEST_SHA512,KeyProperties.DIGEST_NONE)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1,KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                .build());
            generator.generateKeyPair();
        }
        key=(PrivateKey)store.getKey(ALIAS,null);
        certificate=store.getCertificate(ALIAS);
        if(key==null||certificate==null||key.getEncoded()!=null)throw new KeyStoreException();
        setApi(Build.VERSION.SDK_INT);
        setTimeout(3000,TimeUnit.MILLISECONDS);
        setThrowOnUnauthorised(true);
    }
    @Override protected PrivateKey getPrivateKey(){return key;}
    @Override protected Certificate getCertificate(){return certificate;}
    @Override protected String getDeviceName(){return "Brick-F7-Cadence";}
    record Capture(FrameStats.Window window,String gpu,String error){}
    static synchronized Capture capture(Context context,int port,GameBook.Entry entry,long since)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+5000;
        var prefs=context.getSharedPreferences("local-adb",Context.MODE_PRIVATE);
        String pin=prefs.getString("daemon",null);
        var id=entry.id();
        String pkg=id.pkg();
        if(pin==null||port<1024||port>65535||!prefs.getBoolean("paired",false)
            ||!pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+")||GameBook.nativeComponent(pkg))
            throw new SecurityException();
        AppProbe.validate(context,id);
        if(!new GameBook(context).saved(pkg).equals(entry))throw new SecurityException();
        try(var gate=new LocalSocketGate();var client=new WirelessReader(false)){
            if(!client.connect(HOST,port))throw new IOException();
            byte[] peer=client.getAdbConnection().localPeer();
            String fingerprint=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(peer),android.util.Base64.NO_WRAP);
            if(!pin.equals(fingerprint)||!allowed(client.read(Read.UID),client.read(Read.USER)))throw new SecurityException();
            String top="cmd activity get-uid-state "+id.uid();
            if(AppProbe.state(client.collect(top))!=AppProbe.State.TOP)throw new SecurityException();
            String gpu=FrameStats.busy(client.read(Read.GPU_BUSY));
            String names=client.collect("dumpsys -t 1 SurfaceFlinger --list | grep -F '"+pkg+"/' | grep -F SurfaceView | head -n 16");
            FrameStats.Window window=null;
            String error="";
            try{
                String layer=FrameStats.layer(pkg,names);
                if(SystemClock.elapsedRealtime()>=deadline)throw new IOException();
                String raw=client.collect("dumpsys -t 1 SurfaceFlinger --latency '"+layer+"'");
                try{window=FrameStats.parse(raw,System.nanoTime(),since);}
                catch(IllegalArgumentException invalid){error="Frame times missing, stale or incomplete";}
            }catch(IllegalArgumentException unavailable){error="No unique supported game surface";}
            if(AppProbe.state(client.collect(top))!=AppProbe.State.TOP||!"0".equals(client.read(Read.USER))
                ||SystemClock.elapsedRealtime()>=deadline)throw new SecurityException();
            AppProbe.validate(context,id);
            return new Capture(window,gpu,error);
        }
    }
    private enum Read {
        UID("id -u"), USER("am get-current-user"), MEMORY("cat /proc/meminfo"),
        GPU_BUSY("cat /sys/class/kgsl/kgsl-3d0/gpubusy"),
        GPU_DRIVER("cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq"),
        GPU_CLOCK("cat /sys/class/kgsl/kgsl-3d0/gpuclk"),
        CPU_TOTAL("head -n 1 /proc/stat"),
        CPU_PSI("cat /proc/pressure/cpu"), MEMORY_PSI("cat /proc/pressure/memory"), IO_PSI("cat /proc/pressure/io");
        final String command;
        Read(String command){this.command=command;}
    }
    private String read(Read source)throws Exception{return collect(source.command);}
    private String collect(String command)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        try(var stream=openStream("shell:"+command+"; echo __BRICK_END__")){
            var buffer=new ByteArrayOutputStream();
            byte[] bytes=new byte[2048];
            while(buffer.size()<16384){
                int n=stream.read(bytes,0,Math.min(bytes.length,16384-buffer.size()));
                if(n<=0)break;
                buffer.write(bytes,0,n);
                if(bytes[n-1]!=10)continue;
                String value=buffer.toString(StandardCharsets.US_ASCII.name()).replace("\r","");
                if(value.endsWith("__BRICK_END__\n"))return value.substring(0,value.length()-14).strip();
            }
            throw new IOException("Incomplete observation");
        }
    }
    static String pairedCommand(int uid){
        return AppProbe.command(uid)+"; echo __BRICK_SYSTEM__; "+Read.CPU_TOTAL.command;
    }
    private void round(List<Identity> ids,AppComparison.Reading[][] samples,int round,boolean[] valid,long deadline,Context context)throws Exception{
        CleanupAssessment.guard(context);
        long hz=round==3?android.system.Os.sysconf(android.system.OsConstants._SC_CLK_TCK):0;
        for(int i=0;i<ids.size();i++){
            if(!valid[i])continue;
            if(round==3&&(!ProbeQuality.recoverable(samples[i],hz,Runtime.getRuntime().availableProcessors())
                ||deadline-SystemClock.elapsedRealtime()<1300))continue;
            if(round>0){
                long delay=round==2?ProbeQuality.delay(samples[i][0],samples[i][1]):550;
                if(round==2&&deadline-SystemClock.elapsedRealtime()<delay+1000)delay=500;
                long wait=delay-(SystemClock.elapsedRealtime()-samples[i][round-1].at());
                if(wait>0)Thread.sleep(wait);
            }
            if(SystemClock.elapsedRealtime()>=deadline)throw new java.net.SocketTimeoutException();
            long start=SystemClock.elapsedRealtime();
            String raw=collect(pairedCommand(ids.get(i).uid()));
            long end=SystemClock.elapsedRealtime();
            samples[i][round]=AppComparison.Reading.split(raw,start,end);
        }
    }
    static synchronized ShellSnapshot run(Context context,int port,String code)throws Exception{
        return run(context,port,code,null);
    }
    static synchronized ShellSnapshot run(Context context,int port,String code,List<Identity> targets)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+5000;
        boolean[] valid=new boolean[targets==null?0:targets.size()];
        if(targets!=null){
            if(code!=null)throw new SecurityException();
            AppComparison.check(targets);
            CleanupAssessment.guard(context);
            for(int i=0;i<targets.size();i++){
                try{AppProbe.validate(context,targets.get(i));valid[i]=true;}
                catch(SecurityException|android.content.pm.PackageManager.NameNotFoundException changed){valid[i]=false;}
            }
        }
        if(port<1024||port>65535||(code!=null&&!validCode(code))||!AndroidIdentity.primaryReader(context))
            throw new SecurityException();
        String[] owners=context.getPackageManager().getPackagesForUid(android.os.Process.myUid());
        if(owners==null||owners.length!=1||!BuildConfig.APPLICATION_ID.equals(owners[0]))throw new SecurityException();
        var prefs=context.getSharedPreferences("local-adb",Context.MODE_PRIVATE);
        var gate=new LocalSocketGate();
        try(gate;var client=new WirelessReader(code!=null)){
            if(code!=null){
                if(!client.pair(HOST,port,code))throw new IOException();
                if(!prefs.edit().remove("daemon").putBoolean("paired",true).commit())throw new IOException();
                return null;
            }
            if(!prefs.getBoolean("paired",false))throw new java.security.KeyStoreException("Pair this installation first");
            if(!client.connect(HOST,port))throw new IOException();
            byte[] peer=client.getAdbConnection().localPeer();
            String fingerprint=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(peer),android.util.Base64.NO_WRAP);
            String previous=prefs.getString("daemon",null);
            if(previous!=null&&!previous.equals(fingerprint))throw new java.security.cert.CertificateException("Re-pair after daemon change");
            String uid=client.read(Read.UID);
            if(!"2000".equals(uid)||!allowed(uid,client.read(Read.USER)))throw new SecurityException();
            var samples=targets==null?null:new AppComparison.Reading[targets.size()][4];
            var before=targets==null?null:DeviceGuard.audio(context);
            if(targets!=null)client.round(targets,samples,0,valid,deadline,context);
            String first=client.read(Read.CPU_TOTAL);
            long start=android.os.SystemClock.elapsedRealtime();
            var memory=MeminfoParser.parse(client.read(Read.MEMORY));
            var readings=new java.util.EnumMap<Capabilities.Key,ShellSnapshot.Reading>(Capabilities.Key.class);
            for(var key:ShellSnapshot.PSI)
                readings.put(key,ShellSnapshot.Reading.read(client.read(Read.valueOf(key.name()))));
            long remaining=300-(android.os.SystemClock.elapsedRealtime()-start);
            if(first.startsWith("cpu ")&&remaining>0)Thread.sleep(remaining);
            String second=first.startsWith("cpu ")?client.read(Read.CPU_TOTAL):null;
            var cpu=CpuWindow.measure(first,second,android.os.SystemClock.elapsedRealtime()-start);
            AppComparison preview=null;
            if(targets!=null){
                client.round(targets,samples,1,valid,deadline,context);
                StringBuilder focus=new StringBuilder("f=$(dumpsys window windows | grep -F mCurrentFocus); ");
                for(int k=0;k<targets.size();k++)if(!valid[k])focus.append("echo 0; ");else focus.append("echo \"$f\" | grep -Fc ' u0 ").append(targets.get(k).pkg()).append("/'; ");
                String[] hits=client.collect(focus.append("true").toString()).split("\\n");
                client.round(targets,samples,2,valid,deadline,context);
                client.round(targets,samples,3,valid,deadline,context);
                var rows=new java.util.ArrayList<AppComparison.Row>();
                for(int i=0;i<targets.size();i++){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    boolean matched=hits.length==targets.size()&&hits[i].matches("[1-9][0-9]*");
                    var id=targets.get(i);
                    if(!valid[i]){rows.add(AppComparison.unavailable(id,ProbeQuality.IDENTITY));continue;}
                    try{rows.add(AppComparison.finish(context,id,samples[i],matched,before));}
                    catch(InterruptedException cancelled){throw cancelled;}
                    catch(SecurityException|android.content.pm.PackageManager.NameNotFoundException changed){
                        rows.add(AppComparison.unavailable(id,ProbeQuality.IDENTITY));
                    }catch(Exception review){rows.add(AppComparison.unavailable(id,ProbeQuality.REVIEW));}
                }
                CleanupAssessment.guard(context);
                var psi=readings.get(Capabilities.Key.CPU_PSI).value();
                preview=new AppComparison(rows,Pressure.cpu(cpu.busy(),psi==null?java.util.OptionalDouble.empty():
                    java.util.OptionalDouble.of(psi.some().avg10())));
            }
            // Keep the optional clock out of the CPU interval and app comparison budget.
            var gpu=new GpuClock(-1,GpuClock.Source.UNKNOWN);
            if(targets==null){
                String requested=client.read(Read.GPU_CLOCK);
                gpu=GpuClock.pick(requested,DeviceTiles.clock(requested)>0?null:client.read(Read.GPU_DRIVER));
                if(gpu.hz()<0)gpu=new GpuClock(-1,gpu.source(),FrameStats.busy(client.read(Read.GPU_BUSY)));
            }
            if(!allowed(uid,client.read(Read.USER))||!AndroidIdentity.primaryReader(context))throw new SecurityException();
            if(targets!=null&&SystemClock.elapsedRealtime()>=deadline)throw new java.net.SocketTimeoutException();
            if(previous==null&&!prefs.edit().putString("daemon",fingerprint).commit())throw new IOException();
            return new ShellSnapshot(android.os.SystemClock.elapsedRealtime(),memory.map(m->m.availableBytes()).orElse(-1L),readings,cpu,preview,gpu);
        }catch(Exception|LinkageError failure){
            if(code!=null)throw PairFailure.classify(gate.stage(),failure);
            throw failure;
        }
    }
}
