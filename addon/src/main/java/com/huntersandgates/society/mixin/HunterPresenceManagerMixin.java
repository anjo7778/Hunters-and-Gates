package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.OwnedArmor;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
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
    @Inject(method="clearPresenceFields",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$keepSoloAnchor(SocietyHunterProfile profile,CallbackInfo callback){
        if(com.huntersandgates.society.NativeSocietyMonarchAccess.soloHeld(profile))callback.cancel();
    }
    @Inject(method="canMaterialize",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$holdWithdrawalPresence(SocietyHunterProfile profile,CallbackInfoReturnable<Boolean> callback){
        if(com.huntersandgates.monster.NativeWithdrawalService.held(profile)||com.huntersandgates.society.NativeSocietyMonarchAccess.soloHeld(profile))callback.setReturnValue(false);
    }
    @Inject(method="isAmbientEligible",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$holdWithdrawalAmbient(SocietyHunterProfile profile,CallbackInfoReturnable<Boolean> callback){
        if(com.huntersandgates.monster.NativeWithdrawalService.held(profile)||com.huntersandgates.society.NativeSocietyMonarchAccess.soloHeld(profile))callback.setReturnValue(false);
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
        if(level.dimension().equals(com.huntersandgates.monarch.MonarchSoloTrials.DIMENSION)
                &&hunter.getPersistentData().hasUUID("huntersgates_solo_trial"))return;
        NativePowerStorage.captureLegacy(hunter);
        CommerceService.captureOwnedEquipment(hunter, false);
        OwnedArmor.detach(hunter,false);
    }
    @Inject(method="discardManaged(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/HunterEntity;)V",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$keepPersonalTrialBody(ServerLevel level,HunterEntity hunter,CallbackInfo callback){
        if(level.dimension().equals(com.huntersandgates.monarch.MonarchSoloTrials.DIMENSION)
                &&hunter.getPersistentData().hasUUID("huntersgates_solo_trial"))callback.cancel();
    }
}
