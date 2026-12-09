package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterSocietyServer;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** Retires only a permanently removed native identity; unload and surviving ownership handoffs retain development. */
public final class MonsterIntelligenceLifecycle {
    private MonsterIntelligenceLifecycle(){}

    /** The runtime must first match the leave event to its exact previously registered body object.
     * A guard's admitted identity is captured only after its current lease was authenticated, before removal. */
    public static Optional<UUID> retirementIdentity(ServerLevel level,Mob body,UUID admittedIdentity){
        if(level==null||body==null||body.level()!=level||!level.getServer().isSameThread()||!body.isRemoved())return Optional.empty();
        var reason=body.getRemovalReason();
        if(reason!=Entity.RemovalReason.KILLED&&reason!=Entity.RemovalReason.DISCARDED)return Optional.empty();
        if(body instanceof MonsterGuardEntity)
            return reason==Entity.RemovalReason.KILLED?Optional.ofNullable(admittedIdentity):Optional.empty();
        UUID own=body.getUUID();
        if(admittedIdentity!=null&&!own.equals(admittedIdentity))return Optional.empty();
        var tag=body.getPersistentData();
        if(tag.hasUUID("hs_gate_break_id")){
            var owner=MonsterSocietyServer.existingData(level.getServer());
            // Preserve an uncertain handoff when its authoritative save is absent/quarantined.
            // A healthy transfer tombstone, independent of cognition settings or facts, owns the survivor.
            if(owner==null||owner.state().disasters().transferred(tag.getUUID("hs_gate_break_id"),own))return Optional.empty();
        }
        // Native natural despawn uses DISCARDED (destroy=true, save=false). No new identity is assigned here.
        return Optional.of(own);
    }
}
