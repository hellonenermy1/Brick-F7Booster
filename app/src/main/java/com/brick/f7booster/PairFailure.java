package com.brick.f7booster;

import java.io.IOException;
import java.net.*;
import java.security.cert.CertificateException;

/** Public diagnostics contain fixed labels only. No exception messages or local addresses. */
final class PairFailure extends IOException {
    final String label;
    private PairFailure(String label){super(label);this.label=label;}
    static PairFailure classify(String stage,Throwable error){
        Throwable cause=error;
        for(int i=0;i<8&&cause!=null;i++,cause=cause.getCause()){
            if(cause instanceof CertificateException)return new PairFailure("P04 • Certificate check failed. Check automatic date and time.");
            if(cause instanceof ConnectException)return new PairFailure("P03 • Port refused. Open a fresh pairing dialog and use its pairing port.");
            if(cause instanceof SocketTimeoutException||cause instanceof InterruptedException)
                return new PairFailure("P08 • Timed out at "+stage+". Keep the code dialog open.");
            if(cause instanceof LinkageError)return new PairFailure("P09 • Wireless library unavailable at "+stage+".");
        }
        if(Thread.currentThread().isInterrupted())return new PairFailure("P08 • Interrupted at "+stage+".");
        return new PairFailure(switch(stage){
            case "KEY" -> "P02 • Android Keystore or client certificate unavailable.";
            case "SOCKET" -> "P03 • Local socket unavailable. Check the pairing port.";
            case "TLS" -> "P04 • TLS handshake failed. Use the port in the code dialog.";
            case "EXPORT","START" -> "P05 • Cannot initialize secure pairing at "+stage+".";
            case "EXCHANGE" -> "P06 • Pairing exchange interrupted. Keep the dialog open.";
            case "PEER" -> "P07 • Device did not confirm pairing. Use a fresh code.";
            default -> "P10 • Could not save pairing. Check Android paired devices.";
        });
    }
    static String message(Throwable error){
        if(error instanceof PairFailure p)return p.label;
        if(error instanceof SecurityException)return "P11 • Unlock the main space and check permissions.";
        return "P01 • Pairing port unavailable. Reply with the pairing port, a space and the code.";
    }
}
