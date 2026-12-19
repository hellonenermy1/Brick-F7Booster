package f7.core;
import java.util.Objects;
public record Identity(String pkg, int user, int uid, long installed, String cert) {
    public Identity {
        Objects.requireNonNull(pkg); Objects.requireNonNull(cert);
        if (pkg.length()>255 || !pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")) throw new IllegalArgumentException("package");
        if (user!=0 || uid<10000 || uid>19999 || installed<=0 || !cert.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("identity not supported");
    }
}
