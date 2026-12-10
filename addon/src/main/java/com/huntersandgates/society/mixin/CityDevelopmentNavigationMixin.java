package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityDevelopment;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve the paid work owner's existing support gate before native motion.
 * The ordinary navigation tick, Brain, gravity and collision owners still run. */
@Mixin(PathNavigation.class)
public abstract class CityDevelopmentNavigationMixin {
    @Shadow @Final protected Mob mob;
    @Shadow public abstract Path getPath();
    @Shadow public abstract void stop();

    @Inject(method="tick",at=@At("HEAD"),require=1)
    private void huntersgates$validatePaidWorkPath(CallbackInfo callback){
        if(mob instanceof Villager body&&!CityDevelopment.permitsNativeNavigation(body,getPath()))stop();
    }
}
