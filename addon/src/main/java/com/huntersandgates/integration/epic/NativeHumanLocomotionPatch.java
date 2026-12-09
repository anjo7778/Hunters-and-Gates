package com.huntersandgates.integration.epic;

import com.huntersandgates.platform.PowerOperations;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.entries.EpicFightAttributes;
import yesman.epicfight.world.capabilities.entitypatch.Faction;
import yesman.epicfight.world.capabilities.entitypatch.GlobalMobPatch;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.capabilities.item.ArmorCapability;
import yesman.epicfight.world.damagesource.StunType;
import yesman.epicfight.world.gamerule.EpicFightGameRules;

/**
 * Real Epic Fight locomotion with the original native AI, stat initialization, actions and damage owners.
 * Epic Fight itself supplies missing default compatibility attributes for every HurtableEntityPatch,
 * including its existing GlobalMobPatch fallback; this class does not set native bases or health.
 * This intentionally does not extend HumanoidMobPatch: that class replaces attack goals,
 * changes offhand attributes and takes over mounts when equipment changes.
 */
public final class NativeHumanLocomotionPatch<T extends Mob> extends MobPatch<T> {
    private final GlobalMobPatch nativeGlobalStun;

    public NativeHumanLocomotionPatch(T entity) {
        // A dedicated non-null identity cannot match an unrelated native EF faction.
        // Own target checks below still defer to the original native team semantics.
        super(entity, NativeHumanFaction.HUNTERSGATES_NATIVE_HUMAN);
        nativeGlobalStun = new GlobalMobPatch(entity);
    }

    @Override
    public void onJoinWorld(T entity, Level level, boolean addedToWorld) {
        // EntityPatch's exact join behavior is just this flag. Calling MobPatch's
        // implementation would initialize WEIGHT and run AI replacement code.
        initialized = true;
        nativeGlobalStun.onJoinWorld(entity, level, addedToWorld);
    }

    @Override protected void initAI() { /* Native SLR/Society goals remain authoritative. */ }

    @Override
    protected void initAnimator(Animator animator) {
        super.initAnimator(animator);
        animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_IDLE);
        animator.addLivingAnimation(LivingMotions.WALK, Animations.BIPED_WALK);
        animator.addLivingAnimation(LivingMotions.RUN, Animations.BIPED_RUN);
        animator.addLivingAnimation(LivingMotions.JUMP, Animations.BIPED_JUMP);
        animator.addLivingAnimation(LivingMotions.FALL, Animations.BIPED_FALL);
        animator.addLivingAnimation(LivingMotions.SNEAK, Animations.BIPED_SNEAK);
        animator.addLivingAnimation(LivingMotions.SWIM, Animations.BIPED_SWIM);
        animator.addLivingAnimation(LivingMotions.FLOAT, Animations.BIPED_FLOAT);
        animator.addLivingAnimation(LivingMotions.MOUNT, Animations.BIPED_MOUNT);
        // No attack, dodge, death or landing ActionAnimation is installed here.
    }

    @Override
    public void preTick() {
        // Preserve Epic Fight's pre-existing optional GlobalMobPatch stun behavior,
        // without introducing LivingEntityPatch's death-time or body-motion changes.
        nativeGlobalStun.preTick();
        updateMotion(true);
        if (animator != null) animator.tick();
        entityDecorations.tick();
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        LivingMotions motion;
        if (!original.isAlive() || nativeActionOwnsPresentation()) motion = LivingMotions.IDLE;
        else if (original.isInWaterOrBubble()) {
            motion = original.isSwimming() ? LivingMotions.SWIM : LivingMotions.FLOAT;
        } else if (!hasGroundSupportForPresentation() && !original.onClimbable()) {
            motion = original.getDeltaMovement().y > .02 ? LivingMotions.JUMP : LivingMotions.FALL;
        } else if (original.walkAnimation.speed() > .01F
                || original.getDeltaMovement().horizontalDistanceSqr() > .0001) {
            motion = original.isCrouching() ? LivingMotions.SNEAK
                    : original.isSprinting() ? LivingMotions.RUN : LivingMotions.WALK;
        } else motion = LivingMotions.IDLE;
        currentLivingMotion = motion;
        currentCompositeMotion = motion;
    }

    private boolean hasGroundSupportForPresentation() {
        if (original.onGround()) return true;
        // Native NoAI service NPCs do not run LivingEntity.travel, so a body
        // spawned directly on its floor can retain onGround=false indefinitely.
        // Read its actual block support without changing AI, velocity or ground
        // flags. A moving or genuinely unsupported body keeps airborne motion.
        if (!original.isNoAi() || !(original.getDeltaMovement().lengthSqr() < 1.0e-8)
                || original.walkAnimation.speed() > .01F) return false;
        AABB body = original.getBoundingBox();
        AABB feet = new AABB(body.minX + 1.0e-4, body.minY - 1.0e-3, body.minZ + 1.0e-4,
                body.maxX - 1.0e-4, body.minY + 1.0e-5, body.maxZ - 1.0e-4);
        return original.level().getBlockCollisions(original, feet).iterator().hasNext();
    }

    /** Read-only render admission; action frames keep the original native renderer. */
    public boolean nativeActionOwnsPresentation() {
        if (!NativeNpcLocomotion.supported(original) || !original.isAlive() || original.isRemoved()
                || original.swinging || original.attackAnim > 0 || original.isUsingItem()
                || original.hurtTime > 0 || original.deathTime > 0 || original.isPassenger()
                || original.isSleeping() || original.isFallFlying() || original.onClimbable()
                || original.isInLava() || isStunned()) return true;
        Pose pose = original.getPose();
        if (pose != Pose.STANDING && pose != Pose.CROUCHING && pose != Pose.SWIMMING) return true;
        var tags = original.getPersistentData();
        long now = original.level().getGameTime();
        if (tags.getBoolean("huntersgates_controlled_no_ai")
                || tags.getLong("hs_move_attack_commit_until") > now
                || tags.getLong("hs_move_burst_until") > now) return true;
        return !original.level().isClientSide() && PowerOperations.movementControlled(original);
    }

    @Override public boolean overrideRender() { return !nativeActionOwnsPresentation(); }
    @Override public boolean shouldBlockMoving() { return false; }
    @Override public Faction getFaction() { return NativeHumanFaction.HUNTERSGATES_NATIVE_HUMAN; }

    @Override
    public boolean isTargetInvulnerable(Entity target) {
        // Preserve LivingEntityPatch's native team/vehicle checks without MobPatch's
        // faction-based alliance shortcut. Native Hunter attacks do not call this.
        if (!target.isPickable() || target.isSpectator()) return true;
        if (original.getRootVehicle() == target.getRootVehicle() && !target.canRiderInteract()) return true;
        return original.isAlliedTo(target) && original.getTeam() != null
                && !original.getTeam().isAllowFriendlyFire();
    }

    @Override public AttackResult tryHurt(DamageSource source, float amount) {
        // An unpatched native Hunter previously accepted this EF admission step;
        // the original NeoForge/SLR/Society damage and defense listeners still run.
        return AttackResult.success(amount);
    }
    @Override public float getModifiedBaseDamage(float amount) { return amount; }
    @Override public void onFall(float distance, float multiplier) { /* Native fall owner. */ }
    @Override public void onDeath(DamageSource source) { /* Native death timing/rendering. */ }
    @Override public AssetAccessor<? extends StaticAnimation> getHitAnimation(StunType type) { return null; }
    @Override public void updateArmor(ArmorCapability previous, ArmorCapability current, EquipmentSlot slot) {
        // Equipping a rendered item must not add EF armor/stat modifiers.
    }

    private boolean globalStunEnabled() {
        return EpicFightGameRules.GLOBAL_STUN.getRuleValue(original.level());
    }
    @Override public boolean applyStun(StunType type, float duration) {
        return globalStunEnabled() && nativeGlobalStun.applyStun(type, duration);
    }
    @Override public boolean isStunned() { return nativeGlobalStun != null && nativeGlobalStun.isStunned(); }
    @Override public boolean shouldCancelKnockback() {
        return globalStunEnabled() && nativeGlobalStun.shouldCancelKnockback();
    }
    @Override public void knockBackEntity(Vec3 source, float strength) {
        // EF's damage hook can request this even when applyStun returned false.
        // Before cosmetic admission, these bodies only had an EF hurt patch when
        // GLOBAL_STUN was enabled. Keep both its original impulse and cancel flag.
        if (globalStunEnabled()) nativeGlobalStun.knockBackEntity(source, strength);
    }
    @Override public float getWeight() { return nativeGlobalStun.getWeight(); }
    @Override public float getStunArmor() { return nativeGlobalStun.getStunArmor(); }
    @Override public float getStunShield() { return nativeGlobalStun.getStunShield(); }
    @Override public void setStunShield(float value) { nativeGlobalStun.setStunShield(value); }
    @Override public void damageStunShield(float damage, float impact) { nativeGlobalStun.damageStunShield(damage, impact); }
    @Override public float getMaxStunShield() { return 0; }
    @Override public void setMaxStunShield(float value) { /* No new shield resource. */ }
    @Override public int getAssassinationResistance() { return 0; }
    @Override public void setExecutionResistance(int value) { /* No new execution resistance. */ }
    @Override public float getStunReduction() { return nativeGlobalStun.getStunReduction(); }
    @Override public void setStunReductionOnHit(StunType type) { nativeGlobalStun.setStunReductionOnHit(type); }
    @Override public void setDefaultStunReduction(EquipmentSlot slot, ItemStack previous, ItemStack current) {
        // EF normally supplies STUN_ARMOR during construction, but its helper
        // copies the instance without a null guard. Do not create an attribute here.
        if (original.getAttribute(EpicFightAttributes.STUN_ARMOR) != null) {
            nativeGlobalStun.setDefaultStunReduction(slot, previous, current);
        }
    }

    // These compatibility queries do not execute attacks or depend on injected
    // combat attributes. Native attacks retain their existing damage and scheduling.
    @Override public float getAttackSpeed(InteractionHand hand) { return 1; }
    @Override public int getMaxStrikes(InteractionHand hand) { return 1; }
    @Override public float getArmorNegation(InteractionHand hand) { return 0; }
    @Override public float getImpact(InteractionHand hand) { return 0; }
}
