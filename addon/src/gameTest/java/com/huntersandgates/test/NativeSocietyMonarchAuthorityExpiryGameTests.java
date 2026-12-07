package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.monarch.MonarchAuthorityProof;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import static com.huntersandgates.policy.AuthorityLedger.Stage;

/** Separate real-player idle-expiry regression; it never stands in for a completed expedition. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchAuthorityExpiryGameTests {
    public static final String PROPERTY = "huntersgates.monarchAuthorityExpiry";
    public static final String TEST = "huntersgates:monarch_void_native_authority_idle_expiry";
    private static final String BATCH = "huntersgates_monarch_authority_idle_expiry";
    private static final Path EVIDENCE = Path.of("monarch-authority-expiry-evidence.json");

    @GameTestGenerator public static Collection<TestFunction> actualPlayerIdleExpiry() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 4_000, 0, true,
                NativeSocietyMonarchAuthorityExpiryGameTests::run)) : List.of();
    }
    @BeforeBatch(batch = BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper) {
        Fixture[] current = {null}; boolean[] closed = {false}; long started = System.nanoTime();
        Runnable close = () -> { if (!closed[0]) { closed[0] = true; if (current[0] != null) current[0].close(); } };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(180),
                        "The original real-player idle expiry has a finite wall-clock bound");
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper); current[0].prepare();
                } else if (current[0].tick()) { close.run(); helper.succeed(); }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Actual native player Authority expiry failed", failure);
            }
        });
    }

    private static final class Fixture extends NativeSocietyMonarchVoidExpeditionGameTests.Fixture {
        Consumer<PlayerTickEvent.Post> playerTickObserver;
        Map<UUID, AuthorityLedger.Fact> originalFacts;
        AuthorityLedger.Attempt abandoned;
        int nativePlayerEvents, eventsBeforeIdle, playerTicksBeforeIdle;
        long lastPlayerEvent = -1, idleStarted = -1, deadline = -1, latePayment = -1;
        boolean done;

        Fixture(GameTestHelper helper) { super(helper); }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-monarch-authority-expiry"; }
        @Override Path evidenceFile() { return EVIDENCE; }
        @Override void observe() {
            super.observe();
            playerTickObserver = event -> {
                if (event.getEntity() != hunter.player) return;
                long now = home.getGameTime();
                helper.assertTrue(now > lastPlayerEvent, "Only the original connection supplies one actual player tick per world tick");
                lastPlayerEvent = now; nativePlayerEvents++;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Post.class, playerTickObserver);
        }
        @Override boolean tick() throws Exception {
            boolean finished = super.tick();
            return done || finished;
        }
        @Override void fight(long now) throws Exception {
            if (currentAttempt == null || goalFact(0) == null) {
                super.fight(now); return;
            }
            var current = attempt();
            if (originalFacts == null) {
                var next = MonarchAuthorityProof.next(current).orElseThrow();
                helper.assertTrue(next.equals(MonarchAuthorityProof.goals("void", Stage.PARTIAL).get(1))
                                && payments.size() == 1 && current.facts().size() == 3,
                        "A single real paid spatial evasion starts the unchanged next-objective deadline");
                originalFacts = Map.copyOf(current.facts()); idleStarted = now;
                deadline = MonarchAuthorityProof.lastProvenActivity(current) + next.maximumGap();
                eventsBeforeIdle = nativePlayerEvents; playerTicksBeforeIdle = hunter.player.tickCount;
                helper.assertTrue(deadline > now && next.maximumGap() == 240,
                        "The regression observes the authored 240-tick boundary window without changing any clock");
            }
            waiting = "ordinary native player ticks through original idle deadline " + deadline;
            helper.assertTrue(current.facts().equals(originalFacts) && current.fragment().equals(startingFragment)
                            && instance.participants().contains(hunter.player.getUUID()) && !instance.completed()
                            && inside(hunter.player.position()) && hunter.player.serverLevel() == dungeon
                            && !MonarchAuthorityTrials.partialQualified(hunter.player) && !MonarchAuthorityTrials.completeQualified(hunter.player),
                    "The original connected participant stays in its real instance; idle time cannot add facts or later Authority");
            if (now <= deadline) {
                helper.assertTrue(current.status() == AuthorityLedger.AttemptStatus.ACTIVE
                                && MonarchAuthorityTrials.observing(hunter.player) && payments.size() == 1,
                        "The original attempt remains active before its actual authored deadline, with no subsequent paid action");
                return;
            }
            if (current.status() == AuthorityLedger.AttemptStatus.ACTIVE) {
                helper.assertTrue(now <= deadline + 20 && payments.size() == 1,
                        "Ordinary player ticks must abandon the idle attempt within the existing 20-tick maintenance cadence");
                return;
            }
            if (abandoned == null) {
                helper.assertTrue(current.status() == AuthorityLedger.AttemptStatus.ABANDONED
                                && current.endedAt() > deadline && current.endedAt() <= deadline + 20
                                && !MonarchAuthorityTrials.observing(hunter.player) && payments.size() == 1
                                && nativePlayerEvents - eventsBeforeIdle >= deadline - idleStarted
                                && hunter.player.tickCount > playerTicksBeforeIdle,
                        "Actual native player maintenance abandons the original idle attempt before any later action or explicit cleanup");
                abandoned = current;
            }
            helper.assertTrue(current.equals(abandoned), "An abandoned original journal remains immutable");
            if (latePayment < 0) {
                helper.assertTrue(now <= abandoned.endedAt() + 240, "The later real native cast remains a bounded negative control");
                if (AbilityCooldowns.isOnCooldown(hunter.player, "huntersgates", MonarchAuthorityProof.VOID_EVASION)) return;
                var pose = evasion(null); if (pose == null) return;
                navigate(pose.start()); hunter.player.setYRot(pose.yaw()); hunter.player.setXRot(0);
                var before = hunter.player.position(); paid(MonarchAuthorityProof.VOID_EVASION);
                hunter.acknowledgeNativeTeleports();
                helper.assertTrue(before.distanceTo(hunter.player.position()) >= 4 && nativeTarget(pose.threat())
                                && payments.size() == 2 && attempt().equals(abandoned) && !MonarchAuthorityTrials.observing(hunter.player),
                        "A later real paid spatial outcome cannot revive or credit the abandoned original attempt");
                latePayment = now; return;
            }
            if (now - latePayment < 40) return;
            var ledger = PowerPolicyServer.authorityLedger(server);
            helper.assertTrue(attempt().equals(abandoned) && !MonarchAuthorityTrials.observing(hunter.player)
                            && ledger.progress(holder(), "void").orElseThrow().stage() == Stage.ATTUNED
                            && ledger.fragments().get(startingFragment).consumed() && copies(startingFragment) == 0
                            && ledger.transactions().values().stream().filter(t -> t.kind() == AuthorityLedger.TxKind.CONSUME
                                && t.fragment().equals(startingFragment)).count() == 1,
                    "Later native ticks retain only original attunement and its single consumption, without refund, resume or later grant");
            helper.assertTrue(PowerPolicyServer.checkpointAuthority(server), "The abandoned journal reaches its original native world file");
            var storage = home.getDataStorage();
            var saved = PowerPolicySavedData.load(storage.readTagFromDisk(PowerPolicySavedData.NAME, null,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getCompound("data"), server.registryAccess());
            helper.assertTrue(saved.healthy() && saved.authority().attempts().get(currentAttempt).equals(abandoned)
                            && saved.authority().progress(holder(), "void").orElseThrow().stage() == Stage.ATTUNED
                            && GateDepositLedger.get(server).receipt(instance.id()).isPresent(),
                    "Actual compressed native readback preserves abandonment and the independent original exceptional admission receipt");
            checkpoint("world-policy.dat", server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(PowerPolicySavedData.NAME + ".dat"));
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("scope", "native_monarch_authority_player_idle_expiry");
            row.put("test", TEST); row.put("run", runId.toString()); row.put("result", "pass");
            row.put("holder", holder().key()); row.put("instance", instance.id().toString());
            row.put("attempt", currentAttempt.toString()); row.put("fragment", startingFragment.toString());
            row.put("trial_started", trialStarted); row.put("idle_started", idleStarted); row.put("authored_deadline", deadline);
            row.put("abandoned_at", abandoned.endedAt()); row.put("late_paid_cast_at", latePayment);
            row.put("native_player_ticks_while_idle", nativePlayerEvents - eventsBeforeIdle);
            row.put("actual_paid_casts", casts); row.put("facts_retained", originalFacts.size());
            row.put("native_time_unmodified", true); row.put("direct_tick_or_outcome_calls", false);
            row.put("automatic_player_tick_abandonment", true); row.put("later_paid_outcome_cannot_resume", true);
            row.put("original_fragment_consumed_once", true); row.put("world_owner_disk_readback", true);
            row.put("partial_or_complete_granted", false); row.put("completed_expedition_acceptance", false);
            row.put("prerequisites", "explicit earned mastery, System, Job Change, starting physical Fragment and controlled entrant; original native gate and first paid trial outcome are real");
            row.put("native_checkpoints", checkpoints);
            Files.writeString(EVIDENCE, new GsonBuilder().setPrettyPrinting().create().toJson(row)); done = true;
        }
        @Override public void close() {
            if (playerTickObserver != null) { NeoForge.EVENT_BUS.unregister(playerTickObserver); playerTickObserver = null; }
            super.close();
        }
    }
}
