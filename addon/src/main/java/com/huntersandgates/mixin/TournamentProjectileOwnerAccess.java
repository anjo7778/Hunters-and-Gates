package com.huntersandgates.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read the native UUID predicate even after an unloaded owner leaves the lookup. */
@Mixin(Projectile.class)
public interface TournamentProjectileOwnerAccess {
    @Invoker("ownedBy") boolean huntersgates$ownedBy(Entity candidate);
}
