package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import com.huntersandgates.monarch.NaturalMonarchChoice;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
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
        return actor instanceof ServerPlayer p && (JudgmentAwakening.registered(p)||NaturalMonarchChoice.independent(p)) ? 0 : original.call(variables);
    }
    @Inject(method="isVisible",at=@At("HEAD"),cancellable=true)
    private static void hg$hideIncompatibleQuest(Entity actor,CallbackInfoReturnable<Boolean> ci){
        if(actor instanceof ServerPlayer p&&NaturalMonarchChoice.independent(p))ci.setReturnValue(false);
    }
    @Inject(method="startDungeonRun",at=@At("HEAD"),cancellable=true)
    private static void hg$noSecondJob(ServerPlayer player,CallbackInfoReturnable<Boolean> ci){
        if(NaturalMonarchChoice.independent(player))ci.setReturnValue(false);
    }
    @Inject(method="finish",at=@At("HEAD"),cancellable=true)
    private static void hg$noSyntheticCompletion(Entity actor,CallbackInfo ci) {
        if (actor instanceof ServerPlayer p && (JudgmentAwakening.registered(p)||NaturalMonarchChoice.independent(p))) ci.cancel();
    }
}
