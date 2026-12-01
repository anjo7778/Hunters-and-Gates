package com.huntersandgates.society.mixin;

import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateRaidPartyManager", remap = false)
public abstract class CivicPartyStartMixin {
    @Inject(method = "validateStart(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;)Lcom/nexshey/huntersociety/gate/GateRaidPartyManager$StartCheck;", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$civicParty(ServerPlayer player, Entity gate, CallbackInfoReturnable<GateRaidPartyManager.StartCheck> callback) {
        if (callback.getReturnValue() == null || !callback.getReturnValue().allowed()) return;
        var permit = CivicService.authorizeParty(player, gate);
        if (!permit.allowed()) callback.setReturnValue(new GateRaidPartyManager.StartCheck(false, permit.reason()));
    }
}
