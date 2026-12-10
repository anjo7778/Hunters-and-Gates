package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native utility chooses support priorities before a custom power may use an offensive slot. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class HunterCombatAIManagerMixin {
    @Shadow
    private static int finalFatigueCost(SocietyHunterProfile profile, HunterSkillLibrary.Skill skill) {
        throw new AssertionError();
    }
    @WrapOperation(method="tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/combat/HunterCombatAIManager;recoverFatigue(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lnet/solocraft/entity/HunterEntity;ZJLcom/nexshey/huntersociety/data/HunterSocietySavedData;)V"),require=1)
    private static void huntersgates$capturePersonalRecovery(SocietyHunterProfile profile,HunterEntity hunter,
            boolean fighting,long now,com.nexshey.huntersociety.data.HunterSocietySavedData data,Operation<Void> original){
        var tag=hunter.getPersistentData();
        int before=tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE);
        boolean coherent=tag.contains(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE,net.minecraft.nbt.Tag.TAG_INT)
                &&tag.getBoolean(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_AI_INITIALIZED)
                &&before>=0&&before<=100&&profile.combatFatigue==before;
        original.call(profile,hunter,fighting,now,data);
        int after=tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE);
        // The original native recovery can lower live fatigue without mirroring
        // its profile until a later hundred-tick boundary. Finite owned Mana
        // Hearts correctly reject disagreement. Capture only this actual native
        // decrease from a previously coherent, still-authenticated trial body;
        // never adopt a pre-existing mismatch or change the live resource.
        if(!coherent||after<0||after>=before||profile.combatFatigue!=before||hunter.getPersistentData()!=tag||hunter.isNoAi()
                ||hunter.getServer()==null||!hunter.getServer().isSameThread()||!hunter.isAlive()||hunter.isRemoved()
                ||profile.status!=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE||profile.retirementRequested
                ||!hunter.getUUID().equals(profile.presenceEntityId)
                ||data!=com.nexshey.huntersociety.data.HunterSocietySavedData.get(hunter.getServer().overworld())
                ||com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(data,hunter)!=profile
                ||!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter))return;
        com.nexshey.huntersociety.combat.HunterCombatAIManager.captureRuntime(profile,hunter);
        data.setDirty();
    }
    @WrapOperation(method="tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/combat/HunterSkillLibrary;skillsFor(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)Ljava/util/List;"),require=1)
    private static java.util.List<HunterSkillLibrary.Skill> huntersgates$fundedNativeChoices(SocietyHunterProfile profile,
            Operation<java.util.List<HunterSkillLibrary.Skill>> original,HunterEntity hunter){
        var choices=original.call(profile);
        if(!com.huntersandgates.monarch.MonarchSoloTrials.active(hunter))return choices;
        // Let the original utility/range/accuracy owner choose among funded
        // actions. Rejecting only its highest-scored action after selection
        // otherwise selects that same blocked action forever, including while
        // an already paid form needs an ordinary melee attack.
        return choices.stream().filter(skill->NativeSocietyPowerBridge.allowsNativeSkill(hunter,skill,finalFatigueCost(profile,skill))).toList();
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
        // Use the donor's actual profile/rank/injury-adjusted cost. No copied
        // formula, resource debit, cooldown rewrite or successful native action
        // is manufactured when an optional offensive skill would break reserve.
        if (!NativeSocietyPowerBridge.allowsNativeSkill(hunter, skill, finalFatigueCost(profile, skill))) {
            if(com.huntersandgates.monarch.MonarchSoloTrials.active(hunter))selected.set(false);
            return false;
        }
        var tag=hunter.getPersistentData();
        int fatigue=tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE),profileFatigue=profile.combatFatigue;
        long ready=tag.getLong(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY);
        String previous=tag.getString(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_LAST_SKILL);
        boolean used=original.call(level, hunter, target, profile, team, skill, accuracy);
        // A declined, unspent native choice leaves this existing action window unused.
        // Successful support and every observed native payment/deadline change retain priority.
        if(!used&&com.huntersandgates.monarch.MonarchSoloTrials.active(hunter)
                &&fatigue==tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE)
                &&profileFatigue==profile.combatFatigue
                &&ready==tag.getLong(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY)
                &&previous.equals(tag.getString(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_LAST_SKILL)))selected.set(false);
        return used;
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
