package f7.core;
import java.util.*;
/** Stable, bounded round robin over explicit candidates. No process or package changes. */
public final class Rotation {
    private final List<Identity> candidates;
    private int index;
    public Rotation(Collection<Identity> approved){
        if(approved==null||approved.size()>128)throw new IllegalArgumentException();
        Set<String> names=new HashSet<>();
        for(Identity i:approved)if(i==null||!names.add(i.pkg()))throw new IllegalArgumentException();
        candidates=List.copyOf(approved);
    }
    public synchronized List<Identity> next(int count){
        if(count<0||count>128)throw new IllegalArgumentException();
        ArrayList<Identity> out=new ArrayList<>();
        for(int j=0;j<Math.min(count,candidates.size());j++){out.add(candidates.get(index));index=(index+1)%candidates.size();}
        return List.copyOf(out);
    }
}
