package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.life.HunterMortality;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.OwnedArmor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native startup may discard loaded presences before the deferred growth-enrollment pass. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.presence.HunterPresenceManager", remap = false)
public abstract class HunterPresenceManagerMixin {
    /** Ambient candidates defer unavailable terrain; explicit native materialization does not use these probes. */
    @WrapOperation(method = "findDryHunterSpawn(Lnet/minecraft/server/level/ServerLevel;IILjava/util/Random;I)Lnet/minecraft/core/BlockPos;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private static int huntersgates$readAvailableAmbientHeight(ServerLevel level, Heightmap.Types type,
                                                               int x, int z, Operation<Integer> original) {
        // hasChunk also accepts pending FULL holders. Only an immediately available
        // chunk may reach the native height read, which otherwise joins its future.
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return level.getMinBuildHeight();
        return original.call(level, type, x, z);
    }

    @Inject(method = "isDryHunterSpawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$deferUnavailableAmbientColumn(ServerLevel level, BlockPos position,
                                                                  CallbackInfoReturnable<Boolean> callback) {
        // Keep the native null handling and every loaded fluid/support/collision
        // predicate. All direct terrain reads share this X/Z column.
        if (level != null && position != null
                && level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4) == null)
            callback.setReturnValue(false);
    }

    @Inject(method="spawnAtAnchor",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$preventDeadPresence(ServerLevel level, SocietyHunterProfile profile, long now,
                                                         CallbackInfoReturnable<HunterEntity> callback) {
        if (profile == null || profile.hunterId == null) return;
        var owner = HunterSocietySavedData.get(level.getServer().overworld());
        var current = owner.getHunterProfile(profile.hunterId);
        if (profile.status == HunterLifeStatus.DEAD || current != null && current.status == HunterLifeStatus.DEAD
                || HunterMortality.recorded(owner, profile.hunterId)) callback.setReturnValue(null);
    }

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
}
