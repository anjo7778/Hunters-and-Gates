package com.huntersandgates.monarch.input;

import com.huntersandgates.classes.HunterAdvancements;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Choices in the original player's native persisted-data owner. Reads never
 * initialize progression or default settings. Native death/save custody copies
 * PlayerPersisted; a different identity retains its own exact revision. */
public final class MonarchControlPreferencesStore {
    private static final String PERSISTED="PlayerPersisted",KEY="huntersgates_monarch_control_preferences";
    public enum Status { DEFAULT,HEALTHY,QUARANTINED,NOT_OWNER,STALE,REVISION_EXHAUSTED,SAVED }
    public record Read(Status status,Optional<MonarchControlPreferences> preferences){}
    private MonarchControlPreferencesStore(){}
    private static boolean owner(ServerPlayer p,MonarchControlProfile profile){
        return p!=null&&profile!=null&&!profile.ranged()&&p.getServer()!=null&&p.getServer().isSameThread()
                &&p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()
                &&p.connection!=null&&p.connection.player==p&&p.server.getPlayerList().getPlayer(p.getUUID())==p
                &&HunterAdvancements.definition(p).filter(d->d.id().equals(profile.id())&&d.nativeVesselId().equals(profile.vessel())).isPresent();
    }
    static boolean valid(CompoundTag saved){
        if(!saved.getAllKeys().equals(Set.of("schema","jobs"))||!saved.contains("schema",Tag.TAG_INT)||saved.getInt("schema")!=1
                ||!saved.contains("jobs",Tag.TAG_COMPOUND))return false;
        var jobs=saved.getCompound("jobs");if(jobs.size()>8)return false;
        for(String vessel:jobs.getAllKeys()){
            var profile=MonarchControlProfile.byVessel(vessel).filter(p->!p.ranged()).orElse(null);
            if(profile==null||!jobs.contains(vessel,Tag.TAG_COMPOUND)
                    ||MonarchControlPreferences.decode(jobs.getCompound(vessel)).filter(p->p.identity().equals(profile.id())).isEmpty())return false;
        }
        return true;
    }
    public static Read read(ServerPlayer p,MonarchControlProfile profile){
        if(!owner(p,profile))return new Read(Status.NOT_OWNER,Optional.empty());
        var root=p.getPersistentData();
        if(root.contains(PERSISTED)&&!root.contains(PERSISTED,Tag.TAG_COMPOUND))return new Read(Status.QUARANTINED,Optional.empty());
        var persisted=root.getCompound(PERSISTED);
        if(!persisted.contains(KEY))return new Read(Status.DEFAULT,Optional.of(MonarchControlPreferences.defaults(profile)));
        if(!persisted.contains(KEY,Tag.TAG_COMPOUND)||!valid(persisted.getCompound(KEY)))return new Read(Status.QUARANTINED,Optional.empty());
        var jobs=persisted.getCompound(KEY).getCompound("jobs");
        return jobs.contains(profile.vessel())
                ?new Read(Status.HEALTHY,MonarchControlPreferences.decode(jobs.getCompound(profile.vessel())))
                :new Read(Status.DEFAULT,Optional.of(MonarchControlPreferences.defaults(profile)));
    }
    public static Read update(ServerPlayer p,MonarchControlProfile profile,long expectedRevision,MonarchControlPreferences requested){
        var current=read(p,profile);if(current.preferences().isEmpty())return current;
        var original=current.preferences().orElseThrow();
        if(expectedRevision<0||requested==null||!profile.id().equals(requested.identity())
                ||requested.revision()!=expectedRevision||original.revision()!=expectedRevision)return new Read(Status.STALE,current.preferences());
        if(expectedRevision==Long.MAX_VALUE)return new Read(Status.REVISION_EXHAUSTED,current.preferences());
        var next=requested.nextRevision();
        var persisted=p.getPersistentData().getCompound(PERSISTED).copy();
        var saved=persisted.getCompound(KEY).copy();var jobs=saved.getCompound("jobs").copy();
        jobs.put(profile.vessel(),next.encode());saved.putInt("schema",1);saved.put("jobs",jobs);
        if(!valid(saved))return new Read(Status.QUARANTINED,current.preferences());
        persisted.put(KEY,saved);p.getPersistentData().put(PERSISTED,persisted);
        return new Read(Status.SAVED,Optional.of(next));
    }
}
