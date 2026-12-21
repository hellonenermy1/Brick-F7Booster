package io.github.muntashirakon.adb;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.*;

/** One bounded socket per explicit request. Covers pairing before a stream exists. */
public final class LocalSocketGate implements AutoCloseable {
    private static final ThreadLocal<LocalSocketGate> owner=new ThreadLocal<>();
    private String stage="KEY";
    static void mark(String step){var current=owner.get();if(current!=null)current.stage=step;}
    public String stage(){return stage;}
    private final Socket socket=new Socket(Proxy.NO_PROXY);
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    private final Thread caller=Thread.currentThread();
    public LocalSocketGate(){
        owner.set(this);
        timer.schedule(this::abort,5,TimeUnit.SECONDS);
    }
    static Socket open(String host,int port)throws IOException{
        LocalSocketGate gate=owner.get();
        if(gate==null||!"127.0.0.1".equals(host)||port<1024||port>65535||Thread.currentThread().isInterrupted())
            throw new IOException("Invalid local request");
        gate.socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),port),1500);
        gate.socket.setSoTimeout(3500);
        return gate.socket;
    }
    private synchronized void abort(){
        if(timer.isShutdown())return;
        caller.interrupt();
        try{socket.close();}catch(IOException ignored){}
    }
    @Override public synchronized void close()throws IOException{
        owner.remove();
        timer.shutdownNow();
        socket.close();
    }
}
