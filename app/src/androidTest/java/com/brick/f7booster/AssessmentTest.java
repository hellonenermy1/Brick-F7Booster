package com.brick.f7booster;

import static com.brick.f7booster.CleanupAssessment.*;
import static org.junit.Assert.*;
import org.junit.Test;
import f7.core.Pressure;
import java.util.List;

public final class AssessmentTest {
    private static final Pair BOTH=new Pair(75,75);
    private static String ticks(int busy,int idle){return "cpu "+busy+" 0 0 "+idle+" 0 0 0 0 0 0";}
    private static AppComparison.Reading point(int n){
        return new AppComparison.Reading("19 (CACHED_EMPTY)\n22 100 "+4*n+" 0 512\nCOUNT 1",
            n*500L,ticks(75*n,25*n));
    }
    private static AppComparison.Row row(boolean protect){
        return AppComparison.measure("private.target",point(0),point(1),point(2),100,8,4096,false,"",false,protect);
    }
    @Test public void exactThresholds(){
        assertEquals(Pattern.TWO_OVERLAPS,row(false).pattern());
        assertTrue(row(false).allCachedHints());
        assertEquals("INSUFFICIENT_EVIDENCE",row(false).decision());
    }
    @Test public void averageCannotHideSpike(){
        assertEquals(Pattern.SPIKE,BOTH.pattern(90,7.99));
        assertEquals(Pattern.SPIKE,BOTH.pattern(0,8));
        assertEquals(Pattern.BELOW,BOTH.pattern(0,0));
    }
    @Test public void independentSystemChecks(){
        assertEquals(Pattern.ONE_OVERLAP,new Pair(74.99,75).pattern(10,12));
        assertEquals(Pattern.NO_OVERLAP,new Pair(30,50).pattern(10,12));
        assertEquals(Pattern.SYSTEM_UNKNOWN,UNKNOWN.pattern(8,8));
    }
    @Test public void missingData(){
        assertEquals(Pattern.INCOMPLETE,BOTH.pattern(-1,100));
        assertEquals(Pattern.INCOMPLETE,BOTH.pattern(Double.NaN,8));
        assertFalse(new Pair(100,101).known());
    }
    @Test public void counterReversal(){
        var c=new AppComparison.Reading(point(2).raw(),1000,ticks(1,100));
        assertFalse(paired(point(0),point(1),c).known());
    }
    @Test public void rejectTimeGaps(){
        for(long t:new long[]{1,500,899,2501})
            assertFalse(paired(point(0),point(1),new AppComparison.Reading("",t,ticks(150,50))).known());
    }
    @Test public void protectionWins(){
        assertEquals("PROTECTED",row(true).decision());
        assertTrue(row(true).disposition().contains("protection signal"));
    }
    @Test public void noActionsOrNames()throws Exception{
        var data=new AppComparison(List.of(row(false)),Pressure.State.UNKNOWN).json();
        assertEquals(0,data.getInt("closeCount"));
        assertFalse(data.toString().contains("private.target"));
        var r=data.getJSONArray("ranked").getJSONObject(0);
        assertFalse(r.getBoolean("wouldClose"));
        assertEquals("TWO_OVERLAPS",r.getString("cpuPattern"));
        assertEquals(75,r.getDouble("systemFirstPercent"),0.0);
    }
    @Test public void transportBoundaries(){
        String sep="\n__BRICK_SYSTEM__\n";
        String raw=point(0).raw()+sep+point(0).system();
        assertNull(AppComparison.Reading.split(raw,0,151).system());
        assertEquals(point(0).raw(),AppComparison.Reading.split(raw,0,151).raw());
        assertEquals(point(0).system(),AppComparison.Reading.split(raw,0,150).system());
        assertTrue(AppComparison.Reading.split(raw+sep,0,100).raw().isEmpty());
        assertTrue(AppComparison.Reading.split("garbage",0,100).raw().isEmpty());
    }
    @Test public void memoryBoundaries(){
        assertTrue(safe(858993460L,false,0,true,false));
        assertFalse(safe(858993459L,false,0,true,false));
        assertFalse(safe(4000000000L,true,0,true,false));
    }
    @Test public void screenAndThermal(){
        assertFalse(safe(4000000000L,false,0,true,true));
        assertFalse(safe(4000000000L,false,0,false,false));
        for(int heat:new int[]{-1,2,3,7})assertFalse(safe(4000000000L,false,heat,true,false));
    }
}
