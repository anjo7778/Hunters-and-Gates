package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.navigation.GateNavigation;
import com.huntersandgates.navigation.GateNavigation.Status;
import com.huntersandgates.navigation.GateNavigationService;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.gate.NativeGateNavigation;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gameplay.HunterSocietyGameRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.Visibility;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.GateCompletionTokens;

/** Actual native selection and visibility owners, with bounded entry/recorded-clear boundary checks.
 * These tests do not claim generated-dungeon combat, rendered HUD or a full process reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeGateNavigationGameTests {
    private static final String BATCH = "huntersgates_gate_navigation";
    private static final int TIMEOUT = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + 200;
    private static final String OVERWORLD = "minecraft:overworld";
    private static final TicketType<UUID> FIXTURE_TICKET =
            TicketType.create("huntersgates_gate_navigation_fixture", UUID::compareTo);

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void registrationTracksOnlyTheSelectedNativeGateWithoutChangingRights(GameTestHelper helper) {
        withFixture(helper, "registered_identity", f -> {
            assertRejectedAnchorPreservesOwners(helper, f);
            var hunter = f.player(true);
            var observer = f.player(true);
            Entity selected = f.gate();
            Entity closer = f.gate();
            hunter.player.setPos(closer.getX() + 0.5, closer.getY(), closer.getZ());
            helper.assertTrue(hunter.player.distanceToSqr(closer) < hunter.player.distanceToSqr(selected),
                    "Another native Gate is closer than the deliberately selected destination");
            register(helper, hunter.player, selected);
            var playerBefore = hunter.player.getPersistentData().copy();
            var gateBefore = selected.getPersistentData().copy();
            var otherBefore = closer.getPersistentData().copy();
            String rightsBefore = f.state.toJson();
            long wallet = PlayerGuildFunds.balance(hunter.player);
            var forcedBefore = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(helper.getLevel().getForcedChunks());
            for (int repeat = 0; repeat < 12; repeat++) {
                assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.REGISTERED, selected);
                helper.assertTrue(NativeGateNavigation.snapshot(observer.player, true).status() == Status.NONE,
                        "A nearby unregistered observer receives no other player's assignment");
            }
            GateEntryManager.registerRaidFinderTarget(hunter.player, UUID.randomUUID().toString());
            GateEntryManager.registerRaidFinderTarget(hunter.player, "not-a-gate-uuid");
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.REGISTERED, selected);
            helper.assertTrue(playerBefore.equals(hunter.player.getPersistentData())
                            && gateBefore.equals(selected.getPersistentData()) && otherBefore.equals(closer.getPersistentData())
                            && rightsBefore.equals(f.state.toJson()) && forcedBefore.equals(helper.getLevel().getForcedChunks()),
                    "Projection and failed selection leave native sessions, permissions, Gates and chunk tickets unchanged");
            f.assertNoEntry(hunter.player, selected, wallet,
                    "Registering a destination or reading it neither pays for entry nor reserves a raid");
            register(helper, hunter.player, closer);
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.REGISTERED, closer);
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void hiddenNativeEntranceKeepsLastKnownPositionAndRemovalNeverClaimsClear(GameTestHelper helper) {
        withFixture(helper, "entrance_visibility", f -> {
            var hunter = f.player(true);
            Entity gate = f.gate();
            register(helper, hunter.player, gate);
            var sections = ((NativeEntitySectionsAccessor) (Object) helper.getLevel()).huntersgates$nativeEntitySections();
            var chunk = new ChunkPos(gate.blockPosition());
            var forcedBefore = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(helper.getLevel().getForcedChunks());
            try {
                // Hide before any explicit snapshot: only the real registration hook could have remembered this position.
                sections.updateChunkStatus(chunk, Visibility.HIDDEN);
                helper.assertTrue(sections.isLoaded(gate.getUUID()) && helper.getLevel().getEntity(gate.getUUID()) == null,
                        "The actual hidden native section retains the UUID while visible lookup cannot resolve it");
                for (int repeat = 0; repeat < 12; repeat++) {
                    var hidden = NativeGateNavigation.snapshot(hunter.player, true);
                    assertTarget(helper, hidden, Status.LAST_KNOWN, gate);
                    helper.assertTrue(GateNavigation.canGuide(hidden, OVERWORLD)
                                    && !GateNavigation.canGuide(hidden, "minecraft:the_nether"),
                            "Last-known coordinates guide only in the entrance's own dimension");
                }
                helper.assertTrue(forcedBefore.equals(helper.getLevel().getForcedChunks()),
                        "Resolving an unloaded view does not request or force an entrance chunk");
            } finally {
                sections.updateChunkStatus(chunk, Visibility.TICKING);
            }
            helper.assertTrue(helper.getLevel().getEntity(gate.getUUID()) == gate,
                    "Restoring visibility reveals the same native Gate without creating a replacement");
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.REGISTERED, gate);
            gate.discard();
            helper.assertTrue(!sections.isLoaded(gate.getUUID()) && sections.areEntitiesLoaded(chunk.toLong())
                            && helper.getLevel().isPositionEntityTicking(gate.blockPosition()),
                    "The removed Gate is conclusively absent from a ready entrance chunk");
            var unavailable = NativeGateNavigation.snapshot(hunter.player, true);
            assertTarget(helper, unavailable, Status.UNAVAILABLE, gate);
            helper.assertTrue(!GateNavigation.canGuide(unavailable, OVERWORLD),
                    "A removed or expired entrance stops guidance and is never reported as cleared");
            try {
                sections.updateChunkStatus(chunk, Visibility.HIDDEN);
                helper.assertTrue(!sections.isLoaded(gate.getUUID())
                                && !helper.getLevel().isPositionEntityTicking(gate.blockPosition()),
                        "Native visibility loss removes the ready-chunk absence proof used to establish unavailability");
                var stillUnavailable = NativeGateNavigation.snapshot(hunter.player, true);
                assertTarget(helper, stillUnavailable, Status.UNAVAILABLE, gate);
                helper.assertTrue(!GateNavigation.canGuide(stillUnavailable, OVERWORLD),
                        "Losing visibility of an already confirmed empty entrance cannot restore last-known guidance");
            } finally {
                sections.updateChunkStatus(chunk, Visibility.TICKING);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void preferencesCancellationAndLogoutCannotCreateRegistrationOrRights(GameTestHelper helper) {
        withFixture(helper, "preference_cancel_logout", f -> {
            var owner = f.player(false);
            var hunter = f.player(true);
            var guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            long wallet = PlayerGuildFunds.balance(hunter.player);
            helper.assertTrue(!GateAccessService.authorize(hunter.player, gate, Mode.SOLO).allowed(),
                    "This destination belongs to another guild and the hunter has no entry grant");
            hunter.player.setData(GateNavigationService.HUD_ENABLED, false);
            helper.assertTrue(GateNavigationService.snapshot(hunter.player).equals(GateNavigation.View.empty(false)),
                    "Changing the preference cannot manufacture a registration");
            register(helper, hunter.player, gate);
            var disabled = GateNavigationService.snapshot(hunter.player);
            assertTarget(helper, disabled, Status.REGISTERED, gate);
            helper.assertTrue(!disabled.enabled() && !GateNavigation.canGuide(disabled, OVERWORLD),
                    "A hidden HUD keeps the actual assignment but emits no guidance");
            hunter.player.setData(GateNavigationService.HUD_ENABLED, true);
            var enabled = GateNavigationService.snapshot(hunter.player);
            assertTarget(helper, enabled, Status.REGISTERED, gate);
            helper.assertTrue(GateNavigation.canGuide(enabled, OVERWORLD)
                            && !GateAccessService.authorize(hunter.player, gate, Mode.SOLO).allowed(),
                    "Enabling navigation gives directions without granting entry into a private Gate");
            GateEntryManager.cancelRaidFinder(hunter.player);
            helper.assertTrue(!hunter.player.getPersistentData().hasUUID("hs_raid_finder_gate")
                            && GateNavigationService.snapshot(hunter.player).equals(GateNavigation.View.empty(true)),
                    "The native cancellation owner removes the selected destination and the presentation follows it");
            register(helper, hunter.player, gate);
            GateEntryManager.onPlayerLoggedOut(hunter.player);
            GateEntryManager.onPlayerLoggedIn(hunter.player);
            helper.assertTrue(!hunter.player.getPersistentData().hasUUID("hs_raid_finder_gate")
                            && GateNavigationService.snapshot(hunter.player).equals(GateNavigation.View.empty(true)),
                    "Native logout cancels its session-scoped selection; login cannot restore a cached assignment");
            f.assertNoEntry(hunter.player, gate, wallet,
                    "Preferences, cancellation and reconnect callbacks never charge, reserve or enter this private Gate");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = TIMEOUT)
    public static void nativeEntryAndRecordedClearBoundariesAdvanceOnlyTheSelectedAssignment(GameTestHelper helper) {
        withFixture(helper, "native_entry_recorded_clear", f -> {
            var owner = f.player(false);
            var abandonedHunter = f.player(true);
            var guild = f.guild(owner);
            Entity abandonedGate = f.gate();
            f.claim(owner, guild, abandonedGate);
            f.grant(owner, abandonedHunter, abandonedGate, Mode.SOLO, 3);
            f.near(abandonedHunter.player, abandonedGate);
            register(helper, abandonedHunter.player, abandonedGate);
            long abandonedWallet = PlayerGuildFunds.balance(abandonedHunter.player);
            long abandonedClearsBefore = f.data.getPlayerProfile(abandonedHunter.player.getUUID()).soloGateClears;
            GateEntryManager.handleAction(abandonedHunter.player, abandonedGate.getUUID().toString(), "solo");
            helper.assertTrue(abandonedHunter.player.getPersistentData().hasUUID("hs_active_gate")
                            && abandonedGate.getUUID().equals(abandonedHunter.player.getPersistentData().getUUID("hs_active_gate"))
                            && !abandonedHunter.player.getPersistentData().hasUUID("hs_raid_finder_gate")
                            && !abandonedHunter.player.getPersistentData().getBoolean("hs_active_gate_entered")
                            && abandonedGate.getPersistentData().getBoolean("hs_gate_entry_pending"),
                    "The original native solo action replaces its finder selection with the pending active entry");
            assertTarget(helper, NativeGateNavigation.snapshot(abandonedHunter.player, true), Status.PREPARING, abandonedGate);
            helper.assertTrue(!GateCompletionTokens.contains(
                            SololevelingModVariables.MapVariables.get(helper.getLevel()).GatesCleared, abandonedGate.getUUID().toString()),
                    "The unentered native attempt has no exact completion token");
            finish(abandonedHunter.player, f.guilds);
            var abandoned = NativeGateNavigation.snapshot(abandonedHunter.player, true);
            helper.assertTrue(abandoned.equals(GateNavigation.View.empty(true))
                            && !GateNavigation.canGuide(abandoned, OVERWORLD)
                            && !abandonedHunter.player.getPersistentData().hasUUID("hs_raid_finder_gate")
                            && f.data.getPlayerProfile(abandonedHunter.player.getUUID()).soloGateClears == abandonedClearsBefore,
                    "Finishing an unentered session without a completion token leaves no assignment, guidance, clear credit or restored finder");
            f.assertNoEntry(abandonedHunter.player, abandonedGate, abandonedWallet,
                    "Native pending-session cleanup leaves no payment, occupancy, helpers or pending reservation");

            // Society cleanup does not cancel SLR's independently queued procedural preparation.
            // A fresh Hunter and Gate keep the success boundary independent of both native bindings.
            var hunter = f.player(true);
            Entity selected = f.gate();
            Entity unrelated = f.gate();
            f.claim(owner, guild, selected);
            f.grant(owner, hunter, selected, Mode.SOLO, 3);
            f.near(hunter.player, selected);
            register(helper, hunter.player, selected);
            long wallet = PlayerGuildFunds.balance(hunter.player);
            long clearsBefore = f.data.getPlayerProfile(hunter.player.getUUID()).soloGateClears;
            GateEntryManager.handleAction(hunter.player, selected.getUUID().toString(), "solo");
            helper.assertTrue(hunter.player.getPersistentData().hasUUID("hs_active_gate")
                            && selected.getUUID().equals(hunter.player.getPersistentData().getUUID("hs_active_gate"))
                            && !hunter.player.getPersistentData().hasUUID("hs_raid_finder_gate")
                            && !hunter.player.getPersistentData().getBoolean("hs_active_gate_entered")
                            && selected.getPersistentData().getBoolean("hs_gate_entry_pending"),
                    "A separate qualified Hunter starts a genuine pending native entry at a fresh Gate");
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.PREPARING, selected);
            // Invoke the same native confirmation boundary as the existing gate-rights contracts, without simulating combat.
            confirm(hunter.player, selected, f.guilds, helper.getLevel().getGameTime());
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.ENTERED, selected);
            helper.assertTrue(GateEntryManager.isOccupied(selected), "Only native confirmation commits actual raid occupancy");
            GuildGateHelper.markGateCleared(helper.getLevel(), unrelated.getUUID().toString());
            NativeGateNavigation.finished(hunter.player);
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.ENTERED, selected);
            GuildGateHelper.markGateCleared(helper.getLevel(), selected.getUUID().toString());
            finish(hunter.player, f.guilds);
            var cleared = NativeGateNavigation.snapshot(hunter.player, true);
            assertTarget(helper, cleared, Status.CLEARED, selected);
            helper.assertTrue(!GateNavigation.canGuide(cleared, OVERWORLD)
                            && !hunter.player.getPersistentData().hasUUID("hs_active_gate")
                            && f.data.getPlayerProfile(hunter.player.getUUID()).soloGateClears == clearsBefore + 1
                            && PlayerGuildFunds.balance(hunter.player) == wallet,
                    "The exact native recorded-clear owner ends guidance and credits one qualified free solo");
            finish(hunter.player, f.guilds);
            helper.assertTrue(f.data.getPlayerProfile(hunter.player.getUUID()).soloGateClears == clearsBefore + 1,
                    "Projection and repeated native cleanup cannot duplicate clear rewards");
            helper.assertTrue(NativeGateNavigation.snapshot(abandonedHunter.player, true).equals(GateNavigation.View.empty(true))
                            && f.data.getPlayerProfile(abandonedHunter.player.getUUID()).soloGateClears == abandonedClearsBefore
                            && PlayerGuildFunds.balance(abandonedHunter.player) == abandonedWallet,
                    "Another Hunter's successful clear cannot restore the abandoned assignment or reward its owner");
            Entity next = f.gate();
            register(helper, hunter.player, next);
            assertTarget(helper, NativeGateNavigation.snapshot(hunter.player, true), Status.REGISTERED, next);
        });
    }

    private static void register(GameTestHelper helper, ServerPlayer player, Entity gate) {
        String outcome = GateEntryManager.registerRaidFinderTarget(player, gate.getUUID().toString());
        helper.assertTrue(player.getPersistentData().hasUUID("hs_raid_finder_gate")
                        && gate.getUUID().equals(player.getPersistentData().getUUID("hs_raid_finder_gate")),
                "The actual native registration owner retains this exact Gate: " + outcome);
    }

    private static void assertTarget(GameTestHelper helper, GateNavigation.View view, Status expected, Entity gate) {
        var target = view.target();
        helper.assertTrue(view.status() == expected && target != null && target.gate().equals(gate.getUUID())
                        && target.dimension().equals(OVERWORLD) && target.x() == gate.blockPosition().getX()
                        && target.y() == gate.blockPosition().getY() && target.z() == gate.blockPosition().getZ(),
                "Native assignment must be " + expected + " for the exact registered entrance, observed=" + view);
    }

    @FunctionalInterface private interface PreparedTest {
        void run(NativeSocietyGateRightsGameTests.Fixture fixture) throws Exception;
    }

    private static void withFixture(GameTestHelper helper, String name, PreparedTest test) {
        var level = helper.getLevel();
        var position = helper.absolutePos(new BlockPos(1, 1, 1));
        var arena = new ChunkPos(position).getMiddleBlockPosition(position.getY());
        var countries = new CountryState(56, new CountryConfig(1, 65_536, 0));
        boolean useArena = countries.countryAt(arena.getX(), arena.getZ()) == 0;
        var capital = countries.country(0).cities().getFirst();
        // Near-origin Alpha 1 keeps its already prepared arena. Broad runners
        // may place structures beyond national bounds: prepare one legitimate
        // capital chunk instead of changing geography or synchronously loading it.
        var origin = useArena ? arena
                : new ChunkPos(new BlockPos(capital.x(), 80, capital.z())).getMiddleBlockPosition(80);
        var chunk = new ChunkPos(origin);
        UUID ticketOwner = UUID.randomUUID();
        boolean[] ticketHeld = {false};
        Runnable release = () -> {
            if (!ticketHeld[0]) return;
            ticketHeld[0] = false;
            level.getChunkSource().removeRegionTicket(FIXTURE_TICKET, chunk, 2, ticketOwner, true);
        };
        try {
            if (!useArena) {
                ticketHeld[0] = true;
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET, chunk, 2, ticketOwner, true);
            }
            NativeFixtureReadiness.run(helper, name,
                    () -> level.areEntitiesLoaded(chunk.toLong()) && level.isPositionEntityTicking(origin),
                    200, () -> {
                        try (var fixture = new NativeSocietyGateRightsGameTests.Fixture(helper, origin)) {
                            try { test.run(fixture); }
                            finally {
                                for (var hunter : fixture.players) NativeGateNavigation.loggedOut(hunter.player);
                            }
                        }
                        catch (RuntimeException | Error failure) { throw failure; }
                        catch (Exception failure) { throw new IllegalStateException("Native navigation fixture failed", failure); }
                        helper.succeed();
                    }, release, () -> "fixture=" + chunk + "/uses_arena=" + useArena
                            + "/entities_loaded=" + level.areEntitiesLoaded(chunk.toLong())
                            + "/entity_ticking=" + level.isPositionEntityTicking(origin));
        } catch (RuntimeException | Error failure) {
            try { release.run(); }
            catch (RuntimeException | Error cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            throw failure;
        }
    }

    private static void assertRejectedAnchorPreservesOwners(GameTestHelper helper,
            NativeSocietyGateRightsGameTests.Fixture fixture) throws Exception {
        var countries = fixture.countryCache.get(fixture.server);
        var services = fixture.carrier.hg$getServices();
        var quarantine = fixture.carrier.hg$getQuarantinedServices();
        var variables = SololevelingModVariables.MapVariables.get(helper.getLevel());
        String cleared = variables.GatesCleared;
        boolean soloRequirement = HunterSocietyGameRules.soloPowerRequirement(helper.getLevel());
        boolean rejected = false;
        try (var unexpected = new NativeSocietyGateRightsGameTests.Fixture(helper,
                new BlockPos(2_000_000, 80, 2_000_000))) {
            throw new AssertionError("An out-of-country fixture must reject its anchor before installing shared owners");
        } catch (GameTestAssertException expected) {
            if (!expected.getMessage().equals("The selected native fixture anchor remains inside its unchanged synthetic country"))
                throw expected;
            rejected = true;
        }
        helper.assertTrue(rejected && fixture.countryCache.get(fixture.server) == countries
                        && fixture.carrier.hg$getServices() == services
                        && fixture.carrier.hg$getQuarantinedServices() == quarantine
                        && cleared.equals(variables.GatesCleared)
                        && HunterSocietyGameRules.soloPowerRequirement(helper.getLevel()) == soloRequirement,
                "A rejected fixture constructor preserves the exact country, services, quarantine, clear tokens and native gate rule");
    }

    private static void confirm(ServerPlayer player, Entity gate, GuildSavedData guilds, long tick) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("confirmActiveEntry", ServerPlayer.class,
                Entity.class, GuildSavedData.class, long.class);
        method.setAccessible(true);
        method.invoke(null, player, gate, guilds, tick);
    }

    private static void finish(ServerPlayer player, GuildSavedData guilds) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("finishRaid", ServerPlayer.class, GuildSavedData.class);
        method.setAccessible(true);
        method.invoke(null, player, guilds);
    }
}
