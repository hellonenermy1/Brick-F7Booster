package f7.core;
import java.nio.file.*;
import java.util.*;
/** Subprocess-only fixture. Hard termination bypasses close/finally handlers. */
public final class JournalCrashProbe {
    public static void main(String[] args)throws Exception {
        var step=Journal.Step.valueOf(args[1]);
        var store=new Journal.Store(Path.of(args[0]),at->{if(at==step)Runtime.getRuntime().halt(73);});
        var id=new Identity("test.disposable",0,10001,1,"a".repeat(64));
        store.prepare(0,new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),id,Recovery.Mode.ALLOW,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1));
        throw new AssertionError("Crash point not hit");
    }
    private JournalCrashProbe(){}
}
