package f7.core;

import java.io.IOException;
import java.util.Objects;

/** Conservative startup interlock for a future coordinator. No Android or
 * privileged operations, and no automatic initialization or journal deletion. */
public final class RecoveryStartup {
    public enum Status { EMPTY, PENDING, UNAVAILABLE }
    public record Result(Status status,int records,long revision) {}
    public static Result inspect(Journal.Store store){
        Objects.requireNonNull(store);
        try{
            var snapshot=store.load();
            return new Result(snapshot.blocksSession()?Status.PENDING:Status.EMPTY,
                snapshot.records().size(),snapshot.revision());
        }catch(IOException|RuntimeException e){
            return new Result(Status.UNAVAILABLE,-1,-1);
        }
    }
    /** Coordinator entry point; this is not a trusted IPC boundary. */
    public static Result enforce(Session session,Journal.Store store){
        Objects.requireNonNull(session);
        var result=inspect(store);
        if(result.status()!=Status.EMPTY)session.recoveryRequired();
        return result;
    }
    private RecoveryStartup(){}
}
