package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativePresenceChunks;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.OwnedArmor;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Native startup may discard loaded presences before the deferred growth-enrollment pass. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.presence.HunterPresenceManager", remap = false)
public abstract class HunterPresenceManagerMixin {
    @Inject(method="canMaterialize",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$holdWithdrawalPresence(SocietyHunterProfile profile,CallbackInfoReturnable<Boolean> callback){
        if(com.huntersandgates.monster.NativeWithdrawalService.held(profile))callback.setReturnValue(false);
    }
    @Inject(method="isAmbientEligible",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$holdWithdrawalAmbient(SocietyHunterProfile profile,CallbackInfoReturnable<Boolean> callback){
        if(com.huntersandgates.monster.NativeWithdrawalService.held(profile))callback.setReturnValue(false);
    }
    @Inject(method = "savePhysicalState(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"
            + "Lnet/solocraft/entity/HunterEntity;J)V", at = @At("HEAD"))
    private static void huntersgates$captureBeforeNativeSave(SocietyHunterProfile profile,
                                                            HunterEntity hunter, long now,
                                                            CallbackInfo callback) {
        NativePowerStorage.captureLegacy(hunter);
        CommerceService.captureOwnedEquipment(hunter, false);
        OwnedArmor.captureAll(hunter);
    }

    @Inject(method = "discardManaged(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/entity/HunterEntity;)V", at = @At("HEAD"))
    private static void huntersgates$captureBeforeNativeDiscard(ServerLevel level,
                                                               HunterEntity hunter,
                                                               CallbackInfo callback) {
        NativePowerStorage.captureLegacy(hunter);
        CommerceService.captureOwnedEquipment(hunter, false);
        OwnedArmor.detach(hunter,false);
    }

    // Keep the original candidate math and consumed RNG prefix. If this actual
    // candidate is unavailable, defer this finder invocation through its native
    // null fallback; do not fabricate a height or scan/request other terrain.
    @Inject(method = "findDryHunterSpawn(Lnet/minecraft/server/level/ServerLevel;II"
            + "Ljava/util/Random;I)Lnet/minecraft/core/BlockPos;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;"
                    + "getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I",
                    remap = false),
            cancellable = true, require = 1, allow = 1, remap = false)
    private static void huntersgates$deferUnavailableCandidate(ServerLevel level,
            int preferredX, int preferredZ, Random random, int searchRadius,
            CallbackInfoReturnable<BlockPos> callback,
            @Local(index = 7) int x, @Local(index = 8) int z) {
        if (!NativePresenceChunks.available(level, x, z)) callback.setReturnValue(null);
    }

    @Inject(method = "isDryHunterSpawn(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"),
            cancellable = true, require = 1, allow = 1, remap = false)
    private static void huntersgates$deferUnavailableDryCheck(ServerLevel level,
            BlockPos feet, CallbackInfoReturnable<Boolean> callback) {
        // Preserve the original null guard and every available-world dry/shape check.
        if (level != null && feet != null
                && !NativePresenceChunks.available(level, feet.getX(), feet.getZ())) {
            callback.setReturnValue(false);
        }
    }
}
