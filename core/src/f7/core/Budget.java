package f7.core;
public final class Budget {
    private final long start;
    private boolean canceled;
    public Budget(long now){if(now<0)throw new IllegalArgumentException();start=now;}
    public synchronized void cancel(){canceled=true;}
    public synchronized long remaining(long now){return canceled||now<start||now-start>=5000?0:5000-(now-start);}
    public synchronized boolean canStart(long now,long maxDuration){return maxDuration>0&&remaining(now)>=maxDuration;}
}
