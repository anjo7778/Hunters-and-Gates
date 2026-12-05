package com.huntersandgates.society.mixin;

import com.huntersandgates.immersion.MedicalSupportEvidence;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Player owns a separate native damage implementation; retain its own armor, food and statistics. */
@Mixin(Player.class)
public abstract class MedicalSupportPlayerDamageMixin {
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void huntersgates$actualPatientWound(Player patient, float health, Operation<Void> original, DamageSource source, float amount) {
        float before = patient.getHealth();
        original.call(patient, health);
        MedicalSupportEvidence.nativeDamage(patient, source, before, patient.getHealth());
    }
}
