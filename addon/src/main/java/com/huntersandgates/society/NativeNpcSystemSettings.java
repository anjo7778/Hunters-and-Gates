package com.huntersandgates.society;

import com.huntersandgates.evolution.system.NpcSystemState.Policy;
import java.nio.file.Files;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Independent opt-in with its own revision; no unrelated expansion edit changes quest credit. */
public final class NativeNpcSystemSettings extends SavedData {
    public static final String NAME="huntersgates_npc_system_settings";
    public static final Policy DEFAULT=new Policy(false,1_000);
    public record View(long revision, Policy policy, boolean healthy) {}
    private static final Map<MinecraftServer,NativeNpcSystemSettings> ACTIVE=new WeakHashMap<>();
    private long revision;
    private Policy policy=DEFAULT;
    private CompoundTag quarantined;
    private boolean unreadable;

    private boolean healthy(){return quarantined==null&&!unreadable;}
    private static NativeNpcSystemSettings data(MinecraftServer server,boolean create){
        if(server==null||!server.isSameThread()||server.overworld()==null)throw new IllegalStateException("NPC System settings require the world server thread");
        if(ACTIVE.containsKey(server)&&(ACTIVE.get(server)!=null||!create))return ACTIVE.get(server);
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<>(NativeNpcSystemSettings::new,NativeNpcSystemSettings::load,null);
        var data=storage.get(factory,NAME);
        if(data==null){
            if(!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat"))){
                data=new NativeNpcSystemSettings();data.unreadable=true;
            }else if(create){
                data=new NativeNpcSystemSettings();storage.set(NAME,data);
            }
        }
        ACTIVE.put(server,data);return data;
    }
    public static View snapshot(MinecraftServer server){
        var data=data(server,false);
        if(data==null)return new View(0,DEFAULT,true);
        return data.healthy()?new View(data.revision,data.policy,true):new View(-1,Policy.disabled(),false);
    }
    static View configure(MinecraftServer server,long expected,Policy next){
        java.util.Objects.requireNonNull(next);
        var before=snapshot(server);
        if(!before.healthy()||before.revision()!=expected)throw new IllegalStateException("NPC System settings are quarantined or changed");
        if(next.equals(before.policy()))return before;
        if(expected==Long.MAX_VALUE)throw new IllegalStateException("NPC System settings revision exhausted");
        var data=data(server,true);
        if(!data.healthy())throw new IllegalStateException("NPC System settings are read-only");
        data.policy=next;data.revision=expected+1;data.setDirty();
        return snapshot(server);
    }
    public static void stopped(MinecraftServer server){ACTIVE.remove(server);}
    public static NativeNpcSystemSettings load(CompoundTag root,HolderLookup.Provider registries){
        var data=new NativeNpcSystemSettings();
        try{
            if(!root.getAllKeys().equals(java.util.Set.of("schema","revision","enabled","chance_per_million"))
                ||!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!root.contains("revision",Tag.TAG_LONG)||root.getLong("revision")<0
                ||!root.contains("enabled",Tag.TAG_BYTE)||root.getByte("enabled")<0||root.getByte("enabled")>1
                ||!root.contains("chance_per_million",Tag.TAG_INT))throw new IllegalArgumentException("Invalid NPC System policy");
            data.revision=root.getLong("revision");
            data.policy=new Policy(root.getBoolean("enabled"),root.getInt("chance_per_million"));
        }catch(RuntimeException invalid){data.quarantined=root.copy();}
        return data;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable NPC System policy must not be overwritten");
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putLong("revision",revision);
        tag.putBoolean("enabled",policy.enabled());tag.putInt("chance_per_million",policy.chancePerMillion());
        return tag;
    }
}
