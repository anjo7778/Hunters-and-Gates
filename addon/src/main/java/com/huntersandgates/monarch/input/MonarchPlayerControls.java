package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.families.sans.ranged.RangedPlayerControls;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.util.JobSkillManager;

/** Routes a physical intent into the original native skill owner. No executor,
 * body, target, progression, payment, cooldown or active-effect owner is added. */
public final class MonarchPlayerControls {
    private MonarchPlayerControls(){}
    public static void intent(ServerPlayer player,MonarchControlProfile profile,MonarchInputArbiter.Intent intent){
        var job=HunterAdvancements.definition(player).filter(d->d.id().equals(profile.id())&&d.nativeVesselId().equals(profile.vessel())).orElse(null);
        if(job==null||profile.ranged())return;
        var saved=MonarchControlPreferencesStore.read(player,profile).preferences().orElse(null);if(saved==null)return;
        var option=profile.request(saved,intent).orElse(null);
        if(option==null){
            String reason=intent.action()==MonarchInputArbiter.Action.RECALL&&intent.kind()==MonarchInputArbiter.Kind.DISMISS_ALL
                    ?"This Monarch has no dismiss-all ability."
                    :profile.fixedDescription(intent.action());
            RangedPlayerControls.feedback(player,reason);return;
        }
        if(PrivateSanctuary.isSanctuary(player.level())){RangedPlayerControls.feedback(player,"Combat abilities are disabled in the private sanctuary.");return;}
        String lock=NativeActionCastGate.reason(player);
        if(lock!=null){RangedPlayerControls.feedback(player,lock);return;}
        if(option.owner()==MonarchControlProfile.Owner.NATIVE_JOB){
            // Ashborn stays entirely in SLR's learned/native army owner. This
            // path neither certifies a family portfolio nor uses NPC shadows.
            if(!JobSkillManager.isJobSkill(option.key())||!JobSkillManager.hasLearnedSkill(player,option.key())){
                RangedPlayerControls.feedback(player,"Unlock "+option.label()+" before using it.");return;
            }
            if(!TournamentSuppression.allowsNativeSkill(player,option.key())){TournamentSuppression.refusedNativeSkill(player);return;}
            // Recast/release exceptions belong to the native job controller;
            // do not pre-empt them with a second cooldown interpretation.
            JobSkillManager.cast(player.level(),player.getX(),player.getY(),player.getZ(),player,option.key());
            return;
        }
        var ability=PowerCatalog.get().abilities().get(option.key());
        if(ability==null||MonarchTechniques.npcOnly(ability.id())||!HunterAdvancements.supports(job,ability)
                ||!HunterSkills.hasLearned(player,ability.name())||!PowerEvolution.canUse(player,ability)){
            RangedPlayerControls.feedback(player,"Unlock "+option.label()+" and meet its requirements before using it.");return;
        }
        if(AbilityCooldowns.remainingTicks(player,HuntersGates.ID,ability.id())>0)return;
        HunterAbilityRegistry.cast(player,ability.name());
    }
}
