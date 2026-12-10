package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager.Intent;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Unique;

/** Offer the trial's alternate hostile before the original movement owner reads its target. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatMovementManager", remap = false)
public abstract class HunterCombatMovementManagerMixin {
    @Unique private static final String huntersgates$owner = "Lcom/nexshey/huntersociety/combat/HunterCombatMovementManager;";
    @Unique private static final String huntersgates$pace = "Lcom/nexshey/huntersociety/combat/HunterCombatMovementManager$MovementPace;";
    @Inject(method="tryBasicAttack",at=@At("HEAD"),cancellable=true,require=1)
    private static void huntersgates$observePersonalDefense(HunterEntity hunter,LivingEntity target,
            SocietyHunterProfile profile,Intent intent,long now,CallbackInfo callback){
        if(com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalDefense(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalColony(hunter)
                ||com.huntersandgates.monarch.MonarchAuthorityTrials.awaitingPersonalBoundary(hunter))callback.cancel();
    }

    /** The pinned pace enum is private. Pass its actual WALK constant to both
     * original native consumers, preserving its native speed and fatigue rules. */
    @Unique
    private static boolean huntersgates$walking(HunterEntity hunter) {
        Intent intent;
        try { intent = Intent.valueOf(hunter.getPersistentData().getString("hs_move_intent")); }
        catch (IllegalArgumentException unknown) { return false; }
        return NativeSocietyPowerBridge.prefersAuthorityWalk(hunter, intent);
    }

    @Unique
    private static Object huntersgates$paidPace(HunterEntity hunter, Object pace) {
        if (!huntersgates$walking(hunter) || !(pace instanceof Enum<?> value)) return pace;
        for (Object candidate : value.getDeclaringClass().getEnumConstants())
            if (((Enum<?>) candidate).name().equals("WALK")) return candidate;
        return pace;
    }

    @WrapOperation(method = "applyMovement", at = @At(value = "INVOKE", target = huntersgates$owner
            + "movementSpeedModifier(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lnet/solocraft/entity/HunterEntity;"
            + huntersgates$pace + ")D"), require = 1)
    private static double huntersgates$walkSpeed(SocietyHunterProfile profile, HunterEntity hunter,
            @Coerce Object pace, Operation<Double> original) {
        return original.call(profile, hunter, huntersgates$paidPace(hunter, pace));
    }

    @WrapOperation(method = "applyMovement", at = @At(value = "INVOKE", target = huntersgates$owner
            + "applyMovementFatigue(Lnet/solocraft/entity/HunterEntity;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;" + huntersgates$pace + "J)V"), require = 1)
    private static void huntersgates$walkFatigue(HunterEntity hunter, SocietyHunterProfile profile,
            HunterSocietySavedData data, @Coerce Object pace, long now, Operation<Void> original) {
        original.call(hunter, profile, data, huntersgates$paidPace(hunter, pace), now);
    }

    @WrapOperation(method = "applyMovement", at = @At(value = "INVOKE", target = huntersgates$owner
            + "applySprintFlag(Lnet/solocraft/entity/HunterEntity;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"
            + "Lcom/nexshey/huntersociety/combat/HunterCombatMovementManager$Intent;)V"), require = 2)
    private static void huntersgates$walkFlag(HunterEntity hunter, SocietyHunterProfile profile, Intent intent,
            Operation<Void> original) {
        original.call(hunter, profile, intent);
        // Native passes CHASE here for every sprint pace, including a dodge.
        // Use its original stored intent so defensive sprinting stays intact.
        if (huntersgates$walking(hunter)) hunter.setSprinting(false);
    }

    @Inject(method = "maybeStartBurst", at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$deferOptionalBurst(ServerLevel level, HunterEntity hunter, LivingEntity target,
            SocietyHunterProfile profile, HunterSocietySavedData data, Intent intent, Vec3 destination,
            long now, CompoundTag tag, CallbackInfoReturnable<Boolean> callback) {
        if (NativeSocietyPowerBridge.prefersAuthorityWalk(hunter, intent)) callback.setReturnValue(false);
    }

    @Inject(method = "tick(Lnet/solocraft/entity/HunterEntity;)V", at = @At("HEAD"), require = 1)
    private static void huntersgates$offerVoidTrialPursuit(HunterEntity hunter, CallbackInfo callback) {
        NativeSocietyPowerBridge.offerVoidTrialPursuit(hunter);
    }
}
