package f7.core;
import java.util.*;
/** Live read adapters. Unsupported sources stay explicit, never guessed from the OS version. */
public final class CapabilityDetector {
    public static Map<Capabilities.Key,Capabilities.Observation> inspect(ReadExecutor executor,Budget budget){
        var result=new EnumMap<Capabilities.Key,Capabilities.Observation>(Capabilities.Key.class);
        for(var query:ReadExecutor.Query.values()){
            var read=executor.inspect(query,budget);
            var key=switch(query){case SHELL_UID->Capabilities.Key.SHELL_UID;case CPU_PSI->Capabilities.Key.CPU_PSI;case MEMORY_PSI->Capabilities.Key.MEMORY_PSI;case IO_PSI->Capabilities.Key.IO_PSI;case MEMINFO->Capabilities.Key.MEMORY;};
            boolean valid=read.status()==ReadExecutor.Status.OK&&switch(query){
                case SHELL_UID->read.output().strip().equals("2000");
                case MEMINFO->MeminfoParser.parse(read.output()).isPresent();
                default->PsiParser.parse(read.output()).isPresent();
            };
            var status=valid?Capabilities.Status.SUPPORTED:switch(read.status()){
                case DENIED->Capabilities.Status.DENIED;
                case UNAVAILABLE->Capabilities.Status.UNAVAILABLE;
                default->Capabilities.Status.UNVERIFIED;
            };
            result.put(key,new Capabilities.Observation(status,read.at(),valid?"Validated read-only source":"Read unavailable, unsupported identity or malformed output"));
            // Root/unknown service identity must never read further device sources.
            if(query==ReadExecutor.Query.SHELL_UID&&!valid)break;
        }
        return Map.copyOf(result);
    }
    private CapabilityDetector(){}
}
