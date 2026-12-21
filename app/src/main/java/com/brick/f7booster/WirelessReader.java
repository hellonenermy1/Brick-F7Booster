package com.brick.f7booster;

import android.content.Context;
import android.os.Build;
import android.security.keystore.*;
import f7.core.*;
import io.github.muntashirakon.adb.*;
import java.io.*;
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
    @Override protected String getDeviceName(){return "Brick-F7-Lens";}
    private enum Read {
        UID("id -u"), USER("am get-current-user"), MEMORY("cat /proc/meminfo"),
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
    static synchronized ShellSnapshot run(Context context,int port,String code)throws Exception{
        return run(context,port,code,null);
    }
    static synchronized ShellSnapshot run(Context context,int port,String code,f7.core.Identity target)throws Exception{
        if(target!=null){
            if(code!=null)throw new SecurityException();
            AppProbe.validate(context,target);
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
            String begin=target==null?null:client.collect(AppProbe.command(target.uid()));
            long sampleStart=android.os.SystemClock.elapsedRealtime();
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
            AppProbe.Result preview=null;
            if(target!=null){
                // The validated package is a fixed-string match only. Never return window titles.
                String hits=client.collect("dumpsys window windows | grep -F mCurrentFocus | grep -Fc ' u0 "+target.pkg()+"/'");
                long wait=650-(android.os.SystemClock.elapsedRealtime()-sampleStart);
                if(wait>0)Thread.sleep(wait);
                String end=client.collect(AppProbe.command(target.uid()));
                long window=android.os.SystemClock.elapsedRealtime()-sampleStart;
                preview=AppProbe.finish(context,target,begin,end,window,hits.matches("[1-9][0-9]*"));
            }
            if(!allowed(uid,client.read(Read.USER))||!AndroidIdentity.primaryReader(context))throw new SecurityException();
            if(previous==null&&!prefs.edit().putString("daemon",fingerprint).commit())throw new IOException();
            return new ShellSnapshot(android.os.SystemClock.elapsedRealtime(),memory.map(m->m.availableBytes()).orElse(-1L),readings,cpu,preview);
        }catch(Exception|LinkageError failure){
            if(code!=null)throw PairFailure.classify(gate.stage(),failure);
            throw failure;
        }
    }
}
