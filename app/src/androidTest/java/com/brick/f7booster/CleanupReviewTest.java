package com.brick.f7booster;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.Identity;
import f7.core.Protection;
import f7.core.SafetySnapshot;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class CleanupReviewTest {
    private static final Identity ID=new Identity("fixture.app",0,10001,1,"a".repeat(64));
    @Test public void missingAndOldSignalsCannotClearReview(){
        var s=new SafetySnapshot(ID);
        for(var risk:Protection.Risk.values())s.record(risk,SafetySnapshot.State.CLEAR,"fixture",1);
        assertTrue(CleanupReview.describe(ID,s,1,2).contains("no approval"));
        assertTrue(CleanupReview.describe(ID,s,1,1002).contains("incomplete evidence"));
        assertTrue(CleanupReview.describe(ID,s,1,5001).contains("expired"));
        assertTrue(CleanupReview.describe(ID,s,2,1).contains("expired"));
        assertTrue(CleanupReview.describe(ID,new SafetySnapshot(ID),1,2).contains("media"));
    }
    @Test public void selectedGameReviewDoesNotEnrollTarget()throws Exception{
        var inst=InstrumentationRegistry.getInstrumentation();
        var ctx=inst.getTargetContext();
        var target=AndroidIdentity.resolve(ctx,inst.getContext().getPackageName());
        var runtime=((App)ctx.getApplicationContext()).runtime();
        var before=runtime.permanent();
        var state=runtime.state();
        String report=CleanupReview.inspect(ctx,runtime,target,target);
        assertTrue(report,report.startsWith("Protected"));
        assertTrue(report,report.contains("Selected game or same UID") || report.contains("Platform game category"));
        assertFalse(report.contains(target.cert()));
        assertEquals(before,runtime.permanent());
        assertEquals(state,runtime.state());
    }
    @Test public void changedInstallCannotGainPermanentSelection()throws Exception{
        var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var self=AndroidIdentity.resolve(ctx,ctx.getPackageName());
        var changed=new Identity(self.pkg(),0,self.uid(),self.installed()+1,self.cert());
        var runtime=((App)ctx.getApplicationContext()).runtime();
        var before=runtime.permanent();
        try{runtime.protect(changed);fail("stale identity");}
        catch(SecurityException expected){assertEquals(before,runtime.permanent());}
        assertTrue(CleanupReview.describe(changed,new SafetySnapshot(self),1,2).contains("changed"));
    }
}
