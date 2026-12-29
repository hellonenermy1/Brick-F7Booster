package f7.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.security.*;
import java.util.*;
import static java.nio.file.StandardOpenOption.*;

/**
 * Phase A read-only recovery foundation. Stores simulated transaction records
 * only; never issues Android commands. Not yet an executor-owned authority.
 * An invalid or unreadable file must block a session, never become an empty list.
 */
public final class Journal {
    public static final int MAX_BYTES=16384, MAX_RECORDS=3;
    private static final int MAGIC=0x46374a31;
    private static final byte[] ZERO=new byte[32];
    private Journal(){}

    public record Snapshot(long revision,List<Recovery.Record> records) {
        public Snapshot {
            if(revision<0)throw new IllegalArgumentException("revision");
            records=List.copyOf(records);
            if(records.size()>MAX_RECORDS)throw new IllegalArgumentException("capacity");
            Set<UUID> transactions=new HashSet<>();
            Set<String> packages=new HashSet<>();
            Set<Integer> uids=new HashSet<>();
            UUID session=null;
            for(var r:records){
                if(!transactions.add(r.transaction())||!packages.add(r.identity().pkg())||!uids.add(r.identity().uid()))
                    throw new IllegalArgumentException("duplicate");
                if(session==null)session=r.session();
                else if(!session.equals(r.session()))throw new IllegalArgumentException("mixed session");
            }
        }
        public boolean blocksSession(){return !records.isEmpty();}
    }

    public static Snapshot prepare(Snapshot s,Recovery.Record r){
        Objects.requireNonNull(s);Objects.requireNonNull(r);
        if(r.phase()!=Recovery.Phase.PREPARED)throw new IllegalArgumentException("not prepared");
        var records=new ArrayList<>(s.records());records.add(r);
        return new Snapshot(Math.incrementExact(s.revision()),records);
    }

    public static Snapshot advance(Snapshot s,UUID tx,Recovery.Phase next){
        Objects.requireNonNull(s);Objects.requireNonNull(tx);Objects.requireNonNull(next);
        var records=new ArrayList<>(s.records());
        for(int i=0;i<records.size();i++){
            var r=records.get(i);
            if(!r.transaction().equals(tx))continue;
            if(!allowed(r.phase(),next))throw new IllegalStateException("invalid transition");
            records.set(i,new Recovery.Record(r.schema(),r.session(),r.transaction(),
                r.identity(),r.original(),r.requested(),next,r.preparedAt()));
            return new Snapshot(Math.incrementExact(s.revision()),records);
        }
        throw new IllegalArgumentException("unknown transaction");
    }

    private static boolean allowed(Recovery.Phase from,Recovery.Phase to){
        if(to==Recovery.Phase.REVIEW_REQUIRED)
            return from!=Recovery.Phase.RESTORED_VERIFIED&&from!=Recovery.Phase.REVIEW_REQUIRED;
        return switch(from){
            case PREPARED -> to==Recovery.Phase.APPLYING||to==Recovery.Phase.RESTORE_PENDING;
            case APPLYING -> to==Recovery.Phase.APPLIED_VERIFIED||to==Recovery.Phase.RESTORE_PENDING;
            case APPLIED_VERIFIED -> to==Recovery.Phase.RESTORE_PENDING;
            case RESTORE_PENDING -> to==Recovery.Phase.RESTORED_VERIFIED;
            default -> false;
        };
    }

    // No unresolved record deletion or automatic resolution of REVIEW_REQUIRED.
    private static void uuid(DataOutputStream d,UUID u)throws IOException{
        d.writeLong(u.getMostSignificantBits());d.writeLong(u.getLeastSignificantBits());
    }
    private static UUID uuid(DataInputStream d)throws IOException{return new UUID(d.readLong(),d.readLong());}
    private static byte[] digest(byte[] b){
        try{return MessageDigest.getInstance("SHA-256").digest(b);}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static byte[] encode(Snapshot s)throws IOException{
        Objects.requireNonNull(s);
        var buf=new ByteArrayOutputStream();
        try(var d=new DataOutputStream(buf)){
            d.writeInt(MAGIC);d.writeLong(s.revision());d.writeInt(s.records().size());
            for(var r:s.records()){
                d.writeInt(r.schema());uuid(d,r.session());uuid(d,r.transaction());
                var id=r.identity();d.writeUTF(id.pkg());d.writeInt(id.user());d.writeInt(id.uid());
                d.writeLong(id.installed());d.writeUTF(id.cert());
                d.writeUTF(r.original().name());d.writeUTF(r.requested().name());
                d.writeUTF(r.phase().name());d.writeLong(r.preparedAt());
            }
        }
        byte[] body=buf.toByteArray();
        if(body.length+32>MAX_BYTES)throw new IOException("oversize");
        buf.write(digest(body));return buf.toByteArray();
    }
    public static Snapshot decode(byte[] raw)throws IOException{
        if(raw==null||raw.length<48||raw.length>MAX_BYTES)throw new IOException("invalid size");
        byte[] body=Arrays.copyOf(raw,raw.length-32);
        if(!MessageDigest.isEqual(digest(body),Arrays.copyOfRange(raw,body.length,raw.length)))
            throw new IOException("checksum");
        try(var d=new DataInputStream(new ByteArrayInputStream(body))){
            if(d.readInt()!=MAGIC)throw new IOException("schema");
            long revision=d.readLong();int count=d.readInt();
            if(count<0||count>MAX_RECORDS)throw new IOException("capacity");
            var records=new ArrayList<Recovery.Record>();
            for(int i=0;i<count;i++){
                int schema=d.readInt();UUID session=uuid(d),transaction=uuid(d);
                var id=new Identity(d.readUTF(),d.readInt(),d.readInt(),d.readLong(),d.readUTF());
                records.add(new Recovery.Record(schema,session,transaction,id,
                    Recovery.Mode.valueOf(d.readUTF()),Recovery.Mode.valueOf(d.readUTF()),
                    Recovery.Phase.valueOf(d.readUTF()),d.readLong()));
            }
            if(d.read()!=-1)throw new IOException("trailing data");
            return new Snapshot(revision,records);
        }catch(IllegalArgumentException e){throw new IOException("invalid record",e);}
    }

    /** Desktop fixture only. Missing state is an error unless explicitly initialized.
     * Directory must be private and preexisting. Lock is advisory; no shell trust claim.
     */
    public enum Step { BEFORE_TEMP, AFTER_WRITE, AFTER_FILE_SYNC, BEFORE_RENAME, AFTER_RENAME, AFTER_DIRECTORY_SYNC, AFTER_READBACK }
    @FunctionalInterface interface Fault { void at(Step step) throws IOException; }
    public static final class Store {
        private final Fault fault;
        private final Path dir,file,lock;
        public Store(Path directory)throws IOException{this(directory,step->{});}
        Store(Path directory,Fault fault)throws IOException{
            this.fault=Objects.requireNonNull(fault);
            dir=directory.toRealPath();
            if(!Files.isDirectory(dir))throw new IOException("not directory");
            file=dir.resolve("journal.bin");lock=dir.resolve("journal.lock");
        }
        private Snapshot loadUnlocked()throws IOException{
            try(var in=Files.newInputStream(file,READ,LinkOption.NOFOLLOW_LINKS)){
                byte[] bytes=in.readNBytes(MAX_BYTES+1);return decode(bytes);
            }
        }
        public synchronized Snapshot load()throws IOException{
            try(var c=FileChannel.open(lock,CREATE,WRITE,LinkOption.NOFOLLOW_LINKS);
                var ignored=c.tryLock()){
                if(ignored==null)throw new IOException("busy");
                return loadUnlocked();
            }catch(java.nio.channels.OverlappingFileLockException e){throw new IOException("busy",e);}
        }
        public synchronized void initialize()throws IOException{
            try(var c=FileChannel.open(lock,CREATE,WRITE,LinkOption.NOFOLLOW_LINKS);
                var ignored=c.tryLock()){
                if(ignored==null)throw new IOException("busy");
                if(Files.exists(file,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(file.toString());
                saveUnlocked(new Snapshot(0,List.of()));
            }catch(java.nio.channels.OverlappingFileLockException e){throw new IOException("busy",e);}
        }
        // No arbitrary snapshot replacement: transition from the persisted state under lock.
        public synchronized Snapshot prepare(long expected,Recovery.Record r)throws IOException{
            return change(expected,s->Journal.prepare(s,r));
        }
        public synchronized Snapshot advance(long expected,UUID tx,Recovery.Phase p)throws IOException{
            return change(expected,s->Journal.advance(s,tx,p));
        }
        /** Explicit archival only after every record is verified restored. Archive first;
         * a failed/uncertain clear leaves the authoritative journal available to reconcile. */
        public synchronized Snapshot archiveRestored(long expected)throws IOException{
            try(var c=FileChannel.open(lock,CREATE,WRITE,LinkOption.NOFOLLOW_LINKS);var held=c.tryLock()){
                if(held==null)throw new IOException("busy");
                Snapshot old=loadUnlocked();
                if(old.revision()!=expected)throw new IOException("revision conflict");
                if(old.records().isEmpty()||old.records().stream().anyMatch(r->r.phase()!=Recovery.Phase.RESTORED_VERIFIED))throw new IOException("Unresolved records cannot be archived");
                Path archive=dir.resolve("restored-"+old.revision()+".bin");
                byte[] bytes=encode(old);
                if(Files.exists(archive,LinkOption.NOFOLLOW_LINKS)){
                    try(var in=Files.newInputStream(archive,READ,LinkOption.NOFOLLOW_LINKS)){
                        if(!old.equals(decode(in.readNBytes(MAX_BYTES+1))))throw new IOException("archive conflict");
                    }
                }else{
                    try(var files=Files.list(dir)){if(files.filter(p->p.getFileName().toString().startsWith("restored-")).limit(17).count()>=16)throw new IOException("Archive capacity; export and review old archives first");}
                    Path temp=Files.createTempFile(dir,"archive-",".tmp");
                    try{
                        try(var ch=FileChannel.open(temp,WRITE)){
                            var buffer=java.nio.ByteBuffer.wrap(bytes);while(buffer.hasRemaining())ch.write(buffer);ch.force(true);
                        }
                        Files.move(temp,archive,StandardCopyOption.ATOMIC_MOVE);
                        try(var directory=FileChannel.open(dir,READ)){directory.force(true);}
                        try(var in=Files.newInputStream(archive,READ,LinkOption.NOFOLLOW_LINKS)){
                            if(!old.equals(decode(in.readNBytes(MAX_BYTES+1))))throw new IOException("archive readback");
                        }
                    }finally{Files.deleteIfExists(temp);}
                }
                Snapshot empty=new Snapshot(Math.incrementExact(old.revision()),List.of());saveUnlocked(empty);return empty;
            }catch(java.nio.channels.OverlappingFileLockException e){throw new IOException("busy",e);}
        }
        private Snapshot change(long expected,java.util.function.UnaryOperator<Snapshot> f)throws IOException{
            try(var c=FileChannel.open(lock,CREATE,WRITE,LinkOption.NOFOLLOW_LINKS);
                var ignored=c.tryLock()){
                if(ignored==null)throw new IOException("busy");
                Snapshot old=loadUnlocked();
                if(old.revision()!=expected)throw new IOException("revision conflict");
                Snapshot next=f.apply(old);saveUnlocked(next);return next;
            }catch(java.nio.channels.OverlappingFileLockException e){throw new IOException("busy",e);}
        }
        private void saveUnlocked(Snapshot s)throws IOException{
            byte[] bytes=encode(s);
            fault.at(Step.BEFORE_TEMP);
            Path tmp=Files.createTempFile(dir,"journal-",".tmp");
            try{
                try(var ch=FileChannel.open(tmp,WRITE)){
                    var b=java.nio.ByteBuffer.wrap(bytes);
                    while(b.hasRemaining())ch.write(b);
                    fault.at(Step.AFTER_WRITE);
                    ch.force(true);
                    fault.at(Step.AFTER_FILE_SYNC);
                }
                fault.at(Step.BEFORE_RENAME);
                Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                fault.at(Step.AFTER_RENAME);
                try(var d=FileChannel.open(dir,READ)){d.force(true);}
                fault.at(Step.AFTER_DIRECTORY_SYNC);
                if(!s.equals(loadUnlocked()))throw new IOException("readback mismatch");
                fault.at(Step.AFTER_READBACK);
            }finally{Files.deleteIfExists(tmp);}
        }
    }
}

