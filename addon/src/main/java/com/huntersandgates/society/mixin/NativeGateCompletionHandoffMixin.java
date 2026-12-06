package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.gate.GateEntryManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.GateCompletionTokens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Let the existing raid owner settle its entered players before the native
 * gate owner consumes its completion signal and removes their source body. */
@Pseudo
@Mixin(targets = "net.solocraft.procedures.IsGateClearedProcedure", remap = false)
abstract class NativeGateCompletionHandoffMixin {
    @Inject(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void huntersgates$awaitNativePlayerSettlement(Event event, LevelAccessor world, Entity gate, CallbackInfo callback) {
        if (!(world instanceof ServerLevel level) || gate == null || gate.tickCount % 20 != 0 || !GateEntryManager.isOccupied(gate)
                || !GateCompletionTokens.contains(SololevelingModVariables.MapVariables.get(level).GatesCleared, gate.getStringUUID())) return;
        for (var player : level.getServer().getPlayerList().getPlayers()) {
            var nativeSession = player.getPersistentData();
            if (nativeSession.hasUUID("hs_active_gate") && gate.getUUID().equals(nativeSession.getUUID("hs_active_gate"))
                    && nativeSession.getBoolean("hs_active_gate_entered")) {
                callback.cancel(); return;
            }
        }
    }
}
