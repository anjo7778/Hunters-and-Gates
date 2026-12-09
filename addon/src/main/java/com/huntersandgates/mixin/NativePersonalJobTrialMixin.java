package com.huntersandgates.mixin;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The original job-change owner earns its own advancement; party membership is not admission. */
@Mixin(value=JobChangeQuestManager.class,remap=false)
abstract class NativePersonalJobTrialMixin {
    @Inject(method="questParticipants",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$personalParticipants(ServerPlayer owner,boolean advancement,
            CallbackInfoReturnable<List<ServerPlayer>> result){
        result.setReturnValue(owner==null?List.of():List.of(owner));
    }
    @Inject(method="matchesActiveAttempt",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$originalOwner(ServerPlayer candidate,Entity opponent,CallbackInfoReturnable<Boolean> result){
        if(candidate!=null&&opponent!=null&&!candidate.getUUID().equals(JobChangeQuestManager.attemptOwner(opponent)))
            result.setReturnValue(false);
    }
}
