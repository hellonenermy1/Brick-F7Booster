package f7.core;
import java.util.*;
public final class Metrics {
    public enum Unit { PERCENT_ONE_CORE, PERCENT_ALL_CORES, PERCENT_STALL_TIME, MIB }
    public record Sample(String source,long id,long start,long end,Unit unit,Double value,boolean coverageVerified,Identity subject) {
        public Sample{Objects.requireNonNull(source);Objects.requireNonNull(unit);if(source.isBlank()||source.length()>80||id<0||start<0||end<=start)throw new IllegalArgumentException();if(value!=null&&(!Double.isFinite(value)||value<0||(unit==Unit.PERCENT_ALL_CORES||unit==Unit.PERCENT_STALL_TIME)&&value>100))throw new IllegalArgumentException();}
        public boolean valid(long now,long age,Unit expected,Identity target){return value!=null&&coverageVerified&&now>=end&&age>=0&&now-end<=age&&unit==expected&&Objects.equals(subject,target);}
    }
    public static final class Window {
        private Sample last;
        private int consecutive;
        public int count(){return consecutive;}
        public void reset(){last=null;consecutive=0;}
        public boolean accept(Sample s,long now,long maxAge,long maxGap,double threshold,Unit unit,Identity target){
            if(s==null||maxGap<0||!Double.isFinite(threshold)||threshold<0||!s.valid(now,maxAge,unit,target)){consecutive=0;return false;}
            if(last!=null&&(!last.source().equals(s.source())||!Objects.equals(last.subject(),s.subject())||last.unit()!=s.unit())){consecutive=0;return false;}
            if(last!=null&&(s.id()<=last.id()||s.start()<last.end())){consecutive=0;return false;}
            if(last!=null&&s.start()-last.end()>maxGap)consecutive=0;
            last=s; consecutive=s.value()>=threshold?Math.min(3,consecutive+1):0;return true;
        }
    }
    private Metrics(){}
}
