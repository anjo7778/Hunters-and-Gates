package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.SocietyPowerAccess;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

import static com.huntersandgates.progression.MasteryEvidence.Kind.*;

/** Optional earned specializations inside the existing individual family portfolio. No second XP or army store. */
public final class MonarchLineages {
    public static final String DRAGON_HEART = "monarch_destruction_heart";
    public static final String DRAGON_VANGUARD = "monarch_destruction_vanguard";
    public static final String DRAGON_LEGION = "monarch_destruction_legion";
    public static final String PREDATOR = "monarch_evolution_predator";
    public static final String CARAPACE = "monarch_evolution_carapace";
    public static final String PACK = "monarch_evolution_lineage";
    public static final String VERDICT = "monarch_judgment_verdict";
    public static final String GUARD = "monarch_judgment_guard";
    public static final String DISCIPLINE = "monarch_judgment_discipline";

    public record Certificate(String monarch, String family, MasteryChallenge challenge) {}
    /** Additions to the reviewed base form, snapshotted only when that paid form is admitted. */
    public record FormTraits(double armor, double attack, double movement, double knockback) {
        public static final FormTraits NONE = new FormTraits(0, 0, 0, 0);
    }

    private MonarchLineages() {}

    private static Certificate goal(String monarch, String family, String id,
                                    Set<MasteryEvidence.Kind> kinds, Set<String> abilities) {
        return new Certificate(monarch, family, new MasteryChallenge(id, PowerMastery.MASTER,
                kinds, abilities, 3, 3, 2, 40, 1, false,
                Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)));
    }

    private static final List<Certificate> CERTIFICATES = List.of(
            goal("destruction", "destruction", DRAGON_HEART, Set.of(BEAM), Set.of("monarch_destruction_breath")),
            goal("destruction", "destruction", DRAGON_VANGUARD, Set.of(TRANSFORMATION), Set.of("monarch_destruction_manifestation")),
            goal("destruction", "destruction", DRAGON_LEGION, Set.of(SUMMON_ASSIST), Set.of("monarch_destruction_manifestation")),
            goal("evolution", "adaptation", PREDATOR, Set.of(TRANSFORMATION), Set.of("monarch_evolution_manifestation")),
            goal("evolution", "adaptation", CARAPACE, Set.of(MasteryEvidence.Kind.GUARD), Set.of("adaptation_1")),
            goal("evolution", "adaptation", PACK, Set.of(SUMMON_ASSIST), Set.of("monarch_evolution_pack")),
            goal("judgment", "sans", VERDICT, Set.of(DOMAIN), Set.of("monarch_judgment_domain")),
            goal("judgment", "sans", GUARD, Set.of(INTERCEPT, MasteryEvidence.Kind.GUARD), Set.of("monarch_judgment_manifestation")),
            goal("judgment", "sans", DISCIPLINE, Set.of(CONTROL), Set.of("monarch_judgment_domain")));

    public static List<Certificate> certificates() { return CERTIFICATES; }

    /** Ordinary Master and Transcendent requirements remain exactly as authored. */
    public static List<MasteryChallenge> withCertificates(LivingEntity actor, String family, List<MasteryChallenge> base) {
        var additions = CERTIFICATES.stream().filter(c -> c.family().equals(family)
                && MonarchResearch.mayEarn(actor, c.monarch())).map(Certificate::challenge).toList();
        if (additions.isEmpty() || base.size() + additions.size() > 64) return base;
        var names = new HashSet<String>();
        for (var challenge : base) if (!names.add(challenge.id())) return base;
        for (var challenge : additions) if (!names.add(challenge.id())) return base;
        var combined = new ArrayList<>(base);
        combined.addAll(additions);
        return List.copyOf(combined);
    }

    private static FamilyProgress progress(LivingEntity actor, Certificate certificate) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()
                || !PowerPolicyServer.healthy(actor.getServer())
                || !MonarchNativeAccess.identity(actor).filter(certificate.monarch()::equals).isPresent()
                || !PowerProgression.owns(actor, certificate.family())
                || PowerProgression.effective(actor, certificate.family()).ordinal() < PowerMastery.MASTER.ordinal()) return null;
        var progress = PowerProgression.get(actor).map(p -> p.families().get(certificate.family())).orElse(null);
        return progress != null && progress.earned().ordinal() >= PowerMastery.MASTER.ordinal() ? progress : null;
    }

    /** Existing learned traits remain usable when future world progression is paused. */
    public static boolean has(LivingEntity actor, String id) {
        var certificate = CERTIFICATES.stream().filter(c -> c.challenge().id().equals(id)).findFirst().orElse(null);
        if (certificate == null) return false;
        var progress = progress(actor, certificate);
        return progress != null && progress.completed().contains(id);
    }

    public static FormTraits traits(LivingEntity actor, String abilityId) {
        return switch (abilityId) {
            case "monarch_destruction_manifestation" -> new FormTraits(has(actor, DRAGON_HEART) ? 2 : 0,
                    has(actor, DRAGON_VANGUARD) ? .15 : 0, 0, has(actor, DRAGON_LEGION) ? .1 : 0);
            case "monarch_evolution_manifestation" -> new FormTraits(has(actor, CARAPACE) ? 6 : 0,
                    has(actor, PREDATOR) ? .2 : 0, has(actor, PREDATOR) ? .1 : 0, has(actor, CARAPACE) ? .25 : 0);
            case "monarch_judgment_manifestation" -> new FormTraits(has(actor, GUARD) ? 4 : 0,
                    has(actor, VERDICT) ? .1 : 0, has(actor, DISCIPLINE) ? .1 : 0, 0);
            default -> FormTraits.NONE;
        };
    }

    /** Stable learned cohorts, not extracted individuals. The existing retainer facade owns live deployments. */
    public static List<MonarchRetainers.Deployment> deployments(LivingEntity actor, String monarchId, int maximum) {
        if (maximum <= 0 || actor == null || !Set.of("destruction", "evolution").contains(monarchId)
                || !MonarchNativeAccess.identity(actor).filter(monarchId::equals).isPresent()) return List.of();
        PowerHolder holder = actor instanceof ServerPlayer player ? PowerHolder.player(player.getUUID())
                : actor instanceof HunterEntity hunter ? SocietyPowerAccess.holder(hunter) : null;
        if (holder == null || holder.kind() == PowerHolder.Kind.ENTITY_HUNTER) return List.of();
        var result = new ArrayList<MonarchRetainers.Deployment>();
        if (monarchId.equals("destruction")) {
            add(result, actor, holder, DRAGON_HEART, "huntersgates:young_dragon", "Heartborn Dragon", true);
            add(result, actor, holder, DRAGON_VANGUARD, "huntersgates:young_dragon", "Ruin Vanguard", true);
            add(result, actor, holder, DRAGON_LEGION, "huntersgates:young_dragon", "Legion Dragon", true);
        } else {
            add(result, actor, holder, PREDATOR, "minecraft:wolf", "Predator Wolf", false);
            add(result, actor, holder, CARAPACE, "minecraft:polar_bear", "Ironhide Bear", false);
            add(result, actor, holder, PACK, "minecraft:wolf", "Pack Alpha", false);
        }
        return List.copyOf(result.subList(0, Math.min(Math.min(maximum, 3), result.size())));
    }

    private static void add(List<MonarchRetainers.Deployment> result, LivingEntity actor, PowerHolder holder,
                            String certificate, String entityType, String name, boolean ranged) {
        if (!has(actor, certificate)) return;
        var id = UUID.nameUUIDFromBytes(("huntersgates:lineage:" + holder.key() + ":" + certificate)
                .getBytes(StandardCharsets.UTF_8));
        result.add(new MonarchRetainers.Deployment(id, entityType, name, ranged));
    }
}
