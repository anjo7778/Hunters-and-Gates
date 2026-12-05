package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.NativeRestBridge;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** An active tick-backed solar owner cannot use vanilla's instantaneous night jump. */
@Mixin(ServerLevel.class)
public abstract class LivingTimeSleepMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/SleepStatus;areEnoughDeepSleeping(ILjava/util/List;)Z"))
    private boolean huntersgates$nativeSleepTicks(SleepStatus original, int percentage, List<ServerPlayer> players) {
        return original.areEnoughDeepSleeping(percentage, players)
                && !NativeRestBridge.ownsSleepProgression((ServerLevel) (Object) this);
    }
}
