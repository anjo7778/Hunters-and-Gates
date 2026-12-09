package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** One private overworld owner; stable profile IDs survive presence replacement and restarts. */
public final class MonarchDisclosureSavedData extends SavedData {
    public static final String NAME="huntersgates_monarch_disclosure";
    private MonarchDisclosureState state=MonarchDisclosureState.empty();
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public static MonarchDisclosureSavedData get(MinecraftServer server){
        if(server==null||!server.isSameThread()||server.overworld()==null)throw new IllegalStateException("Disclosure requires its world owner");
        var path=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(NAME+".dat");
        boolean existed=java.nio.file.Files.exists(path,java.nio.file.LinkOption.NOFOLLOW_LINKS);
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(()->{
            var data=new MonarchDisclosureSavedData();data.unreadableFile=existed;return data;
        },MonarchDisclosureSavedData::load),NAME);
    }
    public boolean healthy(){return quarantined==null&&!unreadableFile;}
    public MonarchDisclosureState state(){return state;}
    void update(MonarchDisclosureState next){
        if(!healthy())throw new IllegalStateException("Unreadable disclosure is preserved; identities remain concealed");
        if(!state.equals(next)){state=Objects.requireNonNull(next);setDirty();}
    }
    public static MonarchDisclosureSavedData load(CompoundTag tag,HolderLookup.Provider registries){
        var data=new MonarchDisclosureSavedData();
        try{
            if(!tag.getAllKeys().equals(Set.of("schema","identities"))||!tag.contains("schema",Tag.TAG_INT)
                    ||tag.getInt("schema")!=1||!tag.contains("identities",Tag.TAG_LIST))throw new IllegalArgumentException("Invalid disclosure schema");
            var list=tag.getList("identities",Tag.TAG_COMPOUND);
            if(list.size()!=((ListTag)tag.get("identities")).size()||list.size()>MonarchDisclosureState.MAX_IDENTITIES)
                throw new IllegalArgumentException("Invalid identity list");
            var records=new HashMap<MonarchDisclosureState.Identity,MonarchDisclosureState.Entry>();
            for(int i=0;i<list.size();i++){
                var row=list.getCompound(i);
                if(!row.getAllKeys().equals(Set.of("holder","monarch","revealed","manual","witnesses"))
                        ||!row.contains("holder",Tag.TAG_STRING)||!row.contains("monarch",Tag.TAG_STRING)
                        ||!flag(row,"revealed")||!flag(row,"manual")||!row.contains("witnesses",Tag.TAG_LIST))
                    throw new IllegalArgumentException("Invalid disclosure record");
                var id=new MonarchDisclosureState.Identity(PowerHolder.parse(row.getString("holder")),row.getString("monarch"));
                var saved=row.getList("witnesses",Tag.TAG_STRING);
                if(saved.size()!=((ListTag)row.get("witnesses")).size()||saved.size()>MonarchDisclosureState.MAX_WITNESSES)
                    throw new IllegalArgumentException("Invalid witnesses");
                var witnesses=new HashSet<PowerHolder>();
                for(int j=0;j<saved.size();j++)if(!witnesses.add(PowerHolder.parse(saved.getString(j))))
                    throw new IllegalArgumentException("Duplicate witness");
                if(records.put(id,new MonarchDisclosureState.Entry(row.getBoolean("revealed"),row.getBoolean("manual"),witnesses))!=null)
                    throw new IllegalArgumentException("Duplicate identity");
            }
            data.state=new MonarchDisclosureState(records);
        }catch(RuntimeException malformed){
            data.quarantined=tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Monarch disclosure is unreadable and preserved; public identity disclosure is disabled",malformed);
        }
        data.setDirty(false);return data;
    }
    private static boolean flag(CompoundTag tag,String key){return tag.contains(key,Tag.TAG_BYTE)&&(tag.getByte(key)==0||tag.getByte(key)==1);}
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadableFile)throw new IllegalStateException("Never overwrite an unreadable disclosure file");
        tag.putInt("schema",1);var list=new ListTag();
        state.entries().entrySet().stream().sorted(Comparator.comparing(e->e.getKey().holder().key()+":"+e.getKey().monarch())).forEach(e->{
            var row=new CompoundTag();row.putString("holder",e.getKey().holder().key());row.putString("monarch",e.getKey().monarch());
            row.putBoolean("revealed",e.getValue().revealed());row.putBoolean("manual",e.getValue().manual());
            var witnesses=new ListTag();e.getValue().witnesses().stream().map(PowerHolder::key).sorted().forEach(s->witnesses.add(StringTag.valueOf(s)));
            row.put("witnesses",witnesses);list.add(row);
        });
        tag.put("identities",list);return tag;
    }
}
