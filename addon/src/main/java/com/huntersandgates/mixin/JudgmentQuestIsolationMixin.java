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
    @Inject(method="finish",at=@At("HEAD"),cancellable=true)
    private static void hg$noSyntheticCompletion(Entity actor,CallbackInfo ci) {
        if (actor instanceof ServerPlayer p && JudgmentAwakening.awakened(p)) ci.cancel();
    }
}
