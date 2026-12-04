package com.huntersandgates.equipment;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import static com.huntersandgates.equipment.ExceptionalTreasureRules.*;

/** Stores actual item IDs AND empty rolls. Native instance retirement or a mob replacement cannot reroll. */
public final class ExceptionalTreasureLedger extends SavedData {
    public static final String NAME="huntersgates_exceptional_treasure";
    public static final int MAX_RECEIPTS=65_536;
    public record Receipt(UUID instance,long seed,UUID finder,String encounter,String marker,String outcome,int tableVersion){
        public Receipt{
            Objects.requireNonNull(instance);Objects.requireNonNull(finder);Objects.requireNonNull(outcome);
            if(!valid(encounter)||!valid(marker)||!outcome.equals(ExceptionalTreasureRules.outcome(tableVersion,roll(seed,instance))))
                throw new IllegalArgumentException("Invalid exceptional treasure receipt");
        }
        private static boolean valid(String id){return id!=null&&id.matches("[a-zA-Z0-9_.:/-]{1,160}");}
    }
    private final Map<UUID,Receipt> receipts=new HashMap<>();
    private CompoundTag quarantined;
    private boolean unreadable;
    public boolean healthy(){return quarantined==null&&!unreadable;}
    public boolean available(UUID instance){return healthy()&&instance!=null&&receipts.size()<MAX_RECEIPTS&&!receipts.containsKey(instance);}
    public Optional<Receipt> receipt(UUID instance){return healthy()?Optional.ofNullable(receipts.get(instance)):Optional.empty();}
    public int size(){return receipts.size();}
    Optional<Receipt> discover(UUID instance,long seed,UUID finder,String encounter,String marker){
        if(!available(instance)||finder==null)return Optional.empty();
        Receipt receipt;
        try{receipt=new Receipt(instance,seed,finder,encounter,marker,outcome(roll(seed,instance)),CURRENT_VERSION);}
        catch(IllegalArgumentException invalid){return Optional.empty();}
        receipts.put(instance,receipt);setDirty();return Optional.of(receipt);
    }
    public static ExceptionalTreasureLedger get(MinecraftServer server){
        if(server==null||!server.isSameThread())throw new IllegalStateException("Treasure discovery requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<ExceptionalTreasureLedger>(ExceptionalTreasureLedger::new,ExceptionalTreasureLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        if(!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat"))){
            var blocked=new ExceptionalTreasureLedger();blocked.unreadable=true;return blocked;
        }
        data=new ExceptionalTreasureLedger();storage.set(NAME,data);return data;
    }
    public static ExceptionalTreasureLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            int schema=root.getInt("schema");
            if(!root.contains("schema",Tag.TAG_INT)||(schema!=1&&schema!=2)||!root.contains("receipts",Tag.TAG_LIST))
                throw new IllegalArgumentException("Unknown exceptional treasure schema");
            var rows=(ListTag)root.get("receipts");
            if(rows.size()>MAX_RECEIPTS||(!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid exceptional discovery list");
            var data=new ExceptionalTreasureLedger();
            for(Tag raw:rows){
                var row=(CompoundTag)raw;
                if(!row.hasUUID("instance")||!row.hasUUID("finder")||!row.contains("seed",Tag.TAG_LONG)
                    ||!row.contains("encounter",Tag.TAG_STRING)||!row.contains("marker",Tag.TAG_STRING)||!row.contains("outcome",Tag.TAG_STRING))
                    throw new IllegalArgumentException("Incomplete exceptional discovery");
                if(schema==2&&!row.contains("table_version",Tag.TAG_INT))
                    throw new IllegalArgumentException("Missing saved table version");
                int version=schema==1?1:row.getInt("table_version");
                var receipt=new Receipt(row.getUUID("instance"),row.getLong("seed"),row.getUUID("finder"),row.getString("encounter"),
                    row.getString("marker"),row.getString("outcome"),version);
                if(data.receipts.putIfAbsent(receipt.instance(),receipt)!=null)
                    throw new IllegalArgumentException("Duplicate exceptional discovery");
            }
            return data;
        }catch(RuntimeException invalid){
            var blocked=new ExceptionalTreasureLedger();blocked.quarantined=root.copy();return blocked;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable discovery ledger must not be overwritten");
        root.putInt("schema",2);
        var rows=new ListTag();
        receipts.values().stream().sorted(Comparator.comparing(Receipt::instance)).forEach(receipt->{
            var row=new CompoundTag();row.putUUID("instance",receipt.instance());row.putLong("seed",receipt.seed());
            row.putUUID("finder",receipt.finder());row.putString("encounter",receipt.encounter());row.putString("marker",receipt.marker());
            row.putString("outcome",receipt.outcome());row.putInt("table_version",receipt.tableVersion());rows.add(row);
        });
        root.put("receipts",rows);return root;
    }
}
