package com.huntersandgates.mixin;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Read the four original antipodal corner pairs of a private collider copy.
 * Returned native arrays are never changed or exposed by the forecast. */
@Pseudo @Mixin(targets="yesman.epicfight.api.collider.OBBCollider",remap=false)
public interface RangedEpicObbVerticesAccess {
    @Accessor("rotatedVertices") Vec3[] huntersgates$copiedVertices();
}
