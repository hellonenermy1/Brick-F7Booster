package com.brick.f7booster;

import android.content.pm.*;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ApexTest {
    @Test public void mobileLegends(){
        assertTrue(GameBook.matches("Mobile Legends: Bang Bang"));
        assertTrue(GameBook.matches("Mobile Legends"));
        assertTrue(GameBook.matches("Mobile Legends - Bang Bang"));
        assertTrue(GameBook.PLAY_IDS.contains("com.mobile.legends"));
    }
    @Test public void clashRoyale(){
        assertTrue(GameBook.matches("CLASH ROYALE™"));
        assertTrue(GameBook.PLAY_IDS.contains("com.supercell.clashroyale"));
    }
    @Test public void pokemonGo(){
        for(String name:new String[]{"Pokemon GO","Pokémon GO","Poke\u0301mon GO"})assertTrue(GameBook.matches(name));
        assertTrue(GameBook.PLAY_IDS.contains("com.nianticlabs.pokemongo"));
    }
    @Test public void noCompanionAliases(){
        for(String name:new String[]{"Pokémon GO Guide","Clash Royale Stats","Mobile Legends: Bang Bang Guide"})
            assertFalse(GameBook.matches(name));
        assertFalse(GameBook.PLAY_IDS.contains("com.mobile.legends.guide"));
    }
    @Test public void nativeToolsExcluded(){
        var a=new ActivityInfo();a.applicationInfo=new ApplicationInfo();a.applicationInfo.uid=10045;
        a.exported=true;a.enabled=true;a.applicationInfo.enabled=true;
        for(String pkg:new String[]{"com.miui.securitycenter","com.miui.powerkeeper","com.xiaomi.joyose",
                "com.miui.securityadd","com.miui.gamebooster","com.xiaomi.gameboosterglobal"}){
            a.packageName=pkg;a.applicationInfo.packageName=pkg;
            assertFalse(GameBook.launcher(a,"other.app"));
        }
    }
    @Test public void fullLibrary(){
        assertEquals(27,new java.util.HashSet<>(GameBook.HINTS).size());
        assertEquals(3,GameBook.PLAY_IDS.size());
        for(String pkg:GameBook.PLAY_IDS)assertFalse(GameBook.nativeComponent(pkg));
    }
    @Test public void titles(){
        for(String name:GameBook.HINTS)assertTrue(GameBook.matches(name));
        for(String name:new String[]{"Call of Duty®: Mobile","Subway Surf","Casino Slots, Poker","bloxd.io","Arena Breakout: Infinite"})
            assertTrue(name,GameBook.matches(name));
        for(String name:new String[]{"Chessboard","Chessify","Not Roblox","My Call of Duty"})assertFalse(GameBook.matches(name));
    }
    @Test public void scope(){
        var a=new ActivityInfo();a.applicationInfo=new ApplicationInfo();a.packageName="test.fixture";
        a.applicationInfo.packageName=a.packageName;a.applicationInfo.uid=10055;a.enabled=true;a.exported=true;
        a.applicationInfo.enabled=true;
        assertTrue(GameBook.launcher(a,"other.app"));assertFalse(GameBook.launcher(a,a.packageName));
        a.exported=false;assertFalse(GameBook.launcher(a,"other.app"));a.exported=true;
        a.applicationInfo.uid=99910055;assertFalse(GameBook.launcher(a,"other.app"));
        a.applicationInfo.uid=10055;a.applicationInfo.flags|=ApplicationInfo.FLAG_SUSPENDED;
        assertFalse(GameBook.launcher(a,"other.app"));
    }
    @Test public void detectInstalledAndKeepRemoval()throws Exception{
        var instrumentation=InstrumentationRegistry.getInstrumentation();
        var c=instrumentation.getTargetContext();
        var pkg=instrumentation.getContext().getPackageName();
        var book=new GameBook(c);
        var owner=((App)c.getApplicationContext()).runtime();
        book.forget(pkg);
        c.getSharedPreferences("game-book-v1",0).edit().remove("hidden:"+pkg).commit();
        try{
            var first=book.discover(owner);
            assertEquals(1L,first.games().stream().filter(e->e.id().pkg().equals(pkg)).count());
            var entry=book.saved(pkg);
            assertTrue(owner.permanent().contains(entry.id()));
            assertFalse(entry.slow());
            assertEquals(0,book.discover(owner).added());
            book.forget(pkg);
            assertFalse(book.discover(owner).games().contains(entry));
            book.confirm(entry,true,owner);
            assertTrue(book.saved(pkg).slow());
        }finally{book.forget(pkg);}
    }
    @Test public void requestPreferred(){
        assertEquals(GpuClock.Source.REQUEST,GpuClock.pick("500000000","450000000").source());
    }
    @Test public void driverFallback(){
        for(String raw:new String[]{"0","Permission denied",null,"junk"}){
            var gpu=GpuClock.pick(raw,"450000000");
            assertEquals(GpuClock.Source.DEVFREQ,gpu.source());assertEquals("450.0 MHz",gpu.label());
        }
    }
    @Test public void failures(){
        assertEquals(GpuClock.Source.DENIED,GpuClock.pick("cat: Permission denied","junk").source());
        assertEquals(GpuClock.Source.IDLE,GpuClock.pick("0",null).source());
        assertEquals(GpuClock.Source.MISSING,GpuClock.pick("No such file or directory",null).source());
        assertEquals(GpuClock.Source.INVALID,GpuClock.pick("12","-1234567").source());
    }
    @Test public void noInventedFrequency(){
        try{new GpuClock(500000000,GpuClock.Source.DENIED);fail();}catch(IllegalArgumentException expected){}
        try{new GpuClock(-1,GpuClock.Source.REQUEST);fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void maxAndCompare(){
        var c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("Max",c.getString(R.string.gaming_mode));
        assertEquals("Compare run",c.getString(R.string.launch_game));
    }
}
