package com.huntersandgates.test;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.block.state.BlockState;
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
            f.prepareReturn(destination);
            var saved = new CompoundTag(); saved.putString("dimension", f.level.dimension().location().toString());
            saved.putDouble("x", destination.x); saved.putDouble("y", destination.y); saved.putDouble("z", destination.z);
            f.actor.getPersistentData().put("huntersgates:tournament_return", saved);
            var witnesses = List.of(f.witness(), f.witness());
            h.assertTrue(PowerTargets.standable(f.actor, destination),
                    "The saved return has a loaded, clear, dry native body space and sturdy support before departure; destination="
                            + destination + ", body=" + f.actor.getBoundingBox().move(destination.subtract(start)));
            float health = f.actor.getHealth();
            f.visibility(Visibility.HIDDEN);
            h.assertTrue(f.actor.position().equals(start) && EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                            && f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                    "The native leave callback retains the saved return without moving its current section entry");
            f.visibility(Visibility.TICKING);
            h.runAfterDelay(1, () -> {
                try {
                    h.assertTrue(f.actor.position().distanceToSqr(destination) < .001,
                            "Safe departure restores the owned return; actual=" + f.actor.position() + ", expected=" + destination
                                    + ", distanceSquared=" + f.actor.position().distanceToSqr(destination)
                                    + ", pending=" + EntityDepartureCleanup.pending(f.actor)
                                    + ", savedReturn=" + f.actor.getPersistentData().contains("huntersgates:tournament_return"));
                    h.assertTrue(!f.actor.getPersistentData().contains("huntersgates:tournament_return"),
                            "Safe departure consumes the owned return; savedReturn="
                                    + f.actor.getPersistentData().contains("huntersgates:tournament_return"));
                    h.assertTrue(!EntityDepartureCleanup.pending(f.actor),
                            "The ordinary Post boundary completes owned cleanup; combatPending="
                                    + EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.COMBAT)
                                    + ", tournamentPending=" + EntityDepartureCleanup.pending(f.actor, EntityDepartureCleanup.Owner.TOURNAMENT));
                    h.assertTrue(f.actor.getHealth() <= health,
                            "Safe departure grants no health; before=" + health + ", after=" + f.actor.getHealth()
                                    + ", maximum=" + f.actor.getMaxHealth());
                    for (int i = 0; i < witnesses.size(); i++) {
                        var witness = witnesses.get(i);
                        h.assertTrue(!witness.isRemoved(), "Safe departure preserves independent section occupant " + i
                                + "; removed=" + witness.isRemoved() + ", position=" + witness.position());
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
        final Map<BlockPos, BlockState> returnBlocks = new LinkedHashMap<>();
        boolean closed;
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
        void prepareReturn(Vec3 destination) {
            var body = actor.getBoundingBox().move(destination.subtract(actor.position()));
            var min = BlockPos.containing(body.minX, body.minY, body.minZ);
            var max = BlockPos.containing(Math.nextDown(body.maxX), Math.nextDown(body.maxY), Math.nextDown(body.maxZ));
            // The cross-chunk return can lie outside the test structure's cleared
            // volume. Prepare exactly the native body pocket and retain every
            // overwritten block for cleanup; the production admission still decides.
            returnBlock(BlockPos.containing(destination).below(), Blocks.STONE.defaultBlockState());
            for (var position : BlockPos.betweenClosed(min, max)) returnBlock(position, Blocks.AIR.defaultBlockState());
        }
        void returnBlock(BlockPos position, BlockState state) {
            var owned = position.immutable();
            returnBlocks.putIfAbsent(owned, level.getBlockState(owned));
            level.setBlock(owned, state, 2);
        }
        void visibility(Visibility visibility) { manager(level).updateChunkStatus(chunk, visibility); }
        @Override public void close() {
            if (closed) return; closed = true;
            visibility(Visibility.TICKING); PowerCombat.clear(actor);
            actor.getPersistentData().remove("huntersgates:tournament_return");
            bodies.forEach(Entity::discard);
            returnBlocks.forEach((position, state) -> level.setBlock(position, state, 2));
        }
    }
}
