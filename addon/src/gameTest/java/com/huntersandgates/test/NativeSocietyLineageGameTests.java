package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.life.FamilyState;
import com.huntersandgates.society.life.LifeFamilyService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterNameGenerator;
import com.nexshey.huntersociety.hunter.HunterStateManager;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.lang.reflect.Field;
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
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyLineageGameTests {
    private static final String BATCH = "huntersgates_society_family";
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void actualHouseholdCarePaysNativeMoneyAndSurvivingParentBecomesGuardian(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var parents = f.parents(); long money = parents.get(0).marketGold + parents.get(1).marketGold;
            var child = f.welcome(parents);
            helper.assertTrue(child != null && child.supportedDays() == 1 && child.spentGold() == 1
                            && parents.get(0).marketGold + parents.get(1).marketGold == money - 1
                            && f.data.getHunterProfile(child.id()) == null,
                    "An established household pays a real daily expense without creating a native combat child or a child wallet");
            var firstGuardian = f.data.getHunterProfile(child.guardian());
            HunterStateManager.markDead(firstGuardian, f.data.getSimulationCycle(), 0, "fixture", "fixture", "fixture", "fixture");
            long next = f.data.getSimulationCycle() + 1; f.cycle(next);
            LifeFamilyService.advance(f.server, f.data, f.life, next, 4);
            var surviving = parents.stream().filter(p -> p != firstGuardian).findFirst().orElseThrow();
            helper.assertTrue(child.guardian().equals(surviving.hunterId) && child.supportedDays() == 2,
                    "Actual native death transfers care to the surviving adult parent");
            long after = surviving.marketGold;
            LifeFamilyService.advance(f.server, f.data, f.life, next, 4);
            helper.assertTrue(surviving.marketGold == after && child.supportedDays() == 2,
                    "Repeated ticks on the same native cycle cannot charge a household again");
            var restored = f.restore(helper);
            var family = ((SocietyServicesCarrier) (Object) restored).hg$getServices().life().families().dependent(child.id());
            helper.assertTrue(family.guardian().equals(surviving.hunterId) && family.spentGold() == 2
                            && restored.getHunterProfile(surviving.hunterId).marketGold == after,
                    "Real native save/load persists the dependent, new guardian, payment checkpoint and native money together");
        }
        helper.succeed();
    }
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void grownChildUsesOneRealNativePopulationVacancyWithTheSameIdentity(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var parents = f.parents(); var child = f.welcome(parents); UUID identity = child.id();
            f.cycle(child.adulthoodCycle());
            int fullCount = f.data.allHunterProfiles().size();
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            helper.assertTrue(f.data.allHunterProfiles().size() == fullCount && !child.hunterRegistered(),
                    "Coming of age alone cannot create an extra native Hunter while its native population is full");
            for (var profile : f.data.allHunterProfiles()) {
                if (IndependentHunterPopulation.count(f.data) <= IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS - 1) break;
                if (!parents.contains(profile) && profile.isIndependent() && profile.status != HunterLifeStatus.DEAD
                        && profile.status != HunterLifeStatus.RETIRED) {
                    f.statuses.put(profile, profile.status); profile.status = HunterLifeStatus.RETIRED;
                }
            }
            helper.assertTrue(IndependentHunterPopulation.count(f.data) == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS - 1,
                    "Fixture exposes exactly one ordinary native replacement slot");
            parents.forEach(p -> { p.xp = 123456789; p.trainingSessions = 99; p.mainWeaponId = "minecraft:netherite_sword"; });
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            var grown = f.data.getHunterProfile(identity);
            helper.assertTrue(grown != null && child.hunterRegistered() && grown.hunterId.equals(identity) && grown.name.equals(child.name())
                            && f.data.allHunterProfiles().size() == fullCount + 1
                            && IndependentHunterPopulation.count(f.data) == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS,
                    "The exact native vacancy factory registers the existing grown child's UUID once and retains its own population cap");
            helper.assertTrue(grown.trainingSessions == 0 && grown.raids == 0 && grown.xp != 123456789
                            && !"minecraft:netherite_sword".equals(grown.mainWeaponId) && f.life.ageYears(identity, f.data.getSimulationCycle()) == 18,
                    "The replacement receives fresh native progression and equipment, never inherited parental XP or gear");
            helper.assertTrue(CountryServer.data(f.server).state().citizen(identity).nationality() == child.country(),
                    "The family country survives awakening without rerolling the dependent's origin");
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            helper.assertTrue(f.data.allHunterProfiles().size() == fullCount + 1, "A repeated native fill cannot register or duplicate that child again");
            var restored = f.restore(helper);
            helper.assertTrue(restored.getHunterProfile(identity) != null
                            && ((SocietyServicesCarrier) (Object) restored).hg$getServices().life().families().dependent(identity).hunterRegistered(),
                    "Native and lineage identity survive the actual shared save/load transaction");
        }
        helper.succeed();
    }
    private static final class Fixture implements AutoCloseable {
        final MinecraftServer server; final HunterSocietySavedData data; final SocietyServicesCarrier carrier;
        final SocietyServicesState prior; final Tag quarantine; final LifeState life; final long originalCycle;
        final Map<MinecraftServer, CountrySavedData> countryCache; final CountrySavedData countries;
        final Set<UUID> originalIds = new HashSet<>(); final Map<SocietyHunterProfile, HunterLifeStatus> statuses = new HashMap<>();
        final Field cycleField;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper) throws Exception {
            server = helper.getLevel().getServer(); data = HunterSocietySavedData.get(server.overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
            helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(), "Native bootstrap completed");
            IndependentHunterPopulation.ensure(server.overworld(), data);
            data.allHunterProfiles().forEach(p -> originalIds.add(p.hunterId));
            originalCycle = data.getSimulationCycle(); cycleField = HunterSocietySavedData.class.getDeclaredField("simulationCycle"); cycleField.setAccessible(true);
            carrier = (SocietyServicesCarrier) (Object) data; prior = carrier.hg$getServices(); quarantine = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            life = carrier.hg$getServices().life(); life.settings(false, true); life.families().configure(true, 8);
            countries = CountryServer.data(server); Field field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) field.get(null);
            countryCache.put(server, new CountrySavedData(new CountryState(server.overworld().getSeed(), CountryConfig.defaults())));
        }
        void cycle(long cycle) throws Exception { cycleField.setLong(data, cycle); }
        List<SocietyHunterProfile> parents() {
            long nativeSeed = server.overworld().getSeed() ^ 5282234477442321988L
                    ^ Long.rotateLeft(420L * -7046029254386353131L, 17);
            String origin = HunterNameGenerator.rollCountry(new Random(nativeSeed));
            var first = parent("Family parent one", origin); var second = parent("Family parent two", origin);
            for (int i = 0; i < 14; i++) HunterLifeSimulation.recordRaidProfiles(List.of(first.hunterId, second.hunterId), data, 1, true, new Random(i), false);
            return List.of(first, second);
        }
        SocietyHunterProfile parent(String name, String origin) {
            var p = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", "Fighter");
            p.level = 20; p.marketGold = 500; p.loyalty = 70; p.country = origin; p.markIndependent(); data.putHunterProfile(p);
            life.enroll(p.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Family", false, 24, true, originalCycle, 0, 0);
            life.observe(p.hunterId, originalCycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            var country = CountryServer.data(server).state(); var city = country.country(0).cities().getFirst();
            country.enroll(p.hunterId, false, origin, city.x(), city.z(), true, null, originalCycle);
            return p;
        }
        FamilyState.Dependent welcome(List<SocietyHunterProfile> parents) throws Exception {
            long birth = originalCycle + 8;
            if (Math.floorMod(parents.get(0).hunterId.getMostSignificantBits() ^ parents.get(1).hunterId.getLeastSignificantBits() ^ birth, 4) == 0) birth++;
            cycle(birth);
            UUID child = LifeFamilyService.welcomeChild(server, data, life, parents.get(0), parents.get(1), birth);
            if (child == null) throw new AssertionError("Actual established household should welcome a dependent");
            return life.families().dependent(child);
        }
        HunterSocietySavedData restore(GameTestHelper helper) throws Exception {
            CompoundTag tag = data.save(new CompoundTag(), helper.getLevel().registryAccess());
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
            return (HunterSocietySavedData) load.invoke(null, tag, helper.getLevel().registryAccess());
        }
        @Override public void close() throws Exception {
            data.allHunterProfiles().removeIf(p -> !originalIds.contains(p.hunterId)); statuses.forEach((p, status) -> p.status = status);
            cycle(originalCycle); countryCache.put(server, countries);
            carrier.hg$setServices(prior); carrier.hg$setQuarantinedServices(quarantine); data.setDirty();
        }
    }
}
