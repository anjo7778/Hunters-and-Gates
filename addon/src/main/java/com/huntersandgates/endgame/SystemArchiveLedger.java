package com.huntersandgates.endgame;

import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.MaterialAssay;
import com.huntersandgates.society.AtomicSocietySave;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Private history of observed native clears and paid material work; never a reward or progression owner. */
public final class SystemArchiveLedger extends SavedData {
    public static final String NAME="huntersgates_private_system_archive";
    public static final int MAX_PER_PLAYER=256, MAX_ENTRIES=16384, MAX_ENCOUNTERS=256;
    public static final int MAX_RESEARCH_ENTRIES=16384;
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
    private final Map<UUID,Map<String,MaterialAssay.Discovery>> research=new HashMap<>();
    private final Set<UUID> researchOrders=new HashSet<>();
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
    List<MaterialAssay.Discovery> ownResearch(UUID owner){
        if(!healthy()||owner==null)return List.of();
        return research.getOrDefault(owner,Map.of()).values().stream()
            .sorted(Comparator.comparingLong(MaterialAssay.Discovery::observedAt).reversed()
                .thenComparing(d->d.assay().recipe())).toList();
    }
    Optional<MaterialAssay.Discovery> research(UUID owner,String recipe){
        return healthy()?Optional.ofNullable(research.getOrDefault(owner,Map.of()).get(recipe)):Optional.empty();
    }
    boolean canResearch(UUID owner,String recipe,int reserved,int ownReserved){
        return healthy()&&owner!=null&&MaterialAssay.forRecipe(recipe,0).isPresent()
            &&reserved>=0&&ownReserved>=0&&researchOrders.size()+(long)reserved<MAX_RESEARCH_ENTRIES
            &&research.getOrDefault(owner,Map.of()).size()+(long)ownReserved<MaterialAssay.MAX_RECIPES
            &&research(owner,recipe).isEmpty();
    }
    boolean appendResearch(UUID owner,MaterialAssay.Discovery discovery){
        if(discovery==null||!canResearch(owner,discovery.assay().recipe(),0,0)
                ||researchOrders.contains(discovery.order()))return false;
        research.computeIfAbsent(owner,ignored->new HashMap<>()).put(discovery.assay().recipe(),discovery);
        researchOrders.add(discovery.order());setDirty();return true;
    }
    /** This existing owner writes synchronously so an older queued native snapshot cannot
     * overwrite a discovery that has already permitted the original output to be claimed. */
    @Override public void save(File file,HolderLookup.Provider registries){
        if(!isDirty())return;
        try{
            var root=new CompoundTag();root.put("data",save(new CompoundTag(),registries));
            NbtUtils.addCurrentDataVersion(root);
            AtomicSocietySave.write(file.toPath(),root);setDirty(false);
        }catch(Exception failure){
            setDirty();
            com.mojang.logging.LogUtils.getLogger().error("Private System archive checkpoint failed; output custody retained",failure);
        }
    }
    /** Exact readback before the existing commerce owner releases a completed assay's output. */
    boolean checkpoint(MinecraftServer server){
        if(server==null||!server.isSameThread()||!healthy()||get(server)!=this)return false;
        var file=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat");
        var expected=save(new CompoundTag(),server.registryAccess());
        setDirty();save(file.toFile(),server.registryAccess());
        if(isDirty())return false;
        try{
            var root=NbtIo.readCompressed(file,NbtAccounter.create(32L*1024*1024));
            if(root.contains("data",Tag.TAG_COMPOUND)&&expected.equals(root.getCompound("data"))
                    &&load(root.getCompound("data"),server.registryAccess()).healthy())return true;
        }catch(Exception unavailable){ /* original escrow remains available for retry */ }
        setDirty();return false;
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
            if(!root.contains("schema",Tag.TAG_INT)||(root.getInt("schema")!=1&&root.getInt("schema")!=2)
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
            if(root.getInt("schema")==1){
                if(root.contains("research"))throw new IllegalArgumentException("Research metadata in legacy archive");
            }else{
                if(!(root.get("research") instanceof ListTag studies)||studies.size()>MAX_RESEARCH_ENTRIES
                        ||!studies.isEmpty()&&studies.getElementType()!=Tag.TAG_COMPOUND)
                    throw new IllegalArgumentException("Invalid private research archive");
                for(var raw:studies){
                    var row=(CompoundTag)raw;
                    if(!row.hasUUID("owner")||!row.hasUUID("order")||!row.hasUUID("specialist")
                            ||!row.contains("metal",Tag.TAG_STRING)||!row.contains("started",Tag.TAG_LONG)
                            ||!row.contains("fee",Tag.TAG_LONG)||!row.contains("work",Tag.TAG_INT)
                            ||!row.contains("completed",Tag.TAG_LONG)||!row.contains("observed_at",Tag.TAG_LONG))
                        throw new IllegalArgumentException("Incomplete private research receipt");
                    var assay=new MaterialAssay(GateDepositPlan.Metal.valueOf(row.getString("metal")),row.getLong("started"));
                    var discovery=new MaterialAssay.Discovery(row.getUUID("order"),row.getUUID("specialist"),assay,
                        row.getLong("fee"),row.getInt("work"),row.getLong("completed"),row.getLong("observed_at"));
                    if(!data.appendResearch(row.getUUID("owner"),discovery))
                        throw new IllegalArgumentException("Duplicate or over-capacity private research");
                }
            }
            data.setDirty(false);return data;
        }catch(RuntimeException invalid){
            var blocked=new SystemArchiveLedger();blocked.quarantined=root.copy();return blocked;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable archive must not be overwritten");
        root.putInt("schema",2);
        var rows=new ListTag();
        entries.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(owner->
            owner.getValue().values().stream().sorted(Comparator.comparing(Entry::instance)).forEach(entry->{
                var row=new CompoundTag();row.putUUID("owner",owner.getKey());row.putUUID("instance",entry.instance());
                row.putString("dungeon",entry.dungeon());row.putString("dimension",entry.dimension());
                row.putInt("level",entry.effectiveLevel());row.putInt("encounters",entry.completedEncounters());
                row.putInt("bosses",entry.completedBosses());row.putLong("observed_at",entry.observedAt());rows.add(row);
            }));
        root.put("entries",rows);
        var studies=new ListTag();
        research.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(owner->
            owner.getValue().values().stream().sorted(Comparator.comparing(d->d.assay().recipe())).forEach(discovery->{
                var row=new CompoundTag();row.putUUID("owner",owner.getKey());row.putUUID("order",discovery.order());
                row.putUUID("specialist",discovery.specialist());row.putString("metal",discovery.assay().metal().name());
                row.putLong("started",discovery.assay().startedCycle());row.putLong("fee",discovery.fee());
                row.putInt("work",discovery.completedWork());row.putLong("completed",discovery.completedCycle());
                row.putLong("observed_at",discovery.observedAt());studies.add(row);
            }));
        root.put("research",studies);return root;
    }
}
