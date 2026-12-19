package f7.core;

import java.util.*;

/** Every protection category is accounted for; missing observations are UNKNOWN. */
public final class SafetySnapshot {
    public enum State { PROTECTED, CLEAR, UNKNOWN }
    public record Signal(State state,String source,long at){
        public Signal{Objects.requireNonNull(state);Objects.requireNonNull(source);if(at<0||source.isBlank()||source.length()>160)throw new IllegalArgumentException();}
    }
    private final Identity identity;
    private final EnumMap<Protection.Risk,Signal> signals=new EnumMap<>(Protection.Risk.class);
    public SafetySnapshot(Identity identity){this.identity=Objects.requireNonNull(identity);}
    public SafetySnapshot record(Protection.Risk risk,State state,String source,long at){
        Objects.requireNonNull(risk);Signal previous=signals.get(risk);
        // A positive protection cannot be erased by a later, narrower observation.
        if(previous==null||previous.state()!=State.PROTECTED)signals.put(risk,new Signal(state,source,at));
        return this;
    }
    public Map<Protection.Risk,Signal> signals(long now){
        var out=new EnumMap<Protection.Risk,Signal>(Protection.Risk.class);
        for(var risk:Protection.Risk.values())out.put(risk,signals.getOrDefault(risk,new Signal(State.UNKNOWN,"No qualified observation",now)));
        return Map.copyOf(out);
    }
    public Protection.Evidence evidence(long now,long maxAge){
        if(now<0||maxAge<0)throw new IllegalArgumentException();
        Set<Protection.Risk> protectedRisks=EnumSet.noneOf(Protection.Risk.class);
        boolean complete=true;long oldest=now;
        for(var risk:Protection.Risk.values()){
            var signal=signals.get(risk);
            if(signal==null||signal.at()>now||now-signal.at()>maxAge){complete=false;continue;}
            oldest=Math.min(oldest,signal.at());
            if(signal.state()==State.PROTECTED)protectedRisks.add(risk);
            if(signal.state()==State.UNKNOWN)complete=false;
        }
        return new Protection.Evidence(identity,protectedRisks,complete,oldest);
    }
}
