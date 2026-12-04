package com.huntersandgates.bestiary;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Shared server-owned attack and navigation behavior for the command-only native pilot monsters. */
public abstract class TimedMeleeMonster extends Monster {
    private static final EntityDataAccessor<Long> ATTACK_START =
        SynchedEntityData.defineId(TimedMeleeMonster.class, EntityDataSerializers.LONG);
    private final MonsterAttackCycle attack;
    private UUID activeVictim;
    private UUID materialKiller;
    private long materialTick=-1;
    private SpeciesMaterialLedger.Key materialKey;
    private final double reachSquared;

    protected TimedMeleeMonster(EntityType<? extends Monster> type, Level level, String pilotId, double reach) {
        super(type, level);
        if (!Double.isFinite(reach) || reach < 0.5 || reach > 4.0)
            throw new IllegalArgumentException("Pilot melee reach out of bounds");
        reachSquared = reach * reach;
        attack = new MonsterAttackCycle(MonsterPilotProfiles.ALL.get(pilotId).attack());
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACK_START, -1L);
    }
    public long attackStartTick() { return entityData.get(ATTACK_START); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new TimedAttackGoal());
        goalSelector.addGoal(5, roamingGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    protected Goal roamingGoal() { return new RandomStrollGoal(this, .85); }

    private boolean validTarget(LivingEntity target) {
        return target != null && target.isAlive() && target.level() == level()
            && canAttack(target) && !isAlliedTo(target);
    }
    private boolean inReach(LivingEntity target) {
        return validTarget(target) && distanceToSqr(target) <= reachSquared
            && getSensing().hasLineOfSight(target);
    }
    private void cancelAttack() {
        if (!level().isClientSide) {
            attack.cancel(level().getGameTime());
            activeVictim = null;
            entityData.set(ATTACK_START, -1L);
        }
    }

    private final class TimedAttackGoal extends Goal {
        TimedAttackGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return validTarget(getTarget()); }
        @Override public boolean canContinueToUse() { return validTarget(getTarget()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() {
            cancelAttack();
            getNavigation().stop();
        }
        @Override public void tick() {
            if (level().isClientSide) return;
            long now = level().getGameTime();
            LivingEntity victim = getTarget();
            if (activeVictim != null && (victim == null || !activeVictim.equals(victim.getUUID()))) {
                cancelAttack();
            }
            boolean valid = inReach(victim);
            var frame = attack.tick(now, valid);
            if (frame.target() == null) {
                activeVictim = null;
                entityData.set(ATTACK_START, -1L);
                if (valid && attack.begin(now, victim.getUUID())) {
                    activeVictim = victim.getUUID();
                    entityData.set(ATTACK_START, now);
                    getNavigation().stop();
                } else if (validTarget(victim) && !valid && tickCount % 5 == 0) {
                    getNavigation().moveTo(victim, 1.0);
                } else if (valid) {
                    getNavigation().stop();
                }
            } else {
                getNavigation().stop();
                if (frame.impact() && inReach(victim) && frame.target().equals(victim.getUUID())) {
                    TimedMeleeMonster.this.doHurtTarget(victim);
                }
            }
            if (validTarget(victim)) getLookControl().setLookAt(victim, 30, 30);
        }
    }

    // Only a same-tick native tracked death may enable the species drop pipeline.
    // No in-flight claim is serialized; no ordinary command-spawned loot.
    final void prepareMaterialClaim(UUID killer,long tick,SpeciesMaterialLedger.Key key){
        materialKiller=killer;materialTick=tick;materialKey=key;
    }
    final void clearMaterialClaim(){materialKiller=null;materialTick=-1;materialKey=null;}
    final SpeciesMaterialLedger.Key consumeMaterialClaim(UUID killer,long tick){
        var key=materialKiller!=null&&materialKiller.equals(killer)&&materialTick==tick?materialKey:null;
        clearMaterialClaim();return key;
    }
    @Override protected boolean shouldDropLoot() {
        return materialKiller!=null&&materialTick==level().getGameTime()
            &&!getPersistentData().getBoolean(NativeMonsterMaterialDrops.CLAIMED);
    }
    @Override public boolean shouldDropExperience() { return false; }
}
