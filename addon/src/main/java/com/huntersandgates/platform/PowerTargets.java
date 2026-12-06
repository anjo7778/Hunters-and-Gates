package com.huntersandgates.platform;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.solocraft.network.SololevelingModVariables;

/** Native friendship/damage plus loaded-world targeting shared by every family. */
public final class PowerTargets {
    private PowerTargets() {}
    public static Vec3 aim(LivingEntity actor){
        return PowerCombat.aim(actor);
    }
    public static List<LivingEntity> hostiles(LivingEntity actor,double range,int limit){
        return actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(range),
                t->NativeHunterAccess.isValidTarget(actor,t)&&t.distanceToSqr(actor)<=range*range&&PowerCombat.hasLoadedLineOfSight(actor,t))
                .stream().sorted(Comparator.comparingDouble(actor::distanceToSqr)).limit(Math.min(16,limit)).toList();
    }
    public static LivingEntity aimed(LivingEntity actor,double range){
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)){
            var target=hunter.getTarget();
            return target!=null&&hunter.distanceToSqr(target)<=range*range&&NativeHunterAccess.isValidTarget(hunter,target)
                    &&PowerCombat.hasLoadedLineOfSight(hunter,target)?target:null;
        }
        Vec3 aim=aim(actor);
        return hostiles(actor,range,16).stream().filter(t->t.getEyePosition().subtract(actor.getEyePosition()).normalize().dot(aim)>.55)
                .min(Comparator.comparingDouble(t->1-t.getEyePosition().subtract(actor.getEyePosition()).normalize().dot(aim)+actor.distanceTo(t)*.001)).orElse(null);
    }
    public static boolean ally(LivingEntity actor,LivingEntity target){
        if(com.huntersandgates.tournament.TournamentService.opponents(actor,target))return false;
        if(actor==null||target==null||actor.level()!=target.level())return false;
        if(com.huntersandgates.tournament.TournamentSuppression.limited(actor))
            return actor==target||actor.getUUID().toString().equals(target.getPersistentData().getString("huntersgates_summoner"));
        if(com.huntersandgates.tournament.TournamentService.protectedEntity(target)&&actor!=target)return false;
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                &&com.huntersandgates.society.SocietyPowerAccess.allied(hunter,target))return true;
        if(target instanceof net.solocraft.entity.HunterEntity hunter&&com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                &&com.huntersandgates.society.SocietyPowerAccess.allied(hunter,actor))return true;
        if(actor==target||net.solocraft.util.MageCombatHelper.areAllied(actor,target))return true;
        if(target instanceof TamableAnimal pet&&actor.getUUID().equals(pet.getOwnerUUID()))return true;
        if(actor.getUUID().toString().equals(target.getPersistentData().getString("huntersgates_summoner")))return true;
        if(actor instanceof net.minecraft.world.entity.player.Player&&target instanceof net.minecraft.world.entity.player.Player){
            var a=actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
            var b=target.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
            return a!=null&&b!=null&&a.isPresent()&&b.isPresent()&&!a.get().party.isBlank()&&a.get().party.equals(b.get().party);
        }
        return false;
    }
    public static List<LivingEntity> allies(LivingEntity actor,double range){
        var result=new ArrayList<LivingEntity>();result.add(actor);
        result.addAll(actor.level().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(range),t->t!=actor&&t.isAlive()&&ally(actor,t)&&PowerCombat.hasLoadedLineOfSight(actor,t)).stream().limit(7).toList());
        return result;
    }
    public static boolean standable(LivingEntity actor,Vec3 destination){
        var observation = StandableObservation.enter(actor, destination);
        try {
            if(!(StandableObservation.level(observation, actor.level()) instanceof ServerLevel level)
                    ||!StandableObservation.predicate(observation, StandableObservation.FINITE_DESTINATION,
                            Double.isFinite(destination.lengthSqr())))return false;
            AABB body=StandableObservation.body(observation,
                    actor.getBoundingBox().move(destination.subtract(actor.position())));
            BlockPos feet=StandableObservation.feet(observation, BlockPos.containing(destination));
            if(!StandableObservation.predicate(observation, StandableObservation.BODY_LOADED_AND_UNOBSTRUCTED,
                            PowerCombat.isLoadedAndUnobstructed(level,actor,StandableObservation.bodyArgument(observation, body)))
                    ||!StandableObservation.predicate(observation, StandableObservation.FLOOR_CHUNK_PRESENT,
                            level.hasChunkAt(feet.below()))
                    ||StandableObservation.predicate(observation, StandableObservation.BODY_CONTAINS_LIQUID,
                            level.containsAnyLiquid(body)))return false;
            return StandableObservation.predicate(observation, StandableObservation.FLOOR_STURDY_UP,
                    level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP));
        } finally {
            StandableObservation.end(observation);
        }
    }
    public static boolean safeTeleport(LivingEntity actor,Vec3 destination){
        return safeTeleportAttributed(actor,destination,PowerEngine.currentAbility(actor),null);
    }
    public static boolean safeTeleport(LivingEntity actor,Vec3 destination,PowerEngine.StepLease lease){
        return lease!=null&&lease.valid(actor)&&safeTeleportAttributed(actor,destination,lease.abilityId(),lease);
    }
    private static boolean safeTeleportAttributed(LivingEntity actor,Vec3 destination,String source,PowerEngine.StepLease lease){
        if(!standable(actor,destination))return false;
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,destination,lease))return false;
        Vec3 start=actor.position();
        if(actor instanceof ServerPlayer player)player.connection.teleport(destination.x,destination.y,destination.z,player.getYRot(),player.getXRot());else actor.teleportTo(destination.x,destination.y,destination.z);
        actor.setDeltaMovement(Vec3.ZERO);actor.fallDistance=0;
        if(lease==null)com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,start,destination,source);
        else com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,start,destination,lease);
        com.huntersandgates.entity.PowerEffectEntity.spawn(actor,source,com.huntersandgates.entity.PowerEffectEntity.PORTAL,start,start.add(0,2,0),1,15);
        return true;
    }
    public static boolean hit(LivingEntity actor,LivingEntity target,float damage,PowerCatalog.Step spec){
        return hit(actor,target,damage,spec,PowerEngine.lease(actor,PowerCombat.abilityForStep(actor,spec),spec));
    }
    public static boolean hit(LivingEntity actor,LivingEntity target,float damage,PowerCatalog.Step spec,String source){
        return hit(actor,target,damage,spec,PowerEngine.lease(actor,source,spec));
    }
    public static boolean hit(LivingEntity actor,LivingEntity target,float damage,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        if(lease==null||!lease.permits(actor,spec)||!NativeHunterAccess.isValidTarget(actor,target))return false;
        double bonus=spec.number("execute_bonus",0)*(1-target.getHealth()/Math.max(1,target.getMaxHealth()));
        if(target.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD))bonus+=spec.number("undead_bonus",0);
        float before=target.getHealth()+target.getAbsorptionAmount();
        float nativeDamage=com.huntersandgates.families.sans.SansNativePassives.magicDamage(actor,(float)(damage*(1+bonus)),lease);
        if("sans_karmic_retribution".equals(lease.abilityId()))nativeDamage=Math.min(nativeDamage,Math.max(0,target.getHealth()-1));
        if(nativeDamage<=0)return false;
        if(!NativeHunterAccess.hurt(actor,target,(float)Math.min(1024,nativeDamage)))return false;
        if(!lease.valid(actor))return true;
        effects(actor,target,spec,lease);
        double life=spec.number("lifesteal",0);float actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
        com.huntersandgates.progression.PowerMasteryEvents.damage(actor,target,spec,lease,actual,true);
        if(actual>0)com.huntersandgates.families.sans.SansSoulRefinements.outcome(actor,target,lease);
        if(life>0)actor.heal((float)Math.min(8,actual*life));
        double force=spec.number("knockback",0);if(force>0)target.knockback(Math.min(1.5,force),actor.getX()-target.getX(),actor.getZ()-target.getZ());
        return true;
    }
    public static void effects(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec){
        effects(actor,target,spec,PowerEngine.lease(actor,PowerCombat.abilityForStep(actor,spec),spec));
    }
    public static void effects(LivingEntity actor,LivingEntity target,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        if(lease==null||!lease.permits(actor,spec)||!NativeHunterAccess.isValidTarget(actor,target))return;
        if(spec.integer("fire_ticks",0)>0&&!target.fireImmune())target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(),spec.integer("fire_ticks",0)));
        if(spec.integer("frost_ticks",0)>0)target.setTicksFrozen(Math.max(target.getTicksFrozen(),spec.integer("frost_ticks",0)));
        String name=spec.text("effect","");if(name.isBlank())return;
        var key=ResourceLocation.tryParse(name);if(key==null)return;
        BuiltInRegistries.MOB_EFFECT.getHolder(key).ifPresent(effect->PowerRuntime.applyStatus(actor,target,
                new MobEffectInstance(effect,Math.min(1200,spec.integer("duration_ticks",80)),Math.min(4,spec.integer("amplifier",0))),lease));
    }
    public static boolean cleanse(LivingEntity actor){
        var ids=actor.getActiveEffects().stream().filter(e->!e.getEffect().value().isBeneficial()).map(MobEffectInstance::getEffect).toList();
        boolean changed=!ids.isEmpty()||actor.isOnFire()||actor.getTicksFrozen()>0;
        ids.forEach(actor::removeEffect);actor.clearFire();actor.setTicksFrozen(0);
        changed|=com.huntersandgates.families.sans.SansSoulRefinements.cleanse(actor);
        return PowerOperations.cleanseRetribution(actor)||changed;
    }
}
