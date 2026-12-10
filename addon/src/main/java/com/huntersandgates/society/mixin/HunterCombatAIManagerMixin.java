package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native utility chooses support priorities before a custom power may use an offensive slot. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class HunterCombatAIManagerMixin {
    @Inject(method="tickEntity(Lnet/solocraft/entity/HunterEntity;)V",at=@At("HEAD"))
    private static void huntersgates$observeVisibleMonster(HunterEntity hunter,CallbackInfo callback){
        com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeTarget(hunter);
    }

    @WrapOperation(method="chooseAction",at=@At(value="INVOKE",target=
            "Lcom/nexshey/huntersociety/combat/HunterCombatAIManager;strategyModifier("
            +"Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;DDI"
            +"Lcom/nexshey/huntersociety/combat/HunterCombatAIManager$TeamState;)D"),require=1)
    private static double huntersgates$learnedPreparation(SocietyHunterProfile profile,HunterSkillLibrary.Skill skill,
            double distance,double health,int fatigue,@Coerce Object team,Operation<Double> original,
            @Local(argsOnly=true) HunterEntity hunter,@Local(argsOnly=true) LivingEntity target){
        return original.call(profile,skill,distance,health,fatigue,team)
                +com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.preference(hunter,target,profile,skill);
    }

    @Inject(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/nexshey/huntersociety/combat/HunterSkillLibrary;skillsFor("
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)Ljava/util/List;"))
    private static void huntersgates$openNativeActionWindow(HunterEntity hunter, CallbackInfo callback,
            @Share("huntersgates_action_window") LocalBooleanRef window) {
        window.set(true);
    }

    @WrapOperation(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/nexshey/huntersociety/combat/HunterCombatAIManager;execute("
                    + "Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/HunterEntity;"
                    + "Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"
                    + "Lcom/nexshey/huntersociety/combat/HunterCombatAIManager$TeamState;"
                    + "Lcom/nexshey/huntersociety/combat/HunterSkillLibrary$Skill;D)Z"),
            require = 1)
    private static boolean huntersgates$offerOffensiveSlot(ServerLevel level, HunterEntity hunter,
            LivingEntity target, SocietyHunterProfile profile, @Coerce Object team,
            HunterSkillLibrary.Skill skill, double accuracy, Operation<Boolean> original,
            @Share("huntersgates_native_selected") LocalBooleanRef selected) {
        selected.set(true);
        // A custom cast pays its own native resource cost. Returning false prevents the
        // replaced skill from charging again or running its unrelated movement aftermath.
        if (NativeSocietyPowerBridge.replaceNativeOffense(hunter, skill)) return false;
        return original.call(level, hunter, target, profile, team, skill, accuracy);
    }

    @Inject(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V", at = @At("RETURN"))
    private static void huntersgates$offerUnusedNativeWindow(HunterEntity hunter, CallbackInfo callback,
            @Share("huntersgates_action_window") LocalBooleanRef window,
            @Share("huntersgates_native_selected") LocalBooleanRef selected) {
        // Invocation-local state covers an empty loadout or no decision above native utility
        // threshold. Earlier target/cadence/resource/canonical returns never open this window.
        if (window.get() && !selected.get()) NativeSocietyPowerBridge.tickCombat(hunter);
    }
}
