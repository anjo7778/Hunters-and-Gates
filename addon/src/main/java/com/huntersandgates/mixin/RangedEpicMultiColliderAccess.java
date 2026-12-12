package com.huntersandgates.mixin;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import yesman.epicfight.api.collider.*;
/** Observe original configured samples without touching live transformed shapes. */
@Pseudo @Mixin(targets="yesman.epicfight.api.collider.MultiCollider",remap=false)
public interface RangedEpicMultiColliderAccess {
    @Accessor("colliders") List<? extends Collider> huntersgates$originalColliders();
}
