package f7.core;
import java.util.*;
/** Strict, bounded parser for Linux PSI. Absent or malformed data remains unknown. */
public final class PsiParser {
    public record Row(double avg10,double avg60,double avg300,long totalMicros) {}
    public record Snapshot(Row some,Optional<Row> full) {}
    public static Optional<Snapshot> parse(String text) {
        if(text==null||text.length()>1024)return Optional.empty();
        Row some=null,full=null;
        try{
            for(String line:text.strip().split("\\R")){
                String[] p=line.strip().split("[ \\t]+");
                if(p.length!=5||!p[1].matches("avg10=[0-9]{1,3}(\\.[0-9]{1,6})?")||!p[2].matches("avg60=[0-9]{1,3}(\\.[0-9]{1,6})?")||!p[3].matches("avg300=[0-9]{1,3}(\\.[0-9]{1,6})?")||!p[4].matches("total=[0-9]{1,19}"))return Optional.empty();
                Row row=new Row(Double.parseDouble(p[1].substring(6)),Double.parseDouble(p[2].substring(6)),Double.parseDouble(p[3].substring(7)),Long.parseLong(p[4].substring(6)));
                if(row.avg10()>100||row.avg60()>100||row.avg300()>100)return Optional.empty();
                if(p[0].equals("some")&&some==null)some=row;else if(p[0].equals("full")&&full==null)full=row;else return Optional.empty();
            }
            return some==null?Optional.empty():Optional.of(new Snapshot(some,Optional.ofNullable(full)));
        }catch(NumberFormatException e){return Optional.empty();}
    }
    private PsiParser(){}
}
