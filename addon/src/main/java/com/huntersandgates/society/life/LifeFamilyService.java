package com.huntersandgates.society.life;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterNameGenerator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildHunter;

/** Civil dependents share their eventual native Hunter identity; no parallel combat population is created. */
public final class LifeFamilyService {
    private LifeFamilyService() {}

    /** An established mutually chosen household may decide to adopt; neither stranger pairing nor children are rolled at enrollment. */
    public static void considerHousehold(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                         SocietyHunterProfile first, long cycle) {
        var person = state.person(first.hunterId);
        if (person == null || person.partner() == null || first.hunterId.compareTo(person.partner()) >= 0) return;
        SocietyHunterProfile second = data.getHunterProfile(person.partner());
        if (second == null || Math.floorMod(first.hunterId.hashCode() ^ second.hunterId.hashCode(), 3) == 0) return;
        welcomeChild(server, data, state, first, second, cycle);
    }

    /** Trusted server operation, subject to the same autonomous household requirements. */
    public static UUID welcomeChild(MinecraftServer server, HunterSocietySavedData data, LifeState state,
                                    SocietyHunterProfile first, SocietyHunterProfile second, long cycle) {
        if (server == null || !server.isSameThread() || first == null || second == null || !state.relationshipsEnabled()
                || !idle(first) || !idle(second) || first.canonical || second.canonical
                || first.marketGold < 200 || second.marketGold < 200
                || !state.families().mayWelcome(first.hunterId, second.hunterId, cycle)) return null;
        var a = state.person(first.hunterId); var b = state.person(second.hunterId);
        if (a == null || b == null || !second.hunterId.equals(a.partner()) || !first.hunterId.equals(b.partner())
                || a.partnershipCycle() < 0 || cycle - a.partnershipCycle() < state.families().cyclesPerYear()
                || state.ageYears(first.hunterId, cycle) < 21 || state.ageYears(first.hunterId, cycle) > 55
                || state.ageYears(second.hunterId, cycle) < 21 || state.ageYears(second.hunterId, cycle) > 55
                || first.loyalty < 40 || second.loyalty < 40 || state.families().related(first.hunterId, second.hunterId)) return null;
        var countryData = CountryServer.data(server); if (!countryData.healthy()) return null;
        var firstCitizen = countryData.state().citizen(first.hunterId);
        var secondCitizen = countryData.state().citizen(second.hunterId);
        if (firstCitizen == null || secondCitizen == null || firstCitizen.residence() != secondCitizen.residence()) return null;
        Set<String> used = new HashSet<>(HunterNameGenerator.usedNames(data));
        state.families().dependents().forEach(child -> used.add(child.name()));
        long seed = first.hunterId.getMostSignificantBits() ^ second.hunterId.getLeastSignificantBits() ^ cycle;
        var identity = HunterNameGenerator.generateUnique(new Random(seed), first.country, used);
        var child = state.families().welcome(first.hunterId, second.hunterId, cycle, identity.name(),
                firstCitizen.residence(), identity.country(), Math.floorMod(seed, 4) != 0);
        if (child == null) return null;
        state.familyMemory(first.hunterId, cycle, "FAMILY", child.id(), "Welcomed an adopted child into their established household.");
        state.familyMemory(second.hunterId, cycle, "FAMILY", child.id(), "Welcomed an adopted child into their established household.");
        care(data, state, child, cycle);
        data.setDirty(); return child.id();
    }

    /** Saved cursor and a small independent budget keep civil care alive even when the native roster is large. */
    public static void advance(MinecraftServer server, HunterSocietySavedData data, LifeState state, long cycle, int budget) {
        if (!server.isSameThread()) throw new IllegalStateException("Family work requires the server thread");
        FamilyState families = state.families();
        if (!families.enabled()) return;
        long before = state.changes();
        if (families.needsCycle(cycle)) families.beginCycle(cycle);
        long deadline = System.nanoTime() + 500_000L;
        for (int processed = 0; processed < Math.clamp(budget, 0, 4)
                && (processed == 0 || System.nanoTime() < deadline); processed++) {
            UUID id = families.nextWork(); if (id == null) break;
            FamilyState.Dependent child = families.dependent(id);
            if (child != null) {
                FamilyState.Birthday birthday = families.observeBirthdayTransition(id, cycle);
                if (birthday != null) {
                    String text = birthday.cameOfAge() ? "A family member reached adulthood."
                            : birthday.age() >= 18 ? "Marked an adult family member's birthday."
                            : "Marked a child's birthday with the household.";
                    state.familyMemory(child.firstParent(), cycle, "BIRTHDAY", id, text);
                    state.familyMemory(child.secondParent(), cycle, "BIRTHDAY", id, text);
                }
                if (families.mayDevelopSlumber(id,cycle) && data.getHunterProfile(id) == null) {
                    var incident = com.huntersandgates.immersion.EternalSlumberService.regionalExposure(server,families,child);
                    if (incident != null && families.observeSlumberExposure(id,incident,cycle)) {
                        state.familyMemory(child.firstParent(),cycle,"MEDICAL",id,"An adult family member developed Eternal Slumber.");
                        state.familyMemory(child.secondParent(),cycle,"MEDICAL",id,"An adult family member developed Eternal Slumber.");
                    }
                }
                if (child.stage(cycle) == FamilyState.Stage.CHILD) {
                    UUID guardian = guardian(data, state, child, cycle);
                    if (!Objects.equals(child.guardian(), guardian)) {
                        families.assignGuardian(id, guardian);
                        if (guardian != null) state.familyMemory(guardian, cycle, "GUARDIAN", id,
                                "Took responsibility for a dependent after their previous guardian became unavailable.");
                    }
                    care(data, state, child, cycle);
                }
            }
            families.finishWork(id);
        }
        if (state.changes() != before) data.setDirty();
    }
    private static UUID guardian(HunterSocietySavedData data, LifeState state, FamilyState.Dependent child, long cycle) {
        if (canGuard(data, state, child.guardian(), cycle)) return child.guardian();
        var candidates = new LinkedHashSet<UUID>(); candidates.add(child.firstParent()); candidates.add(child.secondParent());
        for (UUID parent : List.of(child.firstParent(), child.secondParent())) {
            var family = state.families().dependent(parent);
            if (family != null) { candidates.add(family.firstParent()); candidates.add(family.secondParent()); }
            state.families().children(parent).stream().limit(4).forEach(sibling -> candidates.add(sibling.id()));
        }
        candidates.addAll(state.candidateGuardians(child.country()));
        return candidates.stream().filter(id -> !id.equals(child.id()) && canGuard(data, state, id, cycle)).findFirst().orElse(null);
    }
    private static boolean canGuard(HunterSocietySavedData data, LifeState state, UUID id, long cycle) {
        var profile = id == null ? null : data.getHunterProfile(id);
        return profile != null && profile.status != HunterLifeStatus.DEAD && state.ageYears(id, cycle) >= 18;
    }
    private static void care(HunterSocietySavedData data, LifeState state, FamilyState.Dependent child, long cycle) {
        if (cycle <= child.lastCareCycle() || child.stage(cycle) != FamilyState.Stage.CHILD) return;
        SocietyHunterProfile payer = child.guardian() == null ? null : data.getHunterProfile(child.guardian());
        if (payer == null || payer.status == HunterLifeStatus.DEAD || payer.marketGold < 1) {
            payer = null;
            for (UUID id : List.of(child.firstParent(), child.secondParent())) {
                var parent = data.getHunterProfile(id);
                if (parent != null && parent.status != HunterLifeStatus.DEAD && parent.marketGold >= 1) { payer = parent; break; }
            }
        }
        // Real daily living expense is recorded as spent gold, never a child wallet or an item grant.
        if (state.families().recordCare(child.id(), cycle, payer != null) && payer != null) payer.marketGold--;
    }

    /** Only the native population's already-authorized vacancy factory calls this method. */
    public static void prepareNativeReplacement(GuildHunter recruit, String nativeOrigin, long cycle) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (!ready(server) || recruit == null) return;
        var services = SocietyServices.state(server); if (services == null) return;
        LifeState state = services.life(); if (state.people().size() >= LifeState.MAX_PEOPLE) return;
        var data = HunterSocietySavedData.get(server.overworld());
        Set<UUID> existing = new HashSet<>(); data.allHunterProfiles().forEach(profile -> existing.add(profile.hunterId));
        var child = state.families().eligibleAdult(cycle, existing, nativeOrigin); if (child == null) return;
        recruit.id = child.id(); recruit.name = child.name();
    }
    public static void nativeRegistered(HunterSocietySavedData data, SocietyHunterProfile profile) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (!ready(server) || data != HunterSocietySavedData.get(server.overworld()) || profile == null) return;
        var services = SocietyServices.state(server); if (services == null) return;
        LifeState state = services.life(); var child = state.families().dependent(profile.hunterId);
        long cycle = Math.max(0, data.getSimulationCycle());
        if (child == null || child.hunterRegistered() || !child.seeksAwakening() || child.age(cycle) < 18
                || data.getHunterProfile(child.id()) != profile || LifeService.enroll(state, profile, cycle) == null) return;
        if (!state.families().confirmNativeRegistration(profile.hunterId, cycle)) return;
        state.familyMemory(profile.hunterId, cycle, "AWAKENING", child.firstParent(),
                "Came of age and entered the native Hunter registry with the same family identity.");
        state.familyMemory(child.firstParent(), cycle, "AWAKENING", child.id(), "A grown child began an independent registered Hunter career.");
        state.familyMemory(child.secondParent(), cycle, "AWAKENING", child.id(), "A grown child began an independent registered Hunter career.");
        var countries = CountryServer.data(server);
        if (countries.healthy()) ensureCountryRegistration(server, countries.state(), profile, cycle);
        data.setDirty();
    }
    /** Replay before ordinary first enrollment repairs a separately saved country ledger without changing an existing nationality. */
    public static void ensureCountryRegistration(MinecraftServer server, CountryState countries,
                                                  SocietyHunterProfile profile, long cycle) {
        var services = SocietyServices.state(server); if (services == null || countries.citizen(profile.hunterId) != null) return;
        var child = services.life().families().dependent(profile.hunterId);
        if (child == null || !child.hunterRegistered() || child.country() >= countries.config().countryCount()
                || countries.citizenCount() >= CountryState.MAX_CITIZENS) return;
        var capital = countries.country(child.country()).cities().getFirst();
        countries.enroll(child.id(), false, child.nativeOrigin(), capital.x(), capital.z(), true, profile.slrGuildId, cycle);
        countries.observe(child.id(), profile.slrGuildId, profile.status != HunterLifeStatus.DEAD && profile.status != HunterLifeStatus.RETIRED,
                idle(profile), profile.ambition, -1);
        CountryServer.data(server).setDirty();
    }
    /** Family detail is for owner/authorized family views; the ordinary Hunter directory exposes no private relationships. */
    public static List<FamilyState.View> householdViews(LifeState state, UUID parent, long cycle) {
        return state.families().children(parent).stream().map(child -> state.families().view(child.id(), cycle)).toList();
    }
    private static boolean idle(SocietyHunterProfile profile) {
        return profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested && profile.injuryDaysRemaining <= 0
                && (profile.operationalState == null || profile.operationalState == HunterOperationalState.IDLE)
                && !profile.hasIndependentWorldActivity();
    }
    private static boolean ready(MinecraftServer server) {
        return server != null && server.isSameThread() && NpcGuildBootstrap.isComplete(server)
                && HunterSocietySavedData.get(server.overworld()).isWorldAgeInitialized();
    }
}
