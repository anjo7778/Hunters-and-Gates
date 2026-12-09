package com.huntersandgates.test;

import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.mixin.NativeEntitySectionStorageAccessor;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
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
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Instance;

/** Original activation in native HIDDEN entity sections without loading the
 * successful marker chunks. No visibility, game-rule, original mob tag, health
 * or removal owner is changed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeHiddenEncounterRollbackGameTests {
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation POOL = ResourceLocation.parse("slrdungeons:the_absolute_being_normal");
    private static final String PARTIAL = "native_hidden_partial", COMMITTED = "native_hidden_committed";
    private static final ThreadLocal<Proof> ACTIVE = new ThreadLocal<>();

    @GameTestGenerator
    public static Collection<TestFunction> originalHiddenRollback() {
        if (!ModList.get().isLoaded("slrdungeons")) return List.of();
        return List.of(new TestFunction("native_encounter_rollback",
                "nativehiddenencounterrollbackgametests.originalhiddenpartialactivationclearsregisteredbody",
                "huntersgates:empty", 100, 0, true, NativeHiddenEncounterRollbackGameTests::run));
    }

    public static void afterNativeSpawnStabilized(Entity entity) {
        Proof proof = ACTIVE.get();
        if (proof != null && entity instanceof Mob mob) proof.spawned(mob);
    }

    private static void run(GameTestHelper helper) {
        try (Proof proof = new Proof(helper)) {
            ACTIVE.set(proof);
            proof.run();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Original pinned hidden rollback entrypoint failed", error);
        } finally {
            ACTIVE.remove();
        }
        helper.succeed();
    }

    private record Spawn(Mob body, UUID id, CompoundTag metadata, int healthBits) {}

    private static final class Proof implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final DungeonInstanceSavedData data;
        final PersistentEntitySectionManager<Entity> manager;
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        final List<Spawn> spawns = new ArrayList<>();
        Instance instance;
        boolean observing;
        int hiddenRegistrations, impostorChecks;

        Proof(GameTestHelper helper) {
            this.helper = helper;
            level = helper.getLevel();
            data = DungeonInstanceSavedData.get(level);
            manager = ((NativeEntitySectionsAccessor) level).huntersgates$nativeEntitySections();
        }

        void run() throws ReflectiveOperationException {
            helper.assertTrue(keepFloor(), "The effective original KEEP_FLOOR rule starts enabled");
            helper.assertTrue(DungeonDataManager.snapshot().mobPool(POOL).isPresent(), "The pinned native mob pool is loaded");
            var created = data.create(DUNGEON, level.dimension(), 0x52A12L, 350, level.getGameTime());
            helper.assertTrue(created.success(), "The original native owner creates the disposable instance");
            instance = (Instance) created.value();
            // Reading blocks would promote a success chunk to FULL/TRACKED.
            // Select absent success chunks without loading them; only the
            // separate physically blocked marker is read and changed.
            BlockPos keptAt = findMarkerPair();
            BlockPos partialAt = keptAt.offset(64, 0, 0), blockedAt = keptAt.offset(128, 0, 0);
            change(blockedAt, Blocks.STONE.defaultBlockState());
            helper.assertTrue(!hasFullChunk(keptAt) && !hasFullChunk(partialAt),
                    "Both original success marker chunks remain below FULL after blocked-marker preparation");
            helper.assertTrue(!level.isPositionEntityTicking(keptAt) && !level.isPositionEntityTicking(partialAt),
                    "Ordinary remote fixture cells are not granted entity ticking");
            EncounterState kept = encounter(COMMITTED), partial = encounter(PARTIAL);
            helper.assertTrue(kept.addMarker("kept", "normal", keptAt), "One original committed marker");
            helper.assertTrue(partial.addMarker("clear", "normal", partialAt)
                            && partial.addMarker("blocked", "normal", blockedAt), "Original clear and physically blocked markers");
            Method activate = Class.forName("net.solocraft.dungeon.runtime.DungeonEncounterRuntime")
                    .getDeclaredMethod("activate", ServerLevel.class, Instance.class, EncounterState.class);
            activate.setAccessible(true); observing = true;
            helper.assertTrue((Boolean) activate.invoke(null, level, instance, kept), "The original hidden one-marker wave commits");
            helper.assertTrue(spawns.size() == 1, "One original committed native success");
            Mob survivor = spawns.getFirst().body();
            CompoundTag keptMetadata = survivor.getPersistentData().copy();
            int keptHealth = Float.floatToRawIntBits(survivor.getHealth());
            helper.assertTrue(kept.trackedMobs().contains(survivor.getUUID())
                    && !keptMetadata.contains("slr_dungeon_pending_track"), "Only the native successful track transition commits the survivor");
            survivor.discard(); requireKept(survivor, kept, keptMetadata, keptHealth);

            for (int attempt = 0; attempt < 2; attempt++) {
                int before = spawns.size();
                helper.assertTrue(!(Boolean) activate.invoke(null, level, instance, partial),
                        "The original hidden activation rejects its physically blocked marker");
                helper.assertTrue(spawns.size() == before + 1, "One native accepted hidden partial success precedes rollback");
                Spawn rejected = spawns.getLast();
                EntitySection<Entity> section = section(rejected.body());
                boolean member = section != null && section.getEntities().anyMatch(value -> value == rejected.body());
                LogUtils.getLogger().info("HG_NATIVE_HIDDEN_ROLLBACK phase=after_original_consumer attempt={} body={} "
                        + "removed={} reason={} known_uuid={} exact_section={} visible={} pending={} rule={}",
                        attempt, rejected.id(), rejected.body().isRemoved(), rejected.body().getRemovalReason(),
                        manager.isLoaded(rejected.id()), member, level.getEntity(rejected.id()) != null,
                        rejected.body().getPersistentData().getBoolean("slr_dungeon_pending_track"), keepFloor());
                helper.assertTrue(rejected.body().isRemoved()
                                && rejected.body().getRemovalReason() == Entity.RemovalReason.DISCARDED
                                && !manager.isLoaded(rejected.id()) && !member
                                && !NativeEntityRegistration.contains(level, rejected.body()) && level.getEntity(rejected.id()) == null,
                        "The original native rollback must remove its exact HIDDEN registered pending success from both native owners");
                helper.assertTrue(rejected.metadata().equals(rejected.body().getPersistentData())
                                && rejected.healthBits() == Float.floatToRawIntBits(rejected.body().getHealth())
                                && rejected.body().getHealth() > 0,
                        "Hidden native rollback preserves post-stabilization health and every original metadata field");
                helper.assertTrue(!partial.activated() && !partial.completed() && partial.trackedMobs().isEmpty(),
                        "The original failed wave resets only its own progress");
                requireKept(survivor, kept, keptMetadata, keptHealth);
            }
            helper.assertTrue(hiddenRegistrations == 3 && impostorChecks == 6 && spawns.size() == 3
                            && spawns.stream().map(Spawn::id).distinct().count() == 3 && keepFloor(),
                    "Two original hidden retries leave no accumulation and preserve every original rule and survivor");
            LogUtils.getLogger().info("HG_NATIVE_HIDDEN_ROLLBACK original_activations=3 hidden_registrations=3 "
                    + "native_partial_discards=2 committed_survivors=1 never_added_and_same_uuid_checks=6 rule_unchanged=true instance={}", instance.id());
        }

        private EncounterState encounter(String key) {
            var result = instance.createEncounter(key, POOL, false, 350, 350);
            helper.assertTrue(result.success(), "The original encounter owner accepts " + key);
            return (EncounterState) result.value();
        }

        void spawned(Mob mob) {
            if (!observing || instance == null || mob.level() != level
                    || !instance.id().toString().equals(mob.getPersistentData().getString("slr_dungeon_instance"))) return;
            String key = mob.getPersistentData().getString("slr_dungeon_encounter");
            if (!key.equals(PARTIAL) && !key.equals(COMMITTED)) return;
            helper.assertTrue(spawns.size() < 3 && mob.getPersistentData().getBoolean("slr_dungeon_pending_track"),
                    "Only three original post-stabilization pending successes are observed");
            // Retain ownership immediately, including if a precondition fails.
            spawns.add(new Spawn(mob, mob.getUUID(), mob.getPersistentData().copy(), Float.floatToRawIntBits(mob.getHealth())));
            EntitySection<Entity> section = section(mob);
            boolean member = section != null && section.getEntities().anyMatch(value -> value == mob);
            LogUtils.getLogger().info("HG_NATIVE_HIDDEN_ROLLBACK phase=post_native_stabilize body={} native_added={} "
                    + "known_uuid={} exact_section={} visibility={} public_lookup_null={} pending={}", mob.getUUID(), mob.isAddedToLevel(),
                    manager.isLoaded(mob.getUUID()), member, section == null ? "missing" : section.getStatus(),
                    level.getEntity(mob.getUUID()) == null, mob.getPersistentData().getBoolean("slr_dungeon_pending_track"));
            helper.assertTrue(mob.isAddedToLevel() && manager.isLoaded(mob.getUUID()) && member
                            && section.getStatus() == Visibility.HIDDEN && level.getEntity(mob.getUUID()) == null
                            && NativeEntityRegistration.contains(level, mob),
                    "The actual native accepted body is registered in its existing HIDDEN section, not publicly tracked");
            hiddenRegistrations++;
            Entity impostor = mob.getType().create(level);
            helper.assertTrue(impostor != null, "An unregistered negative-control object has its own original identity");
            impostor.setPos(mob.position());
            helper.assertTrue(!manager.isLoaded(impostor.getUUID()) && !NativeEntityRegistration.contains(level, impostor),
                    "A never-added fresh object has no native registration"); impostorChecks++;
            impostor.setUUID(mob.getUUID()); impostor.getPersistentData().merge(mob.getPersistentData().copy());
            helper.assertTrue(manager.isLoaded(impostor.getUUID()) && !NativeEntityRegistration.contains(level, impostor),
                    "A never-added same-UUID metadata copy cannot borrow the original section's object membership"); impostorChecks++;
        }

        private EntitySection<Entity> section(Entity body) {
            return ((NativeEntitySectionStorageAccessor) manager).huntersgates$nativeSectionStorage()
                    .getSection(SectionPos.asLong(body.blockPosition()));
        }

        private void requireKept(Mob survivor, EncounterState kept, CompoundTag metadata, int health) {
            helper.assertTrue(survivor.isAlive() && !survivor.isRemoved() && NativeEntityRegistration.contains(level, survivor)
                            && level.getEntity(survivor.getUUID()) == null && kept.trackedMobs().contains(survivor.getUUID())
                            && metadata.equals(survivor.getPersistentData()) && health == Float.floatToRawIntBits(survivor.getHealth()),
                    "The original committed hidden survivor remains protected with unchanged native ownership, health and metadata");
        }

        private boolean keepFloor() throws ReflectiveOperationException {
            Class<?> rules = Class.forName("fr.saruki.slrdungeons.config.SlrGameRules");
            return (Boolean) rules.getMethod("enabled", Level.class, GameRules.Key.class, boolean.class)
                    .invoke(null, level, rules.getField("KEEP_FLOOR").get(null), true);
        }

        private BlockPos findMarkerPair() {
            // Prior native batches can retain ordinary chunk tickets. Inspect
            // only eight fixed candidates; never unload another test's chunk.
            for (int candidate = 1; candidate <= 8; candidate++) {
                int offset = candidate * 512;
                BlockPos keptAt = helper.absolutePos(new BlockPos(offset, 12, offset));
                if (!hasFullChunk(keptAt) && !hasFullChunk(keptAt.offset(64, 0, 0))) return keptAt;
            }
            throw new IllegalStateException("No absent success-marker pair among eight native fixture candidates");
        }

        private boolean hasFullChunk(BlockPos position) {
            return level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(position.getX()),
                    SectionPos.blockToSectionCoord(position.getZ()));
        }

        private void change(BlockPos position, BlockState state) {
            BlockPos pos = position.immutable(); BlockState previous = level.getBlockState(pos);
            if (previous.equals(state)) return;
            originalBlocks.putIfAbsent(pos, previous); level.setBlock(pos, state, 3);
        }

        @Override public void close() {
            observing = false;
            for (Spawn spawn : spawns) if (!spawn.body().isRemoved()) spawn.body().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            if (instance != null) data.remove(instance.id());
            originalBlocks.forEach((position, state) -> level.setBlock(position, state, 3));
        }
    }

    private NativeHiddenEncounterRollbackGameTests() {}
}
