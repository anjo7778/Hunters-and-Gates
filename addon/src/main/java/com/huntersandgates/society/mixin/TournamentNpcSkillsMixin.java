package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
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

/** Keep native tactical selection, while excluding skills whose team scope escapes a duel. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class TournamentNpcSkillsMixin {
    /** The pinned AI rejects managed peers before consulting its normal hostility rule. */
    @ModifyExpressionValue(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 1), require = 1)
    private static boolean huntersgates$retainDrawnOpponent(boolean managedTarget, HunterEntity actor) {
        // Ordinal zero verifies the actor's native identity and must stay unchanged.
        return managedTarget && !TournamentService.opponents(actor, actor.getTarget());
    }

    @ModifyExpressionValue(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/combat/HunterSkillLibrary;skillsFor("
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)Ljava/util/List;"))
    private static List<HunterSkillLibrary.Skill> huntersgates$divisionLoadout(List<HunterSkillLibrary.Skill> skills,
                                                                           HunterEntity actor) {
        if (!TournamentSuppression.limited(actor)) return skills;
        return skills.stream().filter(skill -> huntersgates$admitted(actor, skill)).toList();
    }

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$divisionExecution(ServerLevel level, HunterEntity actor, LivingEntity target,
            SocietyHunterProfile profile, @Coerce Object team, HunterSkillLibrary.Skill skill, double accuracy,
            CallbackInfoReturnable<Boolean> callback) {
        if (!huntersgates$admitted(actor, skill)) callback.setReturnValue(false);
    }

    private static boolean huntersgates$admitted(HunterEntity actor, HunterSkillLibrary.Skill skill) {
        if (!TournamentSuppression.limited(actor)) return true;
        if (skill == null || skill.minimumRank() > TournamentSuppression.cap(actor).ordinal() + 1) return false;
        if (!TournamentSuppression.equipmentIssue(actor, TournamentSuppression.cap(actor)).isEmpty()) return false;
        // Native HEAL can choose an unrelated nearby guild member. Group buffs,
        // taunt and stealth likewise have effects outside the observed opponent.
        // Reviewed addon healing remains available through the normal action window.
        return switch (skill.kind()) {
            case HEAL, GROUP_HEAL, BUFF, TAUNT, STEALTH -> false;
            default -> true;
        };
    }
}
