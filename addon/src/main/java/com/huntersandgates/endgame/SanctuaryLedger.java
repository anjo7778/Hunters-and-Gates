package com.huntersandgates.endgame;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** A finite, non-recycled plot allocation. There is no second progression or property market. */
public final class SanctuaryLedger extends SavedData {
    public static final String NAME="huntersgates_system_sanctuary";
    public static final int MAX_PLOTS=4096;
    public record Plot(UUID owner,int index) {
        public Plot {
            Objects.requireNonNull(owner);
            if(index<0||index>=MAX_PLOTS)throw new IllegalArgumentException("Invalid sanctuary plot");
        }
        public int x(){return 1040+(index%64)*2048;}
        public int z(){return 1040+(index/64)*2048;}
        public boolean contains(double x,double y,double z){
            return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
                &&x>=x()-11&&x<x()+12&&z>=z()-11&&z<z()+12&&y>=64&&y<=70;
        }
    }
    private final Map<UUID,Plot> owners=new HashMap<>();
    private final BitSet allocated=new BitSet(MAX_PLOTS);
    private CompoundTag quarantined;
    private boolean unreadable;
    public boolean healthy(){return quarantined==null&&!unreadable;}
    public Optional<Plot> plot(UUID owner){
        return healthy()?Optional.ofNullable(owners.get(owner)):Optional.empty();
    }
    Optional<Plot> allocate(UUID owner){
        if(!healthy()||owner==null)return Optional.empty();
        var existing=owners.get(owner);
        if(existing!=null)return Optional.of(existing);
        int slot=allocated.nextClearBit(0);
        if(slot>=MAX_PLOTS)return Optional.empty();
        var plot=new Plot(owner,slot);
        owners.put(owner,plot);allocated.set(slot);setDirty();return Optional.of(plot);
    }
    static SanctuaryLedger get(MinecraftServer server){
        if(server==null||!server.isSameThread())throw new IllegalStateException("Sanctuary requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<SanctuaryLedger>(SanctuaryLedger::new,SanctuaryLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        if(!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat"))){
            var blocked=new SanctuaryLedger();blocked.unreadable=true;return blocked;
        }
        data=new SanctuaryLedger();storage.set(NAME,data);return data;
    }
    public static SanctuaryLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!(root.get("plots") instanceof ListTag rows)||rows.size()>MAX_PLOTS
                ||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid sanctuary save");
            var data=new SanctuaryLedger();
            for(var value:rows){
                var row=(CompoundTag)value;
                if(!row.hasUUID("owner")||!row.contains("index",Tag.TAG_INT))throw new IllegalArgumentException("Incomplete plot");
                var plot=new Plot(row.getUUID("owner"),row.getInt("index"));
                if(data.allocated.get(plot.index())||data.owners.putIfAbsent(plot.owner(),plot)!=null)
                    throw new IllegalArgumentException("Duplicate sanctuary identity");
                data.allocated.set(plot.index());
            }
            return data;
        }catch(RuntimeException invalid){
            var blocked=new SanctuaryLedger();blocked.quarantined=root.copy();return blocked;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable sanctuary ledger must be preserved");
        root.putInt("schema",1);var rows=new ListTag();
        owners.values().stream().sorted(Comparator.comparingInt(Plot::index)).forEach(plot->{
            var row=new CompoundTag();row.putUUID("owner",plot.owner());row.putInt("index",plot.index());rows.add(row);
        });
        root.put("plots",rows);return root;
    }
}
