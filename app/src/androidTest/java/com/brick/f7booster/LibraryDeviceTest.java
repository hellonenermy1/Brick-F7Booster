package com.brick.f7booster;

import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import java.util.OptionalDouble;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LibraryDeviceTest {
    private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
    private String fixture(){return InstrumentationRegistry.getInstrumentation().getContext().getPackageName();}
    @Test public void hintsAreNotIdentities(){
        assertEquals(24,GameBook.HINTS.size());
        for(String hint:GameBook.HINTS)assertTrue(GameBook.matches(hint));
        assertTrue(GameBook.matches("CALL OF DUTY: Mobile"));
        assertFalse(GameBook.matches("Chessboard unrelated"));
        assertFalse(GameBook.clean("Game\n\u202ename").contains("\u202e"));
    }
    @Test public void savedGameBindsVersionAndProtects()throws Exception{
        var book=new GameBook(context());
        var runtime=new SafetyRuntime(context());
        var game=book.inspect(AndroidIdentity.resolve(context(),fixture()));
        try{
            book.confirm(game,false,runtime);
            book.confirm(game,true,runtime);
            assertTrue(new GameBook(context()).saved(fixture()).slow());
            assertEquals(1,book.packages().size());
            var stale=new GameBook.Entry(game.id(),game.version()+1,game.updated(),game.label(),true,false);
            try{book.confirm(stale,false,runtime);fail("wrong version");}catch(SecurityException expected){assertTrue(book.saved(fixture()).slow());}
        }finally{book.forget(fixture());}
        assertTrue(runtime.permanent().contains(game.id()));
        assertTrue(book.packages().isEmpty());
    }
    @Test public void historyIsPrivateBoundedAndSeparate()throws Exception{
        var book=new GameBook(context());
        var runtime=new SafetyRuntime(context());
        var game=book.inspect(AndroidIdentity.resolve(context(),fixture()));
        book.clear();
        try{
            book.confirm(game,false,runtime);
            var saved=book.saved(fixture());
            var monitor=new AdaptiveScan(false);
            for(int i=0;i<98;i++){
                var memory=new Pressure.Memory(4194304000L,8000000000L,false,OptionalDouble.empty());
                var f=new AdaptiveScan.Input(i*100L,i*100L+5,memory,OptionalDouble.empty(),OptionalDouble.empty(),
                    OptionalDouble.empty(),Session.Thermal.NORMAL,100,500);
                book.record(saved,f,monitor.accept(f,f.end()));
            }
            String export=book.export();
            assertEquals(96,new JSONObject(export).getJSONArray("samples").length());
            assertFalse(export.contains(fixture()));assertFalse(export.contains(game.id().cert()));
            assertTrue(book.trends(saved).contains("Last 12"));
            book.confirm(game,true,runtime);
            assertTrue(book.trends(book.saved(fixture())).contains("No matching samples"));
            book.clear();
            assertEquals(0,new JSONObject(book.export()).getJSONArray("samples").length());
            assertTrue(runtime.permanent().contains(game.id()));
            assertTrue(book.saved(fixture()).slow());
        }finally{book.clear();book.forget(fixture());}
    }
    private static Button button(View v,String name){
        if(v instanceof Button b&&name.contentEquals(b.getText()))return b;
        if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            var match=button(group.getChildAt(i),name);if(match!=null)return match;
        }
        return null;
    }
    @Test public void tabsAndRecreation(){
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{
                var root=a.getWindow().getDecorView();
                for(String name:new String[]{"Games","Protect","Home","Settings","History"}){
                    var tab=button(root,name);assertNotNull(tab);tab.performClick();assertTrue(tab.isSelected());
                }
                assertFalse(((CheckBox)button(root,a.getString(R.string.remember))).isChecked());
            });
            scenario.recreate();
            scenario.onActivity(a->assertTrue(button(a.getWindow().getDecorView(),"History").isSelected()));
        }
    }
}
