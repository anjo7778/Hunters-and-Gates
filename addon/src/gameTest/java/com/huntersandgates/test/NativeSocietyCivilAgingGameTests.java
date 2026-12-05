package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.life.CivilAgeFraction;
import com.huntersandgates.society.life.CivilAgingServer;
import com.huntersandgates.society.life.CivilAgingState;
import com.huntersandgates.society.life.FamilyState;
import com.huntersandgates.society.life.LifeFamilyService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterNameGenerator;
import com.nexshey.huntersociety.hunter.HunterStateManager;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Actual native ticks, authenticated owner controls, funded care and original
 * Society file storage. The separate vacancy case discloses an already-adult
 * legacy prerequisite; it does not claim to have simulated historical years.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCivilAgingGameTests {
    private static final LivingTimeSettings FAST = new LivingTimeSettings(true, 1, 1, 1, 1);

    @GameTest(template = "empty", batch = "huntersgates_civil_aging_ticks", timeoutTicks = 800)
    public static void actualOwnerClockCarePauseAndNativeReopenPreserveOriginalAges(GameTestHelper helper) throws Exception {
        Fixture f = new Fixture(helper, false); afterTest(helper, f);
        long cycle = f.data.getSimulationCycle(); long funds = f.parents.stream().mapToLong(p -> p.marketGold).sum();
        LifeFamilyService.advance(f.server, f.data, f.life(), cycle, 4);
        helper.assertTrue(f.child().supportedDays() == 1 && f.child().spentGold() == 1
                        && f.parents.stream().mapToLong(p -> p.marketGold).sum() == funds - 1,
                "Original family care spends one real native parent gold, without a child wallet or combat profile");
        long paid = f.parents.stream().mapToLong(p -> p.marketGold).sum();
        LifeFamilyService.advance(f.server, f.data, f.life(), cycle, 4);
        helper.assertTrue(f.parents.stream().mapToLong(p -> p.marketGold).sum() == paid,
                "Repeated original work on the same Society cycle cannot charge care again");

        var witness = f.parent("Native status witness", f.origin);
        helper.assertTrue(HunterStateManager.markDead(witness, cycle, f.server.overworld().getGameTime(),
                        "civil_fixture", "Original native status prerequisite", "", ""), "The original native death owner records the prerequisite");
        var blocked = CivilAgingServer.configure(f.owner.player.createCommandSourceStack(), CivilAgingServer.Action.ADOPT);
        helper.assertTrue(!blocked.ok() && blocked.message().contains("death/retirement") && f.life().civilAging() == null,
                "Adoption refuses a biography that has not yet observed its actual original native death");
        try (var visitor = TestHunters.unawakened(helper)) {
            helper.assertTrue(!CivilAgingServer.configure(visitor.player.createCommandSourceStack(), CivilAgingServer.Action.ADOPT).ok()
                            && f.life().civilAging() == null,
                    "A different real player component cannot adopt world aging");
        }
        await(helper, 500, () -> {
            try {
                if (f.life().backlog() != 0 || f.life().families().nextWork() != null || !f.life().person(witness.hunterId).dead()) return false;
                var before = f.profiles();
                boolean adopted = f.command("hunterage adopt") == 1;
                if (adopted) helper.assertTrue(before.equals(f.profiles()),
                        "Actual owner adoption changes no native XP, rank, money, equipment, injury or death fields");
                return adopted;
            } catch (Exception failure) { throw new IllegalStateException(failure); }
        }, () -> {
            helper.assertTrue(f.life().person(witness.hunterId).dead() && f.aging().age(witness.hunterId).deceased(),
                    "Ordinary native life work settled the original death before adoption froze that chronology");
            helper.assertTrue(f.data.getSimulationCycle() >= cycle && !f.cycleReplaced,
                    "The tick fixture never rewrites or advances the original Society cycle itself");
            var start = LivingTimeServer.status(f.server); long gameTime = f.server.overworld().getGameTime();
            CivilAgeFraction initial = f.aging().exactYears(f.childId); UUID adoption = f.aging().adoption();
            var deadAge = f.aging().exactYears(witness.hunterId);
            f.afterNativeTicks(12, () -> {
                var now = LivingTimeServer.status(f.server);
                var expectedAge = initial.add(days(start.position().advance(12, start.settings())).subtract(days(start.position())).divide(365));
                f.observe("advancing", witness.hunterId, expectedAge, deadAge);
                helper.assertTrue(f.server.overworld().getGameTime() == gameTime + 12 && !now.paused()
                                && now.position().equals(start.position().advance(12, start.settings())),
                        "Twelve genuine native level ticks advance the original selected calendar exactly");
                CivilAgeFraction elapsed = days(now.position()).subtract(days(start.position()));
                helper.assertTrue(f.aging().exactYears(f.childId).equals(initial.add(elapsed.divide(365))),
                        "Civil chronology follows the exact committed calendar progress consumed by the original production Post handler");
                String beforeRead = f.life().toJson();
                helper.assertTrue(f.command("hunterage status") == 1 && f.life().toJson().equals(beforeRead),
                        "The registered status command cannot create age, life history or an adoption");
                f.assertPhone();
                var reopened = disk(helper, f.data); var restored = ((SocietyServicesCarrier) (Object) reopened).hg$getServices();
                helper.assertTrue(restored != null && restored.life().toJson().equals(f.life().toJson())
                                && restored.life().families().dependent(f.childId).id().equals(f.childId)
                                && reopened.getHunterProfile(f.childId) == null,
                        "Fresh native file storage reopens the complete original life/family owner and exact same civil identity");
                f.carrier.hg$setServices(restored); f.data.setDirty();
                helper.assertTrue(f.command("hunterage pause") == 1, "The actual owner pauses the existing chronology");
                var pausedAge = f.aging().exactYears(f.childId); var pausedDays = f.aging().acceptedDays();
                var pauseClock = LivingTimeServer.status(f.server);
                f.afterNativeTicks(12, () -> {
                    f.observe("paused", witness.hunterId, pausedAge, deadAge);
                    helper.assertTrue(f.aging().exactYears(f.childId).equals(pausedAge) && f.aging().acceptedDays().equals(pausedDays)
                                    && LivingTimeServer.status(f.server).position().equals(pauseClock.position().advance(12, pauseClock.settings())),
                            "Original clock ticks continue while disabled aging consumes its checkpoint without banked age");
                    var pausedReload = ((SocietyServicesCarrier) (Object) disk(helper, f.data)).hg$getServices();
                    helper.assertTrue(pausedReload != null && !pausedReload.life().civilAging().enabled()
                                    && pausedReload.life().civilAging().exactYears(f.childId).equals(pausedAge),
                            "A native file reopen preserves the disabled consumer and earned fractional age");
                    f.carrier.hg$setServices(pausedReload); f.data.setDirty();
                    helper.assertTrue(f.command("hunterage resume") == 1, "The actual owner resumes only prospective chronology");
                    var resumeClock = LivingTimeServer.status(f.server); var resumeAge = f.aging().exactYears(f.childId);
                    f.afterNativeTicks(12, () -> {
                        var current = LivingTimeServer.status(f.server);
                        var resumedExpected = resumeAge.add(days(resumeClock.position().advance(12, resumeClock.settings()))
                                .subtract(days(resumeClock.position())).divide(365));
                        f.observe("resumed", witness.hunterId, resumedExpected, deadAge);
                        helper.assertTrue(current.position().equals(resumeClock.position().advance(12, resumeClock.settings())),
                                "Twelve genuine post-reload ticks advance the unchanged native calendar exactly");
                        helper.assertTrue(f.aging().exactYears(f.childId).equals(resumeAge.add(days(current.position()).subtract(days(resumeClock.position())).divide(365)))
                                        && f.aging().adoption().equals(adoption),
                                "Actual post-reload ticks use the same adoption and cannot bank the disabled interval");
                        CivilAgeFraction earned = f.aging().exactYears(f.childId);
                        helper.assertTrue(f.command("hunterclock disable") == 1, "Original owner relinquishes the solar provider before a declared discontinuity");
                        f.server.overworld().setDayTime(Math.addExact(f.server.overworld().getDayTime(), 365L * 24_000));
                        helper.assertTrue(f.command("hunterclock enable") == 1, "Original owner creates a new calendar epoch after the disclosed solar edit");
                        f.afterNativeTicks(2, () -> {
                            f.observe("epoch_changed", witness.hunterId, null, deadAge);
                            helper.assertTrue(f.aging().lastExclusion() == CivilAgingState.Status.CLOCK_CHANGED
                                            && f.aging().exactYears(f.childId).subtract(earned).compareTo(CivilAgeFraction.of(1, 365)) < 0
                                            && f.aging().adoption().equals(adoption),
                                    "A real new clock epoch excludes the unobserved year instead of manufacturing age or historical birthdays");
                            helper.assertTrue(f.life().person(f.parents.get(0).hunterId).memories().stream()
                                            .noneMatch(memory -> memory.kind().equals("BIRTHDAY") && f.childId.equals(memory.other())),
                                    "Adoption, reload and discontinuity do not fabricate a child birthday");
                            // Native GameTestInfo dispatches pass listeners only
                            // inside its own tick, not from a server Post event.
                            helper.runAfterDelay(1, () -> {
                                System.out.println("HG_CIVIL_AGING_NATIVE child=" + f.childId + " adoption=" + adoption
                                        + " actualObservedTicks=38 originalCycleUntouched=true careGold=1 nativeDiskReopens=2 disabledExcluded=true epochExcluded=true");
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /** Already-adult legacy age is a disclosed prerequisite; no historical ticks are claimed. */
    @GameTest(template = "empty", batch = "huntersgates_civil_aging_vacancy", timeoutTicks = 100)
    public static void adoptedLegacyAdultUsesOriginalNativeVacancyAndKeepsStrictProofThroughDiskReopen(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper, true)) {
            long adultCycle = f.child().adulthoodCycle(); f.legacyCycle(adultCycle);
            helper.assertTrue(f.child().age(adultCycle) == 18 && f.life().civilAging() == null,
                    "Declared legacy prerequisite: this existing civil identity already earned age eighteen under its frozen original cycle rate");
            var before = f.profiles();
            helper.assertTrue(f.command("hunterage adopt") == 1 && before.equals(f.profiles()),
                    "The owner adopts the exact already-earned age without changing any original Hunter resource or status");
            helper.assertTrue(f.aging().exactYears(f.childId).equals(CivilAgeFraction.of(18))
                            && f.life().families().observeBirthdayTransition(f.childId, adultCycle) == null,
                    "Adoption preserves the adult prerequisite and does not invent a retrospective coming-of-age event");
            int originalCount = f.data.allHunterProfiles().size();
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            helper.assertTrue(f.data.getHunterProfile(f.childId) == null && f.data.allHunterProfiles().size() == originalCount,
                    "A full original population cannot mint an extra Hunter merely because an adopted age is adult");
            for (var profile : f.data.allHunterProfiles()) {
                if (IndependentHunterPopulation.count(f.data) <= IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS - 1) break;
                if (!f.parents.contains(profile) && profile.isIndependent() && profile.status != HunterLifeStatus.DEAD && profile.status != HunterLifeStatus.RETIRED) {
                    f.statuses.put(profile, profile.status); profile.status = HunterLifeStatus.RETIRED;
                }
            }
            helper.assertTrue(IndependentHunterPopulation.count(f.data) == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS - 1,
                    "Declared native prerequisite exposes exactly one original replacement vacancy");
            f.parents.forEach(parent -> { parent.xp = 123_456_789; parent.trainingSessions = 99; parent.mainWeaponId = "minecraft:netherite_sword"; });
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            var grown = f.data.getHunterProfile(f.childId);
            helper.assertTrue(grown != null && grown.hunterId.equals(f.childId) && grown.name.equals(f.child().name())
                            && f.child().hunterRegistered() && f.data.allHunterProfiles().size() == originalCount + 1
                            && IndependentHunterPopulation.count(f.data) == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS,
                    "The real original vacancy factory and final registration callback admit this same civil UUID exactly once");
            helper.assertTrue(grown.trainingSessions == 0 && grown.raids == 0 && grown.xp != 123_456_789
                            && !"minecraft:netherite_sword".equals(grown.mainWeaponId)
                            && f.aging().exactYears(f.childId).equals(CivilAgeFraction.of(18)),
                    "The original new Hunter receives no inherited XP/equipment and keeps its independent exact chronology");
            IndependentHunterPopulation.ensureBatch(f.server.overworld(), f.data, 1);
            helper.assertTrue(f.data.allHunterProfiles().size() == originalCount + 1, "Repeated original filling cannot duplicate the civil identity");
            var reopened = disk(helper, f.data); var loaded = ((SocietyServicesCarrier) (Object) reopened).hg$getServices();
            helper.assertTrue(loaded != null && loaded.life().toJson().equals(f.life().toJson())
                            && reopened.getHunterProfile(f.childId) != null && loaded.life().families().dependent(f.childId).hunterRegistered(),
                    "Original native files retain the same registered Hunter, family identity and issued adulthood-eligibility witness");

            CompoundTag raw = reopened.save(new CompoundTag(), helper.getLevel().registryAccess());
            CompoundTag envelope = raw.getCompound(SocietyServicesStorage.TAG_KEY);
            var life = JsonParser.parseString(new String(envelope.getByteArray("life"), StandardCharsets.UTF_8)).getAsJsonObject();
            var dependent = life.getAsJsonObject("families").getAsJsonArray("dependents").get(0).getAsJsonObject();
            dependent.getAsJsonObject("civil").getAsJsonObject("awakening").addProperty("schema", 99);
            envelope.putByteArray("life", life.toString().getBytes(StandardCharsets.UTF_8)); CompoundTag expectedRaw = envelope.copy();
            var quarantined = load(raw, helper.getLevel().registryAccess());
            helper.assertTrue(((SocietyServicesCarrier) (Object) quarantined).hg$getServices() == null
                            && expectedRaw.equals(((SocietyServicesCarrier) (Object) quarantined).hg$getQuarantinedServices()),
                    "A future family proof quarantines the complete original services bytes instead of falling back to legacy age");
            var reread = disk(helper, quarantined);
            helper.assertTrue(expectedRaw.equals(reread.save(new CompoundTag(), helper.getLevel().registryAccess()).get(SocietyServicesStorage.TAG_KEY)),
                    "Even an explicit native file rewrite/reopen preserves the exact quarantined original envelope");
            System.out.println("HG_CIVIL_AGING_VACANCY child=" + f.childId + " prerequisite=alreadyAdultLegacy"
                    + " historicalTicksClaimed=0 originalVacancies=1 originalNativeRegistration=true duplicateRegistration=false nativeDiskReopen=true rawQuarantineExact=true");
        }
        helper.succeed();
    }

    private static CivilAgeFraction days(CalendarPosition point) {
        BigInteger units = BigInteger.valueOf(point.solarDay()).multiply(BigInteger.valueOf(24_000)).add(BigInteger.valueOf(point.phase().start()));
        return new CivilAgeFraction(units.multiply(point.denominator()).add(point.numerator().multiply(BigInteger.valueOf(point.phase().span()))),
                point.denominator().multiply(BigInteger.valueOf(24_000)));
    }
    @FunctionalInterface private interface Checked { void run() throws Exception; }
    private static void checked(Checked action) { try { action.run(); } catch (Exception failure) { throw new IllegalStateException(failure); } }
    private static void await(GameTestHelper helper, int remaining, BooleanSupplier ready, Checked action) {
        if (ready.getAsBoolean()) { checked(action); return; }
        helper.assertTrue(remaining > 0, "Original native life work did not settle for owner adoption within its bounded fixture wait");
        helper.runAfterDelay(1, () -> await(helper, remaining - 1, ready, action));
    }
    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true); return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
    @SuppressWarnings("unchecked") private static HunterSocietySavedData disk(GameTestHelper helper, HunterSocietySavedData owner) throws Exception {
        Path directory = Files.createTempDirectory("hg-native-civil-age-");
        try {
            var registries = helper.getLevel().registryAccess();
            var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            owner.setDirty(); writer.set("hunter_society", owner); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            var reopened = reader.get(factory, "hunter_society");
            helper.assertTrue(Files.isRegularFile(directory.resolve("hunter_society.dat")) && reopened != null
                            && reopened.getSimulationCycle() == owner.getSimulationCycle(),
                    "The original native factory reopens an actual written file at the same original Society cycle");
            return reopened;
        } finally {
            IOUtilities.waitUntilIOWorkerComplete();
            try (var paths = Files.walk(directory)) { for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path); }
        }
    }
    private static void afterTest(GameTestHelper helper, Fixture fixture) {
        helper.testInfo.addListener(new GameTestListener() {
            private void close() { checked(fixture::close); }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo oldInfo, GameTestInfo next, GameTestRunner runner) { close(); }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper; final MinecraftServer server; final HunterSocietySavedData data; final SocietyServicesCarrier carrier;
        final SocietyServicesState prior; final Tag quarantine; final TestHunters owner; final GameProfile previousOwner;
        final LivingTimeSettings previousClock; final long previousDay, originalCycle; final float previousFraction; final boolean previousDaylight;
        final Map<MinecraftServer, CountrySavedData> countryCache; final CountrySavedData countries;
        final Set<UUID> originalIds = new HashSet<>(); final Map<SocietyHunterProfile, HunterLifeStatus> statuses = new HashMap<>();
        final List<SocietyHunterProfile> parents = new ArrayList<>(); final UUID childId; final String origin;
        final List<Consumer<ServerTickEvent.Post>> tickObservers = new ArrayList<>();
        boolean cycleReplaced, closed;

        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper, boolean seeksAwakening) throws Exception {
            this.helper = helper; server = helper.getLevel().getServer(); data = HunterSocietySavedData.get(server.overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(server);
            for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
            helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized() && data.getInitialWorldDay() == -1,
                    "The original Society initialization settled without writing its completion flags");
            IndependentHunterPopulation.ensure(server.overworld(), data);
            data.allHunterProfiles().forEach(profile -> originalIds.add(profile.hunterId)); originalCycle = data.getSimulationCycle();
            carrier = (SocietyServicesCarrier) (Object) data; prior = carrier.hg$getServices(); quarantine = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            life().settings(false, false); life().families().configure(true, seeksAwakening ? 8 : 120);
            countries = CountryServer.data(server); Field cache = CountryServer.class.getDeclaredField("ACTIVE"); cache.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) cache.get(null);
            countryCache.put(server, new CountrySavedData(new CountryState(server.overworld().getSeed(), CountryConfig.defaults())));
            long nativeSeed = server.overworld().getSeed() ^ 5282234477442321988L
                    ^ Long.rotateLeft((long) IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS * -7046029254386353131L, 17);
            origin = HunterNameGenerator.rollCountry(new java.util.Random(nativeSeed));
            parents.add(parent("Civil parent one", origin)); parents.add(parent("Civil parent two", origin));
            // Authored original family-record prerequisite, not a claim that a
            // household courtship/adoption was simulated by this clock test.
            var child = life().families().welcome(parents.get(0).hunterId, parents.get(1).hunterId, originalCycle,
                    "Civil dependent " + parents.get(0).hunterId.toString().substring(0, 8), 0, origin, seeksAwakening);
            helper.assertTrue(child != null && data.getHunterProfile(child.id()) == null, "Original dependent exists without a combat profile");
            childId = child.id();
            var clock = LivingTimeServer.status(server);
            helper.assertTrue(clock.healthy() && !clock.enabled(), "Isolated owner-clock fixture begins with the original clock disabled");
            previousClock = clock.settings(); previousDay = server.overworld().getDayTime(); previousFraction = server.overworld().getDayTimeFraction();
            previousDaylight = server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
            owner = TestHunters.unawakened(helper); previousOwner = server.getSingleplayerProfile(); server.setSingleplayerProfile(owner.player.getGameProfile());
            server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
            var applied = LivingTimeServer.apply(owner.player, clock.settingsRevision(), FAST);
            helper.assertTrue(applied.code().equals("applied"), "Original integrated owner enables supported one-minute phases for this fixture");
        }
        LifeState life() { return carrier.hg$getServices().life(); }
        FamilyState.Dependent child() { return life().families().dependent(childId); }
        CivilAgingState aging() { return life().civilAging(); }
        /**
         * GameTest callbacks run during tickChildren, before the real production
         * Post handler. The pinned event bus appends same-priority registrations,
         * so this later LOWEST observer sees that handler's completed checkpoint.
         * Counting actual game time also avoids GameTest scheduler phase offsets.
         */
        void afterNativeTicks(int ticks, Checked action) {
            if (ticks < 1) throw new IllegalArgumentException("A native observation requires elapsed ticks");
            long target = Math.addExact(server.overworld().getGameTime(), ticks);
            class Observation implements Consumer<ServerTickEvent.Post> {
                @Override public void accept(ServerTickEvent.Post event) {
                    if (event.getServer() != server || closed || server.overworld().getGameTime() < target) return;
                    NeoForge.EVENT_BUS.unregister(this); tickObservers.remove(this);
                    try {
                        helper.assertTrue(server.overworld().getGameTime() == target,
                                "The native Post observation occurs after exactly " + ticks + " actual level ticks");
                        action.run();
                    } catch (Throwable failure) {
                        // Failure listeners and cleanup need the same native
                        // GameTest tick dispatch as successful completion.
                        helper.runAfterDelay(1, () -> helper.testInfo.fail(failure));
                    }
                }
            }
            var observation = new Observation(); tickObservers.add(observation);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, observation);
        }
        void observe(String phase, UUID deceased, CivilAgeFraction expectedChild, CivilAgeFraction expectedDead) {
            var clock = LivingTimeServer.status(server); var checkpoint = aging().checkpoint();
            System.out.println("HG_CIVIL_AGING_OBSERVATION phase=" + phase + " gameTime=" + server.overworld().getGameTime()
                    + " nativeCycle=" + data.getSimulationCycle() + " clockEnabled=" + clock.enabled() + " clockPaused=" + clock.paused()
                    + " clockEpoch=" + clock.epoch() + " clockPosition=" + clock.position()
                    + " checkpointGameTime=" + checkpoint.gameTime() + " checkpointCycle=" + checkpoint.nativeCycle()
                    + " checkpointEpoch=" + checkpoint.epoch() + " checkpointPosition=" + checkpoint.position()
                    + " acceptedDays=" + aging().acceptedDays() + " status=" + aging().status() + " lastExclusion=" + aging().lastExclusion()
                    + " childAge=" + aging().exactYears(childId) + " expectedChild=" + expectedChild
                    + " deceasedAge=" + aging().exactYears(deceased) + " expectedDeceased=" + expectedDead
                    + " lifeDead=" + life().person(deceased).dead() + " nativeStatus=" + data.getHunterProfile(deceased).status);
            helper.assertTrue(checkpoint.gameTime() == server.overworld().getGameTime()
                            && checkpoint.epoch().equals(clock.epoch()) && checkpoint.position().equals(clock.position()),
                    "The original production aging handler consumed this exact committed native tick during " + phase);
            helper.assertTrue(life().person(deceased).dead() && aging().age(deceased).deceased()
                            && aging().exactYears(deceased).equals(expectedDead),
                    "The original deceased actor retains its exact frozen age during " + phase);
        }
        SocietyHunterProfile parent(String name, String origin) {
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", "Fighter");
            profile.level = 20; profile.power = 1; profile.potential = 60; profile.ambition = 60; profile.discipline = 60;
            profile.reliability = 60; profile.loyalty = 70; profile.marketGold = 500; profile.country = origin;
            profile.markIndependent(); data.putHunterProfile(profile);
            life().enroll(profile.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Family", false, 24, true, originalCycle, 0, 0);
            life().observe(profile.hunterId, originalCycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            return profile;
        }
        Map<UUID, CompoundTag> profiles() {
            var result = new HashMap<UUID, CompoundTag>();
            life().people().forEach(person -> { var profile = data.getHunterProfile(person.id()); if (profile != null) result.put(profile.hunterId, profile.save().copy()); });
            return result;
        }
        int command(String command) throws Exception { return server.getCommands().getDispatcher().execute(command, owner.player.createCommandSourceStack()); }
        void legacyCycle(long cycle) throws Exception {
            var field = HunterSocietySavedData.class.getDeclaredField("simulationCycle"); field.setAccessible(true);
            field.setLong(data, cycle); cycleReplaced = true;
        }
        void assertPhone() {
            var shown = SocietyPortal.handle(owner.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0, "browse", "simulation", "civil aging"));
            helper.assertTrue(shown.healthy() && shown.rows().stream().anyMatch(row -> row.id().equals("civil-aging")
                            && row.lines().stream().anyMatch(line -> line.contains("365"))
                            && row.actions().stream().anyMatch(action -> action.verb().equals("civil_age_pause"))),
                    "The original owner phone exposes the same saved civil policy and prospective pause action");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            try {
                var packet = new SocietyNetwork.Reply(1, shown); SocietyNetwork.Reply.CODEC.encode(buffer, packet);
                helper.assertTrue(packet.equals(SocietyNetwork.Reply.CODEC.decode(buffer)), "The real existing phone wire preserves the civil-aging rows and actions");
            } finally { buffer.release(); }
        }
        @Override public void close() throws Exception {
            if (closed) return; closed = true;
            for (var observer : List.copyOf(tickObservers)) NeoForge.EVENT_BUS.unregister(observer);
            tickObservers.clear();
            try {
                server.setSingleplayerProfile(owner.player.getGameProfile());
                var clock = LivingTimeServer.status(server); var result = LivingTimeServer.apply(owner.player, clock.settingsRevision(), previousClock);
                if (!result.code().equals("applied") && !result.code().equals("unchanged")) throw new IllegalStateException("Could not restore the native clock provider: " + result.message());
            } finally {
                server.overworld().setDayTime(previousDay); server.overworld().setDayTimeFraction(previousFraction);
                server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(previousDaylight, server);
                if (cycleReplaced) {
                    var field = HunterSocietySavedData.class.getDeclaredField("simulationCycle"); field.setAccessible(true); field.setLong(data, originalCycle);
                }
                data.allHunterProfiles().removeIf(profile -> !originalIds.contains(profile.hunterId)); statuses.forEach((profile, status) -> profile.status = status);
                countryCache.put(server, countries); carrier.hg$setServices(prior); carrier.hg$setQuarantinedServices(quarantine); data.setDirty();
                owner.close(); server.setSingleplayerProfile(previousOwner);
            }
        }
    }
}
