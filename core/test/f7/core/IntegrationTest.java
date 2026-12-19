package f7.core;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Synthetic fault, IPC-policy and command-lane tests. Not Android/device evidence. */
public final class IntegrationTest {
    private static int count;
    private static void check(boolean ok){if(!ok)throw new AssertionError("integration check "+(count+1));count++;}
    private static final Identity APP=new Identity("test.candidate",0,10010,1,"a".repeat(64));
    private static final Identity GAME=new Identity("test.game",0,10011,1,"a".repeat(64));
    private static Recovery.Record record(){return new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),APP,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);}
    private static final class Fake implements ReadExecutor.Child {
        final InputStream input;final int exit;final AtomicLong clock;final boolean finishes;
        boolean closed;
        Fake(String text,int exit,AtomicLong clock,boolean finishes){input=new ByteArrayInputStream(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));this.exit=exit;this.clock=clock;this.finishes=finishes;}
        public InputStream output(){return input;}
        public boolean await(long ms){if(!finishes)clock.addAndGet(ms);return finishes;}
        public int exitCode(){return exit;}
        public void close(){closed=true;}
    }
    public static int run()throws Exception {
        count=0;
        for(var q:ReadExecutor.Query.values()){
            var argv=ReadExecutor.argv(q);check(argv.size()==2);check(argv.get(0).startsWith("/system/bin/"));
            check(!argv.contains("sh"));check(!argv.contains("-c"));
            try{argv.add("arbitrary");throw new AssertionError();}catch(UnsupportedOperationException expected){count++;}
        }
        var clock=new AtomicLong(1);
        for(var status:ReadExecutor.Status.values()){
            // Successful reads, nonzero exits, deadline and output cap each get a real lane.
            if(status!=ReadExecutor.Status.OK&&status!=ReadExecutor.Status.UNAVAILABLE&&status!=ReadExecutor.Status.TIMEOUT&&status!=ReadExecutor.Status.OVERSIZE)continue;
            clock.set(1);var fake=new Fake(status==ReadExecutor.Status.OVERSIZE?"x".repeat(16385):"2000\n",status==ReadExecutor.Status.UNAVAILABLE?1:0,clock,status!=ReadExecutor.Status.TIMEOUT);
            try(var lane=new ReadExecutor(clock::get,argv->fake)){
                var r=lane.inspect(ReadExecutor.Query.SHELL_UID,new Budget(1));check(r.status()==status);check(status==ReadExecutor.Status.OK||r.output().isEmpty());check(fake.closed);
            }
        }
        var launched=new AtomicInteger();var canceled=new Budget(1);canceled.cancel();
        try(var lane=new ReadExecutor(clock::get,argv->{launched.incrementAndGet();throw new IOException();})){
            check(lane.inspect(ReadExecutor.Query.MEMINFO,canceled).status()==ReadExecutor.Status.TIMEOUT);check(launched.get()==0);
        }
        clock.set(1);
        try(var lane=new ReadExecutor(clock::get,argv->{throw new SecurityException();})){
            check(lane.inspect(ReadExecutor.Query.MEMINFO,new Budget(1)).status()==ReadExecutor.Status.DENIED);
        }
        for(String uid:List.of("0\n","1000\n","2000 garbage\n","")){
            launched.set(0);
            try(var lane=new ReadExecutor(clock::get,argv->{launched.incrementAndGet();return new Fake(uid,0,clock,true);})){
                var caps=CapabilityDetector.inspect(lane,new Budget(1));check(launched.get()==1);check(caps.get(Capabilities.Key.SHELL_UID).status()!=Capabilities.Status.SUPPORTED);check(!caps.containsKey(Capabilities.Key.MEMORY));
            }
        }
        String mem="MemTotal: 12000000 kB\nMemAvailable: 4000000 kB\nSwapTotal: 100 kB\n";
        var parsed=MeminfoParser.parse(mem).orElseThrow();check(parsed.totalBytes()==12288000000L);check(parsed.availableBytes()==4096000000L);
        for(String bad:List.of("", "MemTotal: 1 kB", "MemTotal: 1 kB\nMemAvailable: 2 kB",mem+"MemTotal: 1 kB",mem.replace("kB","MB"),mem.replace("12000000","9223372036854775807"),mem.replace("4000000","-1")))check(MeminfoParser.parse(bad).isEmpty());
        try(var lane=new ReadExecutor(clock::get,argv->new Fake(argv.get(0).endsWith("id")?"2000\n":argv.get(1).equals("/proc/meminfo")?mem:"some avg10=0.10 avg60=0.10 avg300=0.10 total=10\n",0,clock,true))){
            var caps=CapabilityDetector.inspect(lane,new Budget(1));check(caps.size()==5);for(var cap:caps.values())check(cap.status()==Capabilities.Status.SUPPORTED);
        }
        List<Protection.Evidence> inventory=List.of(new Protection.Evidence(GAME,Set.of(Protection.Risk.GAME),true,1),new Protection.Evidence(APP,Set.of(),false,1));
        var rows=new Inventory(inventory,Map.of(),Set.of(),1);check(rows.size()==2);check(rows.page(0,1).get(0).verdict()==Protection.Verdict.UNKNOWN);check(rows.page(1,1).get(0).verdict()==Protection.Verdict.PROTECTED);check(rows.page(2,100).isEmpty());
        for(var step:Journal.Step.values()){
            Path dir=Files.createTempDirectory("f7-fault-");
            var clean=new Journal.Store(dir);clean.initialize();var tx=record();
            var failing=new Journal.Store(dir,s->{if(s==step)throw new IOException("injected "+s);});
            try{failing.prepare(0,tx);throw new AssertionError("fault missed");}catch(IOException expected){count++;}
            var persisted=new Journal.Store(dir).load();
            boolean afterRename=step.ordinal()>=Journal.Step.AFTER_RENAME.ordinal();
            check(persisted.revision()==(afterRename?1:0));check(persisted.records().size()==(afterRename?1:0));
            check(RecoveryStartup.inspect(new Journal.Store(dir)).status()==(afterRename?RecoveryStartup.Status.PENDING:RecoveryStartup.Status.EMPTY));
            try(var stream=Files.list(dir)){check(stream.noneMatch(p->p.toString().endsWith(".tmp")));}
            delete(dir);
        }
        // Inject each persistence boundary at each recovery transition, including restored.
        for(var phase:List.of(Recovery.Phase.APPLYING,Recovery.Phase.APPLIED_VERIFIED,Recovery.Phase.RESTORE_PENDING,Recovery.Phase.RESTORED_VERIFIED))for(var step:Journal.Step.values()){
            Path dir=Files.createTempDirectory("f7-transition-");var store=new Journal.Store(dir);store.initialize();var tx=record();var state=store.prepare(0,tx);
            for(var prior:List.of(Recovery.Phase.APPLYING,Recovery.Phase.APPLIED_VERIFIED,Recovery.Phase.RESTORE_PENDING)){
                if(prior==phase)break;state=store.advance(state.revision(),tx.transaction(),prior);
            }
            var before=state;var failing=new Journal.Store(dir,s->{if(s==step)throw new IOException("injected");});
            try{failing.advance(before.revision(),tx.transaction(),phase);throw new AssertionError();}catch(IOException expected){count++;}
            var persisted=store.load();check(persisted.records().get(0).phase()==(step.ordinal()>=Journal.Step.AFTER_RENAME.ordinal()?phase:before.records().get(0).phase()));
            check(persisted.blocksSession());check(RecoveryStartup.inspect(store).status()==RecoveryStartup.Status.PENDING);delete(dir);
        }
        // Real subprocess death: locks are released by the OS, no Java cleanup runs.
        for(var step:Journal.Step.values()){
            Path crashDir=Files.createTempDirectory("f7-hard-crash-");var disk=new Journal.Store(crashDir);disk.initialize();
            Process child=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-cp",System.getProperty("java.class.path"),"f7.core.JournalCrashProbe",crashDir.toString(),step.name()).redirectErrorStream(true).start();
            try{
                check(child.waitFor(5,java.util.concurrent.TimeUnit.SECONDS));check(child.exitValue()==73);
                var reopened=new Journal.Store(crashDir).load();
                boolean renamed=step.ordinal()>=Journal.Step.AFTER_RENAME.ordinal();
                check(reopened.revision()==(renamed?1:0));check(reopened.blocksSession()==renamed);
            }finally{child.destroyForcibly();delete(crashDir);}
        }
        Path dir=Files.createTempDirectory("f7-coordinator-");var store=new Journal.Store(dir);store.initialize();var coordinator=new Coordinator(store);
        var token=coordinator.begin(1).orElseThrow();check(coordinator.begin(1).isEmpty());
        check(coordinator.arm(token,GAME,List.of(new Protection.Approval(APP,true,true)),Set.of(),2));
        var p=new Session.Presence(GAME,3,true,true,true,true,true,Session.Thermal.NORMAL);check(coordinator.observe(token,p,3));
        check(coordinator.preview(token,new Protection.Evidence(APP,Set.of(),true,4),4)==Protection.Verdict.PREVIEW_ONLY);
        store.prepare(0,record());check(coordinator.preview(token,new Protection.Evidence(APP,Set.of(),true,5),5)==Protection.Verdict.UNKNOWN);check(coordinator.state()==Session.State.RECOVERY_PENDING);check(coordinator.begin(6).isEmpty());
        for(var op:ReleaseGate.Operation.values())check(coordinator.permits(op)==(op==ReleaseGate.Operation.INSPECT));delete(dir);
        return count;
    }
    private static void delete(Path dir)throws IOException{try(var files=Files.list(dir)){for(Path p:files.toList())Files.delete(p);}Files.delete(dir);}
    private IntegrationTest(){}
}
