package com.huntersandgates.mixin;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
/** Original vanilla melee hit volume, without changing reach or attack state. */
@Mixin(Mob.class)
public interface RangedMobAttackBoundsAccess {
    @Invoker("getAttackBoundingBox") AABB huntersgates$attackBounds();
}
