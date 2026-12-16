package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CounterReceipts.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import static java.nio.file.StandardOpenOption.*;

/**
 * One private receipt file per world. Stores terms and outcomes only. Neither the
 * receipt nor a difference in balances can prove a debit, transfer or payable.
 * An independent saved checkpoint must agree with the entire file on open.
 */
public final class SavedCounterJournal implements Journal, AutoCloseable {
    public record Head(UUID world, String infrastructure, long sequence, String digest) {
        public Head {
            Objects.requireNonNull(world);
            if(!infrastructure.matches("[0-9a-f]{64}") || sequence<0 || !digest.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Invalid receipt checkpoint");
        }
    }
    public interface Owner {
        /** Persist this head before returning true. Null previous only for explicit first installation. */
        boolean publish(Head previous,Head next);
        /** Durable evidence for this exact actor, request, offer and claim attempt, never a guess. */
        Effects durable(Entry claim);
    }

    private static final int MAGIC=0x48474331, MAX_BYTES=4096;
    private static final long MAX_FILE=128L*1024*1024;
    private final Thread thread=Thread.currentThread();
    private final FileChannel file;
    private final FileLock lock;
    private final Owner owner;
    private final Map<UUID,Entry> entries=new HashMap<>();
    private final Map<UUID,UUID> actors=new HashMap<>(),lots=new HashMap<>();
    private Head head;
    private long length;
    private boolean failed,writing;

    public static SavedCounterJournal install(Path path,UUID world,String infrastructure,Owner owner) throws IOException {
        return new SavedCounterJournal(path,world,infrastructure,null,owner);
    }
    public static SavedCounterJournal reopen(Path path,Head expected,Owner owner) throws IOException {
        return new SavedCounterJournal(path,expected.world(),expected.infrastructure(),expected,owner);
    }
    private SavedCounterJournal(Path path,UUID world,String infrastructure,Head expected,Owner owner)throws IOException {
        this.owner=Objects.requireNonNull(owner);
        byte[] header=ByteBuffer.allocate(52).putInt(MAGIC).putLong(world.getMostSignificantBits())
                .putLong(world.getLeastSignificantBits()).put(HexFormat.of().parseHex(infrastructure)).array();
        head=new Head(world,infrastructure,0,hash(header));
        file=expected==null ? FileChannel.open(path,READ,WRITE,CREATE_NEW,LinkOption.NOFOLLOW_LINKS)
                            : FileChannel.open(path,READ,WRITE,LinkOption.NOFOLLOW_LINKS);
        try {
            lock=file.tryLock();
            if(lock==null || file.size()>MAX_FILE)throw new IOException("Unavailable receipt file");
            if(expected==null){
                append(header);
                if(!owner.publish(null,head)) throw new IOException("First receipt checkpoint was not committed");
            }else{
                if(!Arrays.equals(header,read(header.length)))throw new IOException("Wrong world or format");
                while(file.position()<file.size()){
                    int n=ByteBuffer.wrap(read(4)).getInt();
                    if(n<=0||n>MAX_BYTES)throw new IOException("Invalid record size");
                    byte[] data=read(n);
                    var next=advance(data);
                    if(!Arrays.equals(read(32),HexFormat.of().parseHex(next.digest())))
                        throw new IOException("Damaged receipt history");
                    Entry update=decode(data);
                    if(!legal(entries.get(update.request()),update))throw new IOException("Illegal receipt transition");
                    apply(update); head=next;
                }
                if(!head.equals(expected))throw new IOException("History and saved checkpoint disagree");
            }
            length=file.position();
        } catch(IOException|RuntimeException ex){file.close();throw ex;}
    }
    private static String hash(byte[] b){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
    }
    private Head advance(byte[] b){
        byte[] frame=ByteBuffer.allocate(32+b.length).put(HexFormat.of().parseHex(head.digest())).put(b).array();
        return new Head(head.world(),head.infrastructure(),head.sequence()+1,hash(frame));
    }
    private byte[] read(int n)throws IOException{
        var b=ByteBuffer.allocate(n);
        while(b.hasRemaining())if(file.read(b)<=0)throw new EOFException("Truncated receipt data");
        return b.array();
    }
    private void append(byte[] data)throws IOException{
        var b=ByteBuffer.wrap(data);
        while(b.hasRemaining())if(file.write(b)<=0)throw new IOException("Receipt write stopped");
        file.force(true);
    }
    private void check(){
        if(Thread.currentThread()!=thread || failed || !lock.isValid())throw new IllegalStateException("Receipt store unavailable");
    }
    public boolean matches(Head expected){check();return head.equals(expected);}
    @Override public Entry find(UUID request){check();return entries.get(request);}
    public Optional<UUID> pendingActor(UUID actor){check();return Optional.ofNullable(actors.get(actor));}
    public Optional<UUID> pendingLot(UUID lot){check();return Optional.ofNullable(lots.get(lot));}
    public List<Entry> interrupted(){
        check();return actors.values().stream().sorted().map(entries::get).toList();
    }
    @Override public Effects evidence(Entry claim){
        check();
        if(claim==null || claim.status()!=Status.CLAIMED || !claim.equals(entries.get(claim.request())))return Effects.UNKNOWN;
        Effects result=owner.durable(claim);
        return result!=null && result.covers(claim.known()) ? result : Effects.UNKNOWN;
    }
    private boolean legal(Entry previous,Entry update){
        if(!head.infrastructure().equals(update.offer().infrastructure()))return false;
        if(previous==null)return update.status()==Status.OFFERED;
        if(!previous.request().equals(update.request())||!previous.offer().equals(update.offer()))return false;
        if(previous.status()!=Status.OFFERED && previous.status()!=Status.CLAIMED)return false;
        if(update.status()==Status.CLAIMED){
            UUID actor=update.offer().actor();
            Equipment gear=update.offer().equipment();
            return previous.attempt()<Long.MAX_VALUE && update.attempt()==previous.attempt()+1
                    && update.known().covers(previous.known())
                    && (previous.status()!=Status.OFFERED||update.known()==Effects.NONE)
                    && update.request().equals(actors.getOrDefault(actor,update.request()))
                    && (gear==null||update.request().equals(lots.getOrDefault(gear.lot(),update.request())));
        }
        return previous.status()==Status.CLAIMED && previous.attempt()==update.attempt()
                && (update.status()==Status.COMPLETED || update.status()==Status.DECLINED&&previous.known()==Effects.NONE);
    }
    private void apply(Entry update){
        entries.put(update.request(),update);
        Equipment gear=update.offer().equipment();
        if(update.status()==Status.CLAIMED){
            actors.put(update.offer().actor(),update.request());
            if(gear!=null)lots.put(gear.lot(),update.request());
        }else{
            actors.remove(update.offer().actor(),update.request());
            if(gear!=null)lots.remove(gear.lot(),update.request());
        }
    }
    @Override public boolean replace(Entry previous,Entry update){
        check();
        if(writing || update==null || !Objects.equals(entries.get(update.request()),previous) || !legal(previous,update))return false;
        writing=true;
        try{
            if(previous!=null&&previous.status()==Status.CLAIMED&&evidence(previous)!=update.known())return false;
            byte[] data=encode(update);
            if(data.length>MAX_BYTES || length+36+data.length>MAX_FILE)return false;
            if(file.position()!=length || file.size()!=length)throw new IOException("Receipt file changed");
            Head next=advance(data);
            append(ByteBuffer.allocate(36+data.length).putInt(data.length).put(data)
                    .put(HexFormat.of().parseHex(next.digest())).array());
            if(!owner.publish(head,next))throw new IOException("Checkpoint did not commit");
            apply(update);head=next;length=file.position();return true;
        }catch(IOException ex){failed=true;throw new UncheckedIOException(ex);}
        catch(RuntimeException ex){failed=true;throw ex;}
        finally{writing=false;}
    }
    @Override public void close() throws IOException {file.close();}

    private static void put(DataOutputStream out,UUID id)throws IOException{
        out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID id(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}

    private static byte[] encode(Entry e)throws IOException{
        var bytes=new ByteArrayOutputStream();
        var out=new DataOutputStream(bytes);
        Offer o=e.offer();
        put(out,e.request());put(out,o.actor());out.writeUTF(o.infrastructure());out.writeUTF(o.facility());
        out.writeInt(o.counter().x());out.writeInt(o.counter().y());out.writeInt(o.counter().z());
        out.writeLong(o.version());out.writeLong(o.cycle());out.writeUTF(o.product().name());
        out.writeLong(o.price());out.writeInt(o.stock());out.writeLong(o.sales());out.writeFloat(o.health());out.writeFloat(o.maximum());
        var g=o.equipment();
        if(g!=null){
            put(out,g.lot());put(out,g.seller());put(out,g.worker());put(out,g.installation());
            out.writeInt(g.row());out.writeUTF(g.item());out.writeInt(g.quantity());out.writeInt(g.damage());out.writeInt(g.maxDamage());
        }
        if(o.product()==Product.VEHICLE){
            var v=o.vehicle();
            put(out,v.registration());put(out,v.installation());put(out,v.clerk());
            out.writeUTF(v.garage());out.writeLong(v.garageVersion());out.writeUTF(v.model());
        }
        if(o.product()==Product.HOTEL_STAY)out.writeInt(o.nights());
        out.writeUTF(e.status().name());out.writeLong(e.attempt());out.writeUTF(e.known().name());out.flush();
        return bytes.toByteArray();
    }
    private static Entry decode(byte[] b)throws IOException{
        var in=new DataInputStream(new ByteArrayInputStream(b));
        var req=id(in);var actor=id(in);var infra=in.readUTF();var facility=in.readUTF();
        var pos=new CityLifeState.Position(in.readInt(),in.readInt(),in.readInt());
        long version=in.readLong(),cycle=in.readLong();Product product=Product.valueOf(in.readUTF());
        long price=in.readLong();int stock=in.readInt();long sales=in.readLong();
        float health=in.readFloat(),max=in.readFloat();
        var gear=product!=Product.EQUIPMENT?null:new Equipment(id(in),id(in),id(in),id(in),in.readInt(),
                in.readUTF(),in.readInt(),in.readInt(),in.readInt());
        // Early private builds omitted the duration entirely. No price can prove a stay length.
        int nights=product==Product.HOTEL_STAY ? in.readInt() : 0;
        if(product==Product.HOTEL_STAY && (nights<1 || nights>30))
            throw new IOException("Hotel receipt has no valid duration. Preserve the journal for review.");
        var vehicle=product==Product.VEHICLE ? new VehicleOrder(id(in),id(in),id(in),in.readUTF(),in.readLong(),in.readUTF()) : null;
        var offer=new Offer(actor,infra,facility,pos,version,cycle,product,price,stock,sales,health,max,gear,nights,vehicle);
        var result=new Entry(req,offer,Status.valueOf(in.readUTF()),in.readLong(),Effects.valueOf(in.readUTF()));
        if(in.available()!=0||!Arrays.equals(b,encode(result)))throw new IOException("Noncanonical receipt record");
        return result;
    }
}
