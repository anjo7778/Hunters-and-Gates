package com.huntersandgates.equipment;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Global one-attempt receipts. Retired/cleared instances never become eligible again. */
public final class GateDepositLedger extends SavedData {
    public static final String NAME="huntersgates_gate_deposits";
    public static final int MAX_RECEIPTS=65536;
    public enum Claim { RESERVED, ALREADY_RESERVED, FULL, UNAVAILABLE }
    public record Receipt(String dimension,int nativeThreat,int plannedBlocks) {
        public Receipt {
            if(dimension==null||dimension.length()>160||ResourceLocation.tryParse(dimension)==null
                ||dimension.equals("minecraft:overworld")||dimension.equals("minecraft:the_nether")
                ||dimension.equals("minecraft:the_end")
                ||plannedBlocks<1||plannedBlocks!=GateDepositPlan.count(nativeThreat))
                throw new IllegalArgumentException("Invalid deposit receipt");
        }
    }
    private final Map<UUID,Receipt> receipts=new HashMap<>();
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public boolean healthy(){return quarantined==null&&!unreadableFile;}
    public int size(){return receipts.size();}
    public boolean contains(UUID instance){return receipts.containsKey(instance);}
    public Optional<Receipt> receipt(UUID instance){return Optional.ofNullable(receipts.get(instance));}
    public Claim reserve(UUID instance,Receipt receipt){
        Objects.requireNonNull(instance);Objects.requireNonNull(receipt);
        if(!healthy())return Claim.UNAVAILABLE;
        if(receipts.containsKey(instance))return Claim.ALREADY_RESERVED;
        if(receipts.size()>=MAX_RECEIPTS)return Claim.FULL;
        receipts.put(instance,receipt);
        setDirty();
        return Claim.RESERVED;
    }

    public static GateDepositLedger get(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Deposit ledger requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<GateDepositLedger>(GateDepositLedger::new,GateDepositLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        // DimensionDataStorage returns null for unreadable compressed NBT. Never replace it.
        var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat");
        if(!Files.notExists(path)){
            var unavailable=new GateDepositLedger();unavailable.unreadableFile=true;
            return unavailable;
        }
        data=new GateDepositLedger();
        storage.set(NAME,data);
        return data;
    }
    public static GateDepositLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!root.contains("receipts",Tag.TAG_LIST))throw new IllegalArgumentException("Unknown deposit schema");
            var list=(ListTag)root.get("receipts");
            if(list.size()>MAX_RECEIPTS||(!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid deposit receipt list");
            var result=new GateDepositLedger();
            for(Tag entry:list){
                var row=(CompoundTag)entry;
                if(!row.hasUUID("instance")||!row.contains("dimension",Tag.TAG_STRING)
                    ||!row.contains("threat",Tag.TAG_INT)||!row.contains("blocks",Tag.TAG_INT))
                    throw new IllegalArgumentException("Invalid deposit receipt fields");
                var receipt=new Receipt(row.getString("dimension"),row.getInt("threat"),row.getInt("blocks"));
                if(result.receipts.putIfAbsent(row.getUUID("instance"),receipt)!=null)
                    throw new IllegalArgumentException("Duplicate gate receipt");
            }
            return result;
        }catch(RuntimeException invalid){
            var result=new GateDepositLedger();
            result.quarantined=root.copy();
            return result;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadableFile)throw new IllegalStateException("Unreadable deposit ledger must not be overwritten");
        root.putInt("schema",1);
        var list=new ListTag();
        receipts.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry->{
            var row=new CompoundTag();var r=entry.getValue();
            row.putUUID("instance",entry.getKey());row.putString("dimension",r.dimension());
            row.putInt("threat",r.nativeThreat());row.putInt("blocks",r.plannedBlocks());list.add(row);
        });
        root.put("receipts",list);
        return root;
    }
}
