package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeWeaponRollObservation;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only observation of the original result; never changes its random seed,
 * native accuracy, selected skill, damage, cooldown or return value. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class NativeWeaponRollObservationMixin {
    @Inject(method = "rollHit(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;D)Z",
            at = @At("RETURN"), remap = false, require = 1)
    private static void huntersgates$observeOriginalRoll(HunterEntity hunter, LivingEntity target,
            HunterSkillLibrary.Skill skill, double accuracy, CallbackInfoReturnable<Boolean> callback) {
        NativeWeaponRollObservation.observe(hunter, target,
                hunter.getPersistentData().getString(HunterPresenceManager.TAG_CLASS),
                skill.name(), accuracy, callback.getReturnValue());
    }
}
