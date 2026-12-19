package com.brick.f7booster;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import f7.core.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;

/** Invoked in two instrumentation processes with app termination between them.
 * Dedicated fixture directory only; no real setting or runtime journal is changed.
 */
public final class AuthorityProcessTests {
    private Path directory(){return InstrumentationRegistry.getInstrumentation().getTargetContext().getNoBackupFilesDir().toPath().resolve("authority-process-fixture");}
    @Test public void prepareBeforeProcessDeath()throws Exception {
        Path dir=directory();Files.createDirectories(dir);var store=new Journal.Store(dir);store.initialize();
        var id=new Identity("test.disposable",0,10001,1,"a".repeat(64));
        store.prepare(0,new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),id,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1));
        assertEquals(RecoveryStartup.Status.PENDING,RecoveryStartup.inspect(store).status());
    }
    @Test public void recoverInNewProcess()throws Exception {
        Path dir=directory();var store=new Journal.Store(dir);
        try{assertEquals(RecoveryStartup.Status.PENDING,RecoveryStartup.inspect(store).status());assertTrue(new Coordinator(store).begin(1).isEmpty());assertEquals(Recovery.Mode.DEFAULT,store.load().records().get(0).original());}
        finally{try(var files=Files.list(dir)){for(Path file:files.toArray(Path[]::new))Files.delete(file);}Files.delete(dir);}
    }
}
