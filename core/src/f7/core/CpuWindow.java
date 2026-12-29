package f7.core;

import java.util.OptionalDouble;
import f7.core.Capabilities.Status;

/** System tick share only. No PID or app attribution. Guest fields overlap user and nice. */
public final class CpuWindow {
    public record Estimate(Status status,OptionalDouble busy,long windowMs,String reason) {}
    private CpuWindow(){}
    private static Estimate unknown(String why){
        return new Estimate(Status.UNVERIFIED,OptionalDouble.empty(),0,why);
    }
    private static boolean denied(String row){
        return row!=null&&row.length()<256&&row.startsWith("head:")&&row.contains("/proc/stat")
            &&(row.endsWith("Permission denied")||row.endsWith("Operation not permitted"));
    }
    private static long[] ticks(String row){
        if(row==null||row.length()>512||row.contains("\n"))throw new IllegalArgumentException();
        String[] fields=row.strip().split("[ \\t]+");
        if(fields.length!=11||!"cpu".equals(fields[0]))throw new IllegalArgumentException();
        long[] values=new long[10];
        for(int i=0;i<values.length;i++){
            var field=fields[i+1];
            if(!field.matches("[0-9]{1,19}"))throw new IllegalArgumentException();
            values[i]=Long.parseLong(field);
        }
        return values;
    }
    public static Estimate measure(String first,String second,long ms){
        if(denied(first)||denied(second))return new Estimate(Status.DENIED,OptionalDouble.empty(),0,"System counter access denied");
        if(ms<250||ms>2000)return unknown("Invalid sampling interval");
        try{
            long[] a=ticks(first),b=ticks(second);
            long total=0,work=0;
            for(int i=0;i<10;i++){
                long delta=b[i]-a[i];
                if(delta<0)return unknown("Counter decreased");
                if(i>=8)continue;
                total=Math.addExact(total,delta);
                if(i!=3&&i!=4&&i!=7)work=Math.addExact(work,delta);
            }
            if(total<10||total>ms*1024)return unknown("Insufficient or implausible ticks");
            return new Estimate(Status.SUPPORTED,OptionalDouble.of(100.0*work/total),ms,"Aggregate CPU time across cores");
        }catch(IllegalArgumentException|ArithmeticException malformed){return unknown("Unrecognized system counters");}
    }
}
