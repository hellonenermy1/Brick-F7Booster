package f7.core;

import java.util.*;

/** Shared authentication policy. Production evidence must come from Binder/PackageManager. */
public final class CallerGuard {
    public record Peer(int serviceUid,int callerUid,int installedUid,List<String> uidPackages,Identity installed){
        public Peer{uidPackages=List.copyOf(uidPackages);}
    }
    public static boolean permits(Peer peer,Identity expected){
        return peer!=null&&expected!=null&&peer.serviceUid()==2000&&peer.callerUid()==expected.uid()
            &&peer.installedUid()==expected.uid()&&expected.equals(peer.installed())
            &&peer.uidPackages().equals(List.of(expected.pkg()));
    }
    public static final class Lease {
        private UUID nonce;
        private long start,last;
        private boolean consumed;
        public synchronized String open(long now){if(now<0||nonce!=null&&now<last)throw new IllegalArgumentException();start=last=now;consumed=false;nonce=UUID.randomUUID();return nonce.toString();}
        public synchronized boolean current(String token,long now){return token!=null&&token.length()==36&&nonce!=null&&token.equals(nonce.toString())&&now>=last&&now>=start&&now-start<60000;}
        public synchronized boolean consume(String token,long now){if(!current(token,now)||consumed)return false;last=now;consumed=true;return true;}
        public synchronized boolean cancel(String token,long now){if(!current(token,now))return false;invalidate();return true;}
        public synchronized void invalidate(){nonce=null;consumed=true;}
    }
    private CallerGuard(){}
}
