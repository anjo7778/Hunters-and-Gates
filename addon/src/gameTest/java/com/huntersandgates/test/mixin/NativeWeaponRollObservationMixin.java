package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeSocietyExpandedWeaponGameTests;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only observation of the original result; never changes its random seed,
 * native accuracy, selected skill, damage, cooldown or return value. */
@Mixin(value = HunterCombatAIManager.class, remap = false)
public abstract class NativeWeaponRollObservationMixin {
    @Inject(method = "rollHit(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;D)Z",
            at = @At("RETURN"), remap = false, require = 1)
    private static void huntersgates$observeOriginalRoll(HunterEntity hunter, LivingEntity target,
            HunterSkillLibrary.Skill skill, double accuracy, CallbackInfoReturnable<Boolean> callback) {
        NativeSocietyExpandedWeaponGameTests.observeNativeRoll(hunter, target, skill, accuracy, callback.getReturnValue());
    }
}
