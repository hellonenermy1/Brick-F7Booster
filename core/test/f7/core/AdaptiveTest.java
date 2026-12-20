package f7.core;
import java.util.*;
import static f7.core.AdaptiveScan.*;

public final class AdaptiveTest {
    private static int n;
    private static void check(boolean b){if(!b)throw new AssertionError("D "+(n+1));n++;}
    private static Input frame(long start,long duration,double cpu,long free,Session.Thermal heat,long cost,long pss){
        return new Input(start,start+duration,new Pressure.Memory(free,8000000000L,false,OptionalDouble.of(2)),
            OptionalDouble.of(cpu),OptionalDouble.of(0),OptionalDouble.of(0),heat,cost,pss);
    }
    private static Input normal(long start,double cpu){
        return frame(start,50,cpu,4000000000L,Session.Thermal.NORMAL,1,1234);
    }
    private static Plan apply(AdaptiveScan a,Input i){return a.accept(i,i.end());}
    public static void main(String[] args){
        var normal=Session.Thermal.NORMAL;
        for(boolean endurance:List.of(false,true)){
            var a=new AdaptiveScan(endurance);
            check(apply(a,normal(0,75)).seconds()==(endurance?120:60));
            check(apply(a,normal(120000,75)).seconds()==(endurance?60:30));
            check(apply(a,normal(180000,74.99)).seconds()==(endurance?120:60));
            check(apply(a,normal(300000,0)).seconds()==(endurance?180:120));
            check(apply(a,normal(300000,0)).reason()==Reason.EXPIRED);
            check(apply(a,normal(600000,90)).reason()==Reason.NORMAL);
            check(apply(a,normal(810000,90)).reason()==Reason.NORMAL);
        }
        var a=new AdaptiveScan(false);
        check(a.accept(null,0).seconds()==0);
        check(a.accept(normal(50,50),99).seconds()==0);
        check(a.accept(normal(50,50),1101).seconds()==0);
        check(apply(a,frame(100,5000,20,4000000000L,normal,1,1)).reason()==Reason.EXPIRED);
        check(apply(a,frame(6000,2001,20,4000000000L,normal,1,1)).seconds()==180);
        check(apply(a,frame(9000,2000,20,4000000000L,normal,59999999,35839)).seconds()==60);
        check(apply(a,frame(12000,10,75,4000000000L,normal,60000000,1)).seconds()==180);
        check(apply(a,frame(13000,10,20,4000000000L,normal,1,35840)).seconds()==180);
        check(apply(a,frame(14000,10,20,858993459L,normal,1,1)).seconds()==0);
        check(apply(a,frame(15000,10,20,858993460L,normal,1,1)).seconds()==60);
        check(apply(a,frame(16000,10,20,1000000000L,normal,1,1)).seconds()==30);
        check(apply(a,frame(17000,10,20,1000000000L,Session.Thermal.MODERATE,1,1)).seconds()==180);
        check(apply(a,frame(18000,10,20,1000000000L,Session.Thermal.SEVERE,1,1)).seconds()==0);
        check(apply(a,frame(19000,10,20,1000000000L,Session.Thermal.UNKNOWN,1,1)).seconds()==0);
        for(int k=1;k<=1000;k++){
            var x=new Input(20000+100L*k,20001+100L*k,normal(0,0).memory(),OptionalDouble.empty(),
                    OptionalDouble.empty(),OptionalDouble.of(4),normal,100,4000);
            var p=apply(a,x);
            check(p.cpu()==Pressure.State.UNKNOWN&&p.ioStall()&&p.seconds()==60);
        }
        System.out.println("PASS Phase D "+n+" scheduler checks");
    }
}
