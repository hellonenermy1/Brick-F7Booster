package io.github.muntashirakon.adb;

import java.io.*;
import java.util.Arrays;
import javax.net.ssl.SSLSocket;
import org.conscrypt.Conscrypt;
import static org.junit.Assert.*;

/** Disposable test peer. Use the same upstream library and a synthetic code only. */
public final class FixturePeer {
    private FixturePeer(){}
    private static byte[] receive(DataInputStream input,int type,int length)throws IOException{
        assertEquals(1,input.readUnsignedByte());
        assertEquals(type,input.readUnsignedByte());
        assertEquals(length,input.readInt());
        byte[] payload=new byte[length];input.readFully(payload);return payload;
    }
    private static void send(DataOutputStream output,int type,byte[] data)throws IOException{
        output.writeByte(1);output.writeByte(type);output.writeInt(data.length);
        output.write(data);output.flush();
    }
    public static boolean confirm(SSLSocket peer)throws Exception{
        var in=new DataInputStream(peer.getInputStream());
        var out=new DataOutputStream(peer.getOutputStream());
        byte[] binding=Conscrypt.exportKeyingMaterial(peer,PairingConnectionCtx.EXPORTED_KEY_LABEL,null,64);
        byte[] synthetic=Arrays.copyOf("012345".getBytes(java.nio.charset.StandardCharsets.US_ASCII),70);
        System.arraycopy(binding,0,synthetic,6,64);
        var server=PairingAuthCtx.createBob(synthetic);
        assertNotNull(server);
        try{
            byte[] client=receive(in,0,32);
            send(out,0,server.getMsg());
            assertTrue(server.initCipher(client));
            byte[] request=server.decrypt(receive(in,1,8208));
            if(request==null)return false;
            assertEquals(8192,request.length);assertEquals(0,request[0]);
            byte[] info=new byte[8192];info[0]=1;info[1]='T';
            send(out,1,server.encrypt(info));
            return true;
        }finally{server.destroy();Arrays.fill(synthetic,(byte)0);}
    }
}
