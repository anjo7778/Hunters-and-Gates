package com.huntersandgates.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRule;
import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import com.huntersandgates.dungeon.suppression.SuppressionGateSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.util.MagicReadingHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Disclosure and prospective admission only; original payment, queued entry and return remain native. */
@Mixin(value = DatapackDungeonGateHandler.class, remap = false)
public abstract class SuppressionGateMixin {
    @Inject(method = "interact(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/entity/DatapackGateEntity;)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$inspectAshglass(ServerPlayer player, DatapackGateEntity gate, CallbackInfo callback) {
        if (player != null && SuppressionGateRuntime.isAshglass(gate) && MagicReadingHelper.isHoldingMagicReader(player)) {
            player.sendSystemMessage(Component.literal(SuppressionGateRule.DESCRIPTION + " "
                    + SuppressionGateSettings.status(player.getServer()).message()));
            callback.cancel();
        }
    }

    @Inject(method = "enter(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/entity/DatapackGateEntity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/guild/GuildGateHelper;prepareGateEntry(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Z", remap = false),
            cancellable = true)
    private static void hg$beforeOriginalEntry(ServerPlayer player, DatapackGateEntity gate, CallbackInfo callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, gate);
        if (!blocker.isEmpty()) {
            player.sendSystemMessage(Component.literal(blocker)); callback.cancel();
        }
    }

    @Inject(method = "enterInstance(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/DatapackGateEntity;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("RETURN"))
    private static void hg$afterOriginalArrival(ServerLevel level, DatapackGateEntity gate,
            DungeonInstanceSavedData.Instance instance, BlockPos start, ServerPlayer player, CallbackInfo callback) {
        if (SuppressionGateRuntime.isAshglass(instance.dungeonId())) SuppressionGateRuntime.arrived(player, instance);
    }
}
