package com.huntersandgates.test;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.tournament.TournamentService;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Exercises Minecraft's live section iterator, not a synthetic leave event. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class EntityDepartureGameTests {
    @GameTest(template = "formation_arena", batch = "native_entity_departure", timeoutTicks = 100)
    public static void chunkDemotionRetiresNpcEffectsAfterTraversalAndRejectsRapidReuse(GameTestHelper h) {
        var f = new Fixture(h);
        try {
            var ability = PowerCatalog.get().abilities().get("bone_barrage");
            var lease = PowerEngine.lease(f.actor, ability.id(), ability.steps().getFirst());
            var session = PowerCombat.castSession(f.actor);
            h.assertTrue(lease != null && lease.valid(f.actor), "Original NPC effect lease is live before native demotion");
            var effects = List.of(f.effect(), f.effect(), f.effect());
            for (var effect : effects) h.assertTrue(SectionPos.of(effect.blockPosition()).equals(SectionPos.of(f.actor.blockPosition())),
                    "All owned effects share the actual owner section being iterated");
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(EntityDepartureCleanup.pending(f.actor) && !PowerCombat.isCurrentSession(f.actor, session)
                            && !lease.valid(f.actor) && effects.stream().noneMatch(Entity::isRemoved),
                    "Leave revokes the old lease immediately without mutating Minecraft's live section iterator");
            f.visibility(Visibility.TICKING);
            h.assertTrue(f.level.getEntity(f.actor.getUUID()) == f.actor && !lease.valid(f.actor)
                            && !PowerEngine.execute(f.actor, ability)
                            && PowerEffectEntity.spawn(f.actor, ability.id(), PowerEffectEntity.SIGIL,
                                    f.actor.position(), f.actor.position(), .2f, 100) == null,
                    "Rapid native re-tracking of the same body cannot acquire a new effect before old ownership drains");
            h.runAfterDelay(1, () -> {
                try {
                    h.assertTrue(!EntityDepartureCleanup.pending(f.actor) && effects.stream().allMatch(Entity::isRemoved)
                                    && !PowerCombat.isCurrentSession(f.actor, session),
                            "The real server Post boundary removes every retired effect without reviving its session");
                    var fresh = f.effect();
                    h.assertTrue(!PowerCombat.castSession(f.actor).equals(session), "A later admitted effect has a new native ownership session");
                    PowerCombat.clear(f.actor);
                    h.assertTrue(fresh.isRemoved(), "Explicit clear outside a leave callback remains synchronous");
                    var stopping = f.effect();
                    f.visibility(Visibility.HIDDEN); f.visibility(Visibility.TICKING);
                    h.assertTrue(!stopping.isRemoved() && EntityDepartureCleanup.pending(f.actor), "A second real departure remains pending until a safe boundary");
                    EntityDepartureCleanup.stopping(new ServerStoppingEvent(f.level.getServer()));
                    h.assertTrue(stopping.isRemoved() && !EntityDepartureCleanup.pending(f.actor),
                            "The real stop-handler implementation drains owned cleanup even without another ordinary Post tick");
                    f.close(); h.succeed();
                } catch (RuntimeException | Error failure) { f.close(); throw failure; }
            });
        } catch (RuntimeException | Error failure) { f.close(); throw failure; }
    }

    @GameTest(template = "formation_arena", batch = "native_entity_departure", timeoutTicks = 100)
    public static void nativeTournamentReturnMovesOnlyAfterSectionTraversal(GameTestHelper h) {
        var f = new Fixture(h);
        try {
            var start = f.actor.position();
            var destination = start.add(start.x - f.chunk.getMinBlockX() < 8 ? 10 : -10, 0, 0);
            h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");
            var initialObservation = com.huntersandgates.platform.StandableObservation.begin(f.actor, destination);
            try {
                var floor = BlockPos.containing(destination).below();
                f.floor = floor; f.oldFloor = f.level.getBlockState(floor);
                com.huntersandgates.platform.StandableObservation.supportWrite(initialObservation,
                        f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2));
                h.assertTrue(observeInitialStandableReturn(initialObservation,
                                com.huntersandgates.platform.PowerTargets.standable(f.actor, destination), start, destination),
                        "The saved native return destination is already loaded, unobstructed, dry and supported for the actual actor bounds");
            } finally {
                publishInitialStandability(initialObservation, false, false, start, destination);
            }
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness());
            float health = f.actor.getHealth();
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "The native leave callback retains the saved return without moving its current section entry");
            f.visibility(Visibility.TICKING);
            h.runAfterDelay(1, () -> {
                try {
                    boolean distanceEvaluated = false, returnTagEvaluated = false, pendingEvaluated = false;
                    boolean healthEvaluated = false, witnessesEvaluated = false;
                    double guardDistanceSquared = Double.NaN;
                    boolean guardReturnTagPresent = false, guardPending = false, guardWitnessesPresent = false;
                    float guardHealth = Float.NaN;
                    // Flags are consumed only after this expression returned normally. Every flag factor is true.
                    boolean safeReturn = (distanceEvaluated = true)
                                    && (guardDistanceSquared = f.actor.position().distanceToSqr(destination)) < .001
                                    && (returnTagEvaluated = true)
                                    && !(guardReturnTagPresent = f.actor.getPersistentData().contains("huntersgates:tournament_return"))
                                    && (pendingEvaluated = true) && !(guardPending = EntityDepartureCleanup.pending(f.actor))
                                    && (healthEvaluated = true) && (guardHealth = f.actor.getHealth()) <= health
                                    && (witnessesEvaluated = true)
                                    && (guardWitnessesPresent = witnesses.stream().noneMatch(Entity::isRemoved));
                    try {
                        if (!safeReturn) observeTournamentReturnFailure(start, destination, health,
                                distanceEvaluated, guardDistanceSquared, returnTagEvaluated, guardReturnTagPresent,
                                pendingEvaluated, guardPending, healthEvaluated, guardHealth,
                                witnessesEvaluated, guardWitnessesPresent);
                    } finally {
                        h.assertTrue(safeReturn,
                                "Safe departure restores only the owned return, grants no health and preserves other section occupants");
                    }
                    f.actor.getPersistentData().put("huntersgates:tournament_return", saved.copy());
                    TournamentService.departed(f.actor);
                    h.assertTrue(!f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                            "Explicit tournament departure remains synchronous outside native traversal");
                    f.close(); h.succeed();
                } catch (RuntimeException | Error failure) { f.close(); throw failure; }
            });
        } catch (RuntimeException | Error failure) { f.close(); throw failure; }
    }

    /** Identity tap: publication is bounded and cannot replace the original Boolean. */
    private static boolean observeInitialStandableReturn(
            com.huntersandgates.platform.StandableObservation.Scope scope, boolean original,
            Vec3 start, Vec3 destination) {
        try { publishInitialStandability(scope, true, original, start, destination); }
        catch (Throwable unavailable) {}
        return original;
    }

    /** Called again from finally only to close an uncompleted original call; never retries publication. */
    private static void publishInitialStandability(
            com.huntersandgates.platform.StandableObservation.Scope scope,
            boolean originalReturned, boolean originalValue, Vec3 start, Vec3 destination) {
        try {
            var original = com.huntersandgates.platform.StandableObservation.finish(scope, originalReturned, originalValue);
            if (original == null) return;
            var report = new java.util.LinkedHashMap<String, Object>();
            report.put("kind", "read_only_tournament_initial_standability_v1");
            report.put("scope", "One current fixture invocation; original lazy predicates only; no additional native query");
            String commit = System.getenv("GITHUB_SHA");
            report.put("source_commit", commit != null && commit.matches("[0-9a-f]{40}") ? commit : null);
            report.put("original_test_timeout_ticks", "100");
            report.put("original_start", new String[] {
                    Double.toString(start.x), Double.toString(start.y), Double.toString(start.z) });
            report.put("original_destination", new String[] {
                    Double.toString(destination.x), Double.toString(destination.y), Double.toString(destination.z) });
            report.put("observation", original);
            report.put("limits", List.of(
                    "Captured=false means no successful capture, not proof that a getter was uninvoked",
                    "Predicates are sequential and not an atomic terrain snapshot",
                    "A support-setBlock Boolean is not a replacement for the original sturdy result",
                    "Unavailable collision-view neighbors use the original barrier fallback",
                    "A zero counter with an unobserved enclosing stage is not proof that stage ran",
                    "Feet construction is marked without adding BlockPos getters",
                    "No blocker identity, collision shape or later deferred-return outcome is measured"));
            var gson = new com.google.gson.GsonBuilder().setPrettyPrinting().serializeNulls().create();
            String json = gson.toJson(report) + "\n";
            byte[] bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            boolean longLine = json.lines().anyMatch(line -> line.length() > 512);
            if (bytes.length > 8192 || longLine) {
                var refusal = new java.util.LinkedHashMap<String, Object>();
                refusal.put("kind", "read_only_tournament_initial_standability_v1");
                refusal.put("status", "refused");
                refusal.put("reason", "payload_bound");
                refusal.put("original_payload_bytes", Integer.toString(bytes.length));
                refusal.put("line_limit_exceeded", longLine);
                json = gson.toJson(refusal) + "\n";
                bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512)) return;
            }
            try {
                var cwd = java.nio.file.Path.of("").toAbsolutePath().normalize();
                String profile = switch (cwd.getFileName().toString()) {
                    case "gametest-world" -> "full";
                    case "gametest-without-society" -> "without-society";
                    default -> null;
                };
                if (profile != null) {
                    var directory = cwd.getParent().resolve("modern-native-evidence");
                    java.nio.file.Files.createDirectories(directory);
                    var path = directory.resolve(profile + "-tournament-initial-standability-observation.json");
                    java.nio.file.Files.write(path, bytes);
                    if (!java.util.Arrays.equals(bytes, java.nio.file.Files.readAllBytes(path))) return;
                }
            } catch (Throwable fileUnavailable) {}
            var logger = com.mojang.logging.LogUtils.getLogger();
            logger.error("HG_NATIVE_TOURNAMENT_INITIAL_STANDABILITY_BEGIN");
            String capturedJson = json;
            capturedJson.lines().forEach(line -> logger.error("{}", line));
            logger.error("HG_NATIVE_TOURNAMENT_INITIAL_STANDABILITY_END");
        } catch (Throwable unavailable) {}
    }

    /** Original normal-return operands only; later short-circuited operands remain unobserved. */
    private static void observeTournamentReturnFailure(Vec3 start, Vec3 destination, float originalHealth,
            boolean distanceEvaluated, double distanceSquared, boolean returnTagEvaluated, boolean returnTagPresent,
            boolean pendingEvaluated, boolean pending, boolean healthEvaluated, float currentHealth,
            boolean witnessesEvaluated, boolean witnessesPresent) {
        try {
            var report = new java.util.LinkedHashMap<String, Object>();
            report.put("kind", "read_only_tournament_return_guard_failure_v2");
            report.put("source_commit", boundedObservationText(System.getenv("GITHUB_SHA")));
            report.put("frozen_original_guard_pass", false);
            report.put("scope", "Original returned guard operands from the held fixture actor and original witness stream; no diagnostic entity queries");
            report.put("guard_completed_normally", true);
            report.put("operand_reads_are_not_atomic", true);
            report.put("later_short_circuited_operands_are_unobserved", true);
            report.put("original_test_timeout_ticks", 100);
            report.put("original_observation_delay_ticks", 1);
            report.put("original_start", observationPosition(start));
            report.put("saved_destination", observationPosition(destination));
            report.put("original_health", observationNumber(originalHealth));
            var operands = new java.util.LinkedHashMap<String, Object>();
            operands.put("destination_distance_squared", observedGuardOperand(distanceEvaluated,
                    distanceEvaluated ? observationNumber(distanceSquared) : null));
            operands.put("return_tag_present", observedGuardOperand(returnTagEvaluated,
                    returnTagEvaluated ? returnTagPresent : null));
            operands.put("cleanup_pending", observedGuardOperand(pendingEvaluated,
                    pendingEvaluated ? pending : null));
            operands.put("actor_health", observedGuardOperand(healthEvaluated,
                    healthEvaluated ? observationNumber(currentHealth) : null));
            operands.put("original_witness_stream_none_removed", observedGuardOperand(witnessesEvaluated,
                    witnessesEvaluated ? witnessesPresent : null));
            report.put("original_guard_operands", operands);
            report.put("original_predicates", List.of("distance_squared < 0.001", "return_tag_present == false",
                    "cleanup_pending == false", "actor_health <= original_health", "witness_stream_none_removed == true"));
            report.put("not_measured", List.of("later short-circuited guard operands",
                    "individual witness predicate calls", "destination load/collision/liquid/support at restoration",
                    "actor pose or health at the earlier Post drain", "intermediate actor changes"));
            String json = new com.google.gson.GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n";
            byte[] bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if (bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512)) {
                com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_TOURNAMENT_RETURN_UNAVAILABLE payload_bound"); return;
            }
            try {
                var cwd = java.nio.file.Path.of("").toAbsolutePath().normalize();
                String profile = switch (cwd.getFileName().toString()) {
                    case "gametest-world" -> "full";
                    case "gametest-without-society" -> "without-society";
                    default -> null;
                };
                if (profile != null) {
                    var directory = cwd.getParent().resolve("modern-native-evidence");
                    java.nio.file.Files.createDirectories(directory);
                    java.nio.file.Files.write(directory.resolve(profile + "-tournament-return-failure-observation.json"), bytes);
                } else com.mojang.logging.LogUtils.getLogger().error(
                        "HG_NATIVE_TOURNAMENT_RETURN_FILE_UNAVAILABLE unexpected_working_directory");
            } catch (Exception | LinkageError unavailable) {
                com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_TOURNAMENT_RETURN_FILE_UNAVAILABLE {}",
                        unavailable.getClass().getSimpleName());
            }
            var logger = com.mojang.logging.LogUtils.getLogger();
            logger.error("HG_NATIVE_TOURNAMENT_RETURN_FAILURE_BEGIN");
            json.lines().forEach(line -> logger.error("{}", line));
            logger.error("HG_NATIVE_TOURNAMENT_RETURN_FAILURE_END");
        } catch (Exception | LinkageError unavailable) {
            com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_TOURNAMENT_RETURN_UNAVAILABLE {}",
                    unavailable.getClass().getSimpleName());
        }
    }

    private static java.util.Map<String, Object> observedGuardOperand(boolean evaluated, Object value) {
        var row = new java.util.LinkedHashMap<String, Object>();
        row.put("evaluated", evaluated);
        row.put("value", evaluated ? value : null);
        return row;
    }

    private static List<Object> observationPosition(Vec3 position) {
        return List.of(observationNumber(position.x), observationNumber(position.y), observationNumber(position.z));
    }
    private static Object observationNumber(double value) {
        return Double.isFinite(value) ? value : Double.toString(value);
    }
    private static String boundedObservationText(String value) {
        return value == null || value.length() <= 160 ? value : value.substring(0, 160) + "[omitted]";
    }

    @SuppressWarnings("unchecked")
    static PersistentEntitySectionManager<Entity> manager(ServerLevel level) {
        try {
            Field field = ServerLevel.class.getDeclaredField("entityManager"); field.setAccessible(true);
            return (PersistentEntitySectionManager<Entity>) field.get(level);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Pinned native entity manager is unavailable", failure); }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;
        final ServerLevel level;
        final HunterEntity actor;
        final ChunkPos chunk;
        final List<Entity> bodies = new ArrayList<>();
        boolean closed;
        BlockPos floor;
        net.minecraft.world.level.block.state.BlockState oldFloor;
        Fixture(GameTestHelper h) {
            this.h = h; level = h.getLevel();
            var point = h.absolutePos(new BlockPos(16, 2, 16)); chunk = new ChunkPos(point);
            actor = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            h.assertTrue(actor != null, "The pinned native Hunter entity exists");
            actor.setPos(chunk.getMinBlockX() + 8.5, point.getY(), chunk.getMinBlockZ() + 8.5);
            actor.setNoAi(true); actor.setNoGravity(true);
            h.testInfo.addListener(new GameTestListener() {
                @Override public void testStructureLoaded(GameTestInfo test) {}
                @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { close(); }
            });
            actor.getPersistentData().putString("huntersgates_family_v1", PowerFamily.SANS.id());
            NpcPowerProfiles.ensure(actor);
            h.assertTrue(level.addFreshEntity(actor), "Native Hunter is admitted to the actual section manager");
            bodies.add(actor); visibility(Visibility.TICKING);
            h.assertTrue(level.getEntity(actor.getUUID()) == actor && PowerCombat.canUseAbility(actor, "bone_barrage"),
                    "The original unmanaged starter permission is available in the loaded native section");
        }
        PowerEffectEntity effect() {
            var effect = PowerEffectEntity.spawn(actor, "bone_barrage", PowerEffectEntity.SIGIL, actor.position(), actor.position(), .2f, 100);
            h.assertTrue(effect != null && !effect.isRemoved(), "Original owned effect enters the same native entity section");
            bodies.add(effect); return effect;
        }
        Entity witness() {
            var entity = EntityType.HUSK.create(level); h.assertTrue(entity != null, "Native section witness exists");
            entity.setNoAi(true); entity.setNoGravity(true); entity.setPos(actor.position().add(0, 0, 2));
            h.assertTrue(level.addFreshEntity(entity), "Independent witness is admitted after the owner in the same live section");
            bodies.add(entity); return entity;
        }
        void visibility(Visibility visibility) { manager(level).updateChunkStatus(chunk, visibility); }
        @Override public void close() {
            if (closed) return; closed = true;
            visibility(Visibility.TICKING); PowerCombat.clear(actor);
            actor.getPersistentData().remove("huntersgates:tournament_return");
            bodies.forEach(Entity::discard);
            if (floor != null) level.setBlock(floor, oldFloor, 2);
        }
    }
}
