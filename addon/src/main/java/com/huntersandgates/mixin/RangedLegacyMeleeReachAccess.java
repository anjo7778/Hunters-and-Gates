package com.huntersandgates.mixin;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.ai.LegacyMeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
/** The pinned original SLR squared reach. Only audited goal types are observed. */
@Mixin(value=LegacyMeleeAttackGoal.class,remap=false)
public interface RangedLegacyMeleeReachAccess {
    @Invoker("getAttackReachSqr") double huntersgates$legacyReachSquared(LivingEntity target);
}
