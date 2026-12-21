"""Fetch fixed source revisions without executing their build scripts."""
import pathlib, subprocess, shutil

root=pathlib.Path('build/wireless')
root.mkdir(exist_ok=True,parents=True)
for name,rev,part in [('libadb-android','c849886ebc6d48e7b46d967e78a6bb65c90c3b74','libadb'),
                      ('spake2-java','7615ddd680b990e14513ebb66eac4cb0dbf82464','java')]:
    dest=root/name
    if dest.exists():shutil.rmtree(dest)
    subprocess.run(['git','init','-q',str(dest)],check=True)
    subprocess.run(['git','fetch','--depth=1','https://github.com/MuntashirAkon/'+name+'.git',rev],cwd=dest,check=True)
    subprocess.run(['git','checkout','--detach',rev],cwd=dest,check=True)
    assert subprocess.check_output(['git','rev-parse','HEAD'],cwd=dest,text=True).strip()==rev
    print(name,rev)
adb=root/'libadb-android/libadb/src/main/java/io/github/muntashirakon/adb'
def change(name,start,end,replacement):
    path=adb/(name+'.java')
    data=path.read_text()
    assert data.count(start)==1,start
    i=data.index(start)
    j=data.index(end,i+len(start)) if end else i+len(start)
    path.write_text(data[:i]+replacement+data[j:])

# Refuse legacy AUTH and plaintext CNXN. Only a loopback socket may be opened.
change('AdbConnection','case AdbProtocol.A_AUTH:', 'synchronized (AdbConnection.this) {\n                                mProtocolVersion', '''case AdbProtocol.A_AUTH:
                            throw new IOException("Legacy authentication disabled");
                        case AdbProtocol.A_CNXN: {
                            if (!mIsTls) throw new IOException("TLS required");
                            ''')
change('AdbConnection','new Socket(host, port);',None,'LocalSocketGate.open(host,port);')
change('PairingConnectionCtx','if (mRole == Role.Server) {\n            SSLServerSocket','socket.setTcpNoDelay','socket = LocalSocketGate.open(mHost,mPort);\n        ')
change('PairingConnectionCtx','Log.d(TAG, theirPeerInfo.toString());',None,'')
change('SslUtils','if (sslContext != null) {','customConscrypt = true;', '''Provider provider = new org.conscrypt.OpenSSLProvider();
        sslContext = SSLContext.getInstance("TLSv1.3", provider);
        ''')
change('SslUtils','customConscrypt = true;', 'sslContext.init(', 'customConscrypt = true;\n        ')
# adbd uses an ephemeral self-signed leaf. Validate it, then enforce key
# continuity for inspections before opening a shell. Pairing uses SPAKE2.
change('SslUtils','@SuppressLint("TrustAllX509TrustManager")','            @Override\n            public X509Certificate[] getAcceptedIssuers()', '''@SuppressLint("CustomX509TrustManager")
    private static X509TrustManager localDaemonTrust() {
        return new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType)
                    throws java.security.cert.CertificateException {
                throw new java.security.cert.CertificateException("Client only");
            }
            @Override public void checkServerTrusted(X509Certificate[] chain, String authType)
                    throws java.security.cert.CertificateException {
                if (chain == null || chain.length != 1) throw new java.security.cert.CertificateException();
                X509Certificate leaf = chain[0];
                leaf.checkValidity();
                try {
                    if (!(leaf.getPublicKey() instanceof java.security.interfaces.RSAPublicKey)
                            || ((java.security.interfaces.RSAPublicKey)leaf.getPublicKey()).getModulus().bitLength() < 2048)
                        throw new java.security.cert.CertificateException();
                    leaf.verify(leaf.getPublicKey());
                } catch (java.security.GeneralSecurityException invalid) {
                    throw new java.security.cert.CertificateException(invalid);
                }
            }
''')
change('SslUtils','getAllAcceptingTrustManager()',None,'localDaemonTrust()')
change('AdbConnection','private volatile boolean mIsTls = false;',None,'''private volatile boolean mIsTls = false;
    private volatile byte[] peer;
    public byte[] localPeer() { return peer.clone(); }''')
change('AdbConnection','tlsSocket.startHandshake();',None,'''tlsSocket.startHandshake();
                                peer = tlsSocket.getSession().getPeerCertificates()[0].getPublicKey().getEncoded();''')
change('PairingConnectionCtx','mInputStream.close();',None,'if (mInputStream != null) mInputStream.close();')
change('PairingConnectionCtx','mOutputStream.close();',None,'if (mOutputStream != null) mOutputStream.close();')
change('PairingConnectionCtx','if (mState != State.Ready) {\n            mPairingAuthCtx.destroy();',None,'if (mPairingAuthCtx != null) {\n            mPairingAuthCtx.destroy();')
# Stage identifiers only. Never forward raw protocol data into diagnostics.
for anchor,stage in [('socket = LocalSocketGate.open(mHost,mPort);','SOCKET'),
                     ('sslSocket.startHandshake();','TLS'),
                     ('byte[] keyMaterial = exportKeyingMaterial','EXPORT'),
                     ('PairingAuthCtx pairingAuthCtx = PairingAuthCtx.createAlice','START'),
                     ('if (!doExchangeMsgs())','EXCHANGE'),
                     ('if (!doExchangePeerInfo())','PEER'),
                     ('PeerInfo theirPeerInfo = PeerInfo.readFrom','COMPLETE')]:
    change('PairingConnectionCtx',anchor,None,'LocalSocketGate.mark("'+stage+'");\n        '+anchor)
