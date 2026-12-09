package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger.Stage;
import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Private admission/return journal. Corrupt originals are preserved without opening a trial. */
public final class MonarchSoloTrialSavedData extends SavedData {
    public static final String NAME="huntersgates_monarch_solo_trials";
    private MonarchSoloTrialState state=MonarchSoloTrialState.empty();
    private CompoundTag quarantined;
    private boolean unreadable;
    public static MonarchSoloTrialSavedData get(MinecraftServer server){
        if(server==null||!server.isSameThread()||server.overworld()==null)throw new IllegalStateException("Trial journal requires its world owner");
        boolean exists=java.nio.file.Files.exists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(NAME+".dat"));
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(()->{
            var data=new MonarchSoloTrialSavedData();data.unreadable=exists;return data;
        },MonarchSoloTrialSavedData::load),NAME);
    }
    public boolean healthy(){return quarantined==null&&!unreadable;}
    public MonarchSoloTrialState state(){return state;}
    void update(MonarchSoloTrialState expected,MonarchSoloTrialState next){
        if(!healthy()||state!=expected||next.revision()!=state.revision()+1)throw new IllegalStateException("Trial return journal changed");
        state=next;setDirty();
    }
    static CompoundTag encode(MonarchSoloTrialState state){
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putLong("revision",state.revision());var visits=new ListTag();
        state.visits().values().stream().sorted(Comparator.comparing(v->v.instance().toString())).forEach(v->{
            var row=new CompoundTag();row.putUUID("instance",v.instance());row.putString("holder",v.holder().key());
            row.putString("monarch",v.monarch());row.putString("stage",v.stage().name());row.putUUID("body",v.body());
            row.putInt("slot",v.slot());row.putLong("started",v.startedAt());row.putString("status",v.status().name());row.putBoolean("victory",v.victory());
            var home=new CompoundTag();home.putString("dimension",v.home().dimension());home.putDouble("x",v.home().x());
            home.putDouble("y",v.home().y());home.putDouble("z",v.home().z());home.putFloat("yaw",v.home().yaw());home.putFloat("pitch",v.home().pitch());
            row.put("home",home);visits.add(row);
        });tag.put("visits",visits);return tag;
    }
    public static MonarchSoloTrialSavedData load(CompoundTag tag,HolderLookup.Provider registries){
        var data=new MonarchSoloTrialSavedData();
        try{
            require(tag,Map.of("schema",Tag.TAG_INT,"revision",Tag.TAG_LONG,"visits",Tag.TAG_LIST));
            if(tag.getInt("schema")!=1)throw new IllegalArgumentException("Unknown solo trial schema");
            var list=tag.getList("visits",Tag.TAG_COMPOUND);
            if(list.size()!=((ListTag)tag.get("visits")).size()||list.size()>MonarchSoloTrialState.MAX_VISITS)throw new IllegalArgumentException("Invalid visit list");
            var visits=new HashMap<UUID,MonarchSoloTrialState.Visit>();
            for(int i=0;i<list.size();i++){
                var row=list.getCompound(i);
                require(row,Map.ofEntries(Map.entry("instance",Tag.TAG_INT_ARRAY),Map.entry("holder",Tag.TAG_STRING),Map.entry("monarch",Tag.TAG_STRING),
                        Map.entry("stage",Tag.TAG_STRING),Map.entry("body",Tag.TAG_INT_ARRAY),Map.entry("slot",Tag.TAG_INT),Map.entry("started",Tag.TAG_LONG),
                        Map.entry("status",Tag.TAG_STRING),Map.entry("victory",Tag.TAG_BYTE),Map.entry("home",Tag.TAG_COMPOUND)));
                if(!row.hasUUID("instance")||!row.hasUUID("body")||row.getByte("victory")<0||row.getByte("victory")>1)throw new IllegalArgumentException("Invalid owner");
                var home=row.getCompound("home");require(home,Map.of("dimension",Tag.TAG_STRING,"x",Tag.TAG_DOUBLE,"y",Tag.TAG_DOUBLE,"z",Tag.TAG_DOUBLE,"yaw",Tag.TAG_FLOAT,"pitch",Tag.TAG_FLOAT));
                var point=new MonarchSoloTrialState.ReturnPoint(home.getString("dimension"),home.getDouble("x"),home.getDouble("y"),home.getDouble("z"),home.getFloat("yaw"),home.getFloat("pitch"));
                var visit=new MonarchSoloTrialState.Visit(row.getUUID("instance"),PowerHolder.parse(row.getString("holder")),row.getString("monarch"),Stage.valueOf(row.getString("stage")),
                        row.getUUID("body"),row.getInt("slot"),point,row.getLong("started"),MonarchSoloTrialState.Status.valueOf(row.getString("status")),row.getBoolean("victory"));
                if(visits.put(visit.instance(),visit)!=null)throw new IllegalArgumentException("Duplicate trial ID");
            }
            data.state=new MonarchSoloTrialState(tag.getLong("revision"),visits);
        }catch(RuntimeException invalid){data.quarantined=tag.copy();com.mojang.logging.LogUtils.getLogger().error("Private Monarch trial journal is unreadable; original preserved",invalid);}
        data.setDirty(false);return data;
    }
    private static void require(CompoundTag tag,Map<String,Byte> fields){
        if(!tag.getAllKeys().equals(fields.keySet())||fields.entrySet().stream().anyMatch(e->!tag.contains(e.getKey(),e.getValue())))throw new IllegalArgumentException("Invalid trial journal fields");
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Never overwrite an unreadable trial journal");
        return encode(state);
    }
}
