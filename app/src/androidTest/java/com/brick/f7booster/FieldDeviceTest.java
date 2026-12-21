package com.brick.f7booster;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FieldDeviceTest {
    private static final String PREFIX="Wireless read-only sources\nSHELL_UID: SUPPORTED\nCPU_PSI: UNAVAILABLE\nMEMORY_PSI: SUPPORTED\nIO_PSI: DENIED\nMEMORY: SUPPORTED\n";
    private static final String END="Mutations: DISABLED";
    @Test public void shellRejectsMissingAndStale(){
        var shell=FieldReport.parse(PREFIX+END,5);
        assertNotNull(shell);
        assertTrue(FieldReport.fresh(shell,60005));
        assertFalse(FieldReport.fresh(shell,60006));
        assertFalse(FieldReport.fresh(shell,4));
        assertNull(FieldReport.parse(PREFIX+"MEMORY: DENIED\n"+END,5));
        assertNull(FieldReport.parse(PREFIX.replace("SHELL_UID: SUPPORTED","SHELL_UID: DENIED")+END,5));
        assertNull(FieldReport.parse(PREFIX+"x".repeat(4096)+END,5));
        assertNull(FieldReport.parse(PREFIX,5));
    }
    @Test public void neverEnables(){
        assertEquals(20,FieldReport.CASES.size());
        for(var op:ReleaseGate.Operation.values())assertEquals(op==ReleaseGate.Operation.INSPECT,ReleaseGate.permits(op));
        assertEquals("Untested",FieldReport.STATES[0]);
    }
    @Test public void cancellation(){
        var b=new Budget(SystemClock.elapsedRealtime());b.cancel();
        try{FieldReport.capture(null,null,null,new int[20],b);fail("canceled");}
        catch(java.util.concurrent.CancellationException expected){assertEquals(0,b.remaining(SystemClock.elapsedRealtime()));}
        catch(Exception unexpected){throw new AssertionError(unexpected);}
    }
    @Test public void realDeviceSnapshot()throws Exception{
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            var ref=new AtomicReference<MainActivity>();
            scenario.onActivity(ref::set);
            var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
            var app=(App)ctx.getApplicationContext();
            var data=FieldReport.capture(ref.get(),app.runtime(),null,new int[20],new Budget(SystemClock.elapsedRealtime()));
            assertEquals(23,data.getJSONObject("capabilities").length());
            assertEquals("BLOCKED",data.getString("release"));
            assertFalse(data.has("shell"));
            for(var name:FieldReport.CASES)assertEquals("Untested",data.getJSONObject("manual").getString(name));
            assertEquals(64,data.getString("apkSha256").length());
            assertTrue(FieldReport.summary(data).contains("20 pending"));
            String raw=data.toString(2);
            assertFalse(raw.contains("com.brick.f7booster.paircheck.test"));
            assertFalse(raw.contains("serial"));
            Files.write(ctx.getFilesDir().toPath().resolve("field-control.json"),raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
