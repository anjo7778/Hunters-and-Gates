package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Consumer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.platform.neoforge.event.NeoForgeEntityEvent;

@Mixin(value = NeoForgeEntityEvent.class, remap = false)
public abstract class EpicPhysicalForgeEventMixin {
    @WrapOperation(method = "epicfight$livingDamagePre(Lnet/neoforged/neoforge/event/entity/living/LivingDamageEvent$Pre;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/event/impl/VanillaEntityEventHooks;onCalculateDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLjava/util/function/Consumer;)V"),
            require = 1, expect = 1, allow = 1)
    private static void hg$actualPreCall(LivingEntity target, DamageSource source, float amount,
            Consumer<Float> consumer, Operation<Void> original, LivingDamageEvent.Pre event) {
        NativeEpicPhysicalRuntime.preCall(event, target, source, amount, consumer,
                () -> original.call(target, source, amount, consumer));
    }
}
