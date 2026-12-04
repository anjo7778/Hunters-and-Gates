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
            var floor = BlockPos.containing(destination).below();
            f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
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
                    boolean safeReturn = f.actor.position().distanceToSqr(destination) < .001
                                    && !f.actor.getPersistentData().contains("huntersgates:tournament_return")
                                    && !EntityDepartureCleanup.pending(f.actor) && f.actor.getHealth() <= health
                                    && witnesses.stream().noneMatch(Entity::isRemoved);
                    try {
                        if (!safeReturn) observeTournamentReturnFailure(f, start, destination, health, witnesses);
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

    /** Terminal held-reference reads only; the original frozen assertion still fails. */
    private static void observeTournamentReturnFailure(Fixture f, Vec3 start, Vec3 destination,
            float originalHealth, List<Entity> witnesses) {
        try {
            var actor = f.actor;
            var position = actor.position();
            float currentHealth = actor.getHealth();
            boolean pending = EntityDepartureCleanup.pending(actor);
            var data = actor.getPersistentData();
            boolean returnPresent = data.contains("huntersgates:tournament_return");
            var report = new java.util.LinkedHashMap<String, Object>();
            report.put("kind", "read_only_tournament_return_failure_v1");
            report.put("source_commit", boundedObservationText(System.getenv("GITHUB_SHA")));
            report.put("frozen_original_guard_pass", false);
            report.put("scope", "Held original actor, destination, witnesses and existing tag/queue scalars after the unchanged one-delay assertion failed");
            report.put("snapshot_reads_are_not_atomic", true);
            report.put("snapshot_conjuncts_are_post_predicate_reads", true);
            report.put("original_test_timeout_ticks", 100);
            report.put("original_observation_delay_ticks", 1);
            report.put("original_start", observationPosition(start));
            report.put("saved_destination", observationPosition(destination));
            report.put("actor_uuid", actor.getUUID().toString());
            report.put("actor_tick_count", actor.tickCount);
            report.put("actor_position", observationPosition(position));
            report.put("actor_removed", actor.isRemoved());
            report.put("actor_removal_reason", String.valueOf(actor.getRemovalReason()));
            report.put("actor_health", observationNumber(currentHealth));
            report.put("actor_max_health", observationNumber(actor.getMaxHealth()));
            report.put("original_health", observationNumber(originalHealth));
            report.put("destination_distance_squared", observationNumber(position.distanceToSqr(destination)));
            report.put("return_tag_present", returnPresent);
            if (returnPresent) {
                var tag = data.getCompound("huntersgates:tournament_return");
                report.put("remaining_return", java.util.Map.of(
                        "dimension", boundedObservationText(tag.getString("dimension")),
                        "position", List.of(observationNumber(tag.getDouble("x")),
                                observationNumber(tag.getDouble("y")), observationNumber(tag.getDouble("z")))));
            }
            report.put("pending_any", pending);
            report.put("pending_combat", EntityDepartureCleanup.pending(actor, EntityDepartureCleanup.Owner.COMBAT));
            report.put("pending_tournament", EntityDepartureCleanup.pending(actor, EntityDepartureCleanup.Owner.TOURNAMENT));
            var rows = new ArrayList<java.util.Map<String, Object>>();
            boolean witnessesPresent = true;
            for (int i = 0; i < Math.min(2, witnesses.size()); i++) {
                Entity witness = witnesses.get(i);
                boolean removed = witness.isRemoved();
                witnessesPresent &= !removed;
                rows.add(java.util.Map.of("uuid", witness.getUUID().toString(), "removed", removed,
                        "removal_reason", String.valueOf(witness.getRemovalReason()),
                        "tick_count", witness.tickCount, "position", observationPosition(witness.position())));
            }
            report.put("witness_count", witnesses.size());
            report.put("witnesses", rows);
            report.put("witnesses_omitted", Math.max(0, witnesses.size() - rows.size()));
            report.put("snapshot_conjuncts", java.util.Map.of(
                    "at_saved_destination", position.distanceToSqr(destination) < .001,
                    "return_tag_absent", !returnPresent, "pending_absent", !pending,
                    "no_health_increase", currentHealth <= originalHealth,
                    "original_witnesses_not_removed", witnesses.size() == rows.size() && witnessesPresent));
            report.put("not_measured", List.of("destination load/collision/liquid/support at restoration",
                    "actor pose or health at the earlier Post drain", "intermediate actor changes"));
            String json = new com.google.gson.GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n";
            byte[] bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if (bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512)) {
                System.out.println("HG_NATIVE_TOURNAMENT_RETURN_UNAVAILABLE payload_bound"); return;
            }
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
            } else System.out.println("HG_NATIVE_TOURNAMENT_RETURN_FILE_UNAVAILABLE unexpected_working_directory");
            System.out.println("HG_NATIVE_TOURNAMENT_RETURN_FAILURE_BEGIN");
            System.out.print(json);
            System.out.println("HG_NATIVE_TOURNAMENT_RETURN_FAILURE_END");
        } catch (Exception | LinkageError unavailable) {
            System.out.println("HG_NATIVE_TOURNAMENT_RETURN_UNAVAILABLE " + unavailable.getClass().getSimpleName());
        }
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
