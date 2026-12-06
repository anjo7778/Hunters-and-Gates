package com.huntersandgates.mixin;

import com.huntersandgates.monarch.MonarchVessels;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = JobChangeQuestManager.class, remap = false)
abstract class MonarchVesselClaimMixin {
    @WrapMethod(method = "selectVessel(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V")
    private static void huntersgates$earnedMonarch(ServerPlayer player, String type, String identity, Operation<Void> original) {
        MonarchVessels.select(player, type, identity, () -> original.call(player, type, identity));
    }
}
