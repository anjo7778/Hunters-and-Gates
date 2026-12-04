package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.TimberService;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The original idle stroll yields its next start to current legitimate timber
 * work. Its existing continuation and native selector priorities remain intact. */
@Mixin(RandomStrollGoal.class)
public abstract class TimberIdleStrollMixin {
    @Shadow @Final protected PathfinderMob mob;

    @Inject(method="canUse()Z",at=@At("HEAD"),cancellable=true)
    private void huntersgates$keepOriginalTimberWork(CallbackInfoReturnable<Boolean> callback){
        if(!(mob instanceof HunterEntity hunter)||((Object)this).getClass()!=RandomStrollGoal.class
                ||hunter.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.getPriority()==7
                    &&goal.getGoal()==(Object)this&&!goal.isRunning()))return;
        if(TimberService.retainAxeDuringWork(hunter))callback.setReturnValue(false);
    }
}
