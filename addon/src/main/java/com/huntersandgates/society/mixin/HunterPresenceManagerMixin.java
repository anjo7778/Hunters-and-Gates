package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.raid.NativeRaidPresence;
import com.huntersandgates.society.commerce.CommerceService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native startup may discard loaded presences before the deferred growth-enrollment pass. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.presence.HunterPresenceManager", remap = false)
public abstract class HunterPresenceManagerMixin {
    @Inject(method = "savePhysicalState(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"
            + "Lnet/solocraft/entity/HunterEntity;J)V", at = @At("HEAD"))
    private static void huntersgates$captureBeforeNativeSave(SocietyHunterProfile profile,
                                                            HunterEntity hunter, long now,
                                                            CallbackInfo callback) {
        NativeRaidPresence.observe(hunter,profile);
        NativePowerStorage.captureLegacy(hunter);
        CommerceService.captureOwnedEquipment(hunter, false);
    }

    @Inject(method = "discardManaged(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/entity/HunterEntity;)V", at = @At("HEAD"))
    private static void huntersgates$captureBeforeNativeDiscard(ServerLevel level,
                                                               HunterEntity hunter,
                                                               CallbackInfo callback) {
        NativeRaidPresence.observe(hunter);
        NativePowerStorage.captureLegacy(hunter);
        CommerceService.captureOwnedEquipment(hunter, false);
    }
}
