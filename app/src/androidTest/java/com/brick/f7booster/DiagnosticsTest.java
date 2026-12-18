package com.brick.f7booster;

import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;

/** Android lifecycle and filesystem smoke tests; emulator is not HyperOS qualification. */
@RunWith(AndroidJUnit4.class)
public final class DiagnosticsTest {
    private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
    @Test public void inventoryNeverInfersWriteApproval()throws Exception {
        var snapshot=AndroidInventory.collect(context());assertFalse(snapshot.rows().isEmpty());
        for(var row:snapshot.rows())assertTrue(row.reasons().contains("Live safety evidence incomplete: no intervention approved"));
        assertTrue(AndroidInventory.page(snapshot,0).contains("All entries blocked from intervention"));
    }
    @Test public void ordinaryProcessCannotConstructPrivilegedService()throws Exception {
        try{new ReadService(context());fail("Non-shell process accepted");}catch(SecurityException expected){assertTrue(expected.getMessage().contains("2000"));}
    }
    @Test public void journalSurvivesReopenAndBlocksCoordinator()throws Exception {
        Path dir=Files.createTempDirectory(context().getNoBackupFilesDir().toPath(),"android-journal-");
        try{
            var store=new Journal.Store(dir);store.initialize();assertEquals(RecoveryStartup.Status.EMPTY,RecoveryStartup.inspect(store).status());
            var id=new Identity("test.disposable",0,10001,1,"a".repeat(64));
            var tx=new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),id,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);
            store.prepare(0,tx);assertEquals(tx,new Journal.Store(dir).load().records().get(0));
            assertTrue(new Coordinator(new Journal.Store(dir)).begin(1).isEmpty());
            Files.write(dir.resolve("journal.bin"),new byte[]{1,2,3});assertEquals(RecoveryStartup.Status.UNAVAILABLE,RecoveryStartup.inspect(store).status());
        }finally{try(var files=Files.list(dir)){for(Path p:files.toArray(Path[]::new))Files.delete(p);}Files.delete(dir);}
    }
    @Test public void diagnosticsAndRecreationWorkWithoutShizuku()throws Exception {
        try(ActivityScenario<MainActivity> activity=ActivityScenario.launch(MainActivity.class)){
            activity.onActivity(a->{View button=find(a.getWindow().getDecorView(),a.getString(R.string.inspect));assertNotNull(button);button.performClick();});
            long end=android.os.SystemClock.elapsedRealtime()+10000;boolean[] completed={false};
            while(android.os.SystemClock.elapsedRealtime()<end&&!completed[0]){
                activity.onActivity(a->{String text=allText(a.getWindow().getDecorView());completed[0]=text.contains("Mutations: DISABLED");});
                if(!completed[0])Thread.sleep(100);
            }
            assertTrue("Local snapshot must complete on Android",completed[0]);
            activity.recreate();
            activity.onActivity(a->{View b=find(a.getWindow().getDecorView(),a.getString(R.string.connect));assertNotNull(b);b.performClick();assertTrue(allText(a.getWindow().getDecorView()).contains(a.getString(R.string.shizuku_unavailable)));});
            activity.onActivity(a->find(a.getWindow().getDecorView(),a.getString(R.string.cancel)).performClick());
        }
    }
    private static View find(View v,String text){if(v instanceof Button b&&text.contentEquals(b.getText()))return b;if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View found=find(group.getChildAt(i),text);if(found!=null)return found;}return null;}
    private static String allText(View v){StringBuilder out=new StringBuilder();if(v instanceof TextView text)out.append(text.getText());if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++)out.append(allText(group.getChildAt(i)));return out.toString();}
}
