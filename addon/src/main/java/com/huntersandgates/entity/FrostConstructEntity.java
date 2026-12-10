package com.huntersandgates.entity;

import com.huntersandgates.monarch.MonarchFrostRules;
import com.huntersandgates.monarch.MonarchFrostState;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.extensions.BoundedFamilyConstruct;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Native-health ice body. Its paid source alone commands movement, damage and protection. */
public final class FrostConstructEntity extends PathfinderMob implements BoundedFamilyConstruct {
    private static final EntityDataAccessor<Boolean> PILLAR = SynchedEntityData.defineId(FrostConstructEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> SOURCE = SynchedEntityData.defineId(FrostConstructEntity.class, EntityDataSerializers.STRING);
    private MonarchFrostState source;

    public FrostConstructEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoAi(true); setPersistenceRequired(); setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MonarchFrostRules.GUARDIAN_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, .18).add(Attributes.ATTACK_DAMAGE, MonarchFrostRules.GUARDIAN_DAMAGE)
                .add(Attributes.ARMOR, 0).add(Attributes.KNOCKBACK_RESISTANCE, .5);
    }

    /** Called only after the exact source has reserved this body inside its paid callback. */
    public boolean bind(MonarchFrostState owner, boolean pillar) {
        if (source != null || owner == null || !(level() instanceof ServerLevel)
                || isAddedToLevel() || isRemoved() || !owner.reserved(this)) return false;
        source = owner;
        entityData.set(PILLAR, pillar); entityData.set(SOURCE, owner.abilityId());
        refreshDimensions();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(pillar ? MonarchFrostRules.PILLAR_HEALTH : MonarchFrostRules.GUARDIAN_HEALTH);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(pillar ? 1 : .5);
        setHealth(getMaxHealth());
        return true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(PILLAR, false); builder.define(SOURCE, "");
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key); if (key.equals(PILLAR)) refreshDimensions();
    }
    public boolean pillar() { return entityData.get(PILLAR); }
    public String sourceAbility() { return entityData.get(SOURCE); }
    public boolean ownedBy(LivingEntity actor) { return source != null && source.ownedBy(actor) && source.reserved(this); }
    public boolean ownedBy(LivingEntity actor, PowerEngine.StepLease lease) {
        return source != null && source.ownedBy(actor, lease) && source.reserved(this);
    }
    public boolean paidLive() { return source != null && source.liveBody(this); }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        return pillar() ? EntityDimensions.scalable(.95f, 2.5f) : EntityDimensions.scalable(1.25f, 2.35f);
    }
    @Override public boolean isPushable() { return !pillar() && super.isPushable(); }
    @Override public boolean canBeCollidedWith() { return isAlive() && !isRemoved(); }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) return;
        if (!paidLive()) { discard(); return; }
        if (pillar()) setDeltaMovement(new Vec3(0, getDeltaMovement().y, 0));
    }
    @Override public boolean hurt(DamageSource damage, float amount) {
        if (!level().isClientSide && !paidLive()) return false;
        // Native fire still owns i-frames, attribution and death; heat is a real weakness.
        return super.hurt(damage, damage.is(DamageTypeTags.IS_FIRE) ? amount * 2 : amount);
    }
    @Override public void remove(RemovalReason reason) {
        var previous = source; source = null;
        try { super.remove(reason); } finally { if (previous != null) previous.removed(this); }
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    @Override public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data); source = null;
    }
}
