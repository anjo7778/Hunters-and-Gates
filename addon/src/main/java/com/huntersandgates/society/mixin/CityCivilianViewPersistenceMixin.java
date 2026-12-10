package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.CityLifeService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The saved city biography owns this physical view, including while it rides another saved entity.
 * Keep shouldBeSaved unchanged: the native section manager uses it to select bodies for unloading.
 * Serialization, not that native lifetime selection, is the boundary for these transient views. */
@Mixin(Entity.class)
public abstract class CityCivilianViewPersistenceMixin {
    @Inject(method="saveAsPassenger",at=@At("HEAD"),cancellable=true)
    private void hg$cityOwnsPassenger(CompoundTag tag,CallbackInfoReturnable<Boolean> result){
        if((Object)this instanceof Villager villager&&villager.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                &&!CityLifeService.persistedNativeView(villager))result.setReturnValue(false);
    }
}
