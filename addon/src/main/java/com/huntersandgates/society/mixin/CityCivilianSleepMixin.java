package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityResidenceActivity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Household admission before vanilla sleep can change pose, bed flags or position. */
@Mixin(Villager.class)
public abstract class CityCivilianSleepMixin {
    @Inject(method="startSleeping",at=@At("HEAD"),cancellable=true)
    private void hg$assignedHouseholdBed(BlockPos bed,CallbackInfo callback){
        var body=(Villager)(Object)this;
        if(body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)&&!CityResidenceActivity.maySleep(body,bed))
            callback.cancel();
    }

    /** Native death releases POIs before the entity leaves its level. Remove
     * the released HOME key so later view cleanup cannot release a new owner. */
    @Inject(method="releasePoi",at=@At("RETURN"))
    private void hg$forgetReleasedHome(MemoryModuleType<GlobalPos> memory,CallbackInfo callback){
        var body=(Villager)(Object)this;
        if(memory==MemoryModuleType.HOME&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))
            body.getBrain().eraseMemory(MemoryModuleType.HOME);
    }
}
