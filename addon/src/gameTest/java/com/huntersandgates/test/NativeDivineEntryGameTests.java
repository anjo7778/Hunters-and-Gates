package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterOperationalState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Fast transformed-runtime denial gate. Prior Authority is controlled; no earned-route claim is made. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeDivineEntryGameTests {
    public static final String PROPERTY = "huntersgates.npcDivineEntry";
    public static final String TEST = "huntersgates:npc_divine_native_entry";
    private static final String BATCH = "huntersgates_npc_divine_native_entry";

    @GameTestGenerator public static Collection<TestFunction> nativeEntryLifetime() {
        return Boolean.getBoolean(PROPERTY) ? List.of(new TestFunction(BATCH, TEST, "huntersgates:empty", 12_000, 0, true,
                NativeDivineEntryGameTests::run)) : List.of();
    }
    @BeforeBatch(batch = BATCH) public static void prepareCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = BATCH) public static void restoreCapital(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper) {
        NativeSocietyDivineReachabilityGameTests.Fixture[] current = {null};
        boolean[] closed = {false}; int[] component = {0}; long start = System.nanoTime();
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
                helper.assertTrue(System.nanoTime() - start < TimeUnit.MINUTES.toNanos(5),
                        "Actual native entry, paid observation and original abandon remain bounded");
                if (current[0] == null) {
                    if (!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) return;
                    current[0] = component[0] == 0 ? new Fixture(helper)
                            : new NativeDivineScopeControls.Fixture(helper, NativeDivineScopeControls.Control.values()[component[0] - 1]);
                    current[0].prepare();
                } else if (current[0].tick()) {
                    current[0].close(); current[0] = null; component[0]++;
                    if (component[0] == 1 + NativeDivineScopeControls.Control.values().length) { close.run(); helper.succeed(); }
                }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native Divine entry lifetime control failed", failure);
            }
        });
    }

    static final class Fixture extends NativeSocietyDivineReachabilityGameTests.Fixture {
        final boolean priorDivine;
        long disconnectAt = -1;
        boolean harmlessCandidate, invalidityRetired, firstAssertionObserved;
        Fixture(GameTestHelper helper) {
            super(helper, "absolute"); priorDivine = EvolutionPolicyServer.npcDivineEvolutionEnabled(server);
            NativeDivineEntryObservation.begin(this);
        }
        @Override boolean ordinaryEntryCombat() { return true; }
        @Override String runProperty() { return PROPERTY; }
        @Override String runDirectory() { return "gametest-npc-divine-entry"; }
        @Override Path evidenceFile() { return Path.of("npc-divine-entry-evidence.json"); }
        @Override void beforeEntry() { super.beforeEntry(); flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true); }
        @Override boolean tick() throws Exception {
            if (disconnectAt < 0) return super.tick();
            helper.assertTrue(home.getGameTime() - disconnectAt < 100, "The real native disconnect settles its original interrupted session");
            if (hunter.player.getPersistentData().hasUUID("hs_active_gate") || !raidBody.isRemoved()) return false;
            helper.assertTrue(!connection.isConnected() && profiles.stream().noneMatch(p -> p.operationalState == HunterOperationalState.RAIDING)
                            && profiles.stream().allMatch(p -> NativeDivineEvolutionStorage.state(p) == null)
                            && attempt() == null && boss.isAlive() && boss.getHealth() == initialBossHealth
                            && !instance.completed() && realDeaths == 0 && realDrops == 0 && altarStrikes == 0,
                    "Only original interrupted-session cleanup releases the admitted party; it grants no clear or certificate");
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("test", TEST); row.put("status", "pass"); row.put("fresh_world_run", runId.toString());
            row.put("scope", "native_entry_paid_invalidity_and_abandon_only"); row.put("controlled_prior_authority", true);
            row.put("hunter", finderProfile.hunterId.toString()); row.put("body", raidBody.getStringUUID());
            row.put("gate", gate.getStringUUID()); row.put("instance", instance.id().toString()); row.put("boss", boss.getStringUUID());
            row.put("own_ore_receipt", NativeDivineScopeControls.nativeDepositHash(server, instance.id()));
            row.put("native_transit", nativeTransitEvidence());
            row.put("native_entry_combat", nativeEntryCombatEvidence());
            row.put("paid_casts", paid.values().stream().map(NativeDivineAuthorityTrials::receipt).toList());
            row.put("native_closed_window_refused", closedBeamDenied); row.put("unrelated_candidate_harmless", harmlessCandidate);
            row.put("observed_bound_marker_invalidity_retired", invalidityRetired); row.put("actual_native_disconnect_abandoned", true);
            row.put("earned_divine_certificate", false); row.put("native_elapsed_ticks", home.getGameTime() - startedTick);
            Files.writeString(evidenceFile(), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_DIVINE_NATIVE_ENTRY_PASS {}", new GsonBuilder().create().toJson(row)); return true;
        }
        @Override void fight(long now) throws Exception {
            if (!closedBeamDenied) { super.fight(now); return; }
            var attempt = attempt();
            if (!firstAssertionObserved) {
                firstAssertionObserved = true; NativeDivineEntryObservation.fixture("first_closed_beam_assertion");
            }
            helper.assertTrue(attempt != null && field(attempt, "boss") == boss && field(attempt, "admission") != null,
                    "The first controlled boss-measurement payment bound its exact original native encounter without causing damage"
                            + ": attempt=" + (attempt != null) + ", boss=" + (attempt != null && field(attempt, "boss") == boss)
                            + ", admission=" + (attempt != null && field(attempt, "admission") != null));
            if (!harmlessCandidate) {
                var bind = attempt.getClass().getDeclaredMethod("bind", LivingEntity.class); bind.setAccessible(true);
                helper.assertTrue(Boolean.FALSE.equals(bind.invoke(attempt, hunter.player)) && attempt() == attempt,
                        "An unrelated candidate cannot cancel the actual original bound encounter"); harmlessCandidate = true;
            }
            if (now < realNativeDecisionReady || !com.huntersandgates.society.NativePowerStorage.state(raidBody).orElseThrow().ready("divine_energy_1", now)) return;
            var tags = boss.getPersistentData(); String original = tags.getString(DungeonMobLevelAdapter.MARKER_TAG);
            try {
                tags.putString(DungeonMobLevelAdapter.MARKER_TAG, "fixture:temporarily_wrong_marker");
                var actualPaid = super.requestPaidBeam(now);
                helper.assertTrue(actualPaid != null && attempt() == null,
                        "A real separate native payment observes the changed bound marker and retires its captured attempt");
            } finally { tags.putString(DungeonMobLevelAdapter.MARKER_TAG, original); }
            invalidityRetired = attempt() == null;
            helper.assertTrue(invalidityRetired && paid.size() == 2 && boss.getHealth() == initialBossHealth,
                    "Restoring the exact native marker in the same call cannot restore paid evidence or evade God protection");
            disconnectAt = now;
            hunter.player.connection.disconnect(Component.literal("Completed native Divine entry lifetime control"));
        }
        private Object attempt() throws ReflectiveOperationException {
            var get = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class); get.setAccessible(true); return get.invoke(null, raidBody);
        }
        private Object field(Object owner, String name) throws ReflectiveOperationException {
            var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
        }
        @Override public void close() {
            if (closed) return;
            try { flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, priorDivine); super.close(); }
            finally { NativeDivineEntryObservation.end(this); }
        }
    }
    private NativeDivineEntryGameTests() {}
}
