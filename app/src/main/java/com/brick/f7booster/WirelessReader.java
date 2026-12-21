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
    @Override protected String getDeviceName(){return "Brick-F7";}
    private enum Read {
        UID("id -u"), USER("am get-current-user"), MEMORY("cat /proc/meminfo"),
        CPU_PSI("cat /proc/pressure/cpu"), MEMORY_PSI("cat /proc/pressure/memory"), IO_PSI("cat /proc/pressure/io");
        final String command;
        Read(String command){this.command=command;}
    }
    private String read(Read source)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        try(var stream=openStream("shell:"+source.command+"; echo __BRICK_END__")){
            var buffer=new ByteArrayOutputStream();
            byte[] bytes=new byte[2048];
            while(buffer.size()<=16384){
                int n=stream.read(bytes,0,bytes.length);
                if(n<=0)break;
                buffer.write(bytes,0,n);
                String value=buffer.toString(StandardCharsets.US_ASCII.name()).replace("\r","");
                if(value.endsWith("__BRICK_END__\n"))return value.substring(0,value.length()-14).strip();
            }
            throw new IOException("Incomplete observation");
        }
    }
    static synchronized String run(Context context,int port,String code)throws Exception{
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
            StringBuilder result=new StringBuilder("Wireless read-only sources\nSHELL_UID: SUPPORTED\n");
            var memory=MeminfoParser.parse(client.read(Read.MEMORY));
            result.append(memory.isPresent()?"MEMORY: SUPPORTED\n":"MEMORY: UNVERIFIED\n");
            memory.ifPresent(m->result.append("Available MiB: ").append(m.availableBytes()/1048576).append('\n'));
            for(Read source:new Read[]{Read.CPU_PSI,Read.MEMORY_PSI,Read.IO_PSI}){
                var psi=PsiParser.parse(client.read(source));
                result.append(source.name()).append(psi.isPresent()?": SUPPORTED\n":": UNVERIFIED\n");
                psi.ifPresent(p->result.append("Stalled over 10 s: ").append(p.some().avg10()).append("%\n"));
            }
            if(!allowed(uid,client.read(Read.USER))||!AndroidIdentity.primaryReader(context))throw new SecurityException();
            if(previous==null&&!prefs.edit().putString("daemon",fingerprint).commit())throw new IOException();
            return result.append("Mutations: DISABLED").toString();
        }catch(Exception|LinkageError failure){
            if(code!=null)throw PairFailure.classify(gate.stage(),failure);
            throw failure;
        }
    }
}
