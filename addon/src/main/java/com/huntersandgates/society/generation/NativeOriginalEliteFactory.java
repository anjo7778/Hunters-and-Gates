package com.huntersandgates.society.generation;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.mixin.OriginalEliteFactoryInvoker;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildHunter;

/**
 * Experimental founding-vacancy adapter. Uses the native independent factory and save owner,
 * never schedules an extra population. Activation must wait for the native slot budget,
 * canonical-role replacement and pre-world history orchestration.
 */
public final class NativeOriginalEliteFactory {
    private static final ThreadLocal<GuildHunter> FOUNDING_RECRUIT = new ThreadLocal<>();

    private NativeOriginalEliteFactory() {}

    /** Only the exact recruit inside this scoped native factory call bypasses family adoption. */
    public static boolean isFoundingRecruit(GuildHunter recruit) {
        return recruit != null && FOUNDING_RECRUIT.get() == recruit;
    }

    public static Prepared prepare(HunterSocietySavedData owner, List<NpcGuildDefinition> definitions) {
        requireThread();
        var snapshot = snapshot(owner);
        var plan = snapshot.settings().plan();
        if (snapshot.independents() != null)
            throw new IllegalStateException("Native scheduler owns the reserved founding vacancies");
        if (plan.population().target() > LifeState.MAX_PEOPLE)
            throw new IllegalStateException("Founding population target exceeds current native life-state capacity");
        var candidates = NativeOriginalEliteRoster.preview(plan, snapshot.guilds(), definitions, List.of());
        return new Prepared(owner, snapshot, candidates.stream().collect(Collectors.toUnmodifiableMap(
                OriginalEliteCandidates.Candidate::foundingSlot, Function.identity())));
    }

    private static SocietyGenerationStorage.Snapshot snapshot(HunterSocietySavedData owner) {
        Objects.requireNonNull(owner);
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (snapshot.guilds() == null || snapshot.settings() == null
                || snapshot.settings().plan().mode() != SocietyGenerationPlan.Mode.ORIGINAL
                || owner.isWorldAgeInitialized() || owner.getSimulationCycle() != 0)
            throw new IllegalStateException("An original founding manifest and unstarted native world are required");
        return snapshot;
    }

    private static void requireThread() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Native elite factory requires server thread");
    }

    /** Called once for a new native founder, never while repairing an existing profile. */
    static void applyEraStartingExperience(EraFoundingPolicy policy, SocietyHunterProfile profile) {
        if (policy == null) return;
        requireThread();
        if (profile == null || profile.canonical || profile.nationalLevel || profile.createdCycle != 0
                || profile.trainingSessions != 0 || profile.raids != 0 || profile.wins != 0 || profile.losses != 0)
            throw new IllegalStateException("Era projection requires a newly created native founder");
        HunterProgressionRules.ensureAwakeningPowerModel(profile);
        long innate = profile.awakeningPower, ceiling = profile.powerCeiling;
        int potential = profile.potential;
        String rank = profile.rank, hunterClass = profile.hunterClass;
        // The native rank floor is intrinsic combat competence. Only randomized
        // mastery above it and current XP belong to these starting conditions.
        int floor = Math.max(1, HunterProgressionRules.naturalMinLevel(profile.rank));
        profile.level = floor + (int) NativeOriginalGuildDefinitions.scale(
                Math.max(0, profile.level - floor), policy.hunterExperiencePercent());
        profile.xp = Math.min(NativeOriginalGuildDefinitions.scale(profile.xp, policy.hunterExperiencePercent()),
                Math.max(0, HunterProgressionRules.xpForNextLevel(profile.level) - 1));
        profile.publicReputation = (int) NativeOriginalGuildDefinitions.scale(
                Math.max(0, profile.publicReputation), policy.hunterReputationPercent());
        HunterProgressionRules.recalculatePower(profile);
        if (profile.awakeningPower != innate || profile.powerCeiling != ceiling || profile.potential != potential
                || !rank.equals(profile.rank) || !hunterClass.equals(profile.hunterClass))
            throw new IllegalStateException("Era projection changed intrinsic native Hunter attributes");
    }

    /** Build exactly one unregistered profile; the native scheduler owns its registration. */
    static SocietyHunterProfile createFoundingProfile(SocietyGenerationPlan plan, int slot, String name,
            String country, String rank, String hunterClass, Random random, OriginalEliteCandidates.Rank elite) {
        requireThread();
        if (name == null || name.isBlank() || country == null || country.isBlank() || rank == null
                || hunterClass == null || hunterClass.isBlank() || FOUNDING_RECRUIT.get() != null)
            throw new IllegalArgumentException("Invalid native founding vacancy");
        UUID id = FoundingEliteIdentity.id(plan, slot);
        String nativeRank = elite == null ? rank : "S";
        var recruit = new GuildHunter(id, name, nativeRank, hunterClass);
        SocietyHunterProfile profile;
        FOUNDING_RECRUIT.set(recruit);
        try {
            profile = OriginalEliteFactoryInvoker.huntersgates$createProfile(recruit, nativeRank, country, random, 0);
        } finally {
            FOUNDING_RECRUIT.remove();
        }
        if (profile == null || !id.equals(profile.hunterId) || !name.equals(profile.name)
                || !country.equalsIgnoreCase(profile.country) || !nativeRank.equals(profile.rank)
                || !hunterClass.equals(profile.hunterClass) || profile.slrGuildId != null
                || profile.canonical || profile.nationalLevel || profile.trainingSessions != 0
                || profile.raids != 0 || profile.wins != 0)
            throw new IllegalStateException("Native factory did not preserve founding identity or clean history");
        if (elite == null) return profile;

        HunterProgressionRules.ensureAwakeningPowerModel(profile);
        var baseline = FoundingEliteIdentity.baseline(plan, slot, elite, profile.awakeningPower, profile.powerCeiling);
        var growth = NativeGrowthState.enroll(id, HumanRank.valueOf(elite.name()),
                baseline.innate(), baseline.ceiling(), profile.potential, 0, 0, 0, 0);
        var carrier = (NativeGrowthCarrier) (Object) profile;
        if (carrier.hg$getGrowth() != null || carrier.hg$getQuarantinedGrowth() != null)
            throw new IllegalStateException("Unexpected existing growth owner on founding candidate");
        carrier.hg$setGrowth(growth);
        profile.awakeningPower = baseline.innate();
        profile.powerCeiling = baseline.ceiling();
        long xpBefore = profile.xp;
        int levelBefore = profile.level;
        HunterProgressionRules.recalculatePower(profile);
        if (profile.awakeningPower != baseline.innate() || profile.powerCeiling != baseline.ceiling()
                || profile.power <= 0 || profile.xp != xpBefore || profile.level != levelBefore)
            throw new IllegalStateException("Native power model did not retain the founding baseline without a mastery award");
        return profile;
    }

    public static final class Prepared {
        private final HunterSocietySavedData owner;
        private final SocietyGenerationStorage.Snapshot founding;
        private final Map<Integer, OriginalEliteCandidates.Candidate> candidates;

        private Prepared(HunterSocietySavedData owner, SocietyGenerationStorage.Snapshot founding,
                         Map<Integer, OriginalEliteCandidates.Candidate> candidates) {
            this.owner = owner; this.founding = founding; this.candidates = candidates;
        }

        /**
         * Materialize only a caller-authorized, already budgeted native founding vacancy.
         * The caller supplies the native class for that vacancy; this does not allocate
         * new raid/guild slots. A replay never rewrites an existing character.
         */
        public boolean materializeVacancy(int slot, GuildHunter nativeVacancy) {
            requireThread();
            if (!founding.equals(snapshot(owner))) throw new IllegalStateException("Founding configuration changed");
            var candidate = candidates.get(slot);
            if (candidate == null) return false; // An ordinary slot stays native.
            var plan = founding.settings().plan();
            var id = FoundingEliteIdentity.id(plan, slot);
            if (owner.getHunterProfile(id) != null || owner.allHunterProfiles().size() >= plan.population().target()) return false;
            if (owner.allHunterProfiles().stream().anyMatch(profile -> profile != null
                    && candidate.name().equalsIgnoreCase(profile.name))) return false;
            if (nativeVacancy == null || nativeVacancy.hunterClass == null || nativeVacancy.hunterClass.isBlank()
                    || nativeVacancy.hunterClass.length() > 64 || FOUNDING_RECRUIT.get() != null)
                throw new IllegalArgumentException("A valid native founding vacancy is required");
            var profile = createFoundingProfile(plan, slot, candidate.name(), candidate.nativeOrigin(),
                    "S", nativeVacancy.hunterClass, new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits()),
                    candidate.proposedRank());
            applyEraStartingExperience(founding.settings().eraPolicy(), profile);
            owner.putHunterProfile(profile);
            owner.setDirty();
            return true;
        }
    }
}
