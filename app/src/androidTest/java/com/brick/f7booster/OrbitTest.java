package com.brick.f7booster;

import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import org.junit.Test;
import static org.junit.Assert.*;

public final class OrbitTest {
    private static View find(View v,String label){
        if(v instanceof TextView t && label.contentEquals(t.getText()))return v;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            var match=find(g.getChildAt(i),label);
            if(match!=null)return match;
        }
        return null;
    }
    @Test public void validFraction(){
        assertEquals(50,OrbitDial.percentage(1,2));
        assertEquals(0,OrbitDial.percentage(0,100));
        assertEquals(100,OrbitDial.percentage(Long.MAX_VALUE,Long.MAX_VALUE));
    }
    @Test public void missingFraction(){
        assertEquals(-1,OrbitDial.percentage(0,0));
        assertEquals(-1,OrbitDial.percentage(-1,1));
        assertEquals(-1,OrbitDial.percentage(3,2));
    }
    @Test public void navigateEveryTab(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{
                View root=a.getWindow().getDecorView();
                String[] names={"Games","Protect","History","Settings","Home"};
                int[] ids={R.string.saved_games,R.string.guard_check,R.string.saved_checks,R.string.theme,R.string.field_run};
                for(int i=0;i<names.length;i++){
                    var button=find(root,names[i]);
                    assertNotNull(button);assertTrue(button.performClick());assertTrue(button.isSelected());
                    assertTrue(find(root,a.getString(ids[i])).isShown());
                    assertTrue(find(root,"READ ONLY").isShown());
                }
            });
        }
    }
    @Test public void retainedTab(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->find(a.getWindow().getDecorView(),"Settings").performClick());
            scenario.recreate();
            scenario.onActivity(a->assertTrue(find(a.getWindow().getDecorView(),"Settings").isSelected()));
        }
    }
    @Test public void homeTools(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{
                var root=a.getWindow().getDecorView();
                for(int id:new int[]{R.string.rehearse,R.string.recovery_review,R.string.ports,R.string.quick_memory,R.string.quick_pair,R.string.compare_apps})
                    assertTrue(find(root,a.getString(id)).isShown());
                assertTrue(find(root,"AVAILABLE RAM").isShown());
            });
        }
    }
}
