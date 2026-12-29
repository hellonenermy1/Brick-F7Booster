package com.brick.f7booster;

import android.content.Context;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import f7.core.*;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;

/** Android lifecycle and filesystem smoke tests; emulator is not HyperOS qualification. */
@RunWith(AndroidJUnit4.class)
public final class DiagnosticsTest {
    private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
    @Test public void capabilityMatrixAccountsForEverySource(){
        var matrix=CapabilityMatrix.collect(context());assertEquals(Capabilities.Key.values().length,matrix.size());
        for(var key:Capabilities.Key.values()){assertNotNull(matrix.get(key));assertFalse(matrix.get(key).reason().isBlank());assertTrue(matrix.get(key).at()>=0);}
        assertEquals(Capabilities.Status.UNVERIFIED,matrix.get(Capabilities.Key.FOREGROUND).status());
    }
    @Test public void liveSafetyProtectsCoordinatorAndPreservesUnknowns()throws Exception {
        var identity=AndroidIdentity.resolve(context(),context().getPackageName());
        var snapshot=LiveSafety.collect(context(),identity,Set.of());
        var evidence=snapshot.evidence(android.os.SystemClock.elapsedRealtime(),5000);
        assertTrue(evidence.risks().contains(Protection.Risk.PERSONAL_EXCEPTION));assertFalse(evidence.complete());
        assertEquals(Protection.Risk.values().length,snapshot.signals(android.os.SystemClock.elapsedRealtime()).size());
    }
    @Test public void runtimeHasNoMutationBackendAndRejectsSelfAsGame()throws Exception {
        var runtime=((App)context().getApplicationContext()).runtime();
        assertTrue(runtime.status().contains("Transaction write authority: DISABLED"));
        try{runtime.preview(context().getPackageName());fail("Coordinator accepted as game");}catch(SecurityException expected){assertNotNull(expected.getMessage());}
        assertTrue(runtime.review().contains("No restore mode can be supplied"));
    }
    @Test public void selectedGameIsIdentityBoundAndNoBinderEndsSession()throws Exception {
        String fixture=InstrumentationRegistry.getInstrumentation().getContext().getPackageName();
        var runtime=((App)context().getApplicationContext()).runtime();runtime.acknowledgeInterrupted();runtime.visible(true);
        try{
            var preview=runtime.preview(fixture);runtime.beginReadOnly(preview);
            assertEquals(Session.State.IDLE,runtime.state());
            assertTrue(runtime.permanent().stream().anyMatch(id->id.pkg().equals(fixture)));
        }finally{runtime.visible(false);}
    }
    @Test public void interruptedMarkerNeedsExplicitAcknowledgement()throws Exception {
        var prefs=context().getSharedPreferences("phase-a-checkpoints",Context.MODE_PRIVATE);
        assertTrue(prefs.edit().putBoolean("active-read-only",true).commit());
        var runtime=new SafetyRuntime(context());runtime.visible(false);
        assertTrue(runtime.status().contains("Interrupted read-only session: true"));assertTrue(prefs.getBoolean("active-read-only",false));
        runtime.acknowledgeInterrupted();assertFalse(prefs.getBoolean("active-read-only",true));
    }
    @Test public void inventoryNeverInfersWriteApproval()throws Exception {
        var snapshot=AndroidInventory.collect(context());assertFalse(snapshot.rows().isEmpty());
        for(var row:snapshot.rows())assertTrue(row.reasons().contains("Live safety evidence incomplete: no intervention approved"));
        assertTrue(AndroidInventory.page(snapshot,0).contains("All entries blocked from intervention"));
    }
    @Test public void wirelessGuards()throws Exception {
        for(String s:new String[]{"0","1023","65536","1.2.3.4:1234"," 1234","4444;id","-1234"})
            assertEquals(-1,WirelessReader.port(s));
        assertEquals(65535,WirelessReader.port("65535"));
        assertTrue(WirelessReader.validCode("012345"));
        assertFalse(WirelessReader.validCode("12345"));
        assertFalse(WirelessReader.validCode("abcdef"));
        assertFalse(WirelessReader.allowed("0","0"));
        assertFalse(WirelessReader.allowed("2000","999"));
        assertTrue(WirelessReader.allowed("2000","0"));
        try(var key=new WirelessReader(true)){assertNull(key.getPrivateKey().getEncoded());verifyWirelessHandshake(key);}
    }
    @Test public void journalSurvivesReopenAndBlocksCoordinator()throws Exception {
        Path dir=Files.createTempDirectory(context().getNoBackupFilesDir().toPath(),"android-journal-");
        try{
            var store=new Journal.Store(dir);store.initialize();assertEquals(RecoveryStartup.Status.EMPTY,RecoveryStartup.inspect(store).status());
            var id=new Identity("test.disposable",0,10001,1,"a".repeat(64));
            var tx=new Recovery.Record(1,UUID.randomUUID(),UUID.randomUUID(),id,Recovery.Mode.DEFAULT,Recovery.Mode.IGNORE,Recovery.Phase.PREPARED,1);
            store.prepare(0,tx);assertEquals(tx,new Journal.Store(dir).load().records().get(0));
            assertTrue(new Coordinator(new Journal.Store(dir)).begin(1).isEmpty());
            Files.write(dir.resolve("journal.bin"),new byte[]{1,2,3});assertEquals(RecoveryStartup.Status.UNAVAILABLE,RecoveryStartup.inspect(store).status());
        }finally{try(var files=Files.list(dir)){for(Path p:files.toArray(Path[]::new))Files.delete(p);}Files.delete(dir);}
    }
    @Test public void diagnosticsAndRecreationWorkWithoutPairing()throws Exception {
        try(ActivityScenario<MainActivity> activity=ActivityScenario.launch(MainActivity.class)){
            activity.onActivity(a->{View button=find(a.getWindow().getDecorView(),a.getString(R.string.inspect));assertNotNull(button);button.performClick();});
            long end=android.os.SystemClock.elapsedRealtime()+10000;boolean[] completed={false};
            while(android.os.SystemClock.elapsedRealtime()<end&&!completed[0]){
                activity.onActivity(a->{String text=allText(a.getWindow().getDecorView());completed[0]=text.contains("Mutations: DISABLED");});
                if(!completed[0])Thread.sleep(100);
            }
            assertTrue("Local snapshot must complete on Android",completed[0]);
            activity.recreate();
            activity.onActivity(a->{find(a.getWindow().getDecorView(),a.getString(R.string.ports)).performClick();View b=find(a.getWindow().getDecorView(),a.getString(R.string.connect));assertNotNull(b);b.performClick();assertTrue(allText(a.getWindow().getDecorView()).contains(a.getString(R.string.wireless_invalid)));});
            activity.onActivity(a->find(a.getWindow().getDecorView(),a.getString(R.string.cancel)).performClick());
        }
    }
    private static View find(View v,String text){if(v instanceof Button b&&text.contentEquals(b.getText()))return b;if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View found=find(group.getChildAt(i),text);if(found!=null)return found;}return null;}
    private static String allText(View v){StringBuilder out=new StringBuilder();if(v instanceof TextView text)out.append(text.getText());if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++)out.append(allText(group.getChildAt(i)));return out.toString();}
    // Disposable emulator only. Require client authentication and the first
    // pairing packet, then disconnect. An incomplete pairing must never pass.
    private void verifyWirelessHandshake(WirelessReader client)throws Exception{
        exchange(client,null);
    }
    @Test public void completePairingAndRejectMismatch()throws Exception{
        try(var client=new WirelessReader(true)){
            exchange(client,"012345");
            exchange(client,"654321");
        }
    }
    private void exchange(WirelessReader client,String code)throws Exception{
        var keys=java.security.KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        var km=javax.net.ssl.KeyManagerFactory.getInstance(javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm());
        km.init(keys,null);
        var trust=java.security.KeyStore.getInstance("BKS");
        trust.load(null,null);
        trust.setCertificateEntry("fixture",client.getCertificate());
        var tm=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        tm.init(trust);
        var tls=javax.net.ssl.SSLContext.getInstance("TLSv1.3");
        tls.init(km.getKeyManagers(),tm.getTrustManagers(),null);
        try(var server=(javax.net.ssl.SSLServerSocket)tls.getServerSocketFactory().createServerSocket(
                0,1,java.net.InetAddress.getByName("127.0.0.1"))){
            server.setSoTimeout(5000);
            server.setNeedClientAuth(true);
            server.setEnabledProtocols(new String[]{"TLSv1.3"});
            var task=new java.util.concurrent.FutureTask<Boolean>(()->{
                try(var peer=(javax.net.ssl.SSLSocket)server.accept()){
                    peer.setSoTimeout(4000);
                    peer.startHandshake();
                    assertEquals(client.getCertificate(),peer.getSession().getPeerCertificates()[0]);
                    if(code!=null)return io.github.muntashirakon.adb.FixturePeer.confirm(peer);
                    var input=new java.io.DataInputStream(peer.getInputStream());
                    assertEquals(1,input.readUnsignedByte());
                    assertEquals(0,input.readUnsignedByte());
                    assertEquals(32,input.readInt());
                    input.readFully(new byte[32]);
                    return true;
                }
            });
            new Thread(task,"fixture-tls").start();
            boolean accepted=false;
            try(var gate=new io.github.muntashirakon.adb.LocalSocketGate()){
                accepted=client.pair("127.0.0.1",server.getLocalPort(),code==null?"012345":code);
            }catch(java.io.IOException expected){
                if("012345".equals(code))throw expected;
            }
            assertEquals("012345".equals(code),accepted);
            assertEquals(!"654321".equals(code),task.get(6,java.util.concurrent.TimeUnit.SECONDS).booleanValue());
        }
    }
    @Test public void quickReplyBoundaries()throws Exception{
        assertTrue(PairReply.fresh(1,120000));
        assertFalse(PairReply.fresh(1,120001));
        assertFalse(PairReply.fresh(-1,4));
        assertFalse(PairReply.fresh(10,9));
        assertFalse(LocalDiscovery.local(java.net.InetAddress.getByName("192.0.2.1"),37121));
        assertFalse(LocalDiscovery.local(java.net.InetAddress.getLoopbackAddress(),0));
        assertTrue(LocalDiscovery.local(java.net.InetAddress.getLoopbackAddress(),37121));
        var c=context();
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            activity.onActivity(PairReply::begin);
            long deadline=android.os.SystemClock.elapsedRealtime()+4000;
            while(!PairReply.prefs(c).contains("start")&&android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(20);
            assertTrue(PairReply.prefs(c).contains("start"));
        }
        var notifications=c.getSystemService(android.app.NotificationManager.class);
        long posted=android.os.SystemClock.elapsedRealtime()+3000;
        while(notifications.getActiveNotifications().length==0&&android.os.SystemClock.elapsedRealtime()<posted)Thread.sleep(30);
        var active=java.util.Arrays.stream(notifications.getActiveNotifications())
            .filter(n->n.getId()==PairReply.ID).findFirst().orElseThrow().getNotification();
        assertEquals(android.app.Notification.VISIBILITY_SECRET,active.visibility);
        var action=active.actions[0];
        assertTrue(action.isAuthenticationRequired());
        assertEquals("Port + code",action.title.toString());
        var fill=new android.content.Intent();
        var bundle=new android.os.Bundle();
        bundle.putCharSequence(PairReply.INPUT,"012345");
        android.app.RemoteInput.addResultsToIntent(action.getRemoteInputs(),fill,bundle);
        assertEquals("012345",PairReply.extract(fill));
        bundle.putCharSequence(PairReply.INPUT,"43210 012345");
        android.app.RemoteInput.addResultsToIntent(action.getRemoteInputs(),fill,bundle);
        assertEquals(43210,PairReply.parse(fill).port());
        assertEquals("012345",PairReply.extract(fill));
        assertFalse(PairReply.parse(fill).toString().contains("012345"));
        for(String v:new String[]{"1 012345","65536 012345","192.0.2.1:43333 012345","5555 012345 extra"}){
            bundle.putCharSequence(PairReply.INPUT,v);
            android.app.RemoteInput.addResultsToIntent(action.getRemoteInputs(),fill,bundle);
            assertNull(PairReply.parse(fill));
        }
        assertTrue(PairFailure.classify("PEER",new java.io.EOFException("private")).label.startsWith("P07"));
        assertFalse(PairFailure.classify("TLS",new java.io.IOException("private")).label.contains("private"));
        bundle.putCharSequence(PairReply.INPUT,"12345");
        android.app.RemoteInput.addResultsToIntent(action.getRemoteInputs(),fill,bundle);
        assertNull(PairReply.extract(fill));
        action.actionIntent.send(c,0,fill);
        var prefs=PairReply.prefs(c);
        long until=android.os.SystemClock.elapsedRealtime()+3000;
        while(!prefs.contains(PairReply.STATE)&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(25);
        assertFalse("Reply still pending after 3 seconds",prefs.contains("start"));
        assertFalse(prefs.contains(PairReply.READY));
        assertFalse(prefs.getAll().toString().contains("012345"));
        assertTrue(prefs.getString(PairReply.STATE,"").contains("six digits"));
        try{action.actionIntent.send(c,0,fill);fail("replay");}catch(android.app.PendingIntent.CanceledException expected){}
        prefs.edit().clear().apply();notifications.cancel(PairReply.ID+1);
    }
    @Test public void localEndpointAndAvailability()throws Exception{
        assertEquals(37123,LocalDiscovery.endpoint("127.0.0.1:37123"));
        assertEquals(37123,LocalDiscovery.endpoint(" 37123 "));
        for(String input:new String[]{"192.0.2.1:37123","127.0.0.1","127.0.0.1:0","host:37123","localhost:5555","0.0.0.0:5555","::1:1234"})
            assertEquals(-1,LocalDiscovery.endpoint(input));
        int port;
        try(var local=new java.net.ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1"))){
            port=local.getLocalPort();assertTrue(LocalDiscovery.occupied(port));
        }
        assertFalse(LocalDiscovery.occupied(port));
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            activity.onActivity(a->{
                find(a.getWindow().getDecorView(),a.getString(R.string.ports)).performClick();
                var edits=new java.util.ArrayList<android.widget.EditText>();
                collectFields(a.getWindow().getDecorView(),edits);
                assertTrue(edits.size()>=3);
                for(int i:new int[]{0,2}){
                    var field=edits.get(i);
                    assertEquals(android.text.InputType.TYPE_CLASS_TEXT,field.getInputType()&android.text.InputType.TYPE_MASK_CLASS);
                    String input="127.0.0.1:37123";
                    field.setText(input);assertEquals(input,field.getText().toString());
                }
            });
        }
    }
    private static void collectFields(View v,java.util.List<android.widget.EditText> result){
        if(v instanceof android.widget.EditText edit)result.add(edit);
        if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++)collectFields(group.getChildAt(i),result);
    }
}
