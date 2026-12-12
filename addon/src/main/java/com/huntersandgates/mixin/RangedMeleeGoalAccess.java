package com.huntersandgates.mixin;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Read the original running native attack owner/clock; never tick or reset it. */
@Mixin(MeleeAttackGoal.class)
public interface RangedMeleeGoalAccess {
    @Accessor("mob") PathfinderMob huntersgates$meleeOwner();
    @Accessor("ticksUntilNextAttack") int huntersgates$meleeRemaining();
}
