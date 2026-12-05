package com.huntersandgates.society.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Original tactical costs and cooldowns occur only after accepted native execution. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class SuppressionNpcSkillsMixin {
    @ModifyExpressionValue(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/combat/HunterSkillLibrary;skillsFor(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)Ljava/util/List;"))
    private static List<HunterSkillLibrary.Skill> hg$ashglassTacticalChoices(List<HunterSkillLibrary.Skill> skills,
            HunterEntity actor) {
        if (SuppressionGateRuntime.occupancy(actor) == null) return skills;
        return skills.stream().filter(skill -> SuppressionGateRuntime.allowsNativeSkill(actor, skill.name())).toList();
    }
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforeTacticalCommit(ServerLevel level, HunterEntity actor, LivingEntity target,
            SocietyHunterProfile profile, @Coerce Object team, HunterSkillLibrary.Skill skill, double accuracy,
            CallbackInfoReturnable<Boolean> callback) {
        if (skill != null && !SuppressionGateRuntime.allowsNativeSkill(actor, skill.name())) callback.setReturnValue(false);
    }
}
