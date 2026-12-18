package f7.core;
import java.util.*;
/** Linux kB is KiB here. Partial, duplicate or overflowing values are unknown. */
public final class MeminfoParser {
    public record Memory(long totalBytes,long availableBytes) {}
    public static Optional<Memory> parse(String text){
        if(text==null||text.length()>16384)return Optional.empty();
        Map<String,Long> values=new HashMap<>();
        try{
            for(String line:text.strip().split("\\R")){
                if(!line.startsWith("MemTotal:")&&!line.startsWith("MemAvailable:"))continue;
                String[] p=line.strip().split("\\s+");
                if(p.length!=3||!p[1].matches("[0-9]{1,19}")||!p[2].equals("kB")||values.containsKey(p[0]))return Optional.empty();
                values.put(p[0],Math.multiplyExact(Long.parseLong(p[1]),1024));
            }
            Long total=values.get("MemTotal:"),available=values.get("MemAvailable:");
            if(total==null||available==null||total<=0||available<0||available>total)return Optional.empty();
            return Optional.of(new Memory(total,available));
        }catch(ArithmeticException|NumberFormatException e){return Optional.empty();}
    }
    private MeminfoParser(){}
}
