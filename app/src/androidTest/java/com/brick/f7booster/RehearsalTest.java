package com.brick.f7booster;

import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import org.junit.*;
import static org.junit.Assert.*;

public final class RehearsalTest {
    private Path dir;
    private Journal.Store store;
    private final Identity id=new Identity("fixture.test",0,10100,1,"a".repeat(64));
    private final UUID session=UUID.randomUUID(),tx=UUID.randomUUID();
    private Recovery.Record record(Identity app,UUID key){
        return new Recovery.Record(1,session,key,app,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);
    }
    @Before public void setup()throws Exception{
        dir=Files.createTempDirectory(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir().toPath(),"journal-test-");
        store=new Journal.Store(dir);
        store.initialize();
        store.prepare(0,record(id,tx));
    }
    @After public void clean()throws Exception{
        try(var files=Files.list(dir)){for(Path p:files.toArray(Path[]::new))Files.delete(p);}
        Files.delete(dir);
    }
    @Test public void repeatAndIsolate()throws Exception{
        var old=store.load();
        RecoveryRehearsal.run(dir);
        RecoveryRehearsal.run(dir);
        assertEquals(old,store.load());
        try(var files=Files.list(dir)){assertEquals(2L,files.count());}
    }
    @Test public void sharedUidRejected()throws Exception{
        try{store.prepare(1,record(new Identity("fixture.other",0,id.uid(),2,id.cert()),UUID.randomUUID()));fail();}
        catch(IllegalArgumentException expected){assertEquals(1,store.load().revision());}
    }
    @Test public void changedDuringReview()throws Exception{
        try{
            RecoveryReview.inspect(store,app->{
                store.advance(1,tx,Recovery.Phase.APPLYING);
                return new RecoveryReview.Observation(app,Recovery.Mode.DEFAULT,true,false,false);
            });
            fail();
        }catch(IOException expected){assertEquals(2,store.load().revision());}
    }
    @Test public void corruptBlocksRestart()throws Exception{
        Files.write(dir.resolve("journal.bin"),new byte[]{1});
        assertEquals(RecoveryStartup.Status.UNAVAILABLE,RecoveryStartup.inspect(store).status());
        assertTrue(new Coordinator(store).begin(1).isEmpty());
        assertEquals(1L,Files.size(dir.resolve("journal.bin")));
    }
    @Test public void unresolvedArchiveRejected()throws Exception{
        try{store.archiveRestored(1);fail();}
        catch(IOException expected){assertTrue(store.load().blocksSession());}
    }
    @Test public void reinstallRequiresReview()throws Exception{
        var changed=new Identity(id.pkg(),0,id.uid(),2,id.cert());
        var review=RecoveryReview.inspect(store,app->new RecoveryReview.Observation(changed,Recovery.Mode.DEFAULT,true,false,false));
        assertEquals(Recovery.Decision.REVIEW_REQUIRED,review.get(0).decision());
    }
    @Test public void staleWriterRejected()throws Exception{
        var old=store.load();
        try{new Journal.Store(dir).advance(0,tx,Recovery.Phase.APPLYING);fail();}
        catch(IOException expected){assertEquals(old,store.load());}
    }
    @Test public void uncertainOwnerBlocked()throws Exception{
        store.advance(1,tx,Recovery.Phase.APPLYING);
        var review=RecoveryReview.inspect(store,app->new RecoveryReview.Observation(app,Recovery.Mode.IGNORE,true,false,true));
        assertEquals(Recovery.Decision.REVIEW_REQUIRED,review.get(0).decision());
        assertEquals(TransactionAuthority.Outcome.DISABLED,TransactionAuthority.readOnly(store).restore(tx));
    }
}
