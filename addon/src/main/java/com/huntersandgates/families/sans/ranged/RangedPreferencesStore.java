package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Stores choices in the player's original native persisted-data owner. Reads
 * never write defaults or activate powers. The input/adoption service separately
 * gates new UI requests and every cast through its current server profile. */
public final class RangedPreferencesStore {
    private static final String PERSISTED="PlayerPersisted",KEY="huntersgates_sans_ranged_preferences";
    public enum Status { DEFAULT,HEALTHY,QUARANTINED,NOT_OWNER,STALE,REVISION_EXHAUSTED,SAVED }
    public record Read(Status status,Optional<RangedPreferences> preferences){}
    public record Result(Status status,Optional<RangedPreferences> preferences){}
    private RangedPreferencesStore(){}
    private static boolean owner(ServerPlayer p){
        return p!=null&&p.getServer()!=null&&p.getServer().isSameThread()&&p.isAlive()&&!p.isRemoved()
                &&!p.isSpectator()&&PowerCombat.eligible(p,PowerFamily.SANS);
    }
    public static Read read(ServerPlayer p){
        if(!owner(p))return new Read(Status.NOT_OWNER,Optional.empty());
        var root=p.getPersistentData();
        if(root.contains(PERSISTED)&&!root.contains(PERSISTED,Tag.TAG_COMPOUND))return new Read(Status.QUARANTINED,Optional.empty());
        var persisted=root.getCompound(PERSISTED);
        if(!persisted.contains(KEY))return new Read(Status.DEFAULT,Optional.of(RangedPreferences.DEFAULT));
        if(!persisted.contains(KEY,Tag.TAG_COMPOUND))return new Read(Status.QUARANTINED,Optional.empty());
        var decoded=RangedPreferences.decode(persisted.getCompound(KEY));
        return new Read(decoded.isPresent()?Status.HEALTHY:Status.QUARANTINED,decoded);
    }
    public static Result update(ServerPlayer p,long expectedRevision,RangedPreferences requested){
        var current=read(p);
        if(current.preferences().isEmpty())return new Result(current.status(),Optional.empty());
        var original=current.preferences().orElseThrow();
        if(expectedRevision<0||requested==null||requested.revision()!=expectedRevision||original.revision()!=expectedRevision)
            return new Result(Status.STALE,current.preferences());
        if(expectedRevision==Long.MAX_VALUE)return new Result(Status.REVISION_EXHAUSTED,current.preferences());
        var replacement=requested.nextRevision();
        // Preserve every other original key, including custody/recovery journals.
        // The native PlayerPersisted lifecycle already copies this on death.
        CompoundTag persisted=p.getPersistentData().getCompound(PERSISTED).copy();
        persisted.put(KEY,replacement.encode());p.getPersistentData().put(PERSISTED,persisted);
        return new Result(Status.SAVED,Optional.of(replacement));
    }
}
