package f7.core;
import java.util.*;
/** Full bounded read-only inventory, including protected and uncertain entries. */
public final class Inventory {
    public record Row(Identity identity,Protection.Verdict verdict,Set<Protection.Risk> reasons,long observedAt){public Row{reasons=Set.copyOf(reasons);}}
    private final List<Row> rows;
    public Inventory(Collection<Protection.Evidence> evidence,Map<Identity,Protection.Approval> approvals,Set<Identity> excluded,long now){
        if(evidence==null||evidence.size()>4096)throw new IllegalArgumentException("inventory bound");
        var out=new ArrayList<Row>();var names=new HashSet<String>();
        for(var e:evidence){
            if(e==null||!names.add(e.identity().pkg()))throw new IllegalArgumentException("duplicate identity");
            out.add(new Row(e.identity(),Protection.evaluate(e,approvals.get(e.identity()),excluded,now,5000),e.risks(),e.observedAt()));
        }
        out.sort(Comparator.comparing(r->r.identity().pkg()));rows=List.copyOf(out);
    }
    public int size(){return rows.size();}
    public List<Row> page(int offset,int count){
        if(offset<0||offset>rows.size()||count<1||count>100)throw new IllegalArgumentException("page");
        return rows.subList(offset,Math.min(rows.size(),offset+count));
    }
}
