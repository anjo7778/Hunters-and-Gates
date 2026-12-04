package com.huntersandgates.bestiary;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** One species payout per native instance/encounter/marker, even after mob recovery. */
public final class SpeciesMaterialLedger extends SavedData {
    public static final String NAME="huntersgates_species_materials";
    public static final int MAX_CLAIMS=131072;
    public record Key(UUID instance,String encounter,String marker) {
        public Key {
            Objects.requireNonNull(instance);
            if(!valid(encounter)||!valid(marker))throw new IllegalArgumentException("Invalid native material marker");
        }
        private static boolean valid(String id){
            return id!=null&&id.matches("[a-zA-Z0-9_.:/-]{1,160}");
        }
    }
    private final Set<Key> claims=new HashSet<>();
    private CompoundTag quarantined;
    private boolean unreadable;
    public boolean healthy(){return quarantined==null&&!unreadable;}
    public boolean available(Key key){
        return key!=null&&healthy()&&claims.size()<MAX_CLAIMS&&!claims.contains(key);
    }
    public boolean reserve(Key key){
        if(!available(key)||!claims.add(key))return false;
        setDirty();return true;
    }
    public int size(){return claims.size();}
    public static SpeciesMaterialLedger get(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Species ledger requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<SpeciesMaterialLedger>(SpeciesMaterialLedger::new,SpeciesMaterialLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        if(!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat"))){
            var blocked=new SpeciesMaterialLedger();blocked.unreadable=true;return blocked;
        }
        data=new SpeciesMaterialLedger();storage.set(NAME,data);return data;
    }
    public static SpeciesMaterialLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1||!root.contains("claims",Tag.TAG_LIST))
                throw new IllegalArgumentException("Unknown material ledger schema");
            var rows=(ListTag)root.get("claims");
            if(rows.size()>MAX_CLAIMS||(!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid claim list");
            var data=new SpeciesMaterialLedger();
            for(Tag raw:rows){
                var row=(CompoundTag)raw;
                if(!row.hasUUID("instance")||!row.contains("encounter",Tag.TAG_STRING)||!row.contains("marker",Tag.TAG_STRING))
                    throw new IllegalArgumentException("Invalid claim");
                if(!data.claims.add(new Key(row.getUUID("instance"),row.getString("encounter"),row.getString("marker"))))
                    throw new IllegalArgumentException("Duplicate marker claim");
            }
            return data;
        }catch(RuntimeException invalid){
            var data=new SpeciesMaterialLedger();data.quarantined=root.copy();return data;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Do not overwrite unreadable material ledger");
        var rows=new ListTag();
        claims.stream().sorted(Comparator.comparing(Key::instance).thenComparing(Key::encounter).thenComparing(Key::marker))
            .forEach(key->{var row=new CompoundTag();row.putUUID("instance",key.instance());
                row.putString("encounter",key.encounter());row.putString("marker",key.marker());rows.add(row);});
        root.putInt("schema",1);root.put("claims",rows);return root;
    }
}
