package com.huntersandgates.test.city.mixin;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.test.city.NativeRegionalFoodProof;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the original successful publication; changes no body or result. */
@Mixin(targets="com.huntersandgates.citylife.CityLifeService",remap=false)
public abstract class NativeRegionalReceiverObservationMixin {
    @Inject(method="createView",at=@At("RETURN"))
    private static void hg$observePublication(ServerLevel level,CityLifeState.Civilian person,BlockPos spawn,
            UUID trip,CallbackInfoReturnable<Villager> callback){
        NativeRegionalFoodProof.observeOriginalReceiverPublication(level,person,spawn,callback.getReturnValue());
    }
}
