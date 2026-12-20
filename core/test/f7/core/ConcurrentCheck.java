package f7.core;
import java.util.*;
import java.util.concurrent.*;
import static f7.core.InitialCleanup.*;
public final class ConcurrentCheck {
    static Identity id(int n){return new Identity("fixture.app"+n,0,11000+n,123,"b".repeat(64));}
    static Frame input(int time) {
        return new Frame(new Session.Presence(id(0),time,true,true,true,true,true,Session.Thermal.NORMAL),
            Window.SINGLE_GAME,Media.CLEAR,true,true,true,new Protection.Evidence(id(1),Set.of(),true,time),
            new ProcessKey(id(1),111,43),
            new Metrics.Sample("app",time,time-200,time,Metrics.Unit.PERCENT_ONE_CORE,9.0,true,id(1)),
            new Metrics.Sample("all",time,time-200,time,Metrics.Unit.PERCENT_ALL_CORES,78.0,true,null),4000000000L);
    }
    public static void main(String[] args) throws Exception {
        var peer=new CallerGuard.Peer(2000,id(2).uid(),id(2).uid(),List.of(id(2).pkg()),id(2));
        var pool=Executors.newFixedThreadPool(8);
        var first=input(200);
        var second=input(400);
        try {
            for(int i=0;i<500;i++){
                var gate=new InitialCleanup(id(2),id(0),List.of(new Protection.Approval(id(1),true,false)),Set.of(),0);
                if(gate.observe(gate.token(),peer,first,200)!=Result.NEED_SECOND_SAMPLE)throw new AssertionError();
                var barrier=new CyclicBarrier(8);
                Callable<Result> task=()->{barrier.await(3,TimeUnit.SECONDS);return gate.observe(gate.token(),peer,second,400);};
                var results=pool.invokeAll(Collections.nCopies(8,task));
                int count=0;
                for(var f:results)if(f.get()==Result.WOULD_ATTEMPT)count++;
                if(count!=1||gate.slotsUsed()!=1)throw new AssertionError();
            }
        }finally{pool.shutdownNow();}
        System.out.println("PASS 500 rounds, 4000 competing submissions, exactly one simulated slot each round");
    }
}
