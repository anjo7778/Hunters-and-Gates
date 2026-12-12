package com.huntersandgates.mixin;

import com.huntersandgates.endgame.PrivateSystemArchive;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the same native SLR callback after its own completion handling.
 * Independent of the optional Hunter Society integration. */
@Mixin(targets="net.solocraft.dungeon.runtime.DungeonEncounterRuntime",remap=false)
public abstract class NativeSystemArchiveMixin {
    @Inject(method="onLivingDeath",at=@At("RETURN"))
    private static void hg$observeNativeClear(LivingDeathEvent event,CallbackInfo callback){
        if(!event.isCanceled()){
            PrivateSystemArchive.afterNativeDeath(event.getEntity());
            com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.nativeDeathHandled(event.getEntity());
        }
    }
}
