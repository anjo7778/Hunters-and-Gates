package com.huntersandgates.monster;

import com.huntersandgates.power.PowerCombat;
import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.solocraft.entity.HunterEntity;

/** Loaded observations and accepted native outcomes for the existing ecological body. */
final class EliteObjectiveRuntime {
    private EliteObjectiveRuntime(){}
    private static boolean visible(MonsterGuardEntity guard,LivingEntity target){
        return target!=null&&target!=guard&&target.level()==guard.level()&&target.isAlive()&&!target.isRemoved()
                &&!target.isInvisible()&&!(target instanceof Player p&&(p.isCreative()||p.isSpectator()))
                &&guard.canAttack(target)&&guard.distanceToSqr(target)<=24*24
                &&MonsterSocietyState.Region.atBlock(target.getBlockX(),target.getBlockZ()).equals(guard.lease().home())
                &&MonsterTerrain.loadedArea(target.level(),target.blockPosition(),1)
                &&PowerCombat.hasLoadedLineOfSight(guard,target);
    }
    private static boolean enemy(MonsterSocietyState state,MonsterGuardEntity guard,LivingEntity target){
        if(!visible(guard,target))return false;
        if(target instanceof MonsterGuardEntity other)return MonsterGuardRuntime.hostile(guard,other);
        if(MonsterGuardRuntime.threatensHome(guard,target))return true;
        var trait=state.elite(guard.lease().home()).orElseThrow().trait();
        boolean hunts=switch(trait){case WAR_CAPTAIN,ABYSSAL_VANGUARD,APEX_PREDATOR,DEATH_WARDEN -> true;default -> false;};
        // These are already native guard enemies. A personal target changes
        // commitment, never human rank, hostility rules, statistics or rewards.
        return hunts&&(target instanceof HunterEntity||target instanceof Player);
    }
    static void observe(MonsterGuardEntity guard){
        var saved=MonsterGuardRuntime.exceptionalOwner(guard);if(saved==null)return;
        var state=saved.state();var level=(ServerLevel)guard.level();
        var previous=state.objectives().current(guard.individualId()).filter(p->!p.terminal()).orElse(null);
        LivingEntity target=null;
        if(previous!=null&&previous.goal()==EliteObjectives.Goal.PURSUE_INTRUDER){
            var entity=level.getEntity(previous.target());
            if(entity instanceof LivingEntity living&&enemy(state,guard,living))target=living;
        }else if(previous==null){
            target=level.getEntitiesOfClass(LivingEntity.class,guard.getBoundingBox().inflate(24),
                    living->enemy(state,guard,living)).stream()
                .sorted(Comparator.comparingDouble((LivingEntity living)->guard.distanceToSqr(living))
                    .thenComparing(LivingEntity::getUUID)).findFirst().orElse(null);
        }
        var observation=target==null?null:new EliteObjectives.Observation(target.getUUID(),
                new EliteObjectives.Point(target.getBlockX(),target.getBlockY(),target.getBlockZ()),guard.distanceToSqr(target));
        if(state.objectives().observe(state,guard.lease(),guard.individualId(),observation,level.getGameTime()))saved.setDirty();
    }
    static LivingEntity target(MonsterGuardEntity guard){
        var saved=MonsterGuardRuntime.exceptionalOwner(guard);if(saved==null)return null;
        var p=saved.state().objectives().current(guard.individualId()).orElse(null);
        if(p==null||p.goal()!=EliteObjectives.Goal.PURSUE_INTRUDER||p.status()!=EliteObjectives.Status.ACTIVE)return null;
        var entity=((ServerLevel)guard.level()).getEntity(p.target());
        return entity instanceof LivingEntity living&&enemy(saved.state(),guard,living)?living:null;
    }
    static void hit(MonsterGuardEntity guard,LivingEntity victim,double before){
        var saved=MonsterGuardRuntime.exceptionalOwner(guard);if(saved==null||victim==null||victim.level()!=guard.level()
                ||!Double.isFinite(before)||victim.getHealth()+victim.getAbsorptionAmount()>=before)return;
        if(saved.state().objectives().acceptedHit(saved.state(),guard.lease(),guard.individualId(),victim.getUUID(),guard.level().getGameTime()))saved.setDirty();
    }
    /** LivingEntity calls this only after the cancellable death event returns and sets its native dead flag. */
    static void killed(MonsterGuardEntity guard,ServerLevel level,LivingEntity victim){
        var saved=MonsterGuardRuntime.exceptionalOwner(guard);
        // The callback receiver is the actual current DamageSource entity.
        // getLastDamageSource is updated only after die() returns in the pinned
        // native implementation, so it cannot authenticate a first lethal hit.
        if(saved==null||level!=guard.level()||victim.level()!=level||!victim.isDeadOrDying())return;
        MonsterEvolutionRuntime.observe(guard);
        if(saved.state().objectives().confirmedKill(saved.state(),guard.lease(),guard.individualId(),victim.getUUID(),level.getGameTime())) {
            MonsterEvolutionRuntime.completed(guard,victim);
            saved.setDirty();
        }
    }
}
