package com.huntersandgates.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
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
            var bounds = h.testInfo.getStructureBounds();
            // The native arena is encased in barriers. Either ten-block direction
            // crosses this chunk-centered actor's section; choose the interior.
            var destination = start.add(start.x < bounds.getCenter().x ? 10 : -10, 0, 0);
            h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");
            var floor = BlockPos.containing(destination).below();
            f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            var body = f.actor.getBoundingBox().move(destination.subtract(start));
            h.assertTrue(body.minX >= bounds.minX && body.maxX <= bounds.maxX
                            && body.minY >= bounds.minY && body.maxY <= bounds.maxY
                            && body.minZ >= bounds.minZ && body.maxZ <= bounds.maxZ,
                    "The full saved return body remains inside the actual native arena bounds");
            h.assertTrue(PowerTargets.standable(f.actor, destination),
                    "The saved return has real loaded support and clear native body space before departure");
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness());
            float health = f.actor.getHealth();
            departureObservation("before_native_demotion", f, destination, health, witnesses);
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "The native leave callback retains the saved return without moving its current section entry");
            f.visibility(Visibility.TICKING);
            departureObservation("after_native_retracking", f, destination, health, witnesses);
            h.runAfterDelay(1, () -> {
                try {
                    String observation = departureObservation("after_original_one_tick_delay", f, destination, health, witnesses);
                    h.assertTrue(f.actor.position().distanceToSqr(destination) < .001
                                    && !f.actor.getPersistentData().contains("huntersgates:tournament_return")
                                    && !EntityDepartureCleanup.pending(f.actor) && f.actor.getHealth() <= health
                                    && witnesses.stream().noneMatch(Entity::isRemoved),
                            "Safe departure restores only the owned return, grants no health and preserves other section occupants; " + observation);
                    f.actor.getPersistentData().put("huntersgates:tournament_return", saved.copy());
                    TournamentService.departed(f.actor);
                    h.assertTrue(!f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                            "Explicit tournament departure remains synchronous outside native traversal");
                    f.close(); h.succeed();
                } catch (RuntimeException | Error failure) { f.close(); throw failure; }
            });
        } catch (RuntimeException | Error failure) { f.close(); throw failure; }
    }

    @GameTest(template = "formation_arena", batch = "native_entity_departure", timeoutTicks = 100)
    public static void nativeTournamentReturnRefusesActualArenaBarrierAfterSectionTraversal(GameTestHelper h) {
        var f = new Fixture(h);
        try {
            var start = f.actor.position();
            var bounds = h.testInfo.getStructureBounds();
            var destination = new Vec3(bounds.minX - .5, start.y, start.z);
            h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk),
                    "The original native west wall lies across a real section boundary from the owner");
            var feet = BlockPos.containing(destination);
            var floor = feet.below();
            f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(f.level.hasChunkAt(feet)
                            && f.level.getBlockState(feet).is(Blocks.BARRIER)
                            && f.level.getBlockState(feet.above()).is(Blocks.BARRIER)
                            && !PowerTargets.standable(f.actor, destination),
                    "The real native arena barrier obstructs the saved return body despite its original floor support");
            var feetBlock = f.level.getBlockState(feet); var headBlock = f.level.getBlockState(feet.above());
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness());
            float health = f.actor.getHealth();
            departureObservation("blocked_before_native_demotion", f, destination, health, witnesses);
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "The live traversal defers even an obstructed saved return without moving the owner");
            f.visibility(Visibility.TICKING);
            departureObservation("blocked_after_native_retracking", f, destination, health, witnesses);
            h.runAfterDelay(1, () -> {
                try {
                    String observation = departureObservation("blocked_after_original_one_tick_delay", f, destination, health, witnesses);
                    h.assertTrue(f.actor.position().equals(start)
                                    && !f.actor.getPersistentData().contains("huntersgates:tournament_return")
                                    && !EntityDepartureCleanup.pending(f.actor) && f.actor.getHealth() <= health
                                    && witnesses.stream().noneMatch(Entity::isRemoved)
                                    && !f.actor.isRemoved() && f.level.getEntity(f.actor.getUUID()) == f.actor,
                            "Native cleanup refuses the obstructed return, drains its owned record, grants no health and preserves all original bodies; " + observation);
                    h.assertTrue(f.level.hasChunkAt(feet) && f.level.getBlockState(feet).equals(feetBlock)
                                    && f.level.getBlockState(feet.above()).equals(headBlock)
                                    && !PowerTargets.standable(f.actor, destination),
                            "Refusing the saved return leaves the original native body and head barriers intact");
                    f.close(); h.succeed();
                } catch (RuntimeException | Error failure) { f.close(); throw failure; }
            });
        } catch (RuntimeException | Error failure) { f.close(); throw failure; }
    }

    /** Three bounded passive snapshots; the failing XML retains the actual operands even when logs are truncated. */
    private static String departureObservation(String boundary, Fixture f, Vec3 destination, float health, List<Entity> witnesses) {
        var value = new JsonObject();
        value.addProperty("boundary", boundary);
        value.addProperty("world_tick", f.level.getGameTime());
        value.addProperty("actor_tick", f.actor.tickCount);
        value.addProperty("actor_uuid", f.actor.getStringUUID());
        value.addProperty("original_native_body", f.level.getEntity(f.actor.getUUID()) == f.actor);
        value.addProperty("actor_removed", f.actor.isRemoved());
        value.addProperty("actor_removal", String.valueOf(f.actor.getRemovalReason()));
        value.addProperty("structure_origin", f.h.absolutePos(BlockPos.ZERO).toShortString());
        value.addProperty("structure_bounds", f.h.testInfo.getStructureBounds().toString());
        value.addProperty("x", f.actor.getX()); value.addProperty("y", f.actor.getY()); value.addProperty("z", f.actor.getZ());
        value.addProperty("destination_x", destination.x); value.addProperty("destination_y", destination.y); value.addProperty("destination_z", destination.z);
        value.addProperty("distance_squared", f.actor.position().distanceToSqr(destination));
        value.addProperty("return_tag_present", f.actor.getPersistentData().contains("huntersgates:tournament_return"));
        value.addProperty("cleanup_pending", EntityDepartureCleanup.pending(f.actor));
        value.addProperty("tournament_pending", EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT));
        value.addProperty("health_before", health); value.addProperty("health_now", f.actor.getHealth());
        value.addProperty("max_health_now", f.actor.getMaxHealth());
        value.addProperty("destination_loaded", f.level.hasChunkAt(BlockPos.containing(destination)));
        value.addProperty("destination_standable", PowerTargets.standable(f.actor, destination));
        if (f.level.hasChunkAt(BlockPos.containing(destination))) {
            value.addProperty("destination_feet_block", f.level.getBlockState(BlockPos.containing(destination)).toString());
            value.addProperty("destination_head_block", f.level.getBlockState(BlockPos.containing(destination).above()).toString());
        }
        var occupants = new JsonArray();
        for (var witness : witnesses) {
            var item = new JsonObject(); item.addProperty("uuid", witness.getStringUUID());
            item.addProperty("removed", witness.isRemoved()); item.addProperty("removal", String.valueOf(witness.getRemovalReason()));
            occupants.add(item);
        }
        value.add("witnesses", occupants);
        String observation = value.toString();
        System.out.println("[native-departure-observation] " + observation);
        return observation;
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
