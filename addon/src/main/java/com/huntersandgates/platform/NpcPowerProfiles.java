package com.huntersandgates.platform;

import com.huntersandgates.power.*;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Hidden immutable potential and autonomous use alongside the NPC's existing native target AI. */
public final class NpcPowerProfiles {
    private static final String FAMILY="huntersgates_family_v1",POTENTIAL="huntersgates_hidden_potential_v1";
    private NpcPowerProfiles() {}
    public static void ensure(HunterEntity hunter) {
        if(!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        if(SocietyPowerAccess.isManaged(hunter)){
            SocietyPowerAccess.ensure(hunter);
            return;
        }
        var data=hunter.getPersistentData();
        var holder=PowerHolder.entityHunter(hunter.getUUID());
        if(data.contains(FAMILY)) {
            if(data.contains(FAMILY,net.minecraft.nbt.Tag.TAG_STRING))
                PowerPolicyServer.observeExisting(level.getServer(),holder,data.getString(FAMILY));
        } else PowerPolicyServer.acquireInitial(level.getServer(),holder,
                // Only managed hunters have a verified native Kinetic guard producer.
                family->!family.equals(PowerFamily.KINETIC.id())).ifPresent(family->data.putString(FAMILY,family));
        if(!data.contains(POTENTIAL))data.putString(POTENTIAL,HumanPotential.predetermined(hunter.getUUID(),level.getServer().overworld().getSeed()).ceiling().name());
    }
    public static Optional<PowerFamily> family(HunterEntity hunter) {
        return SocietyPowerAccess.isManaged(hunter)?SocietyPowerAccess.family(hunter)
                :PowerFamily.fromId(hunter.getPersistentData().getString(FAMILY));
    }
    public static Optional<HumanPotential> potential(HunterEntity hunter) {
        if(SocietyPowerAccess.isManaged(hunter))return SocietyPowerAccess.potential(hunter);
        try{return Optional.of(new HumanPotential(HumanPotential.Rank.valueOf(hunter.getPersistentData().getString(POTENTIAL))));}
        catch(IllegalArgumentException error){return Optional.empty();}
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof HunterEntity hunter)||hunter.level().isClientSide||hunter.tickCount%20!=0||!hunter.isAlive()||hunter.isNoAi())return;
        ensure(hunter);
        // Managed characters cast inside their native decision window, using its shared fatigue and pacing.
        if(SocietyPowerAccess.isManaged(hunter)){SocietyPowerAccess.tickRecovery(hunter);return;}
        if(!com.huntersandgates.integration.NativeHunterAccess.isAvailable(hunter))return;
        var target=hunter.getTarget();
        boolean combat=target!=null&&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(hunter,target)&&PowerCombat.hasLoadedLineOfSight(hunter,target);
        boolean recovery=hunter.getHealth()<hunter.getMaxHealth()*.65||PowerTargets.allies(hunter,8).stream().anyMatch(a->a.getHealth()<a.getMaxHealth()*.5);
        if(!combat&&!recovery)return;
        var assigned=family(hunter);if(assigned.isEmpty())return;
        // Keep the native target, navigation, class and resource state. No invented NPC mana pool.
        for(var ability:PowerCatalog.get().abilities().values())if(ability.family().equals(assigned.get().id())
                &&(combat||ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.HEAL||s.type()==PowerCatalog.Operator.AURA||s.type()==PowerCatalog.Operator.REVIVE||s.type()==PowerCatalog.Operator.TRANSFORMATION&&s.number("heal",0)>0||s.type()==PowerCatalog.Operator.SUMMON&&s.text("mode","").equals("healer")))
                &&PowerEngine.castNpc(hunter,ability))break;
    }
}
