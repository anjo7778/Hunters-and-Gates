package com.huntersandgates.endgame;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Read-only achievement history of observed native clears; never a reward or progression owner. */
public final class SystemArchiveLedger extends SavedData {
    public static final String NAME="huntersgates_private_system_archive";
    public static final int MAX_PER_PLAYER=256, MAX_ENTRIES=16384, MAX_ENCOUNTERS=256;
    public record Entry(UUID instance,String dungeon,String dimension,int effectiveLevel,
                        int completedEncounters,int completedBosses,long observedAt) {
        public Entry {
            Objects.requireNonNull(instance);
            if(!validId(dungeon)||!validId(dimension)||dimension.equals("minecraft:overworld")
                    ||dimension.equals("minecraft:the_nether")||dimension.equals("minecraft:the_end")
                    ||effectiveLevel<1||completedEncounters<1||completedEncounters>MAX_ENCOUNTERS
                    ||completedBosses<1||completedBosses>completedEncounters||observedAt<0)
                throw new IllegalArgumentException("Invalid native clear archive entry");
        }
        private static boolean validId(String id){
            return id!=null&&id.length()<=160&&!id.isBlank()&&ResourceLocation.tryParse(id)!=null;
        }
    }
    private final Map<UUID,Map<UUID,Entry>> entries=new HashMap<>();
    private int size;
    private CompoundTag quarantined;
    private boolean unreadable;
    public boolean healthy(){return quarantined==null&&!unreadable;}
    int size(){return size;}
    boolean contains(UUID owner,UUID instance){
        var own=entries.get(owner);return healthy()&&own!=null&&own.containsKey(instance);
    }
    boolean append(UUID owner,Entry entry){
        if(!healthy()||owner==null||entry==null||size>=MAX_ENTRIES||contains(owner,entry.instance()))return false;
        var own=entries.computeIfAbsent(owner,ignored->new HashMap<>());
        if(own.size()>=MAX_PER_PLAYER)return false;
        own.put(entry.instance(),entry);size++;setDirty();return true;
    }
    List<Entry> own(UUID owner){
        if(!healthy()||owner==null)return List.of();
        return entries.getOrDefault(owner,Map.of()).values().stream()
            .sorted(Comparator.comparingLong(Entry::observedAt).reversed().thenComparing(Entry::instance))
            .toList();
    }
    static SystemArchiveLedger get(MinecraftServer server){
        if(server==null||!server.isSameThread())throw new IllegalStateException("System archive requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<SystemArchiveLedger>(SystemArchiveLedger::new,SystemArchiveLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        if(!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat"))){
            var blocked=new SystemArchiveLedger();blocked.unreadable=true;return blocked;
        }
        data=new SystemArchiveLedger();storage.set(NAME,data);return data;
    }
    public static SystemArchiveLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                    ||!(root.get("entries") instanceof ListTag rows)||rows.size()>MAX_ENTRIES
                    ||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Unknown or invalid archive schema");
            var data=new SystemArchiveLedger();
            for(var raw:rows){
                var row=(CompoundTag)raw;
                if(!row.hasUUID("owner")||!row.hasUUID("instance")||!row.contains("dungeon",Tag.TAG_STRING)
                    ||!row.contains("dimension",Tag.TAG_STRING)||!row.contains("level",Tag.TAG_INT)
                    ||!row.contains("encounters",Tag.TAG_INT)||!row.contains("bosses",Tag.TAG_INT)
                    ||!row.contains("observed_at",Tag.TAG_LONG))
                    throw new IllegalArgumentException("Incomplete private archive entry");
                var entry=new Entry(row.getUUID("instance"),row.getString("dungeon"),row.getString("dimension"),
                    row.getInt("level"),row.getInt("encounters"),row.getInt("bosses"),row.getLong("observed_at"));
                if(!data.append(row.getUUID("owner"),entry))throw new IllegalArgumentException("Duplicate or over-capacity archive");
            }
            data.setDirty(false);return data;
        }catch(RuntimeException invalid){
            var blocked=new SystemArchiveLedger();blocked.quarantined=root.copy();return blocked;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable archive must not be overwritten");
        root.putInt("schema",1);
        var rows=new ListTag();
        entries.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(owner->
            owner.getValue().values().stream().sorted(Comparator.comparing(Entry::instance)).forEach(entry->{
                var row=new CompoundTag();row.putUUID("owner",owner.getKey());row.putUUID("instance",entry.instance());
                row.putString("dungeon",entry.dungeon());row.putString("dimension",entry.dimension());
                row.putInt("level",entry.effectiveLevel());row.putInt("encounters",entry.completedEncounters());
                row.putInt("bosses",entry.completedBosses());row.putLong("observed_at",entry.observedAt());rows.add(row);
            }));
        root.put("entries",rows);return root;
    }
}
