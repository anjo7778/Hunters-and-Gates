package com.huntersandgates.society.generation;

import com.huntersandgates.society.mixin.OriginalEliteFactoryInvoker;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Collection;
import java.util.HashSet;
import java.util.Random;
import net.solocraft.guild.GuildHunter;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;

/** Adapter for native ensureBatch only; no extra tick loop or population owner. */
public final class NativeOriginalIndependentFactory {
    private NativeOriginalIndependentFactory() {}

    public static FoundingIndependentRoster prepare(SocietyGenerationPlan plan, FoundingGuildManifest guilds,
                                                      int nativeSlots, Collection<String> otherReservedNames) {
        if (!guilds.matches(plan)) throw new IllegalArgumentException("Founding guild manifest mismatch");
        var names = new HashSet<>(NativeCanonicalExclusions.read().people());
        names.addAll(otherReservedNames);
        guilds.names().values().forEach(value -> names.add(value.leader()));
        return FoundingIndependentRoster.plan(plan, nativeSlots, names);
    }

    private static SocietyGenerationStorage.Snapshot active(HunterSocietySavedData owner) {
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        return snapshot.independents() != null && !owner.isWorldAgeInitialized() && owner.getSimulationCycle() == 0
                ? snapshot : null;
    }

    /** Negative means ordinary native behavior. Only founding vacancies have this explicit cap. */
    public static int room(HunterSocietySavedData owner) {
        if (owner == null) return -1;
        if (NativeOriginalPopulationGuard.quarantined(owner)) return 0;
        var snapshot = active(owner);
        if (snapshot == null) return -1;
        return Math.max(0, Math.min(snapshot.independents().remaining(),
                snapshot.settings().plan().population().target() - owner.allHunterProfiles().size()));
    }

    /** Native batch and bootstrap readiness share the same persisted founding reservation. */
    public static int target(HunterSocietySavedData owner) {
        if (owner == null) return IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS;
        var snapshot = active(owner);
        return snapshot != null && snapshot.settings().eraPolicy() != null
                ? snapshot.independents().roster().names().size()
                : IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS;
    }

    public static SocietyHunterProfile create(HunterSocietySavedData owner, GuildHunter recruit, String rank,
                                               String country, Random random, long cycle) {
        var snapshot = active(owner);
        if (snapshot == null)
            return OriginalEliteFactoryInvoker.huntersgates$createProfile(recruit, rank, country, random, cycle);
        if (cycle != 0 || room(owner) <= 0) throw new IllegalStateException("No budgeted native founding slot remains");
        var progress = snapshot.independents();
        var plan = snapshot.settings().plan();
        int slot = progress.cursor();
        String name = progress.nextName();
        var id = FoundingEliteIdentity.id(plan, slot);
        if (owner.getHunterProfile(id) != null || owner.allHunterProfiles().stream()
                .anyMatch(profile -> profile != null && name.equalsIgnoreCase(profile.name)))
            throw new IllegalStateException("Reserved founding identity is already occupied");
        // The native vacancy selects origin/class and ordinary rank. Only the
        // explicitly planned elite band overrides native E..S rank selection.
        var profile = NativeOriginalEliteFactory.createFoundingProfile(plan, slot, name, country, rank,
                recruit.hunterClass, random, progress.roster().eliteRank(plan, slot));
        NativeOriginalEliteFactory.applyEraStartingExperience(snapshot.settings().eraPolicy(), profile);
        return profile;
    }

    public static void register(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        var snapshot = active(owner);
        if (snapshot == null) {
            owner.putHunterProfile(profile);
            return;
        }
        var progress = snapshot.independents();
        int slot = progress.cursor();
        if (room(owner) <= 0 || profile == null || !progress.nextName().equals(profile.name)
                || !FoundingEliteIdentity.id(snapshot.settings().plan(), slot).equals(profile.hunterId)
                || owner.getHunterProfile(profile.hunterId) != null)
            throw new IllegalStateException("Unexpected native founding registration");
        owner.putHunterProfile(profile);
        // Same server-thread native save transaction; advance only after registration.
        ((SocietyGenerationCarrier) (Object) owner).hg$commitIndependentSlot(slot, profile);
    }
}
