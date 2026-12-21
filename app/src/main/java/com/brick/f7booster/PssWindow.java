package com.brick.f7booster;

/** Bounded visible monitor samples only. No new sampling task or persistent history. */
final class PssWindow {
    private final long[] kib=new long[12];
    private int size,next;
    void clear(){size=next=0;}
    void add(long value){
        kib[next]=value;
        next=(next+1)%kib.length;
        size=Math.min(size+1,kib.length);
    }
    long[] snapshot(){
        long[] copy=new long[size];
        for(int i=0;i<size;i++)copy[i]=kib[(next+12-size+i)%12];
        return copy;
    }
    String describe(){
        long min=Long.MAX_VALUE,max=0;
        int valid=0;
        for(int i=0;i<size;i++)if(kib[i]>0){
            valid++;
            min=Math.min(min,kib[i]);
            max=Math.max(max,kib[i]);
        }
        return "Visible app PSS · "+valid+"/"+size+" valid · "+
            (valid==0?"unknown":min+"–"+max+" KiB"+(max>=35*1024?" · at or above 35 MiB":""))+
            ". Combined steady use unverified.";
    }
}
