package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityDevelopment;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One original paid construction duty owns locomotion while it remains valid.
 * Native sink cleanup and all ordinary navigation/physics remain in place. */
@Mixin(MoveToTargetSink.class)
public abstract class CityDevelopmentMovementMixin {
    @Inject(method="checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;)Z",
            at=@At("HEAD"),cancellable=true)
    private void hg$localConstructionStart(ServerLevel level,Mob body,CallbackInfoReturnable<Boolean> callback){
        if(ModList.get().isLoaded("hunter_society")&&CityDevelopment.ownsNativeMovement(level,body))callback.setReturnValue(false);
    }

    @Inject(method="canStillUse(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;J)Z",
            at=@At("HEAD"),cancellable=true)
    private void hg$localConstructionRunning(ServerLevel level,Mob body,long tick,CallbackInfoReturnable<Boolean> callback){
        if(ModList.get().isLoaded("hunter_society")&&CityDevelopment.ownsNativeMovement(level,body))callback.setReturnValue(false);
    }

    @Redirect(method="stop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;J)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
    private void hg$retireOnlyUnownedNavigation(PathNavigation navigation,ServerLevel level,Mob body,long tick){
        if(!ModList.get().isLoaded("hunter_society")||!CityDevelopment.preservesNativePath(level,body,navigation))navigation.stop();
    }
}
