package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.solocraft.procedures.UnlockSkillMurderiousIntentProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** This original procedure only grants a vessel/skill and its advancements; native death remains untouched. */
@Mixin(value = UnlockSkillMurderiousIntentProcedure.class, remap = false)
public abstract class AdaptiveTrialKillSkillMixin {
    @Inject(method = "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$noPracticeKillSkill(Event event, Entity victim, Entity source, CallbackInfo callback) {
        if (source instanceof ServerPlayer player && AdaptiveTrialRewards.practicePlayer(player)
                || victim instanceof LivingEntity living && AdaptiveTrialRewards.practiceParticipantOrTarget(living)) callback.cancel();
    }
}
