package com.huntersandgates.society.commerce;

import java.io.*;
import java.util.*;

/** Learned techniques from completed ordinary masterwork commissions. No items, recipes or currency owned here. */
public final class MasterworkDesigns {
    public static final int REQUIRED_COMPLETIONS=3, MAX_DESIGNS=2048, MAX_PER_SMITH=16;
    public static final int MAX_BYTES=640*1024, MAX_ID=96;
    public static final int SIGNATURE_MATERIALS=4, SIGNATURE_WORK_DAYS=4, SIGNATURE_DURABILITY_PERCENT=25;
    private static final int SCHEMA=1;
    public enum Result { IGNORED, PROGRESS, DISCOVERED, CAPACITY }
    public record Key(UUID smith,String recipe,String item) {
        public Key {
            Objects.requireNonNull(smith);
            if(!validId(recipe)||!validId(item))throw new IllegalArgumentException("Unsupported design identity");
        }
    }
    public record Receipt(UUID order,long day) {
        public Receipt {Objects.requireNonNull(order);if(day<0)throw new IllegalArgumentException("Invalid completion day");}
    }
    public record Evidence(Key key,List<Receipt> receipts) {
        public Evidence {
            Objects.requireNonNull(key);receipts=List.copyOf(receipts);
            if(receipts.isEmpty()||receipts.size()>REQUIRED_COMPLETIONS)throw new IllegalArgumentException("Invalid design evidence");
            long previous=-1;var ids=new HashSet<UUID>();
            for(var r:receipts){
                if(r.day()<=previous||!ids.add(r.order()))throw new IllegalArgumentException("Duplicate or unordered design evidence");
                previous=r.day();
            }
        }
        public int completions(){return receipts.size();}
        public long lastDay(){return receipts.getLast().day();}
        public boolean unlocked(){return completions()==REQUIRED_COMPLETIONS;}
    }
    private final Map<UUID,Map<Key,Evidence>> bySmith=new HashMap<>();
    private final Set<UUID> usedOrders=new HashSet<>();
    private int size;
    public static boolean validId(String s){
        return s!=null&&s.length()<=MAX_ID&&s.startsWith("minecraft:")&&s.length()>10
                &&s.substring(10).chars().allMatch(c->c>='a'&&c<='z'||c>='0'&&c<='9'||c=='_'||c=='-'||c=='/'||c=='.');
    }
    public static int signatureDurability(int base){
        return MasterworkRules.improvedDurability(base)==0?0:base+base*SIGNATURE_DURABILITY_PERCENT/100;
    }
    public Evidence evidence(Key key){var m=bySmith.get(key.smith());return m==null?null:m.get(key);}
    public boolean unlocked(Key key){var e=evidence(key);return e!=null&&e.unlocked();}
    public List<Evidence> learned(UUID smith){
        var m=bySmith.get(smith);return m==null?List.of():m.values().stream().filter(Evidence::unlocked)
                .sorted(Comparator.comparing((Evidence e)->e.key().recipe()).thenComparing(e->e.key().item())).toList();
    }
    public int size(){return size;}
    /** Caller must own the actual WORKING -> READY transition and supply the exact persisted study key. */
    Result completed(Key key,UUID order,long day){
        Objects.requireNonNull(key);var receipt=new Receipt(order,day);
        var old=evidence(key);
        if(usedOrders.contains(order)||old!=null&&(old.unlocked()||day<=old.lastDay()))return Result.IGNORED;
        if(old==null){
            var m=bySmith.get(key.smith());
            if(size>=MAX_DESIGNS||m!=null&&m.size()>=MAX_PER_SMITH)return Result.CAPACITY;
            insert(new Evidence(key,List.of(receipt)));return Result.PROGRESS;
        }
        var receipts=new ArrayList<>(old.receipts());receipts.add(receipt);
        var next=new Evidence(key,receipts);
        bySmith.get(key.smith()).put(key,next);usedOrders.add(order);
        return next.unlocked()?Result.DISCOVERED:Result.PROGRESS;
    }
    private void insert(Evidence e){
        if(size>=MAX_DESIGNS)throw new IllegalArgumentException("Design capacity exceeded");
        var m=bySmith.computeIfAbsent(e.key().smith(),ignored->new HashMap<>());
        if(m.size()>=MAX_PER_SMITH||m.containsKey(e.key())||e.receipts().stream().anyMatch(r->usedOrders.contains(r.order())))
            throw new IllegalArgumentException("Duplicate or oversized smith design book");
        m.put(e.key(),e);e.receipts().forEach(r->usedOrders.add(r.order()));size++;
    }
    private static void uuid(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    public byte[] save(){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(SCHEMA);out.writeInt(size);
            for(var smith:bySmith.keySet().stream().sorted().toList()){
                var entries=bySmith.get(smith).values().stream().sorted(Comparator.comparing((Evidence e)->e.key().recipe())
                        .thenComparing(e->e.key().item())).toList();
                for(var e:entries){uuid(out,smith);out.writeUTF(e.key().recipe());out.writeUTF(e.key().item());
                    out.writeByte(e.completions());for(var r:e.receipts()){uuid(out,r.order());out.writeLong(r.day());}}
            }
            out.flush();return bytes.toByteArray();
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    /** Legacy absence is handled by the enclosing owner; corrupt/future bytes must be quarantined there. */
    public static MasterworkDesigns load(byte[] bytes){
        if(bytes==null||bytes.length>MAX_BYTES)throw new IllegalArgumentException("Oversized design book");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=SCHEMA)throw new IllegalArgumentException("Unknown design schema");
            int count=in.readInt();if(count<0||count>MAX_DESIGNS)throw new IllegalArgumentException("Invalid design count");
            var result=new MasterworkDesigns();
            for(int i=0;i<count;i++){
                var key=new Key(uuid(in),in.readUTF(),in.readUTF());int n=in.readUnsignedByte();
                if(n<1||n>REQUIRED_COMPLETIONS)throw new IllegalArgumentException("Invalid receipt count");
                var receipts=new ArrayList<Receipt>();for(int j=0;j<n;j++)receipts.add(new Receipt(uuid(in),in.readLong()));
                result.insert(new Evidence(key,receipts));
            }
            if(in.available()!=0)throw new IllegalArgumentException("Trailing design bytes");return result;
        }catch(IOException malformed){throw new IllegalArgumentException("Truncated design book",malformed);}
    }
}
