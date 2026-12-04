package com.huntersandgates.test;

import com.huntersandgates.test.NativeSocietyGodAcquisitionGameTests.RoomTickets;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native chunk ownership and disk reload; no fabricated boss or acquisition reward. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAcquisitionTicketGameTests {
    private static final String BATCH = "huntersgates_acquisition_ticket_owners";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2400)
    public static void originalLivingBodySurvivesOtherTicketOwnersUntilEveryOwnerReleases(GameTestHelper helper) {
        var control = new LifetimeControl(helper);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { control.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { control.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { control.close(); }
        });
        try { control.start(); }
        catch (RuntimeException | Error failure) { control.close(); throw failure; }
        helper.onEachTick(() -> {
            if (control.closed) return;
            try {
                if (control.tick()) {
                    control.close();
                    helper.succeed();
                }
            } catch (RuntimeException | Error failure) {
                try { control.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void acquisitionTicketBudgetRejectsSeventeenthAndClosedOwnersWithoutGlobalFlags(GameTestHelper helper) {
        var level = helper.getLevel();
        var before = new java.util.HashSet<Long>(level.getForcedChunks());
        var owner = new RoomTickets(level, UUID.randomUUID());
        try {
            var first = new ChunkPos(112_353, -112_369);
            for (int i = 0; i < 16; i++)
                helper.assertTrue(owner.retain(new ChunkPos(first.x + i % 4, first.z + i / 4)),
                        "Each distinct bounded fixture chunk acquires its own native ticket");
            long retained = owner.retainedTick(first);
            helper.assertTrue(owner.size() == 16 && !owner.retain(first) && owner.retainedTick(first) == retained,
                    "Retaining the same native chunk is idempotent and cannot spend or reset another slot");
            boolean refused = false;
            try { owner.retain(new ChunkPos(first.x + 8, first.z)); }
            catch (IllegalStateException expected) { refused = true; }
            helper.assertTrue(refused && owner.size() == 16,
                    "The seventeenth chunk is refused before the unchanged sixteen-ticket budget can grow");
            owner.close(); owner.close();
            helper.assertTrue(owner.size() == 0, "Repeated close releases every ticket owned by this run");
            refused = false;
            try { owner.retain(first); }
            catch (IllegalStateException expected) { refused = true; }
            helper.assertTrue(refused && owner.size() == 0 && before.equals(new java.util.HashSet<Long>(level.getForcedChunks())),
                    "A closed owner cannot reacquire tickets and no vanilla forced-chunk flag was rewritten");
        } finally { owner.close(); }
        helper.succeed();
    }

    private static final class LifetimeControl implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final ChunkPos chunk = new ChunkPos(112_321, -112_337);
        final RoomTickets temporary, originalOwner, independentOwner, reloadOwner;
        final Consumer<EntityJoinLevelEvent> join;
        final Consumer<EntityLeaveLevelEvent> leave;
        LivingEntity original;
        UUID bodyId;
        float originalHealth;
        int phase, joins, diskJoins, originalLeaves;
        long phaseTick, lastTick = Long.MIN_VALUE;
        boolean closed;

        LifetimeControl(GameTestHelper helper) {
            this.helper = helper; level = helper.getLevel();
            temporary = new RoomTickets(level, UUID.randomUUID());
            originalOwner = new RoomTickets(level, UUID.randomUUID());
            independentOwner = new RoomTickets(level, UUID.randomUUID());
            reloadOwner = new RoomTickets(level, UUID.randomUUID());
            join = event -> {
                if (event.getLevel() != level || !event.getEntity().getUUID().equals(bodyId)) return;
                joins++; if (event.loadedFromDisk()) diskJoins++;
                if (event.getEntity() == original) {
                    helper.assertTrue(!event.loadedFromDisk(), "The controlled original living body has one actual fresh join");
                    originalOwner.retain(chunk); // Same nonblocking owner path as the genuine boss observer.
                }
            };
            leave = event -> {
                if (event.getLevel() == level && event.getEntity() == original) originalLeaves++;
            };
        }

        void start() {
            helper.assertTrue(!level.getForcedChunks().contains(chunk.toLong())
                            && !level.getChunkSource().hasChunk(chunk.x, chunk.z)
                            && !level.areEntitiesLoaded(chunk.toLong())
                            && chunk.getChessboardDistance(new ChunkPos(level.getSharedSpawnPos())) > 32
                            && level.players().stream().allMatch(player -> player.chunkPosition().getChessboardDistance(chunk) > 32),
                    "The owned-body control starts in an unforced, unloaded chunk outside native player and spawn tickets");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, join);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityLeaveLevelEvent.class, leave);
            temporary.retain(chunk);
        }

        boolean tick() {
            long now = level.getGameTime();
            helper.assertTrue(lastTick == Long.MIN_VALUE || now == lastTick + 1,
                    "Each ownership observation follows the original native world tick without clock changes");
            lastTick = now;
            helper.assertTrue(!level.getForcedChunks().contains(chunk.toLong()),
                    "Only run-owned region tickets retain this chunk; no global forced flag conceals a missing owner");
            if (phase == 0) {
                if (!level.isPositionEntityTicking(chunk.getWorldPosition()) || !level.areEntitiesLoaded(chunk.toLong())) return false;
                original = EntityType.ARMOR_STAND.create(level);
                helper.assertTrue(original != null, "The native living-body control exists");
                bodyId = original.getUUID(); originalHealth = original.getHealth();
                original.setPos(chunk.getMinBlockX() + 8.5, level.getMaxBuildHeight() - 8, chunk.getMinBlockZ() + 8.5);
                original.setNoGravity(true); // Stationary control only; no boss or canonical acquisition state is touched.
                helper.assertTrue(level.addFreshEntity(original) && joins == 1 && diskJoins == 0
                                && originalOwner.size() == 1 && originalOwner.retainedTick(chunk) == now,
                        "The original native join acquires its independent ticket before the temporary loader releases");
                temporary.close(); temporary.close();
                phase = 1; phaseTick = now;
                return false;
            }
            if (phase == 1 || phase == 2) {
                helper.assertTrue(level.getEntity(bodyId) == original && original.isAlive() && !original.isRemoved()
                                && original.getHealth() == originalHealth && original.getMaxHealth() == originalHealth
                                && level.isPositionEntityTicking(original.blockPosition()) && joins == 1 && originalLeaves == 0,
                        "The exact original healthy living object stays resident after another native ticket owner closes");
                if (now - phaseTick < 80) return false;
                if (phase == 1) {
                    independentOwner.retain(chunk);
                    originalOwner.close(); originalOwner.close();
                    helper.assertTrue(originalOwner.size() == 0 && independentOwner.size() == 1,
                            "Closing one run leaves the same ticket type with a different native owner intact");
                    phase = 2; phaseTick = now;
                } else {
                    independentOwner.close(); independentOwner.close();
                    phase = 3;
                }
                return false;
            }
            if (phase == 3) {
                if (!original.isRemoved() || level.getEntity(bodyId) != null || level.areEntitiesLoaded(chunk.toLong())
                        || level.getChunkSource().hasChunk(chunk.x, chunk.z)) return false;
                helper.assertTrue(original.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK
                                && originalLeaves == 1 && temporary.size() == 0 && originalOwner.size() == 0 && independentOwner.size() == 0,
                        "Only releasing every owner permits the actual native unload of that same original body");
                reloadOwner.retain(chunk);
                phase = 4;
                return false;
            }
            var reloaded = level.getEntity(bodyId);
            if (reloaded == null || !level.isPositionEntityTicking(reloaded.blockPosition())) return false;
            helper.assertTrue(reloaded instanceof LivingEntity body && reloaded != original && body.isAlive()
                            && body.getHealth() == originalHealth && body.getMaxHealth() == originalHealth
                            && joins == 2 && diskJoins == 1 && originalLeaves == 1,
                    "Actual disk reload preserves UUID and health but produces a distinct Java body, which cannot satisfy original identity");
            return true;
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            NeoForge.EVENT_BUS.unregister(join); NeoForge.EVENT_BUS.unregister(leave);
            var failures = new java.util.ArrayList<Throwable>();
            try {
                var body = bodyId == null ? null : level.getEntity(bodyId);
                if (body != null) body.discard();
            } catch (Throwable failure) { failures.add(failure); }
            for (var owner : List.of(temporary, originalOwner, independentOwner, reloadOwner))
                try { owner.close(); } catch (Throwable failure) { failures.add(failure); }
            if (!failures.isEmpty()) {
                var failure = new IllegalStateException("Native acquisition ticket control cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(failure::addSuppressed); throw failure;
            }
        }
    }
}
