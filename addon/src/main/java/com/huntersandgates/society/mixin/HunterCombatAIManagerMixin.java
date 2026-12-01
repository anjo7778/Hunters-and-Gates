package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retains native threat/resource/canonical gates and offers custom skills in its action window. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class HunterCombatAIManagerMixin {
    @Inject(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/nexshey/huntersociety/combat/HunterSkillLibrary;skillsFor("
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)Ljava/util/List;"),
            cancellable = true)
    private static void huntersgates$offerNativeFamilyAbility(HunterEntity hunter, CallbackInfo callback) {
        if (NativeSocietyPowerBridge.tickCombat(hunter)) callback.cancel();
    }
}
