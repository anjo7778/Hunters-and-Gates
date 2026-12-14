package com.huntersandgates.society.gate;

import com.huntersandgates.assessment.GateCombatReadiness;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.civic.GateRightsState;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.gate.GateEntryManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.api.HunterMana;

/** Explicit development profile. The native owner still handles gate lookup,
 * permission, party state, compatibility, reservations, raid and rewards.
 * No saved entitlement and no change to the normal menu or permit decision. */
public final class ContextualSolo {
    private ContextualSolo() {}
    private static final ThreadLocal<Request> ACTIVE=new ThreadLocal<>();
    private record Request(ServerPlayer player,Entity gate,long tick) {}

    public static boolean enabled(){
        return Boolean.getBoolean("huntersgates.alpha21.contextualSolo")&&Alpha1Profile.monarchsDevelopment();
    }

    private static boolean eligible(ServerPlayer p,Entity gate){
        if(!enabled()||p==null||gate==null||!p.server.isSameThread()||!p.isAlive()||p.isRemoved()
                ||p.isSpectator()||p.isCreative()||p.noPhysics||p.isInvulnerable()||HunterMana.isFree(p)
                ||p.serverLevel().dimension()!=Level.OVERWORLD||p.level()!=gate.level()||gate.isRemoved()
                ||p.serverLevel().getEntity(gate.getUUID())!=gate||p.distanceToSqr(gate)>16*16
                ||!p.hasLineOfSight(gate)||p.getPersistentData().hasUUID("hs_active_gate")
                ||PowerPolicyServer.sharedProgressionVersion(p.server)!=1
                ||PowerOperations.suppressed(p)||PowerOperations.movementControlled(p)
                ||!GateAccessService.authorize(p,gate,GateRightsState.Mode.SOLO).allowed()
                ||DungeonExpansionCompatibility.gateRank(gate)!=9)return false;
        // Same live, earned counter that authorizes resistance in the encounter.
        // A stage label, a National licence or a large estimate cannot create it.
        return NativeGodQualification.earned(p);
    }

    public static String advice(ServerPlayer p,Entity gate,net.minecraft.nbt.CompoundTag snapshot){
        if(!eligible(p,gate))return "";
        var assessment=GateCombatReadiness.advice(snapshot,gate.getUUID(),p.getHealth(),p.getMaxHealth(),
                NativeHunterAccess.mana(p),NativeHunterAccess.maxMana(p),p.getFoodData().getFoodLevel());
        if(assessment.isBlank())return assessment;
        return GateCombatReadiness.withIronRecovery(assessment,remaining(p,"monarch_iron_rebuke"),
                remaining(p,"monarch_iron_manifestation"));
    }

    private static int remaining(ServerPlayer p,String id){
        var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get(id);
        return ability!=null && net.solocraft.api.skill.HunterSkills.hasLearned(p,ability.name())
                ?net.solocraft.api.AbilityCooldowns.remainingTicks(p,"huntersgates",id):0;
    }

    private static boolean ready(ServerPlayer p,Entity gate){
        return eligible(p,gate)
                &&GateCombatReadiness.prepared(p.getHealth(),p.getMaxHealth(),NativeHunterAccess.mana(p),
                    NativeHunterAccess.maxMana(p),p.getFoodData().getFoodLevel())
                &&GateCombatReadiness.candidate(GateEntryManager.buildSnapshot(p,gate,""),gate.getUUID());
    }

    /** Dispatch only. Success is determined by the subsequent native raid. */
    public static boolean request(ServerPlayer p,Entity gate){
        if(ACTIVE.get()!=null||!ready(p,gate))return false;
        ACTIVE.set(new Request(p,gate,p.serverLevel().getGameTime()));
        try{
            GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
            return true;
        }finally{ACTIVE.remove();}
    }

    /** Restricted to the original SOLO decision. Consume before re-observing
     * native state so a callback cannot re-use this request. */
    public static boolean consider(ServerPlayer player,String key,String action,Entity gate){
        var intent=ACTIVE.get();
        if(intent==null||intent.player!=player||intent.gate!=gate||!"solo".equals(action)
                ||!gate.getStringUUID().equals(key)||player.serverLevel().getGameTime()!=intent.tick)return false;
        ACTIVE.remove();
        return ready(player,gate);
    }
}
