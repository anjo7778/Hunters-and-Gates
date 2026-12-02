package com.huntersandgates.monster;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;

/** Unsaved, no-loot physical representative. Ordinary guards return to the aggregate roster on release. */
public final class MonsterGuardEntity extends Monster {
    private MonsterPresences.Lease lease;
    public MonsterGuardEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.ARMOR, 0).add(Attributes.FOLLOW_RANGE, 24);
    }
    public static MonsterGuardEntity create(ServerLevel level, MonsterPresences.Lease lease) {
        var guard = new MonsterGuardEntity(MonsterEntities.GUARD.get(), level);
        guard.lease = java.util.Objects.requireNonNull(lease);
        guard.setUUID(lease.id());
        var profile = MonsterPresences.profile(lease.species(), lease.role());
        guard.getAttribute(Attributes.MAX_HEALTH).setBaseValue(profile.health());
        guard.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(profile.damage());
        guard.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(profile.speed());
        guard.getAttribute(Attributes.ARMOR).setBaseValue(profile.armor());
        guard.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(24);
        guard.setHealth(guard.getMaxHealth()); guard.setPersistenceRequired();
        guard.setCustomName(Component.literal(lease.species().name() + " " + lease.role().name() + " (prototype)"));
        return guard;
    }
    public MonsterPresences.Lease lease() { return lease; }
    public boolean retreating() {
        var role = lease == null ? MonsterPresences.Role.DEFENDER : lease.role();
        double threshold = switch (role) { case SCOUT -> .45; case DEFENDER -> .20; case STRIKER -> .30; };
        return getHealth() < getMaxHealth() * threshold;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<Player>(this, Player.class, 8, 1.0, 1.2) {
            @Override public boolean canUse() { return retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return retreating() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(2, new AvoidEntityGoal<HunterEntity>(this, HunterEntity.class, 8, 1.0, 1.2) {
            @Override public boolean canUse() { return retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return retreating() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false) {
            @Override public boolean canUse() { return !retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !retreating() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, true) {
            @Override public boolean canUse() { return !retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !retreating() && super.canContinueToUse(); }
        });
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<HunterEntity>(this, HunterEntity.class, true) {
            @Override public boolean canUse() { return !retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !retreating() && super.canContinueToUse(); }
        });
    }
    @Override public void tick() {
        if (!level().isClientSide && lease == null) { discard(); return; }
        super.tick();
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
}
