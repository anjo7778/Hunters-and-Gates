package com.huntersandgates.mixin;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import yesman.epicfight.api.collider.Collider;
/** Read geometry on a privately copied collider; never select or hurt entities. */
@Pseudo @Mixin(targets="yesman.epicfight.api.collider.Collider",remap=false)
public interface RangedEpicColliderBoundsAccess {
    @Invoker("getHitboxAABB") AABB huntersgates$copiedBounds();
}
