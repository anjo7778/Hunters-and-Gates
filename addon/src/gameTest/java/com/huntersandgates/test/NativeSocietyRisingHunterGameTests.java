package com.huntersandgates.test;

import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.NativeChronicleAccess;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.PhonePublic;
import com.huntersandgates.phone.PhoneSociety;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.RisingHunterTrends;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native raid publisher and original file reopen, with explicitly controlled source-cycle fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRisingHunterGameTests {
    private NativeSocietyRisingHunterGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_rising_hunters", timeoutTicks = 100)
    public static void originalRaidFactsDriveReadOnlyPortalAndPhoneMomentumAcrossNativeDiskReopen(GameTestHelper helper) throws Exception {
        try (var fixture = new Fixture(helper); var viewer = TestHunters.unawakened(helper)) {
            fixture.enrollViewer(viewer);
            var hunter = fixture.hunter(); UUID identity = hunter.hunterId;
            var history = fixture.configureHistory();
            // Controlled source-cycle prerequisites use the original owner increment. This does not
            // claim that sixty cycles of complete world simulation or sixty calendar days were played.
            for (int cycle = 0; cycle <= 60; cycle++) {
                helper.assertTrue(fixture.data.getSimulationCycle() == cycle, "The original native owner supplies the declared source cycle");
                if (List.of(5, 35, 36, 59, 60).contains(cycle))
                    HunterLifeSimulation.recordRaidProfiles(List.of(identity), fixture.data, 1, true, new java.util.Random(7), false);
                if (cycle < 60) fixture.data.nextSimulationCycle();
            }
            helper.assertTrue(hunter.raids == 5 && hunter.wins == 5 && fixture.civic().registration(identity).raids() == 5,
                    "Five actual calls to the original native successful-raid owner produced five original counter changes and civic facts");
            byte[] pending = ChronicleCodec.encode(history);
            helper.assertTrue(CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3).status() == RisingHunterTrends.Status.PENDING_FACTS
                            && Arrays.equals(pending, ChronicleCodec.encode(history)),
                    "Reading a comparison with undrained original facts reports unavailable and preserves the exact inbox");
            var unavailablePhone = PhoneSociety.open(viewer.player).publicView();
            helper.assertTrue(unavailablePhone.rising().size() == 2
                            && unavailablePhone.rising().stream().allMatch(status -> !status.available() && status.notice().contains("pending"))
                            && unavailablePhone.ranks().stream().noneMatch(row -> row.category().equals("RISING HUNTERS")),
                    "The real phone distinguishes pending comparison from a fabricated zero score");
            fixture.drainHistory();
            var expected = CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3);
            helper.assertTrue(expected.available() && expected.entries().size() == 1 && expected.entries().getFirst().id().equals(identity)
                            && expected.entries().getFirst().previous() == 1 && expected.entries().getFirst().recent() == 3
                            && expected.entries().getFirst().increase() == 2,
                    "Archived source cycles 0–29 and 30–59 yield +2; the real raid in incomplete cycle 60 is excluded");
            fixture.assertReadOnlyPublicViews(viewer, identity, expected);
            fixture.reopenNativeSociety();
            helper.assertTrue(expected.equals(CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3)),
                    "A fresh original native file load preserves the same disclosed trend and source-cycle boundaries");
            fixture.assertReadOnlyPublicViews(viewer, identity, expected);
            byte[] archived = ChronicleCodec.encode(fixture.history());
            fixture.civic().conceal(identity, true);
            var hidden = CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3);
            var phone = PhoneSociety.open(viewer.player).publicView();
            var portal = fixture.portal(viewer);
            helper.assertTrue(hidden.available() && hidden.entries().isEmpty()
                            && phone.ranks().stream().noneMatch(row -> row.name().equals("Native rising fixture"))
                            && portal.rows().stream().flatMap(row -> row.lines().stream()).noneMatch(line -> line.contains("Native rising fixture"))
                            && Arrays.equals(archived, ChronicleCodec.encode(fixture.history())),
                    "Current concealment removes the public Hunter from both actual views while retaining original archived facts");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_rising_hunters_unavailable", timeoutTicks = 100)
    public static void publicTrendReadsPreserveAbsentQuarantinedAndGapHistory(GameTestHelper helper) throws Exception {
        try (var fixture = new Fixture(helper); var viewer = TestHunters.unawakened(helper)) {
            fixture.enrollViewer(viewer); fixture.hunter();
            helper.assertTrue(CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3).status() == RisingHunterTrends.Status.HISTORY_UNCONFIGURED,
                    "An original owner without history remains explicitly unconfigured");
            var absentPortal = fixture.portal(viewer); var absentPhone = PhoneSociety.open(viewer.player).publicView();
            helper.assertTrue(fixture.chronicle().hg$getChronicleSnapshot().status() == ChronicleStorage.Status.ABSENT
                            && !fixture.data.save(new CompoundTag(), fixture.server.registryAccess()).contains(ChronicleStorage.TAG_KEY)
                            && absentPhone.rising().size() == 2 && absentPhone.rising().stream().allMatch(row -> !row.available() && row.notice().contains("not configured"))
                            && absentPortal.rows().stream().flatMap(row -> row.lines().stream()).anyMatch(line -> line.contains("not configured")),
                    "Portal and phone reads cannot adopt a history owner or create past facts");
            var unknown = StringTag.valueOf("future original chronology");
            fixture.chronicle().hg$setChronicleSnapshot(new ChronicleStorage.Snapshot(null, unknown));
            helper.assertTrue(CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3).status() == RisingHunterTrends.Status.HISTORY_UNREADABLE,
                    "Quarantined original history is not interpreted as an empty successful comparison");
            var unreadablePortal = fixture.portal(viewer); var unreadablePhone = PhoneSociety.open(viewer.player).publicView();
            helper.assertTrue(unknown.equals(fixture.data.save(new CompoundTag(), fixture.server.registryAccess()).get(ChronicleStorage.TAG_KEY))
                            && unreadablePhone.rising().size() == 2 && unreadablePhone.rising().stream().allMatch(row -> !row.available() && row.notice().contains("unreadable"))
                            && unreadablePortal.rows().stream().flatMap(row -> row.lines().stream()).anyMatch(line -> line.contains("unreadable")),
                    "The original quarantined payload remains verbatim after both public reads");
            var history = fixture.configureHistory();
            for (int cycle = 0; cycle < 60; cycle++) fixture.data.nextSimulationCycle();
            history.noteCaptureFailure(new UUID(91, 1), 1);
            byte[] before = ChronicleCodec.encode(history);
            var view = CivicService.risingHunters(fixture.server, fixture.civic(), -1, 3);
            var gapPhone = PhoneSociety.open(viewer.player).publicView();
            helper.assertTrue(view.status() == RisingHunterTrends.Status.CAPTURE_GAP
                            && gapPhone.rising().size() == 2 && gapPhone.rising().stream().allMatch(status -> !status.available() && status.notice().contains("capture gap"))
                            && Arrays.equals(before, ChronicleCodec.encode(history)),
                    "A saved gap remains an honest unavailable comparison, including when its first source is old");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData originalSociety;
        final CountrySavedData originalCountries, countries;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        HunterSocietySavedData data;
        Path directory;

        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper; server = helper.getLevel().getServer();
            originalSociety = HunterSocietySavedData.get(server.overworld()); originalCountries = CountryServer.data(server);
            helper.assertTrue(originalCountries.healthy(), "The native trend fixture uses the original readable country geography");
            countries = CountrySavedData.load(originalCountries.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            var cache = CountryServer.class.getDeclaredField("ACTIVE"); cache.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) cache.get(null);
            data = new HunterSocietySavedData(); ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
            countryCache.put(server, countries); server.overworld().getDataStorage().set(CountrySavedData.NAME, countries);
            server.overworld().getDataStorage().set("hunter_society", data);
            helper.assertTrue(HunterSocietySavedData.get(server.overworld()) == data,
                    "The isolated native SavedData is the actual provider during this synchronous fixture");
        }

        CivicState civic() { return ((SocietyServicesCarrier) (Object) data).hg$getServices().civic(); }
        ChronicleCarrier chronicle() { return (ChronicleCarrier) (Object) data; }
        WorldChronicle history() { return chronicle().hg$getChronicleSnapshot().chronicle(); }

        void enrollViewer(TestHunters viewer) {
            var capital = countries.state().country(0).cities().getFirst();
            countries.state().enroll(viewer.player.getUUID(), true, "", capital.x(), capital.z(), true, null, 0);
        }

        SocietyHunterProfile hunter() {
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Native rising fixture", "E", "Fighter");
            profile.level = 1; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 500;
            profile.marketGold = 100; profile.combatFatigue = 0; profile.markIndependent(); HunterProgressionRules.recalculatePower(profile);
            data.putHunterProfile(profile);
            var capital = countries.state().country(0).cities().getFirst();
            countries.state().enroll(profile.hunterId, false, "", capital.x(), capital.z(), true, null, 0);
            civic().observe(profile.hunterId, false, profile.name, 0, "E", CivicState.LicenseStatus.ACTIVE, 0);
            return profile;
        }

        WorldChronicle configureHistory() {
            var regions = IntStream.range(0, countries.state().config().countryCount())
                    .mapToObj(country -> CivicChronicleSource.countryRegion(countries.state().seed(), country)).toList();
            var history = WorldChronicle.existingWorld(countries.state().seed(), 0, WorldChronicle.Era.FIRST_AWAKENING, regions);
            chronicle().hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
            NativeChronicleRuntime.bind(server, data, civic()); return history;
        }

        void drainHistory() {
            for (int n = 0; n < 64 && history().pendingCount() > 0; n++) {
                var result = NativeChronicleAccess.drainPending(server, WorldChronicle.MAX_DRAIN_BUDGET).orElseThrow();
                helper.assertTrue(result.invalid() == 0 && !result.archiveFull(), "The original archive commits its valid pending facts");
            }
            helper.assertTrue(history().pendingCount() == 0 && history().captureGap().count() == 0, "All original fixture facts are durably representable without a capture gap");
        }

        SocietyView.Snapshot portal(TestHunters viewer) {
            return SocietyPortal.handle(viewer.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.NEWS, 0, "browse", "rankings", ""));
        }

        void assertReadOnlyPublicViews(TestHunters viewer, UUID identity, RisingHunterTrends.View expected) {
            var hunter = data.getHunterProfile(identity); var before = hunter.save();
            long cycle = data.getSimulationCycle(); String civicBefore = civic().toJson(); byte[] archiveBefore = ChronicleCodec.encode(history());
            var boards = CivicService.leaderboards(server, civic(), -1, 3);
            helper.assertTrue(boards.stream().anyMatch(row -> row.category().equals(RisingHunterTrends.CATEGORY) && row.id().equals(identity) && row.score() == 2),
                    "The original public leaderboard API includes only the independently compared disclosed increase");
            var portal = portal(viewer);
            helper.assertTrue(portal.healthy() && portal.rows().stream().anyMatch(row -> row.id().contains("RISING_HUNTERS")
                            && row.lines().stream().anyMatch(line -> line.contains("Native rising fixture")))
                            && portal.rows().stream().anyMatch(row -> row.id().equals("rising-status--1")
                            && row.lines().contains(expected.windowDescription())),
                    "The actual Society Rankings projection includes the rising record and explicit native-cycle windows");
            var phone = PhoneSociety.open(viewer.player);
            helper.assertTrue(phone.publicView().rising().size() == 2 && phone.publicView().rising().stream().allMatch(PhonePublic.TrendStatus::available)
                            && phone.publicView().ranks().stream().anyMatch(row -> row.category().equals("RISING HUNTERS") && row.score() == 2
                            && row.name().equals("Native rising fixture") && row.evidence().contains("3 recent vs 1 previous")),
                    "The actual phone receives the same public record, score, metric and comparison availability");
            var wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            try {
                PhoneNetwork.Open.CODEC.encode(wire, phone);
                helper.assertTrue(phone.equals(PhoneNetwork.Open.CODEC.decode(wire)) && wire.readableBytes() == 0,
                        "The actual bounded phone payload carries both rising statuses and ranks through native wire decoding");
            } finally { wire.release(); }
            helper.assertTrue(before.equals(hunter.save()) && cycle == data.getSimulationCycle() && civicBefore.equals(civic().toJson())
                            && Arrays.equals(archiveBefore, ChronicleCodec.encode(history())),
                    "Reading original standings, portal, phone and wire projections changes no native Hunter fields, source cycles, civic awards or archived facts");
        }

        @SuppressWarnings("unchecked") void reopenNativeSociety() throws Exception {
            if (directory == null) directory = Files.createTempDirectory("hg-rising-native-history-");
            var registries = server.registryAccess(); var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            data.setDirty(); writer.set("hunter_society", data); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var originalFactory = HunterSocietySavedData.class.getDeclaredField("FACTORY"); originalFactory.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) originalFactory.get(null);
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
            var reopened = reader.get(factory, "hunter_society");
            helper.assertTrue(Files.isRegularFile(directory.resolve("hunter_society.dat")) && reopened != null
                            && reopened.getSimulationCycle() == data.getSimulationCycle(),
                    "A fresh original native factory loads the saved Society counter and its own native file");
            data = reopened; server.overworld().getDataStorage().set("hunter_society", data);
        }

        @Override public void close() throws Exception {
            server.overworld().getDataStorage().set("hunter_society", originalSociety);
            server.overworld().getDataStorage().set(CountrySavedData.NAME, originalCountries); countryCache.put(server, originalCountries);
            if (directory != null) {
                IOUtilities.waitUntilIOWorkerComplete();
                try (var paths = Files.walk(directory)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                }
            }
        }
    }
}
