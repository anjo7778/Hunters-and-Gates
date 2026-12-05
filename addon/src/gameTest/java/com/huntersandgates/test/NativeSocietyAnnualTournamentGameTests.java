package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.time.CalendarLocalTime;
import com.huntersandgates.evolution.time.CalendarPreferencesServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.tournament.AnnualTournamentSchedule;
import com.huntersandgates.tournament.TournamentCodec;
import com.huntersandgates.tournament.TournamentArena;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Real clock events, native admission, original escrow and native disk reopen. Controlled initial dates are explicit. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAnnualTournamentGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private NativeSocietyAnnualTournamentGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_tournament_annual", timeoutTicks = 12_000)
    public static void actualLocalDateWaitsForNativeEntrantsAndOriginalEscrowSurvivesDiskReopen(GameTestHelper helper) {
        var scenario = new Scenario(helper, 2);
        scenario.fixture.prepareThen(() -> {
            var fixture = scenario.fixture;
            scenario.assertNativePositions();
            scenario.enableAt(17_999);
            int country = CountryServer.data(fixture.server).state().countryAt(fixture.arena.x(), fixture.arena.z());
            helper.assertTrue(country >= 0, "The existing physical venue belongs to an original country");
            for (var hunter : fixture.hunters) {
                var profile = hunter.profile();
                fixture.services.civic().observe(profile.hunterId, false, profile.name, country, "E", CivicState.LicenseStatus.ACTIVE,
                        Math.max(0, fixture.nativeData.getSimulationCycle()));
                helper.assertTrue(fixture.nativeData.getHunterProfile(profile.hunterId) == profile,
                        "The declared unwillingness belongs to the original current native profile");
                profile.ambition = 10; // A valid positive native personality value well below the original admission threshold.
            }
            fixture.player.state().golds = 500;
            long originalGold = PlayerGuildFunds.balance(fixture.player.player);
            String original = TournamentCodec.write(scenario.state());
            helper.assertTrue(!TournamentService.action(fixture.player.player, "tournament_annual", scenario.venue.toString(), "01-02 national open E").ok()
                            && original.equals(TournamentCodec.write(scenario.state())),
                    "A connected non-owner cannot configure the annual venue");
            scenario.configureJanuarySecond();
            scenario.logAdmission("declared-unwilling-prerequisite");
            var enabled = LivingTimeServer.status(fixture.server);
            long startedAt = fixture.level.getGameTime();
            helper.assertTrue(enabled.position().civilDay() == 0 && scenario.annual().eligibleYear() == 0,
                    "The explicit initial prerequisite is January 1 before midnight, not a fabricated occurrence");
            scenario.await(() -> {
                if (scenario.annual().receipt() != null) {
                    scenario.logAdmission("unexpected-registration-before-unwilling-block");
                    helper.fail("The declared unwilling native prerequisite must be observed before registration: " + scenario.diagnostic());
                }
                return scenario.annual().notice() == AnnualTournamentSchedule.Notice.NO_ELIGIBLE_ENTRANTS;
            }, 1_200, () -> {
                scenario.logAdmission("observed-unwilling-native-block");
                scenario.assertNativePositions();
                var current = LivingTimeServer.status(fixture.server);
                helper.assertTrue(!current.paused() && current.epoch().equals(enabled.epoch())
                                && current.position().equals(enabled.position().advance(fixture.level.getGameTime() - startedAt, enabled.settings()))
                                && current.position().civilDay() == 1 && scenario.annual().eligibleYear() == 1,
                        "Actual level ticks crossed local midnight; the original calendar epoch and rational tick accounting remain exact");
                helper.assertTrue(scenario.state().events().isEmpty() && scenario.annual().receipt() == null
                                && PlayerGuildFunds.balance(fixture.player.player) == originalGold,
                        "Unwilling native Hunters leave the date pending without inventing an event or money");
                helper.assertTrue(TournamentService.policyRows(fixture.player.player).stream().filter(row -> row.id().equals(scenario.venue.toString()))
                                .flatMap(row -> row.lines().stream()).anyMatch(line -> line.contains("still eligible") && line.contains("two willing")),
                        "The actual settings projection explains why today's registration remains available");
                for (var hunter : fixture.hunters) hunter.profile().ambition = 80;
                scenario.await(() -> scenario.annual().receipt() != null, 450, () -> {
                    scenario.logAdmission("observed-original-registration");
                    scenario.assertNativePositions();
                    var receipt = scenario.annual().receipt(); var event = scenario.state().event(receipt.event());
                    helper.assertTrue(event != null && event.status() == TournamentState.Status.ENROLLMENT
                                    && event.entrants().stream().map(TournamentState.Entrant::id).collect(java.util.stream.Collectors.toSet())
                                            .equals(Set.of(fixture.profile(0).hunterId, fixture.profile(1).hunterId)),
                            "The same live annual date opens the real event and enrolls the two existing licensed physical Hunters");
                    helper.assertTrue(receipt.epoch().equals(enabled.epoch()) && receipt.year() == 1 && receipt.civilDay() == 1
                                    && receipt.nativeCycle() == event.createdCycle() && event.season() == event.createdCycle() / 90
                                    && event.prizePool() == 0 && event.sponsor() == null && event.champion() == null
                                    && event.matches().isEmpty() && scenario.state().standings().isEmpty()
                                    && PlayerGuildFunds.balance(fixture.player.player) == originalGold,
                            "The original 90-cycle season and real event receipt survive; scheduling creates no results or prizes");
                    var funded = TournamentService.action(fixture.player.player, "tournament_fund", event.id().toString(), "125");
                    helper.assertTrue(funded.ok() && PlayerGuildFunds.balance(fixture.player.player) == originalGold - 125
                                    && scenario.state().event(event.id()).prizePool() == 125,
                            "An actual sponsor transfers finite original gold into annual event escrow: " + funded.message());
                    TournamentService.cancel(fixture.server, event.id());
                    helper.assertTrue(scenario.state().event(event.id()).status() == TournamentState.Status.CANCELLED,
                            "The original unplayed event can be cancelled safely");
                    scenario.reopenOriginalTournamentFromDisk();
                    var refund = TournamentService.action(fixture.player.player, "tournament_claim", event.id().toString(), "");
                    helper.assertTrue(refund.ok() && PlayerGuildFunds.balance(fixture.player.player) == originalGold,
                            "The reopened original escrow returns only the sponsor's deposited funds: " + refund.message());
                    scenario.reopenOriginalTournamentFromDisk();
                    helper.assertTrue(!TournamentService.action(fixture.player.player, "tournament_claim", event.id().toString(), "").ok()
                                    && PlayerGuildFunds.balance(fixture.player.player) == originalGold,
                            "A second original disk reopen cannot replay the paid refund");
                    scenario.after(410, () -> {
                        helper.assertTrue(scenario.annual().receipt().equals(receipt) && scenario.annual().eligibleYear() == 0
                                        && scenario.state().events().size() == 1 && scenario.state().event(event.id()).refundClaimed()
                                        && scenario.state().event(event.id()).champion() == null && scenario.state().standings().isEmpty()
                                        && PlayerGuildFunds.balance(fixture.player.player) == originalGold,
                                "Ordinary native scheduling after cache/disk reload retains one consumed occurrence and finite original funds");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_annual_baseline", timeoutTicks = 12_000)
    public static void originalReloadAndChangedEpochExcludeHistoricalAnnualDates(GameTestHelper helper) {
        var scenario = new Scenario(helper, 0);
        scenario.fixture.prepareThen(() -> {
            scenario.enableAt(18_000); scenario.configureJanuarySecond();
            var initialEpoch = LivingTimeServer.status(scenario.fixture.server).epoch();
            helper.assertTrue(scenario.annual().throughYear() == 1 && scenario.annual().eligibleYear() == 0
                            && scenario.annual().notice() == AnnualTournamentSchedule.Notice.CONFIGURED,
                    "Explicit configuration during January 2 excludes the already-current occurrence");
            scenario.reopenOriginalTournamentFromDisk();
            scenario.after(410, () -> {
                helper.assertTrue(scenario.annual().notice() == AnnualTournamentSchedule.Notice.RELOADED
                                && scenario.annual().receipt() == null && scenario.state().events().isEmpty(),
                        "Real native disk reload establishes a visible prospective baseline without a backfilled tournament");
                var server = scenario.fixture.server; long gameTime = scenario.fixture.level.getGameTime();
                long cycle = scenario.fixture.nativeData.getSimulationCycle();
                scenario.asOwner(() -> {
                    scenario.command("hunterclock disable");
                    // A declared test discontinuity changes only solar time. It does not pretend that a native year was played.
                    server.overworld().setDayTime(365L * 24_000 + 18_000);
                    scenario.command("hunterclock enable"); return null;
                });
                helper.assertTrue(!LivingTimeServer.status(server).epoch().equals(initialEpoch)
                                && scenario.fixture.level.getGameTime() == gameTime && scenario.fixture.nativeData.getSimulationCycle() == cycle,
                        "A new explicit calendar epoch changes neither native elapsed ticks nor the original Society cycle");
                scenario.after(410, () -> {
                    helper.assertTrue(scenario.annual().epoch().equals(initialEpoch)
                                    && scenario.annual().notice() == AnnualTournamentSchedule.Notice.CLOCK_CHANGED
                                    && scenario.annual().eligibleYear() == 0 && scenario.annual().receipt() == null && scenario.state().events().isEmpty(),
                            "A different epoch requires owner reconfiguration and never silently adopts or backfills the old annual policy");
                    helper.succeed();
                });
            });
        });
    }

    private static final class Scenario implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyTournamentGameTests.Fixture fixture;
        final LivingTimeServer.Snapshot originalClock;
        final long originalDayTime;
        final float originalRate, originalFraction;
        final boolean originalDaylight;
        final UUID venue;
        Path directory;
        boolean clockTouched, closed;

        Scenario(GameTestHelper helper, int hunters) {
            this.helper = helper; var server = helper.getLevel().getServer(); var level = server.overworld();
            originalClock = LivingTimeServer.status(server);
            helper.assertTrue(originalClock.healthy() && !originalClock.enabled(), "The isolated annual native batch begins with a healthy disabled clock");
            originalDayTime = level.getDayTime(); originalRate = level.getDayTimePerTick(); originalFraction = level.getDayTimeFraction();
            originalDaylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
            var countries = CountryServer.data(server);
            helper.assertTrue(countries.healthy(), "The annual native fixture uses existing readable country geography");
            var center = interior(countries.state(), HunterSocietySavedData.get(level), level.getSharedSpawnPos());
            fixture = new NativeSocietyTournamentGameTests.Fixture(helper, hunters, center); venue = fixture.state.arenas().getFirst().id();
            try { encloseNativeVenue(); }
            catch (Throwable failure) { fixture.close(); throw failure; }
            helper.testInfo.addListener(new GameTestListener() {
                @Override public void testStructureLoaded(GameTestInfo test) {}
                @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { close(); }
            });
        }

        TournamentState state() { return TournamentService.data(fixture.server).state(); }
        AnnualTournamentSchedule annual() { return state().annualSchedule(venue); }

        BlockPos interior(CountryState countries, HunterSocietySavedData nativeData, BlockPos spawn) {
            var bounds = countries.country(0).bounds();
            BlockPos chosen = null; double best = -1;
            // Survey only original data. This deterministic 7 x 7 search neither creates
            // geography nor moves, removes, or changes any existing native identity.
            for (int gx = 1; gx < 8; gx++) for (int gz = 1; gz < 8; gz++) {
                int x = bounds.minX() + (bounds.maxX() - bounds.minX()) * gx / 8;
                int z = bounds.minZ() + (bounds.maxZ() - bounds.minZ()) * gz / 8;
                if (!bounds.containsFootprint(x, z, 96) || countries.countryAt(x, z) != 0) continue;
                double clearance = Math.hypot((double) x - spawn.getX(), (double) z - spawn.getZ());
                for (var country : countries.countries()) for (var city : country.cities())
                    clearance = Math.min(clearance, Math.hypot((double) x - city.x(), (double) z - city.z()) - city.radius());
                for (var profile : nativeData.allHunterProfiles()) if (profile.presenceAnchored
                        && Double.isFinite(profile.presenceX) && Double.isFinite(profile.presenceZ))
                    clearance = Math.min(clearance, Math.hypot(x - profile.presenceX, z - profile.presenceZ));
                if (clearance > best) {
                    best = clearance;
                    chosen = new BlockPos(x, helper.absolutePos(new BlockPos(0, 2, 0)).getY(), z);
                }
            }
            helper.assertTrue(chosen != null && best >= 384 && countries.countryAt(chosen.getX(), chosen.getZ()) == 0,
                    "The original country has an actual interior venue at least 384 blocks from cities, spawn and existing native anchors");
            LOGGER.info("ANNUAL_NATIVE_VENUE country=0 center={} originalMinimumClearance={}", chosen, best);
            return chosen;
        }

        void encloseNativeVenue() {
            var arena = fixture.arena; int radius = 64, roofY = arena.y() + 64;
            var candidates = TournamentArena.bounds(arena).inflate(48);
            helper.assertTrue(roofY > candidates.maxY + 2 && roofY < fixture.level.getMaxBuildHeight() - 2,
                    "The declared venue roof lies above the original candidate volume and inside native build limits");
            // A real roofed hall is the physical prerequisite. Native ambient presence uses
            // MOTION_BLOCKING_NO_LEAVES surface height, so it remains free to materialize
            // outdoors or above this roof. No native population or eligibility is suppressed.
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                fixture.level.setBlock(new BlockPos(arena.x() + dx, roofY, arena.z() + dz), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                if (Math.abs(dx) == radius || Math.abs(dz) == radius)
                    for (int y = arena.y() - 1; y < roofY; y++)
                        fixture.level.setBlock(new BlockPos(arena.x() + dx, y, arena.z() + dz), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            }
            helper.assertTrue(TournamentArena.ready(fixture.level, arena), "The enclosed venue retains every original ring and safety prerequisite");
            LOGGER.info("ANNUAL_NATIVE_VENUE roofY={} candidateMaxY={} enclosureRadius={}", roofY, candidates.maxY, radius);
        }

        void assertNativePositions() {
            var candidates = TournamentArena.bounds(fixture.arena).inflate(48);
            helper.assertTrue(!fixture.player.player.isSpectator()
                            && fixture.server.getPlayerList().getPlayer(fixture.player.player.getUUID()) == fixture.player.player,
                    "An original logged-in nonspectator witnesses the venue and keeps native presences materialized");
            for (var hunter : fixture.hunters) helper.assertTrue(
                            fixture.nativeData.getHunterProfile(hunter.profile().hunterId) == hunter.profile()
                                    && fixture.level.getEntity(hunter.hunter().getUUID()) == hunter.hunter() && hunter.hunter().isAlive()
                                    && candidates.contains(hunter.hunter().position())
                                    && CountryServer.data(fixture.server).state().countryAt(hunter.hunter().getX(), hunter.hunter().getZ()) == 0,
                    "Each actual native competitor retains its original profile, loaded body and physical position inside the original candidate volume");
        }

        void enableAt(long dayTime) {
            clockTouched = true;
            fixture.server.overworld().setDayTime(dayTime);
            fixture.level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, fixture.server);
            asOwner(() -> { command("hunterclock durations 60 35 5 5"); command("hunterclock enable"); return null; });
            var clock = LivingTimeServer.status(fixture.server);
            helper.assertTrue(clock.enabled() && !clock.paused(), "Actual owner commands enable the explicit native date prerequisite");
        }

        void configureJanuarySecond() {
            int country = CountryServer.data(fixture.server).state().countryAt(fixture.arena.x(), fixture.arena.z());
            var preferences = CalendarPreferencesServer.status(fixture.server);
            helper.assertTrue(preferences.healthy() && preferences.preferences().offset(country) == 0
                            && CalendarLocalTime.at(LivingTimeServer.status(fixture.server).position(), 0).hasDate(),
                    "This controlled native fixture uses the existing country's unshifted local date");
            asOwner(() -> { command("huntertournament annual set 1 2 national open E " + venue); return null; });
            helper.assertTrue(annual() != null && annual().enabled(), "The original registered command configures the original venue owner");
        }

        void command(String command) {
            try { helper.assertTrue(fixture.server.getCommands().getDispatcher().execute(command, fixture.player.player.createCommandSourceStack()) == 1,
                    "The original owner command succeeds: " + command); }
            catch (com.mojang.brigadier.exceptions.CommandSyntaxException failure) { throw new IllegalStateException("Native annual command failed: " + command, failure); }
        }

        <T> T asOwner(Supplier<T> action) {
            var previous = fixture.server.getSingleplayerProfile(); fixture.server.setSingleplayerProfile(fixture.player.player.getGameProfile());
            try { return action.get(); } finally { fixture.server.setSingleplayerProfile(previous); }
        }

        void await(BooleanSupplier condition, int remaining, Runnable next) {
            after(1, () -> {
                if (condition.getAsBoolean()) next.run();
                else {
                    helper.assertTrue(remaining > 0, "Native annual prerequisite completes within its bounded real tick window: " + diagnostic());
                    await(condition, remaining - 1, next);
                }
            });
        }

        void after(int ticks, Runnable action) {
            helper.runAfterDelay(ticks, () -> {
                if (closed) return;
                try { action.run(); } catch (Throwable failure) { close(); throw failure; }
            });
        }

        String diagnostic() {
            var clock = LivingTimeServer.status(fixture.server); var policy = annual();
            var event = policy == null || policy.receipt() == null ? null : state().event(policy.receipt().event());
            String detail = "gameTime=" + fixture.level.getGameTime() + ", clockPaused=" + clock.paused() + ", clock=" + clock.pauseReason()
                    + ", localDay=" + clock.position().civilDay() + ", notice=" + (policy == null ? "absent" : policy.notice())
                    + ", entrants=" + (event == null ? "none" : event.entrants().stream().map(e -> e.id().toString().substring(0, 8)).toList())
                    + ", fixture=" + fixture.hunters.stream().map(h -> h.profile().hunterId.toString().substring(0, 8) + ":amb=" + h.profile().ambition
                            + "/discipline=" + h.profile().discipline + "/sameOwner=" + (fixture.nativeData.getHunterProfile(h.profile().hunterId) == h.profile())).toList()
                    + ", nearby=" + nativeCandidates().stream().map(p -> p.hunterId.toString().substring(0, 8) + ":" + p.ambition).limit(8).toList();
            return detail.length() <= 850 ? detail : detail.substring(0, 847) + "...";
        }

        java.util.List<SocietyHunterProfile> nativeCandidates() {
            return fixture.level.getEntitiesOfClass(HunterEntity.class, TournamentArena.bounds(fixture.arena).inflate(48),
                            HunterPresenceManager::isSocietyCombatant).stream()
                    .map(body -> HunterPresenceManager.profileFor(fixture.nativeData, body)).filter(java.util.Objects::nonNull)
                    .sorted(Comparator.comparing(p -> p.hunterId)).limit(64).toList();
        }

        void logAdmission(String boundary) {
            var entrants = state().events().stream().limit(8).map(event -> event.id() + ":" + event.entrants().stream()
                    .map(e -> traits(fixture.nativeData.getHunterProfile(e.id()))).toList()).toList();
            var candidates = nativeCandidates().stream().map(this::traits).toList();
            String detail = diagnostic() + "; allEventEntrants=" + entrants + "; boundedOriginalNearbyCandidates=" + candidates;
            LOGGER.info("ANNUAL_NATIVE_ADMISSION {} {}", boundary, detail.length() <= 16_000 ? detail : detail.substring(0, 15_997) + "...");
        }

        String traits(SocietyHunterProfile profile) {
            if (profile == null) return "missing-original-profile";
            var license = fixture.services.civic().registration(profile.hunterId);
            return profile.hunterId + "[fixture=" + fixture.hunters.stream().anyMatch(h -> h.profile().hunterId.equals(profile.hunterId))
                    + ",ambition=" + profile.ambition + ",discipline=" + profile.discipline + ",status=" + profile.status
                    + ",idle=" + profile.isOperationallyIdle() + ",available=" + profile.isAvailable()
                    + ",license=" + (license == null ? "none" : license.status()) + "]";
        }

        void reopenOriginalTournamentFromDisk() {
            try {
                if (directory == null) directory = Files.createTempDirectory("hg-native-annual-tournament-");
                var registries = fixture.server.registryAccess(); var saved = TournamentService.data(fixture.server);
                String expected = TournamentCodec.write(saved.state()); saved.setDirty();
                var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
                writer.set(TournamentSavedData.NAME, saved); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
                var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
                var restored = reader.get(new SavedData.Factory<>(TournamentSavedData::unreadableFile, TournamentSavedData::load, null), TournamentSavedData.NAME);
                helper.assertTrue(Files.isRegularFile(directory.resolve(TournamentSavedData.NAME + ".dat")) && restored != null && restored.healthy()
                                && expected.equals(TournamentCodec.write(restored.state())),
                        "A fresh native DimensionDataStorage reopens the exact original tournament events, escrow and annual occurrence receipt");
                TournamentService.stopped(fixture.server);
                fixture.server.overworld().getDataStorage().set(TournamentSavedData.NAME, restored);
                helper.assertTrue(expected.equals(TournamentCodec.write(state())), "The production owner reloads that original native checkpoint");
            } catch (java.io.IOException failure) { throw new IllegalStateException("Native annual checkpoint storage failed", failure); }
        }

        @Override public void close() {
            if (closed) return; closed = true;
            try {
                if (clockTouched) asOwner(() -> {
                    var current = LivingTimeServer.status(fixture.server);
                    var result = LivingTimeServer.apply(fixture.player.player, current.settingsRevision(), originalClock.settings());
                    if (!result.code().equals("applied") && !result.code().equals("unchanged"))
                        throw new IllegalStateException("Could not restore the controlled annual clock: " + result.message());
                    var level = fixture.server.overworld(); level.setDayTime(originalDayTime);
                    level.setDayTimePerTick(originalRate); level.setDayTimeFraction(originalFraction);
                    level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(originalDaylight, fixture.server); return null;
                });
            } finally {
                fixture.close();
                if (directory != null) {
                    IOUtilities.waitUntilIOWorkerComplete();
                    try (var paths = Files.walk(directory)) {
                        for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                    } catch (java.io.IOException failure) { throw new IllegalStateException("Could not remove the private annual native checkpoint", failure); }
                }
            }
        }
    }
}
