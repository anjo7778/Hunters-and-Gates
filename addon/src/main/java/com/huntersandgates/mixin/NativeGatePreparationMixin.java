package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativeGatePreparation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DatapackDungeonGateHandler.class, remap = false)
public abstract class NativeGatePreparationMixin {
    @WrapOperation(method = "teleportEntrants(Lnet/solocraft/entity/DatapackGateEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Ljava/util/List;Ljava/util/Map;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/SololevelingMod;queueServerWork(ILjava/lang/Runnable;)V", remap = false),
            remap = false, require = 1)
    private static void huntersgates$preserveNativePreparation(int delay, Runnable work, Operation<Void> original,
            @Local(argsOnly = true) DatapackGateEntity gate,
            @Local(argsOnly = true) ResourceLocation dungeon,
            @Local(argsOnly = true) ProceduralDungeonRank rank,
            @Local(argsOnly = true) List<ServerPlayer> entrants,
            @Local(argsOnly = true) Map<UUID, Long> tokens) {
        Runnable cleanup = NativeGatePreparation.scheduled(gate, dungeon, rank, entrants, tokens, delay);
        try {
            original.call(delay, (Runnable) () -> {
                try { work.run(); }
                finally { cleanup.run(); }
            });
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }
}
