package com.huntersandgates.test;

import com.huntersandgates.integration.waystones.Alpha1Waystones;
import com.huntersandgates.release.Alpha1Profile;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneStyles;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.api.error.WaystoneTeleportError;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEntityEvent;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.blay09.mods.waystones.api.requirement.WarpRequirement;
import net.blay09.mods.waystones.config.WaystonesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.api.HunterMana;

/** Component fixtures use explicit controlled setup; they are not natural progression playtests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1WaystonesGameTests {
    private static final String BATCH = "alpha1_waystones_security";

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void activatedPhysicalStonesMoveActualSurvivalPlayerWithoutChargingOrGranting(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        h.assertTrue(!WaystonesConfig.getActive().teleports.enableCosts,
                "Exact Alpha 1 runtime loads its free ordinary Waystones configuration");
        f.reloadNativeStone(f.source); f.reloadNativeStone(f.target);
        BlockPos nativeTargetAnchor = f.target.getPos().immutable();
        Vec3 before = f.player.position();
        int experience = f.player.totalExperience;
        double nativeLevel = f.hunter.state().Level, mana = f.hunter.state().MP;
        WaystoneTeleportContext context = f.context();
        CompletableFuture<Either<List<Entity>, WaystoneTeleportError>> future = WaystonesAPI.tryTeleportAsync(context);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Native asynchronous travel must finish"))
                .thenExecute(() -> {
                    try {
                        var result = future.join();
                        h.assertTrue(result.left().isPresent() && result.left().orElseThrow().contains(f.player),
                                "Actual provider reports the original teleported player");
                        f.hunter.acknowledgeNativeTeleports();
                        h.assertTrue(f.player.position().distanceToSqr(before) > 36
                                        && f.player.position().distanceToSqr(Vec3.atCenterOf(f.target.getPos())) <= 4
                                        && f.player.serverLevel() == f.level && !f.player.isCreative(),
                                "Original survival body arrives beside the original discovered destination");
                        h.assertTrue(f.player.totalExperience == experience && f.hunter.state().Level == nativeLevel
                                        && f.hunter.state().MP == mana,
                                "No XP payment, native Hunter progression or mana is fabricated by travel");
                        h.assertTrue(WaystonesAPI.isWaystoneActivated(f.player, f.source)
                                        && WaystonesAPI.isWaystoneActivated(f.player, f.target)
                                        && f.target.getPos().equals(nativeTargetAnchor),
                                "Original activation and lower/upper native coordinate representation remain owned by Waystones");
                    } finally { f.close(); }
                }).thenSucceed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void nativeColdDestinationWaitsForOriginalBlockEntityInitializationBeforeConsumption(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        BlockPos targetBase = f.baseOf(f.target);
        UUID originalId = f.target.getWaystoneUid();
        f.reloadNativeStone(f.target, false);
        h.assertTrue(WaystonesAPI.getWaystoneAt(f.level, targetBase).filter(Waystone::isValid).isEmpty()
                        && WaystonesAPI.getWaystoneAt(f.level, targetBase.above()).filter(Waystone::isValid).isEmpty(),
                "Native disk codecs queue original physical halves without calling their onLoad early");
        var context = f.context(); var meter = new MeasuredRequirements(context.getRequirements());
        context.setRequirements(meter);
        Vec3 before = f.player.position(); int experience = f.player.totalExperience;
        int requestedTick = f.player.server.getTickCount();
        var future = WaystonesAPI.tryTeleportAsync(context);
        h.assertTrue(!future.isDone() && f.player.position().equals(before) && meter.consumed == 0,
                "A cold valid native pair remains pending with no teleport or payment before the original BE pass");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Native cold preparation must finish"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(future.join().left().filter(entities -> entities.contains(f.player)).isPresent()
                                        && f.player.server.getTickCount() > requestedTick && meter.consumed == 1,
                                "A later real server tick initializes original halves before one native requirement consumption");
                        f.hunter.acknowledgeNativeTeleports();
                        h.assertTrue(f.player.position().distanceToSqr(before) > 36
                                        && f.player.position().distanceToSqr(Vec3.atCenterOf(f.target.getPos())) <= 4
                                        && f.player.totalExperience == experience,
                                "The actual native player arrives without a coordinate override or XP grant");
                        h.assertTrue(WaystonesAPI.getWaystoneAt(f.level, targetBase)
                                        .filter(stone -> stone.isValid() && originalId.equals(stone.getWaystoneUid())).isPresent()
                                        && WaystonesAPI.getWaystoneAt(f.level, targetBase.above())
                                        .filter(stone -> stone.isValid() && originalId.equals(stone.getWaystoneUid())).isPresent()
                                        && WaystonesAPI.isWaystoneActivated(f.player, f.target),
                                "The native onLoad pass retains both original UUIDs and the existing discovery");
                    } finally { f.close(); }
                }).thenSucceed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void nativeColdDestinationRemovalStillRefusesBeforeRequirementsConsume(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        BlockPos targetBase = f.baseOf(f.target);
        f.reloadNativeStone(f.target, false);
        var context = f.context(); var meter = new MeasuredRequirements(context.getRequirements());
        context.setRequirements(meter);
        Vec3 before = f.player.position(); int experience = f.player.totalExperience;
        var future = WaystonesAPI.tryTeleportAsync(context);
        h.assertTrue(!future.isDone() && meter.consumed == 0,
                "The real cold preparation is pending before its native block-entity initialization");
        f.level.setBlock(targetBase.above(), Blocks.AIR.defaultBlockState(), 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Removed cold destination must terminate"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(future.join().right().isPresent() && meter.consumed == 0
                                        && f.player.position().distanceToSqr(before) < 1
                                        && f.player.totalExperience == experience,
                                "Waiting for native initialization never permits a removed pair or consumes its requirements");
                    } finally { f.close(); }
                }).thenSucceed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 80)
    public static void undiscoveredDestinationIsRejectedBeforeCostsAndNeverActivated(GameTestHelper h) {
        try (Fixture f = new Fixture(h, false)) {
            var context = f.context();
            var meter = new MeasuredRequirements(context.getRequirements());
            context.setRequirements(meter);
            f.denied(context, meter, "Unvisited destination");
            h.assertTrue(!WaystonesAPI.isWaystoneActivated(f.player, f.target),
                    "Denied selection does not grant discovery or native activation");
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 100)
    public static void nativeGatePendingInstanceAndJobChangeStatesDenyWithoutMutation(GameTestHelper h) {
        try (Fixture f = new Fixture(h, true)) {
            f.hunter.state().dungeoning = true;
            f.denied(f.context(), null, "Native dungeon capability");
            h.assertTrue(f.hunter.state().dungeoning, "Gate state is not cleared to permit travel");
            f.hunter.state().dungeoning = false;
            for (String key : List.of("hs_gate_entry_pending", "slr_procedural_dungeon")) {
                f.player.getPersistentData().putBoolean(key, true);
                f.denied(f.context(), null, key);
                h.assertTrue(f.player.getPersistentData().getBoolean(key), "Pending native state is preserved");
                f.player.getPersistentData().remove(key);
            }
            UUID instance = UUID.randomUUID();
            f.player.getPersistentData().putUUID("hs_active_gate", instance);
            f.denied(f.context(), null, "Native Society active gate");
            h.assertTrue(instance.equals(f.player.getPersistentData().getUUID("hs_active_gate")),
                    "Original gate ownership identity is preserved");
            f.player.getPersistentData().remove("hs_active_gate");
            f.player.getPersistentData().putString("slr_dungeon_instance", instance.toString());
            f.denied(f.context(), null, "Native procedural instance");
            h.assertTrue(instance.toString().equals(f.player.getPersistentData().getString("slr_dungeon_instance")),
                    "Original native instance identity is preserved");
            f.player.getPersistentData().remove("slr_dungeon_instance");
            double previous = f.hunter.state().jobtimer;
            for (int state : new int[]{JobChangeQuestManager.STATE_DUNGEON_ACTIVE,
                    JobChangeQuestManager.STATE_ADVANCEMENT, JobChangeQuestManager.STATE_SHADOW_PRESENTATION}) {
                f.hunter.state().jobtimer = state;
                f.denied(f.context(), null, "Native Job Change state " + state);
                h.assertTrue(f.hunter.state().jobtimer == state, "Native Job Change is neither failed nor completed by refusal");
            }
            f.hunter.state().jobtimer = previous;
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 100)
    public static void portableUnboundCarriedEntitiesAndNativeCombatCannotEscape(GameTestHelper h) {
        try (Fixture f = new Fixture(h, true)) {
            var portable = f.context().setWarpItem(WaystonesAPI.createBoundScroll(f.target));
            f.denied(portable, null, "Actual bound scroll");
            f.denied(f.context().setFromWaystone(null), null, "Inventory or unbound teleport");
            var pig = EntityType.PIG.create(f.level);
            h.assertTrue(pig != null, "Native carried entity fixture exists");
            f.denied(f.context().addAdditionalEntity(pig), null, "Additional entity transport");
            var leashed = f.context(); leashed.getLeashedEntities().add(pig);
            f.denied(leashed, null, "Leashed entity transport");
            f.player.setLastHurtMob(pig);
            f.denied(f.context(), null, "Native outgoing combat witness");
            h.assertTrue(f.player.getLastHurtMob() == pig, "Refusal does not clear native combat history");
            f.player.setLastHurtMob(null);
            f.player.setRemainingFireTicks(40);
            f.denied(f.context(), null, "Burning player");
            h.assertTrue(f.player.isOnFire(), "Waystones refusal does not extinguish the player");
            f.player.clearFire();
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 100)
    public static void forcedProviderTeleportStillChecksNativeTrialAndActualBoundary(GameTestHelper h) {
        try (Fixture f = new Fixture(h, true)) {
            var context = f.context();
            f.hunter.state().dungeoning = true;
            Vec3 before = f.player.position();
            var denied = WaystonesAPI.forceTeleportAsync(context);
            h.assertTrue(denied.isDone() && denied.join().right().isPresent()
                            && f.player.position().equals(before) && f.hunter.state().dungeoning,
                    "Force API is denied by supported preparation result before chunks or movement");
            var destination = WaystonesAPI.resolveDefaultDestination(f.level, f.target).orElseThrow();
            var originalPosition = f.player.position();
            var direct = net.blay09.mods.waystones.core.WaystoneTeleportManager.teleportEntity(context, f.player, destination);
            h.assertTrue(!direct.isSuccessful() && f.player.position().equals(originalPosition),
                    "Actual last provider boundary refuses direct entity teleport despite bypassed start event");
            Consumer<WaystoneTeleportEntityEvent.Pre> override = event -> {
                if (event.getContext() == context) {
                    event.setCanceled(true);
                    event.overrideResult(net.blay09.mods.waystones.api.EntityTeleportResult.success(
                            event.getEntity(), destination, destination));
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, WaystoneTeleportEntityEvent.Pre.class, override);
            try {
                var overridden = net.blay09.mods.waystones.core.WaystoneTeleportManager.teleportEntity(context, f.player, destination);
                h.assertTrue(!overridden.isSuccessful() && f.player.position().equals(originalPosition),
                        "A prior cancelled success override cannot hide the denied final boundary");
            } finally { NeoForge.EVENT_BUS.unregister(override); }
            f.hunter.state().dungeoning = false;
            // Corrupt or foreign redirection is refused even with a valid discovered target.
            var redirected = new net.blay09.mods.waystones.api.TeleportDestination(f.level,
                    originalPosition.add(20, 0, 20), Direction.NORTH);
            var escaped = net.blay09.mods.waystones.core.WaystoneTeleportManager.teleportEntity(context, f.player, redirected);
            h.assertTrue(!escaped.isSuccessful() && f.player.position().equals(originalPosition),
                    "A registered stone is not authority for an arbitrary redirected position");
        }
        h.succeed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void blockedNativeArrivalRefusesBeforeRequirementsAreConsumed(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        var targetBase = f.baseOf(f.target);
        for (Direction direction : Direction.Plane.HORIZONTAL) for (int y = 0; y <= 2; y++)
            f.level.setBlock(targetBase.relative(direction).above(y), Blocks.STONE.defaultBlockState(), 3);
        var context = f.context();
        var meter = new MeasuredRequirements(context.getRequirements()); context.setRequirements(meter);
        Vec3 before = f.player.position(); int experience = f.player.totalExperience;
        var future = WaystonesAPI.tryTeleportAsync(context);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Blocked native destination must finish without movement"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(future.join().right().isPresent() && f.player.position().equals(before)
                                        && f.player.totalExperience == experience && meter.consumed == 0,
                                "Native unsafe landing is refused before the original requirement owner consumes anything");
                        h.assertTrue(WaystonesAPI.isWaystoneActivated(f.player, f.target),
                                "Obstruction does not discard original player discovery");
                    } finally { f.close(); }
                }).thenSucceed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void enteringTrialDuringAsyncPreparationCancelsBeforeRequirementsConsume(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        var context = f.context();
        var meter = new MeasuredRequirements(context.getRequirements()); context.setRequirements(meter);
        var barrier = new CompletableFuture<Either<Void, WaystoneTeleportError>>();
        boolean[] prepared = {false};
        Consumer<WaystoneTeleportEvent.Prepare> hold = event -> {
            if (event.getContext() == context) {
                prepared[0] = true;
                event.addPreparationTask(previous -> previous.right().isPresent()
                        ? CompletableFuture.completedFuture(previous) : barrier);
            }
        };
        NeoForge.EVENT_BUS.addListener(hold);
        f.cleanup.add(() -> NeoForge.EVENT_BUS.unregister(hold));
        f.cleanup.add(() -> barrier.complete(Either.right(new WaystoneTeleportError(Component.literal("Fixture closed")))));
        Vec3 before = f.player.position();
        var future = WaystonesAPI.tryTeleportAsync(context);
        h.assertTrue(prepared[0] && !future.isDone(), "Valid native request actually reaches pending preparation");
        f.hunter.state().jobtimer = JobChangeQuestManager.STATE_DUNGEON_ACTIVE;
        barrier.complete(Either.left(null));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Interrupted asynchronous request must finish"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(future.join().right().isPresent() && f.player.position().equals(before)
                                        && meter.consumed == 0 && f.hunter.state().jobtimer == JobChangeQuestManager.STATE_DUNGEON_ACTIVE,
                                "Delayed trial entry refuses without consumed requirements, movement or trial mutation");
                    } finally { NeoForge.EVENT_BUS.unregister(hold); f.close(); }
                }).thenSucceed();
    }

    @GameTest(template = "formation_arena", batch = BATCH, timeoutTicks = 400)
    public static void leavingSourceDuringAsyncPreparationCancelsWithoutCharges(GameTestHelper h) {
        Fixture f = new Fixture(h, true);
        var context = f.context();
        var meter = new MeasuredRequirements(context.getRequirements()); context.setRequirements(meter);
        var barrier = new CompletableFuture<Either<Void, WaystoneTeleportError>>();
        boolean[] prepared = {false};
        Consumer<WaystoneTeleportEvent.Prepare> hold = event -> {
            if (event.getContext() == context) {
                prepared[0] = true;
                event.addPreparationTask(previous -> previous.right().isPresent()
                        ? CompletableFuture.completedFuture(previous) : barrier);
            }
        };
        NeoForge.EVENT_BUS.addListener(hold);
        f.cleanup.add(() -> NeoForge.EVENT_BUS.unregister(hold));
        f.cleanup.add(() -> barrier.complete(Either.right(new WaystoneTeleportError(Component.literal("Fixture closed")))));
        var future = WaystonesAPI.tryTeleportAsync(context);
        h.assertTrue(prepared[0] && !future.isDone(), "Valid native request actually reaches pending preparation");
        f.player.setPos(f.player.position().add(10, 0, 0));
        Vec3 interrupted = f.player.position();
        barrier.complete(Either.left(null));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(future.isDone(), "Source interruption must finish"))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(future.join().right().isPresent() && f.player.position().distanceToSqr(interrupted) < 1
                                        && meter.consumed == 0,
                                "Original source cannot be used remotely after its pending selection");
                    } finally { NeoForge.EVENT_BUS.unregister(hold); f.close(); }
                }).thenSucceed();
    }

    private static final class MeasuredRequirements implements WarpRequirement {
        private final WarpRequirement delegate;
        int consumed;
        MeasuredRequirements(WarpRequirement delegate) { this.delegate = delegate; }
        public boolean canAfford(Player player) { return delegate.canAfford(player); }
        public void consume(Player player) { consumed++; delegate.consume(player); }
        public void rollback(Player player) { delegate.rollback(player); }
        public void appendHoverText(Player player, List<Component> tooltip) { delegate.appendHoverText(player, tooltip); }
        public boolean isEmpty() { return delegate.isEmpty(); }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;
        final ServerLevel level;
        TestHunters hunter;
        ServerPlayer player;
        Waystone source, target;
        final Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        final List<Runnable> cleanup = new ArrayList<>();
        boolean closed;

        Fixture(GameTestHelper helper, boolean discoverTarget) {
            h = helper; level = h.getLevel();
            h.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo info) {}
                public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
            });
            h.assertTrue(Alpha1Profile.enabled(), "This inventory requires the real Alpha 1 profile");
            Alpha1Waystones.init();
            BlockPos sourcePos = h.absolutePos(new BlockPos(5, 1, 5));
            BlockPos targetPos = h.absolutePos(new BlockPos(17, 1, 5));
            for (BlockPos base : List.of(sourcePos, targetPos)) for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) for (int y = -1; y <= 2; y++) {
                    BlockPos p = base.offset(x, y, z);
                    h.assertTrue(level.hasChunkAt(p) && level.getBlockEntity(p) == null, "Controlled loaded fixture has no foreign block entities");
                    previous.putIfAbsent(p, level.getBlockState(p));
                    level.setBlock(p, y < 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                }
            source = WaystonesAPI.placeWaystone(level, sourcePos, WaystoneStyles.DEFAULT).orElseThrow();
            target = WaystonesAPI.placeWaystone(level, targetPos, WaystoneStyles.DEFAULT).orElseThrow();
            hunter = TestHunters.unawakened(h); player = hunter.player;
            hunter.observeNativePresences(); player.setGameMode(GameType.SURVIVAL);
            // Declared component setup keeps ordinary regeneration at its native cap.
            hunter.state().Mana = HunterMana.maximum(player); hunter.state().MP = hunter.state().Mana;
            player.setPos(Vec3.atBottomCenterOf(sourcePos.north())); player.setOnGround(true);
            hunter.acknowledgeNativeTeleports();
            hunter.state().dungeoning = false;
            WaystonesAPI.activateWaystone(player, source);
            if (discoverTarget) WaystonesAPI.activateWaystone(player, target);
            h.assertTrue(!player.isCreative() && player.serverLevel() == level
                            && WaystonesAPI.isWaystoneActivated(player, source), "Actual survival login and source activation");
        }

        WaystoneTeleportContext context() {
            return WaystonesAPI.createUncheckedDefaultTeleportContext(player, target,
                    context -> context.setFromWaystone(source)).left().orElseThrow();
        }

        BlockPos baseOf(Waystone stone) {
            var anchor = stone.getPos();
            var state = level.getBlockState(anchor);
            return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? anchor.below() : anchor;
        }

        void reloadNativeStone(Waystone stone) {
            reloadNativeStone(stone, true);
        }

        void reloadNativeStone(Waystone stone, boolean initializeImmediately) {
            BlockPos base = baseOf(stone);
            var lowerState = level.getBlockState(base); var upperState = level.getBlockState(base.above());
            var lowerTag = level.getBlockEntity(base).saveWithFullMetadata(level.registryAccess());
            var upperTag = level.getBlockEntity(base.above()).saveWithFullMetadata(level.registryAccess());
            level.removeBlockEntity(base); level.removeBlockEntity(base.above());
            var lower = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(base, lowerState, lowerTag, level.registryAccess());
            var upper = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(base.above(), upperState, upperTag, level.registryAccess());
            h.assertTrue(lower instanceof net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase
                            && upper instanceof net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase,
                    "Original native block entity codecs must restore both physical halves");
            level.setBlockEntity(lower); level.setBlockEntity(upper);
            if (!initializeImmediately) return;
            ((net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase) lower).onLoad();
            ((net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase) upper).onLoad();
            h.assertTrue(WaystonesAPI.getWaystoneAt(level, base).orElseThrow().getWaystoneUid().equals(stone.getWaystoneUid())
                            && WaystonesAPI.getWaystoneAt(level, base.above()).orElseThrow().getWaystoneUid().equals(stone.getWaystoneUid()),
                    "Reloaded original halves share the same native activation identity");
        }

        void denied(WaystoneTeleportContext context, MeasuredRequirements measured, String label) {
            MeasuredRequirements meter = measured == null ? new MeasuredRequirements(context.getRequirements()) : measured;
            context.setRequirements(meter);
            Vec3 before = player.position(); int experience = player.totalExperience;
            var result = WaystonesAPI.tryTeleportAsync(context);
            h.assertTrue(result.isDone() && result.join().right().isPresent(), label + " is refused at original provider start");
            h.assertTrue(player.position().equals(before) && player.totalExperience == experience && meter.consumed == 0,
                    label + " retains physical position and costs without a fake success");
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            cleanup.forEach(Runnable::run);
            for (Waystone stone : new Waystone[]{source, target}) {
                if (stone == null) continue;
                if (player != null) WaystonesAPI.deactivateWaystone(player, stone);
                WaystonesAPI.removeWaystoneFromDatabase(level.getServer(), stone);
            }
            if (hunter != null) hunter.close();
            previous.forEach((pos, state) -> level.setBlock(pos, state, 3));
        }
    }
}
