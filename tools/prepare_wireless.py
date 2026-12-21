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
# Android API 33+ provides both TLS 1.3 and the public session exporter.
change('SslUtils','if (sslContext != null) {','sslContext.init(','''sslContext = SSLContext.getInstance("TLSv1.3");
        ''')
change('PairingConnectionCtx','@SuppressLint("PrivateApi")','private void writeHeader(','''private byte[] exportKeyingMaterial(SSLSocket socket, int length) throws SSLException {
        return android.net.ssl.SSLSockets.exportKeyingMaterial(socket, EXPORTED_KEY_LABEL, null, length);
    }

    ''')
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

# Compile the pinned upstream Android binding. Its native dependency is
# identified by the gitlink in the exact source revision above.
import os
sp=root/'spake2-java'
sub='android/src/main/cpp/spake2-c'
rev=subprocess.check_output(['git','rev-parse','HEAD:'+sub],cwd=sp,text=True).strip()
subdir=sp/sub
subdir.mkdir(exist_ok=True)
subprocess.run(['git','init','-q'],cwd=subdir,check=True)
subprocess.run(['git','fetch','--depth=1','https://github.com/MuntashirAkon/spake2-c.git',rev],cwd=subdir,check=True)
subprocess.run(['git','checkout','--detach',rev],cwd=subdir,check=True)
assert subprocess.check_output(['git','rev-parse','HEAD'],cwd=subdir,text=True).strip()==rev
(root/'native-revision').write_text(rev)
ndk=pathlib.Path(os.environ['ANDROID_HOME'])/'ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin'
for abi,arch in [('arm64-v8a','aarch64'),('x86_64','x86_64')]:
    cc=str(ndk/(arch+'-linux-android33-clang'))
    dest=(root/'native'/abi).resolve()
    dest.mkdir(exist_ok=True,parents=True)
    args=['-O2','-fPIC','-fvisibility=hidden','-Ispake2-c/include']
    objects=[]
    for unit in ['sha512','spake2']:
        obj=(root/(unit+'-'+abi+'.o')).resolve()
        subprocess.run([cc,*args,'-c','spake2-c/'+unit+'.c','-o',obj],cwd=subdir.parent,check=True)
        objects.append(obj)
    subprocess.run([cc+'++',*args,'-std=c++17','-static-libstdc++','-fno-exceptions','-fno-rtti',
        '-shared','-Wl,-z,max-page-size=16384','-Wl,-soname,libspake2.so','-Wl,--no-undefined',
        '-Wl,--exclude-libs,ALL','-s','spake2_jni.cpp',*objects,'-o',dest/'libspake2.so'],cwd=subdir.parent,check=True)
