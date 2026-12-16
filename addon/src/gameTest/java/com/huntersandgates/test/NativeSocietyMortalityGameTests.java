package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.generation.NativeOriginalIndependentFactory;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled vacancy opportunities on the native owner, independent of loaded city chunks. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMortalityGameTests {
    @GameTest(template="empty", batch="huntersgates_mortality", timeoutTicks=80)
    public static void emptyHunterCityTracksLocalAndWorldwideCoverage(GameTestHelper helper) throws Exception {
        recovery(helper, false);
        helper.succeed();
    }

    @GameTest(template="empty", batch="huntersgates_mortality", timeoutTicks=80)
    public static void extinctHunterPopulationUsesFreshNativeVacancies(GameTestHelper helper) throws Exception {
        recovery(helper, true);
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static void recovery(GameTestHelper helper, boolean extinct) throws Exception {
        var server = helper.getLevel().getServer();
        var world = server.overworld();
        var prior = HunterSocietySavedData.get(world);
        var storage = world.getDataStorage();
        var cache = ((WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
        String key = cache.entrySet().stream().filter(e -> e.getValue() == prior).map(e -> e.getKey()).findFirst().orElseThrow();
        var clock = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
        clock.setAccessible(true);
        var data = new HunterSocietySavedData();
        var generation = (SocietyGenerationCarrier)(Object)data;
        var settings = new SocietyGenerationSettings(SocietyGenerationPlan.legacy(56), true, false, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, false);
        helper.assertTrue(generation.hg$initializeGeneration(settings), "Retain the old opt-out field for compatibility");
        ((SocietyServicesCarrier)(Object)data).hg$setServices(new SocietyServicesState());
        var region = new CountryState(56, new CountryConfig(1, 4096, 3));
        var site = region.country(0).cities().get(1);
        var field = CountryServer.class.getDeclaredField("ACTIVE");
        field.setAccessible(true);
        var countries = (Map<MinecraftServer, CountrySavedData>)field.get(null);
        var priorCountries = countries.get(server);
        var observe = CivicService.class.getDeclaredMethod("observeHunter", MinecraftServer.class,
                HunterSocietySavedData.class, CivicState.class, CountryState.class, SocietyHunterProfile.class, long.class);
        observe.setAccessible(true);
        var select = IndependentHunterWorldRuntime.class.getDeclaredMethod("selectTeam",
                List.class, Set.class, int.class, Random.class);
        select.setAccessible(true);
        try {
            countries.put(server, new CountrySavedData(region));
            storage.set(key, data);
            clock.setLong(data, 10);
            if (!data.isWorldAgeInitialized()) {
                var initialized = HunterSocietySavedData.class.getDeclaredField("worldAgeInitialized");
                initialized.setAccessible(true);
                initialized.setBoolean(data, true);
            }
            helper.assertTrue(data.isWorldAgeInitialized(), "Use the established native vacancy path");
            var life = SocietyServices.state(server).life();
            SocietyServices.state(server).autonomousTactics(true);
            var fallen = new SocietyHunterProfile(UUID.randomUUID(), null, "Memorial", "E", "Fighter");
            fallen.markIndependent();
            fallen.xp = 123456789;
            fallen.trainingSessions = 87;
            fallen.raids = 45;
            data.putHunterProfile(fallen);
            LifeService.enroll(life, fallen, 10);
            region.enroll(fallen.hunterId, false, "Test", site.x(), site.z(), true, null, 10);
            // Establish four actual casualties, so more than one local candidate can be evaluated.
            var losses = new HashSet<UUID>();
            losses.add(fallen.hunterId);
            for (int i = 1; i < 4; i++) {
                var member = new SocietyHunterProfile(UUID.randomUUID(), null, "Local " + i, "E", "Fighter");
                member.markIndependent();
                data.putHunterProfile(member);
                region.enroll(member.hunterId, false, "Test", site.x(), site.z(), true, null, 10);
                member.status = HunterLifeStatus.DEAD;
                HunterMortality.remember(data, member);
                NativeSocietyCountryBridge.reconcile(server, region, member, 10);
                losses.add(member.hunterId);
            }
            if (!extinct) {
                var survivor = new SocietyHunterProfile(UUID.randomUUID(), null, "Another city", "E", "Fighter");
                survivor.markIndependent();
                data.putHunterProfile(survivor);
                NativeSocietyCountryBridge.reconcile(server, region, survivor, 10);
            }
            fallen.status = HunterLifeStatus.DEAD;
            HunterMortality.remember(data, fallen);
            HunterMortality.remember(data, fallen);
            NativeSocietyCountryBridge.reconcile(server, region, fallen, 10);
            helper.assertTrue(life.families().dependents().isEmpty() && region.citizen(fallen.hunterId).city() == site.id()
                            && region.citizens().stream().noneMatch(c -> c.active() && c.city() == site.id())
                            && IndependentHunterPopulation.count(data) == (extinct ? 0 : 1),
                    "The established site has no living Hunters and there are no grown dependents");
            var seen = new HashSet<UUID>();
            data.allHunterProfiles().forEach(p -> seen.add(p.hunterId));
            // An old active projection must not win over the saved memorial on restart.
            fallen.status = HunterLifeStatus.ACTIVE;
            var addresses = new HashMap<UUID, Integer>();
            int firstRecruit = -1, firstLocal = -1, firstAvailable = -1, firstContract = -1, firstTeam = -1;
            for (int day = 1; day <= 7; day++) {
                data = reload(data, world.registryAccess());
                storage.set(key, data);
                region = CountryState.restore(region.save());
                countries.put(server, new CountrySavedData(region));
                clock.setLong(data, 10L + day);
                life = SocietyServices.state(server).life();
                helper.assertTrue(NativeTacticalReadiness.enabled(server, data),
                        "Retain the established world and native tactical checks");
                for (UUID id : losses) {
                    helper.assertTrue(data.getHunterProfile(id).status == HunterLifeStatus.DEAD && life.person(id).dead()
                                    && !region.citizen(id).active(), "Saved casualty cannot return as a recruit");
                }
                for (var entry : addresses.entrySet()) {
                    var recruit = data.getHunterProfile(entry.getKey());
                    var saved = region.citizen(entry.getKey());
                    long changes = region.changes();
                    NativeOriginalIndependentFactory.register(data, recruit);
                    helper.assertTrue(region.changes() == changes && saved.city() == entry.getValue()
                                    && saved.physicalCountry() == -1 && recruit.raids == 0 && recruit.trainingSessions == 0,
                            "A replay after restart cannot assign a second address, journey or progression");
                }
                var original = data.getHunterProfile(fallen.hunterId);
                helper.assertTrue(original.status == HunterLifeStatus.DEAD && life.person(fallen.hunterId).dead()
                                && life.person(fallen.hunterId).memories().stream().filter(m -> m.kind().equals("MEMORIAL")).count() == 1
                                && !((SocietyGenerationCarrier)(Object)data).hg$getGenerationSnapshot().settings().permanentNpcDeaths(),
                        "A recorded death stays terminal after reload even with the legacy toggle disabled");
                data.putHunterProfile(new SocietyHunterProfile(fallen.hunterId, null, "Stale replay", "E", "Fighter"));
                helper.assertTrue(data.getHunterProfile(fallen.hunterId) == original && original.xp == 123456789,
                        "Same-ID registration cannot replace the deceased");
                int before = IndependentHunterPopulation.count(data);
                CountryServer.data(server).setDirty(false);
                var report = IndependentHunterPopulation.ensureBatch(world, data, 1);
                int created = 0;
                int available = 0, contracts = 0;
                var offers = new ArrayList<SocietyHunterProfile>();
                var candidates = new ArrayList<SocietyHunterProfile>();
                var civic = SocietyServices.state(server).civic();
                for (var profile : data.allHunterProfiles()) {
                    if (seen.add(profile.hunterId)) {
                        created++;
                        helper.assertTrue(profile.isIndependent() && profile.trainingSessions == 0 && profile.raids == 0
                                        && profile.xp != 123456789 && profile.status != HunterLifeStatus.DEAD,
                                "The native vacancy factory creates a distinct untrained Hunter");
                        if (addresses.size() < losses.size()) {
                            var assigned = region.citizen(profile.hunterId);
                            helper.assertTrue(assigned != null && assigned.city() == site.id()
                                            && assigned.physicalCountry() == -1 && !profile.presenceAnchored
                                            && profile.presenceEntityId == null && CountryServer.data(server).isDirty(),
                                    "The registration callback must cover the loss before the ordinary sweep");
                        }
                        LifeService.enroll(life, profile, 10L + day);
                    }
                    NativeSocietyCountryBridge.reconcile(server, region, profile, 10L + day);
                    var citizen = region.citizen(profile.hunterId);
                    if (citizen.active() && citizen.city() == site.id()) {
                        addresses.putIfAbsent(profile.hunterId, citizen.city());
                        observe.invoke(null, server, data, civic, region, profile, 10L + day);
                        var license = civic.registration(profile.hunterId);
                        if (!citizen.available() || !profile.isAvailable() || !profile.isIndependent()
                                || !LifeService.permitsCombat(profile)) continue;
                        available++;
                        if (license == null || license.status() != CivicState.LicenseStatus.ACTIVE
                                || license.country() != citizen.residence()
                                || !civic.authorize(profile.hunterId, citizen.residence(), region, false, 10L + day).allowed())
                            continue;
                        if (profile.isAvailableForPublicContract(world.getGameTime())) {
                            contracts++;
                            offers.add(profile);
                        }
                        candidates.add(profile);
                    }
                }
                int count = IndependentHunterPopulation.count(data);
                long local = region.citizens().stream().filter(c -> c.active() && c.city() == site.id()).count();
                helper.assertTrue(created == report.created() && created <= 1 && count == before + created
                                && count <= IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS
                                && data.allHunterProfiles().size() == seen.size() && region.citizenCount() == seen.size()
                                && life.families().dependents().isEmpty(), "No duplicate registration or quota overrun");
                if (created > 0 && firstRecruit < 0) firstRecruit = day;
                if (local > 0 && firstLocal < 0) firstLocal = day;
                helper.assertTrue(local == Math.min(losses.size(), count - (extinct ? 0 : 1))
                                && local == addresses.size(), "No double enrollment or excess local recovery");
                if (available > 0 && firstAvailable < 0) firstAvailable = day;
                if (contracts > 0 && firstContract < 0) firstContract = day;
                var shortage=com.huntersandgates.society.raid.NativeRaidRecruitment.independentEShortage(
                        offers,java.util.Set.of());
                com.mojang.logging.LogUtils.getLogger().info("HG_E_SUPPLY extinct={} day={} created={} local={} contracts={} {}",
                        extinct,day,created,local,contracts,shortage);
                boolean team = false;
                int selectedSize = 0;
                long beforeSelection=candidates.stream().mapToLong(p->p.power).sum();
                if (!candidates.isEmpty()) {
                    var selected = (List<SocietyHunterProfile>)select.invoke(null, new ArrayList<>(candidates),
                            new HashSet<UUID>(), 1, new Random(1));
                    helper.assertTrue(selected != null, "Native selection must return a party or an empty list");
                    selectedSize = selected.size();
                    var distinct = new HashSet<UUID>();
                    long strength = 0;
                    for (var member : selected) {
                        helper.assertTrue(candidates.contains(member) && distinct.add(member.hunterId)
                                        && member.raids == 0 && civic.registration(member.hunterId).raids() == 0,
                                "Selection uses distinct available local Hunters without awarding a raid");
                        strength += member.power;
                    }
                    team = !selected.isEmpty() && strength >= HunterProgressionRules.gateTeamPower(1)
                            && LifeService.partyCompatible(selected)
                            && NativeTacticalReadiness.approveIndependent(selected, 1);
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_TEAM_DETAIL extinct={} day={} power={} minimum={} compatible={} tactical={} selected={} candidates={}",
                            extinct,day,strength,HunterProgressionRules.gateTeamPower(1),
                            !selected.isEmpty() && LifeService.partyCompatible(selected),
                            !selected.isEmpty() && NativeTacticalReadiness.approveIndependent(selected,1),
                            selected.stream().map(p->p.hunterClass+":"+p.power+":"+p.combatFatigue).toList(),
                            candidates.stream().map(p->p.hunterClass+":"+p.power+":"+p.combatFatigue).toList());
                    var review=NativeSocietyPartyChecks.inspect(candidates, java.util.Set.of(), 1, selected);
                    com.mojang.logging.LogUtils.getLogger().info("HG_PARTY_CHECK phase=recovery extinct={} day={} before={} ranks={} selectedRanks={} {}",
                            extinct,day,beforeSelection,candidates.stream().map(p->p.rank+":"+p.power+":"+p.powerCeiling+":"+p.status).toList(),
                            selected.stream().map(p->p.rank+":"+p.power).toList(), review);
                    helper.assertTrue(review.result()!=NativeSocietyPartyChecks.Result.INVALID_SELECTION &&
                                    team==(review.result()==NativeSocietyPartyChecks.Result.READY),
                            "Independent diagnostic must agree with original strength, compatibility and tactical readiness");
                    if (team && firstTeam < 0) firstTeam = day;
                }
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_HUNTER_RECOVERY extinct={} day={} new={} independent={} city={} available={} contracts={} selected={} team={} "
                                + "firstRecruit={} firstLocal={} firstAvailable={} firstContract={} firstTeam={}",
                        extinct, day, created, count, local, available, contracts, selectedSize, team,
                        firstRecruit, firstLocal, firstAvailable, firstContract, firstTeam);
            }
            helper.assertTrue(firstRecruit > 0 && firstLocal == firstRecruit,
                    "A real independent vacancy should cover the depleted city without a surviving parent");
            helper.assertTrue(firstContract > 0, "Observe a local licensed public-contract candidate");
            helper.assertTrue(firstTeam > 0, "Observe a compatible native party with rank-one Gate strength");
        } finally {
            if (priorCountries == null) countries.remove(server);
            else countries.put(server, priorCountries);
            storage.set(key, prior);
            SocietyServices.nativeData(server);
        }
    }

    private static HunterSocietySavedData reload(HunterSocietySavedData data, HolderLookup.Provider registries) throws Exception {
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        return (HunterSocietySavedData)load.invoke(null, data.save(new CompoundTag(), registries), registries);
    }
}
