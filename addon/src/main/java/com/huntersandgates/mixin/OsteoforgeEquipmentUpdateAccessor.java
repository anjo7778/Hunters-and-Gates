package com.huntersandgates.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Run vanilla equipment detection and its native equipment-change event without a second entity tick. */
@Mixin(LivingEntity.class)
public interface OsteoforgeEquipmentUpdateAccessor {
    @Invoker("detectEquipmentUpdates")
    void huntersgates$detectEquipmentUpdates();
}
