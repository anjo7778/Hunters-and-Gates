package com.huntersandgates.society;

import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerPortfolio;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Immutable family and cast deadlines belonging to the character, not its current entity. */
public record NativePowerState(UUID hunterId, String familyId, long globalReadyAt,
                               Map<String, Long> readyAt, PowerMastery earnedMastery,PowerPortfolio portfolio) {
    public static final int MAX_COOLDOWNS = 64;
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]{0,79}");

    public NativePowerState {
        Objects.requireNonNull(hunterId, "hunterId");
        Objects.requireNonNull(earnedMastery, "earnedMastery");
        Objects.requireNonNull(portfolio,"portfolio");
        requireId(familyId);
        if (globalReadyAt < 0 || readyAt == null || readyAt.size() > MAX_COOLDOWNS) {
            throw new IllegalArgumentException("Invalid native power deadlines");
        }
        var copy = new LinkedHashMap<String, Long>();
        readyAt.forEach((id, until) -> {
            requireId(id);
            if (until == null || until < 0) throw new IllegalArgumentException("Invalid ability deadline");
            copy.put(id, until);
        });
        readyAt = Map.copyOf(copy);
        if(!portfolio.families().isEmpty()&&(!portfolio.primary().equals(familyId)
                ||portfolio.families().get(familyId).earned()!=earnedMastery))throw new IllegalArgumentException("Native primary/mastery projection differs from its portfolio");
    }

    /** Existing schema-1/2 callers are legacy checkpoints until the owning profile migrates once. */
    public NativePowerState(UUID id,String family,long global,Map<String,Long> ready,PowerMastery mastery){this(id,family,global,ready,mastery,PowerPortfolio.EMPTY);}

    public static NativePowerState fresh(UUID id,String family){
        return new NativePowerState(id,family,0,Map.of(),PowerMastery.BEGINNER,PowerPortfolio.EMPTY.acquire(family));
    }

    public NativePowerState withPortfolio(PowerPortfolio value){
        if(value.families().isEmpty()||!value.owns(familyId)||!value.primary().equals(familyId))throw new IllegalArgumentException("Resource updates cannot replace the primary family");
        return new NativePowerState(hunterId,familyId,globalReadyAt,readyAt,value.families().get(familyId).earned(),value);
    }

    /** Old saved state has no addon stage; normal native observation adopts its existing level. */
    public NativePowerState(UUID hunterId, String familyId, long globalReadyAt, Map<String, Long> readyAt) {
        this(hunterId, familyId, globalReadyAt, readyAt, PowerMastery.BEGINNER);
    }

    public NativePowerState observeMastery(int nativeLevel) {
        if(!portfolio.families().isEmpty())return this;
        PowerMastery observed = PowerMastery.fromNativeLevel(nativeLevel);
        return observed.ordinal() <= earnedMastery.ordinal() ? this
                : new NativePowerState(hunterId, familyId, globalReadyAt, readyAt, observed);
    }

    /**
     * Evidence only for a proposed ordinary NPC class technique. The native owner must
     * authenticate the current role, personal record, Ascension and exact class unlock.
     * An archived portfolio, level or cooldown key cannot authorize a grant or a cast.
     */
    public boolean hasClassMilestones(NativeGrowthState growth, HunterRole role, int nativeLevel,
                                      PowerPolicy policy, String technique) {
        if (growth == null || !hunterId.equals(growth.hunterId()) || !growth.bounded()
                || growth.boundedProgress().monarch().bound() || role == null || policy == null || technique == null)
            return false;
        var ability = PowerCatalog.get().abilities().get(technique);
        if (ability == null || !"mastery".equals(ability.tier())
                || MonarchTechniques.requiredIdentity(technique).isPresent()) return false;
        var progress = portfolio.families().get(ability.family());
        if (progress == null) return false;
        var required = ability.requiredMastery();
        var effective = policy.npcMasteryFor(ability.family())
                .effective(PowerMastery.min(progress.earned(), PowerMastery.fromNativeLevel(nativeLevel)),
                        growth.nativeMasteryPotential());
        if (effective.compareTo(required) < 0) return false;

        // Completed records retain challenge IDs, not the particular move used. A mixed
        // challenge cannot prove class training if another class could supply the outcome.
        boolean witnessed = false;
        for (var challenge : PowerMasteryCatalog.challenges(ability.family())) {
            if (challenge.unlocks().compareTo(required) > 0) continue;
            if (!progress.completed().contains(challenge.id()) || challenge.abilities().isEmpty()
                    || !challenge.abilities().stream().allMatch(role::permits)) return false;
            if (challenge.unlocks() == required) witnessed = true;
        }
        return witnessed;
    }

    public boolean ready(String abilityId, long now) {
        requireId(abilityId);
        return now >= 0 && now < Long.MAX_VALUE && now >= globalReadyAt && now >= readyAt.getOrDefault(abilityId, 0L)
                && (readyAt.containsKey(abilityId) || readyAt.size() < MAX_COOLDOWNS
                    || readyAt.values().stream().anyMatch(until -> until <= now));
    }

    /** Keep only outstanding deadlines, so disabled/renamed abilities cannot grow the save forever. */
    public NativePowerState afterCast(String abilityId, long now, int cooldown, int globalDelay) {
        if (now < 0 || cooldown < 0 || globalDelay < 0 || !ready(abilityId, now)) {
            throw new IllegalArgumentException("Cast is not ready");
        }
        var deadlines = new LinkedHashMap<String, Long>();
        readyAt.forEach((id, until) -> { if (until > now) deadlines.put(id, until); });
        deadlines.put(abilityId, saturatedAdd(now, cooldown));
        return new NativePowerState(hunterId, familyId, saturatedAdd(now, globalDelay), deadlines, earnedMastery,portfolio);
    }

    private static long saturatedAdd(long time, int duration) {
        return time > Long.MAX_VALUE - duration ? Long.MAX_VALUE : time + duration;
    }

    private static void requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw new IllegalArgumentException("Invalid power identifier");
    }
}
