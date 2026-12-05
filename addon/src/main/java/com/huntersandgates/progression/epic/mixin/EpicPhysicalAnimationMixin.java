package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

@Mixin(value = AttackAnimation.class, remap = false)
public abstract class EpicPhysicalAnimationMixin {
    @WrapOperation(method = "attackTick(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lyesman/epicfight/api/asset/AssetAccessor;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/animation/types/AttackAnimation;hurtCollidingEntities(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;FFLyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)V"),
            require = 1, expect = 1, allow = 1)
    private void hg$actualCollisionCall(AttackAnimation animation, LivingEntityPatch<?> patch, float previous,
            float current, EntityState before, EntityState after, AttackAnimation.Phase phase, Operation<Void> original) {
        NativeEpicPhysicalRuntime.collisionCall(animation, patch, previous, current, before, after, phase,
                () -> original.call(animation, patch, previous, current, before, after, phase));
    }

    @WrapMethod(method = "hurtCollidingEntities(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;FFLyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)V",
            require = 1, expect = 1, allow = 1)
    private void hg$collisionScope(LivingEntityPatch<?> patch, float previous, float current,
            EntityState before, EntityState after, AttackAnimation.Phase phase, Operation<Void> original) {
        NativeEpicPhysicalRuntime.collisions((AttackAnimation) (Object) this, patch, previous, current, before, after, phase,
                () -> original.call(patch, previous, current, before, after, phase));
    }

    @WrapOperation(method = "hurtCollidingEntities(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;FFLyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/animation/types/AttackAnimation;getEpicFightDamageSource(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/world/entity/Entity;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)Lyesman/epicfight/world/damagesource/EpicFightDamageSource;"),
            require = 1, expect = 1, allow = 1)
    private EpicFightDamageSource hg$freshNativeSource(AttackAnimation animation, LivingEntityPatch<?> patch,
            Entity target, AttackAnimation.Phase phase, Operation<EpicFightDamageSource> original) {
        return NativeEpicPhysicalRuntime.sourceCreated(animation, patch, target, phase,
                () -> original.call(animation, patch, target, phase));
    }

    @WrapOperation(method = "hurtCollidingEntities(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;FFLyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/EntityState;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;attack(Lyesman/epicfight/world/damagesource/EpicFightDamageSource;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;)Lyesman/epicfight/api/utils/AttackResult;"),
            require = 1, expect = 1, allow = 1)
    private AttackResult hg$originalPatchAdmission(LivingEntityPatch<?> patch, EpicFightDamageSource source,
            Entity target, InteractionHand hand, Operation<AttackResult> original) {
        return NativeEpicPhysicalRuntime.patchCall(patch, source, target, hand,
                () -> original.call(patch, source, target, hand));
    }
}
