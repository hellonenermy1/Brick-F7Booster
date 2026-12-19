package f7.core;
public final class ReleaseGate {
    public enum Operation { INSPECT, CACHED_CLEANUP, RESTRICT, RESTORE }
    public static boolean permits(Operation operation){return operation==Operation.INSPECT;}
    private ReleaseGate(){}
}
