package com.huntersandgates.bestiary;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Native test mob. Server controls melee damage; animation is a visual observer. */
public final class GreenSlimeEntity extends Monster {
    private static final EntityDataAccessor<Long> ATTACK_START =
        SynchedEntityData.defineId(GreenSlimeEntity.class, EntityDataSerializers.LONG);
    private final MonsterAttackCycle attack =
        new MonsterAttackCycle(MonsterPilotProfiles.ALL.get("green_slime").attack());
    private UUID activeVictim;
    private static final double REACH_SQUARED = 2.56;

    public GreenSlimeEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16)
            .add(Attributes.MOVEMENT_SPEED, .22).add(Attributes.ATTACK_DAMAGE, 3)
            .add(Attributes.FOLLOW_RANGE, 12).add(Attributes.KNOCKBACK_RESISTANCE, .15);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACK_START, -1L);
    }
    public long attackStartTick() { return entityData.get(ATTACK_START); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new BiteGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, .85));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private boolean validTarget(LivingEntity target) {
        return target != null && target.isAlive() && target.level() == level()
            && canAttack(target) && !isAlliedTo(target);
    }
    private boolean inReach(LivingEntity target) {
        return validTarget(target) && distanceToSqr(target) <= REACH_SQUARED
            && getSensing().hasLineOfSight(target);
    }
    private void cancelAttack() {
        if (!level().isClientSide) {
            attack.cancel(level().getGameTime());
            activeVictim = null;
            entityData.set(ATTACK_START, -1L);
        }
    }

    private final class BiteGoal extends Goal {
        BiteGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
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
                    GreenSlimeEntity.this.doHurtTarget(victim);
                }
            }
            if (validTarget(victim)) getLookControl().setLookAt(victim, 30, 30);
        }
    }

    // The pilot has no gate assignment, new drop table or custom progression payout.
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
}
