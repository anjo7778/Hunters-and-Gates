package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

@Mixin(value = PlayerPatch.class, remap = false)
public abstract class EpicPhysicalPlayerPatchMixin {
    @WrapMethod(method = "attack(Lyesman/epicfight/world/damagesource/EpicFightDamageSource;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;)Lyesman/epicfight/api/utils/AttackResult;",
            require = 1, expect = 1, allow = 1)
    private AttackResult hg$nativePatchScope(EpicFightDamageSource source, Entity target,
            InteractionHand hand, Operation<AttackResult> original) {
        return NativeEpicPhysicalRuntime.patchAttack((PlayerPatch<?>) (Object) this, source, target, hand,
                () -> original.call(source, target, hand));
    }

    @WrapOperation(method = "attack(Lyesman/epicfight/world/damagesource/EpicFightDamageSource;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/InteractionHand;)Lyesman/epicfight/api/utils/AttackResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;attack(Lnet/minecraft/world/entity/Entity;)V"),
            require = 1, expect = 1, allow = 1)
    private void hg$exactNativePlayerCall(Player actor, Entity target, Operation<Void> original) {
        NativeEpicPhysicalRuntime.playerCall(actor, target, () -> original.call(actor, target));
    }
}
