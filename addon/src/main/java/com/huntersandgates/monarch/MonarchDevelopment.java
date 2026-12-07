package com.huntersandgates.monarch;

import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Read-only explanation of the same saved certificates that authorize the actual mechanics. */
public final class MonarchDevelopment {
    private record Description(String name, String benefit) {}
    private static final Map<String, Description> DESCRIPTIONS = Map.ofEntries(
            Map.entry(MonarchLineages.DRAGON_HEART, new Description("Dragon Heart", "Earn a first dragon and strengthen your manifested armor through Ruin Breath.")),
            Map.entry(MonarchLineages.DRAGON_VANGUARD, new Description("Ruin Vanguard", "Earn a second dragon and stronger manifested melee through attacks in your Monarch form.")),
            Map.entry(MonarchLineages.DRAGON_LEGION, new Description("Dragon Legion", "Earn a third dragon and greater manifested stability through your dragons' actual hits.")),
            Map.entry(MonarchLineages.DRAGON_COMMAND, new Description("Dragon Command", "After Heart, Vanguard and Legion, earn Siege and Bastion Dragon reserves through genuine paid summon combat.")),
            Map.entry(MonarchLineages.PREDATOR, new Description("Predator", "Earn a wolf and improve manifested movement and melee through attacks in your Monarch form.")),
            Map.entry(MonarchLineages.CARAPACE, new Description("Carapace", "Earn an armored bear and stronger manifested defenses through Adaptive Carapace.")),
            Map.entry(MonarchLineages.PACK, new Description("Pack Lineage", "Earn another wolf through your deployed pack's actual hits.")),
            Map.entry(MonarchLineages.PACK_COMMAND, new Description("Beast Command", "After Predator, Carapace and Pack, earn Hunt Wolf and Sentinel Bear reserves through genuine paid pack combat.")),
            Map.entry(MonarchLineages.VERDICT, new Description("Measured Verdict", "Increase the Judgment field's finite retaliation budget and manifested melee through real verdicts.")),
            Map.entry(MonarchLineages.GUARD, new Description("Sovereign Guard", "Strengthen manifested armor through actual guards or interceptions by your Monarch form.")),
            Map.entry(MonarchLineages.DISCIPLINE, new Description("Soul Discipline", "Improve manifested movement through successful Judgment control.")),
            Map.entry(MonarchResearch.JUDGMENT_AID, new Description("Reparative Verdict", "After Measured Verdict, Sovereign Guard and Soul Discipline, earn this through genuine paid verdicts. When retaliation succeeds, restore up to two health to the ally actually wounded by that attacker, spending the same finite verdict reserve. Three distinct attackers maximum per cast.")),
            Map.entry(MonarchResearch.PLAGUE_SYMBIOSIS, new Description("Symbiosis", "Recover a limited amount of health from your infection field's confirmed damage.")),
            Map.entry(MonarchResearch.PLAGUE_ORGANISMS, new Description("Specialized Organisms", "Recover a limited amount of health from your brood's confirmed hits.")),
            Map.entry(MonarchResearch.PLAGUE_RECOVERY, new Description("Colony Recovery", "After Symbiosis and Specialized Organisms, learn from paid domain combat. If every carrier is lost, one new susceptible hostile may seed the same field after two seconds. Previously infected targets cannot seed recovery.")),
            Map.entry(MonarchResearch.CREATION_BLUEPRINT, new Description("Guardian Blueprint", "Improve future guardians' health and their attacks through guardian combat.")),
            Map.entry(MonarchResearch.CREATION_WORKSHOP, new Description("Workshop Craft", "Raise each future workshop's repair reserve from 24 to 36 through repairs for recently wounded allies.")),
            Map.entry(MonarchResearch.CREATION_ARTIFICER, new Description("Field Artificer", "After Blueprint and Workshop Craft, earn this through actual paid repairs for wounded allies. Future workshops prioritize maintenance of your own damaged live paid guardian; each restored health point spends two units of the same equipment repair reserve.")),
            Map.entry(MonarchFrostDevelopment.GUARDIANS, new Description("Winter Guardian", "Confirmed Winter damage across distinct opponents and encounters teaches your paid manifestation to deploy one attackable ice guardian.")),
            Map.entry(MonarchFrostDevelopment.BASTION, new Description("Cold Bastion", "After learning Winter Guardian, its real combat teaches your paid Winter field to raise three breakable ice pillars. Crossing attacks spend pillar health; fire and flanking defeat the protection.")),
            Map.entry(MonarchResearch.VOID_FOLD, new Description("Dimensional Fold", "At native level 150, travel between owned, loaded routes in unrestricted dimensions.")),
            Map.entry(MonarchResearch.VOID_BOUNDARY, new Description("Event Horizon", "Raise the field's finite movement-damage bonus through actual domain combat.")),
            Map.entry(MonarchResearch.VOID_DRAG, new Description("Spatial Drag", "After Fold and Event Horizon, earn this through paid domain combat. Confirmed damage against a continuously observed moving target may brake horizontal momentum by up to 60 percent, reduced by knockback resistance. At most three distinct targets per cast; no teleport or persistent root.")));
    private MonarchDevelopment() {}

    public static List<String> describe(LivingEntity actor) {
        var identity = MonarchNativeAccess.identity(actor).orElse("");
        var definition = MonarchRoster.byId(identity).orElse(null);
        if (definition == null) return List.of("Earn a Monarch identity through its native selection or career trial before developing its specializations.");
        var lines = new ArrayList<String>();
        lines.add(definition.name() + " development");
        if (identity.equals("shadow")) {
            lines.add(actor instanceof ServerPlayer
                    ? "Your native Shadow army, extraction, generals and upgrades use their existing Shadow controls."
                    : "Earn distinct retainers by defeating eligible hostile creatures. Owned retainers persist; each deployment has a finite duration and native fatigue cost.");
            if (actor instanceof net.solocraft.entity.HunterEntity hunter && net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
                lines.addAll(com.huntersandgates.society.NativeSocietyShadowRetainers.describe(hunter));
            return List.copyOf(lines);
        }
        var challenges = new ArrayList<MasteryChallenge>();
        for (var certificate : MonarchLineages.certificates())
            if (certificate.monarch().equals(identity)) challenges.add(certificate.challenge());
        for (var certificate : MonarchLineages.advancedCertificates())
            if (certificate.monarch().equals(identity)) challenges.add(certificate.challenge());
        challenges.addAll(MonarchResearch.challenges(identity));
        if (identity.equals("frost")) challenges.addAll(MonarchFrostDevelopment.challenges());
        if (identity.equals("iron_body")) challenges.addAll(MonarchIronDevelopment.challenges());
        String family = actor instanceof ServerPlayer ? definition.familyId() : definition.npcFamilyId();
        var progress = PowerProgression.get(actor).map(portfolio -> portfolio.families().get(family)).orElse(null);
        if (!challenges.isEmpty()) {
            lines.add("Specializations require earned Master mastery and real combat across distinct opponents and encounters.");
            if (!MonarchResearch.mayEarn(actor, identity)) lines.add("New specialization progress is paused by your current prerequisites or world progression settings. Earned records remain saved.");
            for (var challenge : challenges) {
                var description = DESCRIPTIONS.get(challenge.id());
                if (description == null) {
                    var iron = MonarchIronDevelopment.description(challenge.id());
                    if (iron != null) description = new Description(iron.name(), iron.benefit());
                }
                if (description == null) continue;
                var evidence = progress == null ? ChallengeProgress.EMPTY : progress.evidence().getOrDefault(challenge.id(), ChallengeProgress.EMPTY);
                String status = progress != null && progress.completed().contains(challenge.id()) ? "learned"
                        : evidence.outcomes() + "/" + challenge.outcomes() + " outcomes, "
                            + Math.min(evidence.targets().size(), challenge.distinctTargets()) + "/" + challenge.distinctTargets() + " distinct targets, "
                            + Math.min(evidence.encounters().size(), challenge.distinctEncounters()) + "/" + challenge.distinctEncounters() + " encounters";
                String benefit = challenge.id().equals(MonarchResearch.VOID_FOLD) && !(actor instanceof ServerPlayer)
                        ? "Expand this Hunter's saved route capacity from two to four locations within its native world and tactical intent."
                        : description.benefit();
                lines.add(description.name() + ": " + status + ". " + benefit);
            }
        }
        if (identity.equals("destruction") || identity.equals("evolution"))
            lines.add(actor instanceof ServerPlayer
                    ? "After Command is learned, crouch while casting the original summon technique to select its defensive reserve; otherwise deploy its assault reserve. Maximum three active retainers."
                    : "After Command is learned, this Hunter chooses its defensive reserve at half health or lower, otherwise its assault reserve. Maximum three active retainers.");
        if (identity.equals("creation")) lines.add("Each workshop consumes one owned iron ingot; each guardian consumes two. Repairs and constructs never create replacement materials.");
        if (identity.equals("void")) lines.add("Use /huntermonarch routes to inspect and select owned locations. Sneak-cast to record a safe endpoint; cast normally to travel.");
        if (identity.equals("frost")) lines.add("Guardian and pillars last only for their original cast. Pillars stay where Winter was cast; moving too far away, fire, destruction or losing the source ends their protection. No terrain blocks are changed.");
        if (identity.equals("iron_body")) lines.add("Counters expire after three seconds, when the aggressor escapes sight or range, or when Rebuke ends or exhausts its original reserve. Rampart protects direct attacks; it does not redirect indirect projectiles.");
        return List.copyOf(lines);
    }
}
