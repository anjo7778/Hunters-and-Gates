package com.huntersandgates.test;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Instance;

/** Original native activation, successful spawning, rollback and floor guard.
 * The fixture never calls the compatibility gate or changes a native rule. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeEncounterRollbackGameTests {
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation POOL = ResourceLocation.parse("slrdungeons:the_absolute_being_normal");
    private static final String PARTIAL = "native_rollback_partial", COMMITTED = "native_rollback_committed";
    private static final ThreadLocal<Proof> ACTIVE = new ThreadLocal<>();

    @GameTestGenerator
    public static Collection<TestFunction> originalNativeRollback() {
        if (!ModList.get().isLoaded("slrdungeons")) return List.of();
        return List.of(new TestFunction("native_encounter_rollback",
                "nativeencounterrollbackgametests.originalpartialactivationpreservescommittedfloor",
                "huntersgates:empty", 100, 0, true, NativeEncounterRollbackGameTests::run));
    }

    /** Called only after the native spawnExact's own post-add stabilization.
     * No observation occurs outside this synchronous disposable fixture. */
    public static void afterNativeSpawnStabilized(Entity entity) {
        Proof proof = ACTIVE.get();
        if (proof != null && entity instanceof Mob mob) proof.spawned(mob);
    }

    private static void run(GameTestHelper helper) {
        try (Proof proof = new Proof(helper)) {
            ACTIVE.set(proof);
            proof.run();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Original pinned native rollback entrypoint failed", error);
        } finally {
            ACTIVE.remove();
        }
        helper.succeed();
    }

    private record Spawn(Mob body, UUID id, CompoundTag metadata, int healthBits, boolean loaded) {}

    private static final class Proof implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final DungeonInstanceSavedData data;
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        final List<Spawn> spawns = new ArrayList<>();
        final List<Mob> nativeLeaves = new ArrayList<>();
        final Consumer<EntityLeaveLevelEvent> leaveListener = this::left;
        Instance instance;
        Mob committed;
        int wrongObjectChecks;
        boolean observing;

        Proof(GameTestHelper helper) {
            this.helper = helper;
            level = helper.getLevel();
            data = DungeonInstanceSavedData.get(level);
            NeoForge.EVENT_BUS.addListener(leaveListener);
        }

        void run() throws ReflectiveOperationException {
            helper.assertTrue(keepFloor(), "The effective original KEEP_FLOOR rule is enabled without fixture mutation");
            helper.assertTrue(DungeonDataManager.snapshot().mobPool(POOL).isPresent(),
                    "The exact pinned native dungeon mob pool is loaded");
            var created = data.create(DUNGEON, level.dimension(), 0x52A11L, 350, level.getGameTime());
            helper.assertTrue(created.success(), "The native fixture instance is created by its original owner");
            instance = (Instance) created.value();
            BlockPos keptAt = helper.absolutePos(new BlockPos(2, 12, 2));
            BlockPos partialAt = helper.absolutePos(new BlockPos(16, 12, 2));
            BlockPos blockedAt = helper.absolutePos(new BlockPos(30, 12, 2));
            clearSpawnBox(keptAt);
            clearSpawnBox(partialAt);
            change(blockedAt, Blocks.STONE.defaultBlockState());
            EncounterState kept = encounter(COMMITTED);
            helper.assertTrue(kept.addMarker("kept", "normal", keptAt), "One original committed marker");
            EncounterState partial = encounter(PARTIAL);
            helper.assertTrue(partial.addMarker("clear", "normal", partialAt)
                            && partial.addMarker("blocked", "normal", blockedAt),
                    "Original activation has one clear and one physically blocked marker");
            Method activate = Class.forName("net.solocraft.dungeon.runtime.DungeonEncounterRuntime")
                    .getDeclaredMethod("activate", ServerLevel.class, Instance.class, EncounterState.class);
            activate.setAccessible(true);
            observing = true;
            helper.assertTrue((Boolean) activate.invoke(null, level, instance, kept),
                    "The original native one-marker activation commits successfully");
            helper.assertTrue(spawns.size() == 1, "One actual post-stabilization native success is observed");
            Spawn first = spawns.getFirst();
            committed = first.body();
            helper.assertTrue(first.loaded() && kept.trackedMobs().contains(first.id())
                            && !committed.getPersistentData().contains("slr_dungeon_pending_track"),
                    "The native trackMob transition alone commits the original loaded survivor");
            CompoundTag committedMetadata = committed.getPersistentData().copy();
            int committedHealth = Float.floatToRawIntBits(committed.getHealth());
            committed.discard();
            requireKept(committedMetadata, committedHealth, kept);

            for (int attempt = 0; attempt < 2; attempt++) {
                int before = spawns.size();
                helper.assertTrue(!(Boolean) activate.invoke(null, level, instance, partial),
                        "The original native activation rejects its physically blocked second marker");
                helper.assertTrue(spawns.size() == before + 1, "Exactly one real partial success preceded native rollback");
                Spawn rejected = spawns.getLast();
                helper.assertTrue(rejected.loaded() && rejected.body().isRemoved()
                                && rejected.body().getRemovalReason() == Entity.RemovalReason.DISCARDED
                                && level.getEntity(rejected.id()) == null && nativeLeaves.contains(rejected.body()),
                        "The original native rollback removes its exact already-added pending success");
                helper.assertTrue(rejected.metadata().equals(rejected.body().getPersistentData())
                                && rejected.healthBits() == Float.floatToRawIntBits(rejected.body().getHealth())
                                && rejected.body().getHealth() > 0,
                        "Rollback preserves post-stabilization health and all original native metadata");
                helper.assertTrue(rejected.metadata().getBoolean("slr_dungeon_pending_track")
                                && !partial.activated() && !partial.completed() && partial.trackedMobs().isEmpty(),
                        "The original failed activation resets only its own uncommitted encounter");
                requireKept(committedMetadata, committedHealth, kept);
            }
            helper.assertTrue(spawns.size() == 3 && nativeLeaves.size() == 2 && wrongObjectChecks == 2
                            && spawns.stream().map(Spawn::id).distinct().count() == 3,
                    "Two original retries leave no pending accumulation and cannot remove the other native survivor");
            helper.assertTrue(keepFloor(), "The effective original KEEP_FLOOR rule remains enabled");
            LogUtils.getLogger().info("HG_NATIVE_ENCOUNTER_ROLLBACK original_activations=3 native_partial_discards=2 "
                    + "committed_survivors=1 wrong_object_checks=2 rule_unchanged=true instance={}", instance.id());
        }

        private EncounterState encounter(String key) {
            var result = instance.createEncounter(key, POOL, false, 350, 350);
            helper.assertTrue(result.success(), "The original native encounter owner accepts " + key);
            return (EncounterState) result.value();
        }

        void spawned(Mob mob) {
            if (!observing || instance == null || mob.level() != level
                    || !instance.id().toString().equals(mob.getPersistentData().getString("slr_dungeon_instance"))) return;
            String key = mob.getPersistentData().getString("slr_dungeon_encounter");
            if (!key.equals(PARTIAL) && !key.equals(COMMITTED)) return;
            helper.assertTrue(spawns.size() < 3 && mob.getPersistentData().getBoolean("slr_dungeon_pending_track"),
                    "Bounded observation sees the native pending marker before activate tracks or rolls back");
            spawns.add(new Spawn(mob, mob.getUUID(), mob.getPersistentData().copy(),
                    Float.floatToRawIntBits(mob.getHealth()), level.getEntity(mob.getUUID()) == mob));
        }

        private void left(EntityLeaveLevelEvent event) {
            if (!observing || event.getLevel() != level || !(event.getEntity() instanceof Mob mob)
                    || spawns.stream().noneMatch(value -> value.body() == mob)
                    || !PARTIAL.equals(mob.getPersistentData().getString("slr_dungeon_encounter"))) return;
            nativeLeaves.add(mob);
            helper.assertTrue(nativeLeaves.size() <= 2 && committed != null,
                    "Only the two exact partial successes can leave in the original rollback");
            // This discard runs inside the pending object's native removal
            // callback and must not borrow that object's transient permission.
            committed.discard();
            helper.assertTrue(!committed.isRemoved() && level.getEntity(committed.getUUID()) == committed,
                    "A same-thread native callback cannot remove the committed wrong object");
            wrongObjectChecks++;
        }

        private void requireKept(CompoundTag metadata, int health, EncounterState kept) {
            helper.assertTrue(!committed.isRemoved() && committed.isAlive()
                            && level.getEntity(committed.getUUID()) == committed
                            && kept.trackedMobs().contains(committed.getUUID())
                            && metadata.equals(committed.getPersistentData())
                            && health == Float.floatToRawIntBits(committed.getHealth()),
                    "The exact committed KEEP_FLOOR survivor retains native custody, metadata and health");
        }

        private boolean keepFloor() throws ReflectiveOperationException {
            Class<?> rules = Class.forName("fr.saruki.slrdungeons.config.SlrGameRules");
            return (Boolean) rules.getMethod("enabled", Level.class, GameRules.Key.class, boolean.class)
                    .invoke(null, level, rules.getField("KEEP_FLOOR").get(null), true);
        }

        private void clearSpawnBox(BlockPos center) {
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 12, 4)))
                change(pos, Blocks.AIR.defaultBlockState());
        }

        private void change(BlockPos position, BlockState state) {
            BlockPos pos = position.immutable();
            BlockState previous = level.getBlockState(pos);
            if (previous.equals(state)) return;
            originalBlocks.putIfAbsent(pos, previous);
            level.setBlock(pos, state, 3);
        }

        @Override public void close() {
            observing = false;
            NeoForge.EVENT_BUS.unregister(leaveListener);
            // Only this fixture's exact owned objects are unloaded after all
            // assertions; native floor policy, health and tags are untouched.
            for (Spawn spawn : spawns)
                if (!spawn.body().isRemoved()) spawn.body().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            if (instance != null) data.remove(instance.id());
            originalBlocks.forEach((pos, state) -> level.setBlock(pos, state, 3));
        }
    }

    private NativeEncounterRollbackGameTests() {}
}
