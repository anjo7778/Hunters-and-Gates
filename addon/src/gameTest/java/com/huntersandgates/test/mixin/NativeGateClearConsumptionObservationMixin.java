package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGateClearObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.solocraft.procedures.IsGateClearedProcedure", remap = false)
abstract class NativeGateClearConsumptionObservationMixin {
    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/GateCompletionTokens;remove(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", remap = false),
            require = 1, allow = 1, remap = false)
    private static String huntersgates$observeNativeConsumption(String before, String gateId, Operation<String> original,
            @Local(argsOnly = true) LevelAccessor world, @Local(argsOnly = true) Entity gate,
            @Local(argsOnly = true) Event event) {
        String after = original.call(before, gateId);
        NativeGateClearObservation.consumed(world, gate, before, after, event == null ? null : event.getClass().getName());
        return after;
    }
}
