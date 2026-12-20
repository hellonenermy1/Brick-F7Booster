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
