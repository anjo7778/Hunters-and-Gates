package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.StatInvestmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace only the native allocation transaction under explicit opt-in.
 * No new points, no second stat store, no alternate award command. The caller's
 * existing UI/action admission remains mandatory; SLS preview needs qualification. */
@Mixin(value = StatInvestmentHelper.class, remap = false)
public abstract class NativeWideStatInvestmentMixin {
    @Inject(method = "invest(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/util/StatInvestmentHelper$Stat;I)V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void hg$wideStatInvestment(Entity actor, StatInvestmentHelper.Stat stat, int requested, CallbackInfo ci) {
        if (!NativeStatProjectionConfig.enabled()) return;
        ci.cancel();
        if (!(actor instanceof ServerPlayer player) || stat == null || !player.isAlive() || player.isSpectator()
                || player.getServer() == null || !player.getServer().isSameThread()) return;
        player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(state -> {
            double raw = switch (stat) {
                case STRENGTH -> state.Strength;
                case AGILITY -> state.Speed;
                case PERCEPTION -> state.perception;
                case VITALITY -> state.Vitality;
                case INTELLIGENCE -> state.Intelligence;
            };
            var plan = UncappedStatChannels.invest(raw, state.SkillPoints, requested);
            if (!plan.ready()) return;
            switch (stat) {
                case STRENGTH -> state.Strength = plan.newRawStat();
                case AGILITY -> state.Speed = plan.newRawStat();
                case PERCEPTION -> state.perception = plan.newRawStat();
                case VITALITY -> state.Vitality = plan.newRawStat();
                case INTELLIGENCE -> state.Intelligence = plan.newRawStat();
            }
            state.SkillPoints = plan.remainingPoints();
            state.syncPlayerVariables(player);
        });
    }
}
