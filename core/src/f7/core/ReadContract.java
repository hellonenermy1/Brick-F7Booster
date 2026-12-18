package f7.core;
import java.util.*;
/** Policy only. Caller evidence is not a Binder authentication mechanism. No command execution. */
public final class ReadContract {
    public enum Query { CAPABILITIES, MEMORY, CPU_PSI, MEMORY_PSI, IO_PSI, THERMAL }
    public record Caller(int uid,int user,String cert,boolean binderVerified) {}
    public static boolean permits(Caller c,int expectedUid,String expectedCert,int serviceUid,Query query,Budget budget,long now,long cost){
        return c!=null&&c.binderVerified()&&expectedUid>=10000&&expectedUid<=19999&&c.uid()==expectedUid&&c.user()==0&&serviceUid==2000&&expectedCert!=null&&expectedCert.matches("[0-9a-f]{64}")&&expectedCert.equals(c.cert())&&query!=null&&budget!=null&&budget.canStart(now,cost);
    }
    private ReadContract(){}
}
