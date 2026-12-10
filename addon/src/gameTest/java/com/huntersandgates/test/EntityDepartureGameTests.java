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
            var ability = PowerCatalog.get().abilities().get("fire_1");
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
            var destination = start.add(start.x < h.absolutePos(new BlockPos(16, 2, 16)).getX() ? 10 : -10, 0, 0);
            h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");
            var floor = BlockPos.containing(destination).below();
            f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(com.huntersandgates.platform.PowerTargets.standable(f.actor,destination), "Saved native return is loaded, supported and body-clear inside this fixture");
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness());
            float health = f.actor.getHealth();
            com.mojang.logging.LogUtils.getLogger().info("RETURN_NATIVE_DIAGNOSTIC origin={} start={} destination={} safe={} health={} feet={} head={} floor={}",
                    h.absolutePos(BlockPos.ZERO),start,destination,com.huntersandgates.platform.PowerTargets.standable(f.actor,destination),health,
                    f.level.getBlockState(BlockPos.containing(destination)),f.level.getBlockState(BlockPos.containing(destination).above()),f.level.getBlockState(floor));
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "The native leave callback retains the saved return without moving its current section entry");
            f.visibility(Visibility.TICKING);
            h.runAfterDelay(1, () -> {
                try {
                    double distanceSquared = f.actor.position().distanceToSqr(destination);
                    boolean retainedReturn = f.actor.getPersistentData().contains("huntersgates:tournament_return");
                    boolean pending = EntityDepartureCleanup.pending(f.actor);
                    float observedHealth = f.actor.getHealth();
                    long removedWitnesses = witnesses.stream().filter(Entity::isRemoved).count();
                    h.assertTrue(distanceSquared < .001 && !retainedReturn && !pending
                                    && observedHealth <= health && removedWitnesses == 0,
                            "Safe departure restores only the owned return, grants no health and preserves other section occupants"
                                    + "; distanceSquared=" + distanceSquared + ", retainedReturn=" + retainedReturn
                                    + ", pending=" + pending + ", health=" + observedHealth + "/" + health
                                    + ", removedWitnesses=" + removedWitnesses);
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
    public static void nativeTournamentBlockedReturnRemainsDeniedAfterSectionTraversal(GameTestHelper h) {
        var f = new Fixture(h);
        try {
            var start = f.actor.position();
            var destination = start.add(start.x < h.absolutePos(new BlockPos(16, 2, 16)).getX() ? 10 : -10, 0, 0);
            h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Blocked saved return crosses a real section boundary");
            f.floor = BlockPos.containing(destination).below(); f.oldFloor = f.level.getBlockState(f.floor);
            f.level.setBlock(f.floor, Blocks.STONE.defaultBlockState(), 2);
            f.obstruction = BlockPos.containing(destination); f.oldObstruction = f.level.getBlockState(f.obstruction);
            f.level.setBlock(f.obstruction, Blocks.STONE.defaultBlockState(), 2);
            h.assertTrue(!com.huntersandgates.platform.PowerTargets.standable(f.actor, destination), "Actual destination body obstruction denies native standing");
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness()); float health = f.actor.getHealth();
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "Blocked return remains deferred during the actual native section traversal");
            f.visibility(Visibility.TICKING);
            h.runAfterDelay(1, () -> {
                try {
                    h.assertTrue(f.actor.position().equals(start) && !f.actor.getPersistentData().contains("huntersgates:tournament_return")
                                    && !EntityDepartureCleanup.pending(f.actor) && f.actor.getHealth() <= health
                                    && witnesses.stream().noneMatch(Entity::isRemoved),
                            "Blocked native return never teleports or heals, consumes only its return and preserves witnesses");
                    f.level.setBlock(f.obstruction, f.oldObstruction, 2);
                    h.assertTrue(com.huntersandgates.platform.PowerTargets.standable(f.actor, destination), "Removing only the owned obstacle restores the actual safe destination");
                    f.actor.getPersistentData().put("huntersgates:tournament_return", saved.copy());
                    TournamentService.departed(f.actor);
                    h.assertTrue(f.actor.position().distanceToSqr(destination) < .001
                                    && !f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                            "Fresh safe native return still succeeds after the denied blocked return");
                    f.close(); h.succeed();
                } catch (RuntimeException | Error failure) { f.close(); throw failure; }
            });
        } catch (RuntimeException | Error failure) { f.close(); throw failure; }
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
        BlockPos obstruction;
        net.minecraft.world.level.block.state.BlockState oldObstruction;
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
            actor.getEntityData().set(HunterEntity.DATA_HunterClass,"Mage");
            actor.getPersistentData().putString("huntersgates_family_v1", PowerFamily.SANS.id());
            NpcPowerProfiles.ensure(actor);
            h.assertTrue(level.addFreshEntity(actor), "Native Hunter is admitted to the actual section manager");
            bodies.add(actor); visibility(Visibility.TICKING);
            h.assertTrue(level.getEntity(actor.getUUID()) == actor && PowerCombat.canUseAbility(actor, "fire_1"),
                    "The actual unmanaged native Mage class permission is available in the loaded section; its old Sans tag grants no job");
        }
        PowerEffectEntity effect() {
            var effect = PowerEffectEntity.spawn(actor, "fire_1", PowerEffectEntity.SIGIL, actor.position(), actor.position(), .2f, 100);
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
            if (obstruction != null) level.setBlock(obstruction, oldObstruction, 2);
            if (floor != null) level.setBlock(floor, oldFloor, 2);
        }
    }
}
