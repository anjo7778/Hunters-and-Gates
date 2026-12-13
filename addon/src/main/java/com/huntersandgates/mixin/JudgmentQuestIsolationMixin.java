package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SLR normally interprets any positive JOB mirror as proof of quest completion.
 * The Association claim is independent of that dungeon. */
@Mixin(value=JobChangeQuestManager.class,remap=false)
abstract class JudgmentQuestIsolationMixin {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
            method={"isFinished","isUnlocked"},at=@At(value="FIELD",
            target="Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;JOB:D"))
    private static double hg$questMirror(net.solocraft.network.SololevelingModVariables.PlayerVariables variables,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Double> original,Entity actor) {
        // Keep actual unlocked_quests / finished_quests evidence intact.
        return actor instanceof ServerPlayer p && JudgmentAwakening.registered(p) ? 0 : original.call(variables);
    }
    @Inject(method="finish",at=@At("HEAD"),cancellable=true)
    private static void hg$noSyntheticCompletion(Entity actor,CallbackInfo ci) {
        if (actor instanceof ServerPlayer p && JudgmentAwakening.registered(p)) ci.cancel();
    }
}
