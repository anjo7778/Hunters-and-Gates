package com.huntersandgates.endgame;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Immutable private objective history. No quest reward, XP or native lifecycle authority. */
public final class SystemObjectiveState {
    public static final int MAX_ENTRIES=64;
    static final String HIDDEN_DUNGEON="huntersgates:buried_annex";
    public enum Kind { HIDDEN, EMERGENCY }
    public enum Status { ACTIVE, COMPLETED, ABANDONED }
    public record Key(Kind kind,UUID target,int episode){
        public Key{
            Objects.requireNonNull(kind);Objects.requireNonNull(target);
            if(episode<0||(kind==Kind.HIDDEN&&episode!=0))throw new IllegalArgumentException("Invalid objective key");
        }
    }
    public record Entry(Key key,Status status,long acceptedAt,long finishedAt){
        public Entry{
            Objects.requireNonNull(key);Objects.requireNonNull(status);
            if(acceptedAt<0||(status==Status.ACTIVE?finishedAt!=-1:finishedAt<acceptedAt))
                throw new IllegalArgumentException("Invalid objective time");
        }

        /** Only receipts from this player's private archive. Its save can be ahead of the world clock. */
        boolean confirmsHiddenClear(SystemArchiveLedger.Entry clear,long now){
            return status==Status.ACTIVE&&key.kind()==Kind.HIDDEN&&key.target().equals(clear.instance())
                    &&HIDDEN_DUNGEON.equals(clear.dungeon())&&clear.completedBosses()>=2
                    &&acceptedAt<=clear.observedAt()&&clear.observedAt()<=now;
        }
    }
    private final List<Entry> entries;
    public SystemObjectiveState(){this(List.of());}
    private SystemObjectiveState(List<Entry> rows){
        if(rows.size()>MAX_ENTRIES)throw new IllegalArgumentException("Too many objectives");
        var keys=new HashSet<Key>();var active=EnumSet.noneOf(Kind.class);
        for(var row:rows){
            if(!keys.add(row.key())||(row.status()==Status.ACTIVE&&!active.add(row.key().kind())))
                throw new IllegalArgumentException("Duplicate objective or active kind");
        }
        entries=List.copyOf(rows);
    }
    public List<Entry> entries(){return entries;}
    public Optional<Entry> active(Kind kind){
        return entries.stream().filter(e->e.key().kind()==kind&&e.status()==Status.ACTIVE).findFirst();
    }
    public boolean canAccept(Key key){
        return key!=null&&entries.size()<MAX_ENTRIES&&active(key.kind()).isEmpty()
            &&entries.stream().noneMatch(e->e.key().equals(key));
    }
    public Optional<SystemObjectiveState> accept(Key key,long now){
        if(now<0||!canAccept(key))return Optional.empty();
        var next=new ArrayList<>(entries);next.add(new Entry(key,Status.ACTIVE,now,-1));
        return Optional.of(new SystemObjectiveState(next));
    }
    public Optional<SystemObjectiveState> finish(Key key,Status status,long now){
        if(key==null||status==null||status==Status.ACTIVE)return Optional.empty();
        var next=new ArrayList<>(entries);
        for(int i=0;i<next.size();i++){
            var e=next.get(i);
            if(e.key().equals(key)&&e.status()==Status.ACTIVE&&now>=e.acceptedAt()){
                next.set(i,new Entry(key,status,e.acceptedAt(),now));
                return Optional.of(new SystemObjectiveState(next));
            }
        }
        return Optional.empty();
    }
    public CompoundTag save(UUID owner){
        var root=new CompoundTag();root.putInt("schema",1);root.putUUID("owner",owner);
        var rows=new ListTag();
        for(var e:entries){
            var row=new CompoundTag();row.putString("kind",e.key().kind().name());row.putUUID("target",e.key().target());
            row.putInt("episode",e.key().episode());row.putString("status",e.status().name());
            row.putLong("accepted_at",e.acceptedAt());row.putLong("finished_at",e.finishedAt());rows.add(row);
        }
        root.put("entries",rows);return root;
    }
    public static Optional<SystemObjectiveState> load(UUID owner,CompoundTag root){
        try{
            if(owner==null||!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!root.hasUUID("owner")||!owner.equals(root.getUUID("owner"))
                ||!(root.get("entries") instanceof ListTag rows)||rows.size()>MAX_ENTRIES
                ||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)return Optional.empty();
            var entries=new ArrayList<Entry>();
            for(var value:rows){
                var row=(CompoundTag)value;
                if(!row.contains("kind",Tag.TAG_STRING)||!row.hasUUID("target")||!row.contains("episode",Tag.TAG_INT)
                    ||!row.contains("status",Tag.TAG_STRING)||!row.contains("accepted_at",Tag.TAG_LONG)
                    ||!row.contains("finished_at",Tag.TAG_LONG))return Optional.empty();
                var key=new Key(Kind.valueOf(row.getString("kind")),row.getUUID("target"),row.getInt("episode"));
                entries.add(new Entry(key,Status.valueOf(row.getString("status")),row.getLong("accepted_at"),row.getLong("finished_at")));
            }
            return Optional.of(new SystemObjectiveState(entries));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
}
