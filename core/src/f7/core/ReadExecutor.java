package f7.core;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Serialized, bounded, read-only process lane. No caller-supplied paths or argv. */
public final class ReadExecutor implements AutoCloseable {
    public enum Query { SHELL_UID, CPU_PSI, MEMORY_PSI, IO_PSI, MEMINFO }
    public enum Status { OK, DENIED, UNAVAILABLE, FAILED, TIMEOUT, CANCELED, OVERSIZE }
    public record Result(Status status,String output,long at) {}
    public interface Clock { long now(); }
    public interface Child extends AutoCloseable {
        InputStream output();
        boolean await(long millis) throws InterruptedException;
        int exitCode();
        @Override void close();
    }
    public interface Launcher { Child start(List<String> argv) throws IOException; }
    public static final int MAX_OUTPUT=16384;
    private final Clock clock;
    private final Launcher launcher;
    private volatile boolean closed;
    private volatile Child active;
    private final ExecutorService reader=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"f7-bounded-reader");t.setDaemon(true);return t;
    });
    public ReadExecutor(Clock clock,Launcher launcher){this.clock=Objects.requireNonNull(clock);this.launcher=Objects.requireNonNull(launcher);}
    public static List<String> argv(Query query){
        return switch(Objects.requireNonNull(query)){
            case SHELL_UID -> List.of("/system/bin/id","-u");
            case CPU_PSI -> List.of("/system/bin/cat","/proc/pressure/cpu");
            case MEMORY_PSI -> List.of("/system/bin/cat","/proc/pressure/memory");
            case IO_PSI -> List.of("/system/bin/cat","/proc/pressure/io");
            case MEMINFO -> List.of("/system/bin/cat","/proc/meminfo");
        };
    }
    public synchronized Result inspect(Query q,Budget budget){
        Objects.requireNonNull(q);Objects.requireNonNull(budget);
        if(closed)return result(Status.CANCELED);
        long remaining=Math.min(1000,budget.remaining(clock.now()));
        if(remaining<=0)return result(Status.TIMEOUT);
        final long deadline=clock.now()+remaining;
        Future<byte[]> output=null;
        AtomicBoolean oversized=new AtomicBoolean();
        try{
            Child child=launcher.start(argv(q));active=child;
            if(closed){child.close();return result(Status.CANCELED);}
            output=reader.submit(()->{
                byte[] bytes=child.output().readNBytes(MAX_OUTPUT+1);
                if(bytes.length>MAX_OUTPUT){oversized.set(true);child.close();}
                return bytes;
            });
            while(true){
                if(closed||budget.remaining(clock.now())==0){return result(closed?Status.CANCELED:Status.TIMEOUT);}
                long left=deadline-clock.now();
                if(left<=0)return result(Status.TIMEOUT);
                if(child.await(Math.min(25,left)))break;
            }
            long left=Math.min(deadline-clock.now(),budget.remaining(clock.now()));
            if(left<=0)return result(Status.TIMEOUT);
            byte[] bytes=output.get(left,TimeUnit.MILLISECONDS);
            if(oversized.get())return result(Status.OVERSIZE);
            if(closed||budget.remaining(clock.now())==0)return result(Status.CANCELED);
            if(child.exitCode()!=0)return result(Status.UNAVAILABLE);
            String text=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
            if(text.indexOf('\u0000')>=0||text.indexOf('\ufffd')>=0)return result(Status.FAILED);
            return new Result(Status.OK,text,clock.now());
        }catch(SecurityException e){return result(Status.DENIED);}
        catch(TimeoutException e){return result(Status.TIMEOUT);}
        catch(InterruptedException e){Thread.currentThread().interrupt();return result(Status.CANCELED);}
        catch(IOException|ExecutionException|RejectedExecutionException e){return result(Status.FAILED);}
        finally{
            Child child=active;active=null;if(child!=null)child.close();
            if(output!=null)output.cancel(true);
        }
    }
    private Result result(Status status){return new Result(status,"",clock.now());}
    /** One non-shell executable, no grandchildren can be requested through this API. */
    public static Launcher processes(){return argv->{
        Process p=new ProcessBuilder(argv).redirectErrorStream(true).start();
        try{p.getOutputStream().close();}catch(IOException failure){p.destroyForcibly();throw failure;}
        return new Child(){
            public InputStream output(){return p.getInputStream();}
            public boolean await(long ms)throws InterruptedException{return p.waitFor(ms,TimeUnit.MILLISECONDS);}
            public int exitCode(){return p.exitValue();}
            public void close(){p.destroyForcibly();try{p.getInputStream().close();}catch(IOException ignored){/* closed */}}
        };
    };}
    @Override public void close(){closed=true;Child c=active;if(c!=null)c.close();reader.shutdownNow();}
}
