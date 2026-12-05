package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.immersion.MagicalBeastImmunity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterAdaptation;
import com.huntersandgates.monster.MonsterEvolution;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterGuardRuntime;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.power.PowerCombat;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original guard admission, native projectile flight and navigation; no adaptation receipt is created by this fixture. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonsterAdaptationGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final TicketType<UUID> TERRAIN = TicketType.create("hg_adaptation_native_fixture", UUID::compareTo);

    @GameTest(template = "empty", batch = "native_monster_adaptation_learned", timeoutTicks = 12_000)
    public static void nativeProjectileWoundsTeachActualNavigationAndOriginalDiskReprojection(GameTestHelper helper) {
        open(helper, fixture -> fixture.learnThree(() -> {
            fixture.assertConserved(1);
            fixture.positionForRoute();
            fixture.guard.setNoAi(false);
            fixture.await(() -> fixture.guard.adaptingRoute(), 140, "The ordinary native goal admits the arrow-earned lateral route", () -> {
                fixture.assertRoute(fixture.guard.getNavigation().getPath());
                Vec3 start = fixture.guard.position();
                fixture.await(() -> fixture.guard.position().distanceToSqr(start) > .04, 18,
                        "Native navigation moves the original body along its learned route", () -> {
                    helper.assertTrue(fixture.guard.adaptingRoute() && fixture.guard.isWithinRestriction(fixture.guard.blockPosition()),
                            "The observed displacement belongs to the live adaptation goal inside the original home restriction");
                    fixture.assertRoute(fixture.guard.getNavigation().getPath());
                    fixture.log("actual-native-route");
                    fixture.reopenAndReproject();
                    fixture.assertConserved(2);
                    helper.assertTrue(fixture.memory().observations() == 3,
                            "The same surviving individual retains its actually learned observations after original file reopen and reprojection");
                    fixture.log("native-reopened-same-individual");
                    helper.succeed();
                });
            });
        }));
    }

    @GameTest(template = "empty", batch = "native_monster_adaptation_rejections", timeoutTicks = 12_000)
    public static void cancelledAbsorbedHiddenFriendlyCreativeAndForgedDamageCannotTeach(GameTestHelper helper) {
        open(helper, fixture -> {
            float health = fixture.guard.getHealth();
            fixture.guard.setHealth(health - 1);
            helper.assertTrue(fixture.state().adaptation().size() == 0, "A raw native health edit is not a witnessed projectile wound");
            fixture.guard.setHealth(health);
            var reportOnly = fixture.arrow(false);
            float before = fixture.guard.getHealth();
            NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(fixture.guard,
                    new DamageContainer(fixture.guard.damageSources().arrow(reportOnly, fixture.observer.player), 2)));
            helper.assertTrue(fixture.guard.getHealth() == before && fixture.state().adaptation().size() == 0,
                    "A standalone forged post-damage report has no original actuallyHurt health write and cannot teach");
            reportOnly.discard();
            negative(fixture, 0);
        });
    }

    @GameTest(template = "empty", batch = "native_monster_adaptation_restriction", timeoutTicks = 12_000)
    public static void nativeObstacleDetoursAndChangedHomeRestrictionBoundEveryLearnedPathNode(GameTestHelper helper) {
        open(helper, fixture -> fixture.learnThree(() -> {
            // An inside destination beyond this three-block-high barrier is reachable only
            // through an outside-radius detour. All positions and paths are native prerequisites.
            fixture.placeGuard(17, 0); fixture.placeObserver(6, 0);
            for (int z = -8; z <= 8; z++) for (int y = 0; y < 3; y++) fixture.block(18, y, z, Blocks.STONE.defaultBlockState());
            // NoAI also skips the ordinary movement/collision that establishes
            // footing. Let original physics settle the real body while the nearby
            // witness is untargetable, then hold the setup through a full retry interval.
            fixture.observer.player.setGameMode(GameType.CREATIVE);
            fixture.guard.setTarget(null); fixture.guard.setNoAi(false);
            fixture.await(() -> fixture.guard.onGround(), 20, "The original body settles onto the declared obstacle floor", () -> {
            fixture.guard.setNoAi(true); fixture.placeGuard(17, 0);
            fixture.later(45, () -> {
            fixture.observer.player.setGameMode(GameType.SURVIVAL);
            fixture.guard.setTarget(fixture.observer.player); fixture.guard.setNoAi(false);
            helper.assertTrue(fixture.guard.onGround() && fixture.level.getGameTime() >= fixture.adaptationNextAttempt(),
                    "The real footing and original goal retry deadline are both satisfied before the obstacle rejection probe");
            var destination = fixture.center.offset(19, 0, 5);
            var detour = fixture.guard.getNavigation().createPath(destination, 0);
            LOGGER.info("HG_NATIVE_ADAPTATION_DETOUR body={} onGround={} home={} radius={} destination={} destinationInside={} loaded32={} loaded40={} path={}",
                    fixture.guard.position(), fixture.guard.onGround(), fixture.guard.getRestrictCenter(), fixture.guard.getRestrictRadius(),
                    destination, fixture.guard.isWithinRestriction(destination),
                    MonsterTerrain.loadedArea(fixture.level, fixture.guard.blockPosition(), 32),
                    MonsterTerrain.loadedArea(fixture.level, fixture.guard.blockPosition(), 40), fixture.routeDiagnostic(detour));
            LOGGER.info("HG_NATIVE_ADAPTATION_RETRY now={} nextAttempt={}", fixture.level.getGameTime(), fixture.adaptationNextAttempt());
            helper.assertTrue(fixture.guard.isWithinRestriction(destination) && detour != null && detour.canReach()
                            && outsideRestriction(fixture.guard, detour),
                    "The actual native pathfinder found an inside endpoint whose obstacle detour crosses the original home boundary");
            helper.assertTrue(!fixture.adaptationGoal().canUse() && !fixture.guard.adaptingRoute(),
                    "The original adaptation goal rejects the unsafe complete path, even though its requested endpoint is inside home");
            fixture.guard.setNoAi(true); fixture.guard.getNavigation().stop(); fixture.guard.setTarget(null);
            for (int z = -8; z <= 8; z++) for (int y = 0; y < 3; y++) fixture.block(18, y, z, Blocks.AIR.defaultBlockState());
            fixture.later(45, () -> {
                // Keep the real enemy at the home center. Ordinary melee motion
                // before goal admission may move the guard, so a fixed radius
                // chosen for an earlier position is not a valid prerequisite.
                fixture.positionForRoute(10, 0); fixture.guard.setNoAi(false);
                fixture.await(() -> fixture.guard.adaptingRoute(), 140, "A safe ordinary path remains available after the obstacle control", () -> {
                    var admitted = fixture.guard.getNavigation().getPath(); fixture.assertRoute(admitted);
                    helper.assertTrue(fixture.adaptationGoal().canContinueToUse(),
                            "The actual learned native route is still eligible immediately before only its original home restriction changes");
                    double bodyDistance = fixture.center.distSqr(fixture.guard.blockPosition());
                    double enemyDistance = fixture.center.distSqr(fixture.observer.player.blockPosition());
                    int radius = (int) Math.floor(Math.sqrt(Math.max(bodyDistance, enemyDistance))) + 1;
                    helper.assertTrue(radius > 0 && radius < fixture.guard.getRestrictRadius(),
                            "The smallest integer radius containing both actual actors is a genuine narrowing of the native home");
                    fixture.guard.restrictTo(fixture.center, radius);
                    LOGGER.info("HG_NATIVE_ADAPTATION_CHANGED_HOME body={} enemy={} home={} radius={} bodyDistanceSquared={} enemyDistanceSquared={} path={}",
                            fixture.guard.position(), fixture.observer.player.position(), fixture.center, radius,
                            bodyDistance, enemyDistance, fixture.routeDiagnostic(admitted));
                    helper.assertTrue(fixture.guard.isWithinRestriction(fixture.guard.blockPosition())
                                    && fixture.guard.isWithinRestriction(fixture.observer.player.blockPosition())
                                    && outsideRestriction(fixture.guard, admitted),
                            "The changed original home restriction retains the visible enemy and current body but excludes a remaining route node");
                    helper.assertTrue(!fixture.adaptationGoal().canContinueToUse(),
                            "The native goal rechecks the admitted route against the changed original restriction");
                    fixture.await(() -> !fixture.guard.adaptingRoute(), 8,
                            "The ordinary native goal selector stops the now-ineligible route within its bounded continuation window", () -> {
                        fixture.guard.setHome(fixture.center); fixture.assertConserved(1);
                        fixture.log("native-path-boundaries"); helper.succeed();
                    });
                });
            });
            });
            });
        }));
    }

    private enum Mode { CANCELLED, ABSORBED, INVISIBLE, OCCLUDED, ALLIED, CREATIVE, FARMED, INVULNERABLE, UNOWNED, DISABLED, VALID }
    private static final List<Mode> NEGATIVE = List.of(Mode.CANCELLED, Mode.ABSORBED, Mode.INVISIBLE, Mode.OCCLUDED,
            Mode.ALLIED, Mode.CREATIVE, Mode.FARMED, Mode.INVULNERABLE, Mode.UNOWNED, Mode.DISABLED);

    private static void negative(Fixture fixture, int index) {
        if (index == NEGATIVE.size()) {
            fixture.fire(Mode.VALID, () -> {
                fixture.h.assertTrue(fixture.memory().observations() == 1,
                        "After all negative controls, a real ordinary attributed projectile wound still teaches exactly once");
                fixture.assertConserved(1); fixture.log("rejections-and-live-positive-control"); fixture.h.succeed();
            });
            return;
        }
        fixture.fire(NEGATIVE.get(index), () -> fixture.later(25, () -> negative(fixture, index + 1)));
    }

    private static boolean outsideRestriction(MonsterGuardEntity guard, net.minecraft.world.level.pathfinder.Path path) {
        for (int n = path.getNextNodeIndex(); n < path.getNodeCount(); n++)
            if (!guard.isWithinRestriction(path.getNodePos(n))) return true;
        return false;
    }

    private static void open(GameTestHelper helper, Consumer<Fixture> continuation) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var level = helper.getLevel(); var base = helper.absolutePos(new BlockPos(4, 40, 4));
        var home = MonsterSocietyState.Region.atBlock(base.getX(), base.getZ());
        var center = new BlockPos(Math.clamp(base.getX(), home.x() * 256 + 64, home.x() * 256 + 192), base.getY(),
                Math.clamp(base.getZ(), home.z() * 256 + 64, home.z() * 256 + 192));
        var token = UUID.randomUUID(); var chunks = new ArrayList<ChunkPos>();
        for (int x = (center.getX() - 64) >> 4; x <= (center.getX() + 64) >> 4; x++)
            for (int z = (center.getZ() - 64) >> 4; z <= (center.getZ() + 64) >> 4; z++) {
                var chunk = new ChunkPos(x, z); chunks.add(chunk);
                level.getChunkSource().addRegionTicket(TERRAIN, chunk, 2, token, true);
            }
        cleanup(helper, () -> chunks.forEach(chunk -> level.getChunkSource().removeRegionTicket(TERRAIN, chunk, 2, token, true)));
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(MonsterTerrain.loadedArea(level, center, 64), "Declared native navigation terrain includes the guard's original forty-block safety margin at every fixture position");
            for (var chunk : chunks) helper.assertTrue(level.isPositionEntityTicking(chunk.getWorldPosition()), "Original native entity sections are ticking");
        }).thenExecute(() -> {
            var fixture = new Fixture(helper, center); cleanup(helper, fixture::close);
            try { fixture.prepare(); continuation.accept(fixture); }
            catch (RuntimeException | Error failure) { fixture.close(); throw failure; }
        });
    }

    private static void cleanup(GameTestHelper helper, Runnable task) {
        helper.testInfo.addListener(new GameTestListener() {
            boolean closed;
            private void close() { if (!closed) { closed = true; task.run(); } }
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
        });
    }

    private static final class Shot {
        final Arrow arrow; final Mode mode; final Vec3 start; final long tick; final float health, absorption;
        int impacts, cancelledImpacts, incoming, initiallyCancelledIncoming, finallyCancelledIncoming, fixtureCancellations, posts;
        float accepted; boolean conventional;
        Shot(Arrow arrow, Mode mode, MonsterGuardEntity guard, long tick) {
            this.arrow = arrow; this.mode = mode; start = arrow.position(); this.tick = tick;
            health = guard.getHealth(); absorption = guard.getAbsorptionAmount();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h; final ServerLevel level; final MinecraftServer server; final BlockPos center;
        final MonsterSocietyState.Region home; final long day; final int population, stock;
        final List<Runnable> restores = new ArrayList<>(); final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final List<Arrow> projectiles = new ArrayList<>();
        MonsterSocietySavedData saved; Map<MinecraftServer, Object> ecologyCache;
        TestHunters observer; MonsterGuardEntity guard; UUID individual; MonsterEvolution.Individual originalGrowth;
        Shot shot; PlayerTeam team; PlayerTeam previousTeam; Path directory; boolean closed, listening;
        final Consumer<ProjectileImpactEvent> impact = event -> {
            if (shot != null && event.getProjectile() == shot.arrow && event.getRayTraceResult() instanceof EntityHitResult hit
                    && hit.getEntity() == guard) {
                shot.impacts++; if (event.isCanceled()) shot.cancelledImpacts++;
            }
        };
        final Consumer<LivingIncomingDamageEvent> incoming = event -> {
            if (shot == null || event.getEntity() != guard || event.getSource().getDirectEntity() != shot.arrow) return;
            shot.incoming++;
            if (event.isCanceled()) shot.initiallyCancelledIncoming++;
            if (shot.mode == Mode.CANCELLED && !event.isCanceled()) {
                event.setCanceled(true); shot.fixtureCancellations++;
            }
        };
        final Consumer<LivingIncomingDamageEvent> finalIncoming = event -> {
            if (shot != null && event.getEntity() == guard && event.getSource().getDirectEntity() == shot.arrow
                    && event.isCanceled()) shot.finallyCancelledIncoming++;
        };
        final Consumer<LivingDamageEvent.Post> post = event -> {
            if (shot != null && event.getEntity() == guard && event.getSource().getDirectEntity() == shot.arrow) {
                shot.posts++; shot.accepted += event.getNewDamage();
            }
        };

        Fixture(GameTestHelper helper, BlockPos center) {
            h = helper; this.center = center; level = helper.getLevel(); server = level.getServer();
            home = MonsterSocietyState.Region.atBlock(center.getX(), center.getZ());
            day = LivingTimeServer.ecologyDay(server).orElseThrow();
            var state = new MonsterSocietyState(level.getSeed(), day);
            state.found(home, MonsterSocietyState.Species.GOBLIN, day); saved = new MonsterSocietySavedData(state);
            population = state.totalRegionPopulation(home); stock = state.colony(home).orElseThrow().stock();
        }

        @SuppressWarnings("unchecked") Map<MinecraftServer, Object> isolate(Class<?> owner, String field, Object replacement) {
            try {
                Field member = owner.getDeclaredField(field); member.setAccessible(true);
                var map = (Map<MinecraftServer, Object>) member.get(null);
                boolean present = map.containsKey(server); Object before = map.get(server);
                map.put(server, replacement); restores.add(() -> { if (present) map.put(server, before); else map.remove(server); });
                return map;
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Original fixture owner changed: " + field, failure); }
        }

        void prepare() {
            boolean enabled = EvolutionPolicyServer.snapshot(server).policy().monsterGrowth();
            enabled(true); restores.add(() -> enabled(enabled));
            ecologyCache = isolate(MonsterSocietyServer.class, "ACTIVE", saved);
            isolate(MonsterGuardRuntime.class, "ACTIVE", new LinkedHashMap<>());
            isolate(MonsterGuardRuntime.class, "CORES", new LinkedHashMap<>());
            // An explicitly declared original founder and physical floor, with no prelearned receipts.
            for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) for (int y = -1; y <= 3; y++)
                block(x, y, z, y < 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            // Native ambient materialization continues normally. Real walls exclude ground
            // entrants; the surface roof is thirty-two blocks above this floor, beyond the
            // original guard's twenty-four-block target and adaptation perception bounds.
            for (int x = -25; x <= 25; x++) for (int z = -25; z <= 25; z++) {
                block(x, 32, z, Blocks.STONE.defaultBlockState());
                if (Math.abs(x) == 25 || Math.abs(z) == 25)
                    for (int y = -1; y < 32; y++) block(x, y, z, Blocks.STONE.defaultBlockState());
            }
            // Colony guards retain native magical-beast immunity to conventional
            // arrows. The original class-assignment fixture admits an awakened
            // shooter; no immunity flag, damage handler or learning gate changes.
            observer = TestHunters.awakened(h); observer.observeNativePresences();
            observer.player.setGameMode(GameType.SURVIVAL); observer.player.setNoGravity(true);
            h.assertTrue(NativeHunterAccess.isAwakened(observer.player), "The original native class owner supplies the declared awakened projectile source after login");
            placeObserver(0, 0); admit();
            individual = guard.individualId(); originalGrowth = state().evolution().individual(individual).orElseThrow();
            h.assertTrue(guard.species() == MonsterSocietyState.Species.GOBLIN && state().adaptation().size() == 0
                            && originalGrowth.progress().xp().signum() == 0 && originalGrowth.practices() == 0 && originalGrowth.victories() == 0,
                    "The original native owner admitted one conserved supported-species individual without observations or earned XP");
            placeObserver(-6, 0); guard.setNoAi(true);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ProjectileImpactEvent.class, impact);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, finalIncoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, post); listening = true;
        }

        void enabled(boolean value) {
            var policy = EvolutionPolicyServer.snapshot(server).policy();
            EvolutionPolicyServer.edit(server.createCommandSourceStack(), policy.revision(), EvolutionPolicy.Feature.MONSTER_GROWTH, value);
            h.assertTrue(EvolutionPolicyServer.monsterGrowthEnabled(server) == value, "The existing owner policy sets the explicit fixture option");
        }

        void admit() {
            var before = server.getSingleplayerProfile(); server.setSingleplayerProfile(observer.player.getGameProfile());
            String result;
            try { result = MonsterGuardRuntime.project(observer.player, saved); }
            finally { server.setSingleplayerProfile(before); }
            var lease = state().presence(home).orElseThrow(() -> new AssertionError("Original guard admission failed: " + result));
            var entity = level.getEntity(lease.id());
            h.assertTrue(result.startsWith("Projected ") && entity instanceof MonsterGuardEntity,
                    "The original public owner projection admitted a real native guard: " + result);
            guard = (MonsterGuardEntity) entity;
            h.assertTrue(MonsterSocietyServer.existingData(server) == saved && guard.individualId().equals(state().presenceVitals(home).orElseThrow().individualId()),
                    "The original provider, physical lease and native body's stable individual agree");
        }

        MonsterSocietyState state() { return saved.state(); }
        MonsterAdaptation.ProjectileMemory memory() { return state().adaptation().memory(individual).orElseThrow(); }

        void block(int x, int y, int z, BlockState value) {
            var pos = center.offset(x, y, z);
            h.assertTrue(level.getBlockEntity(pos) == null, "Declared disposable geometry preserves native block entities");
            blocks.putIfAbsent(pos.immutable(), level.getBlockState(pos)); level.setBlock(pos, value, 3);
        }

        void placeObserver(int x, int z) {
            observer.player.connection.teleport(center.getX() + x + .5, center.getY(), center.getZ() + z + .5, 0, 0);
            observer.acknowledgeNativeTeleports();
        }

        void placeGuard(int x, int z) {
            guard.setPos(center.getX() + x + .5, center.getY(), center.getZ() + z + .5);
            guard.setDeltaMovement(Vec3.ZERO); guard.getNavigation().stop();
        }

        void positionForRoute() {
            positionForRoute(6, -6);
        }

        void positionForRoute(int guardX, int observerX) {
            clearContext(); placeGuard(guardX, 0); placeObserver(observerX, 0); guard.setHome(center);
            guard.setTarget(observer.player);
            h.assertTrue(guard.isAlive() && !guard.retreating() && PowerCombat.hasLoadedLineOfSight(guard, observer.player),
                    "Declared native route positions retain visible, living enemies and the original ordinary home restriction");
        }

        Arrow arrow(boolean unowned) {
            var arrow = new Arrow(EntityType.ARROW, level);
            if (!unowned) arrow.setOwner(observer.player);
            arrow.setNoGravity(true); arrow.setBaseDamage(1.1);
            Vec3 start = new Vec3(observer.player.getX() + 1, guard.getBoundingBox().getCenter().y, observer.player.getZ());
            arrow.setPos(start); arrow.setDeltaMovement(guard.getBoundingBox().getCenter().subtract(start).normalize().scale(1.5));
            h.assertTrue(start.distanceToSqr(guard.position()) > 25 && level.addFreshEntity(arrow),
                    "A registered native arrow starts outside the target body with declared flight velocity");
            projectiles.add(arrow); return arrow;
        }

        void fire(Mode mode, Runnable next) {
            clearContext(); placeGuard(6, 0); placeObserver(-6, 0); guard.setNoAi(true); guard.setTarget(null);
            int count = state().adaptation().memory(individual).map(MonsterAdaptation.ProjectileMemory::observations).orElse(0);
            if (mode == Mode.ABSORBED) {
                guard.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20); guard.setAbsorptionAmount(20);
            }
            if (mode == Mode.INVISIBLE) observer.player.setInvisible(true);
            if (mode == Mode.CREATIVE) observer.player.setGameMode(GameType.CREATIVE);
            if (mode == Mode.FARMED) observer.player.getPersistentData().putBoolean("huntersgates_mastery_farm", true);
            if (mode == Mode.INVULNERABLE) guard.setInvulnerable(true);
            if (mode == Mode.DISABLED) enabled(false);
            if (mode == Mode.ALLIED) {
                var scoreboard = server.getScoreboard(); previousTeam = observer.player.getTeam();
                team = scoreboard.addPlayerTeam("hga" + UUID.randomUUID().toString().substring(0, 8));
                scoreboard.addPlayerToTeam(observer.player.getScoreboardName(), team); scoreboard.addPlayerToTeam(guard.getScoreboardName(), team);
                h.assertTrue(guard.isAlliedTo(observer.player), "The original scoreboard owns actual friendly status");
            }
            var arrow = arrow(mode == Mode.UNOWNED); shot = new Shot(arrow, mode, guard, level.getGameTime());
            // Preserve the runtime's actual source and immunity classification.
            // An ownerless vanilla arrow may be rejected by native conventional
            // weapon protection; it is never forced into an accepted wound.
            var nativeSource = guard.damageSources().arrow(arrow, arrow.getOwner() == null ? arrow : arrow.getOwner());
            shot.conventional = MagicalBeastImmunity.isConventional(nativeSource);
            LOGGER.info("HG_NATIVE_ADAPTATION_SOURCE mode={} projectile={} owner={} nativeCause={} conventional={} magicalBeast={}",
                    mode, arrow.getUUID(), arrow.getOwner(), nativeSource.getEntity(), shot.conventional, MagicalBeastImmunity.isMagicalBeast(guard));
            h.assertTrue(mode == Mode.UNOWNED ? arrow.getOwner() == null : !shot.conventional,
                    "The declared projectile retains its actual native owner and damage classification without changing magical-beast immunity");
            if (mode == Mode.OCCLUDED) {
                placeObserver(-6, 8);
                for (int x = -1; x <= 1; x++) for (int z = 3; z <= 5; z++) for (int y = 0; y < 3; y++)
                    block(x, y, z, Blocks.STONE.defaultBlockState());
                h.assertTrue(!PowerCombat.hasLoadedLineOfSight(guard, observer.player),
                        "The original shooter moved behind real cover while its launched arrow remains on an unobstructed flight path");
            }
            await(() -> shot.impacts > 0, 45, "The actual native arrow collides with the original guard for " + mode, () -> {
                Shot observed = shot;
                LOGGER.info("HG_NATIVE_ADAPTATION_SHOT mode={} projectile={} nativeFlightTicks={} impacts={} cancelledImpacts={} incoming={} initiallyCancelled={} finallyCancelled={} fixtureCancellations={} post={} accepted={} healthBefore={} healthNow={} absorptionBefore={} absorptionNow={} observations={} arrowPosition={} arrowMotion={} removed={} owner={} ownerMatches={} awakened={} guardInvulnerable={} guardInvulnerableTime={} guardNoAi={}",
                        mode, arrow.getUUID(), arrow.tickCount, observed.impacts, observed.cancelledImpacts, observed.incoming,
                        observed.initiallyCancelledIncoming, observed.finallyCancelledIncoming, observed.fixtureCancellations,
                        observed.posts, observed.accepted, observed.health, guard.getHealth(), observed.absorption, guard.getAbsorptionAmount(),
                        state().adaptation().memory(individual).map(MonsterAdaptation.ProjectileMemory::observations).orElse(0),
                        arrow.position(), arrow.getDeltaMovement(), arrow.isRemoved(), arrow.getOwner() == null ? "none" : arrow.getOwner().getUUID(),
                        arrow.getOwner() == observer.player, NativeHunterAccess.isAwakened(observer.player), guard.isInvulnerable(),
                        guard.invulnerableTime, guard.isNoAi());
                h.assertTrue(observed.arrow.tickCount > 0 && observed.arrow.position().distanceToSqr(observed.start) > 1
                                && level.getGameTime() > observed.tick,
                        "The impact followed actual projectile movement and native ticks, not a submitted damage report");
                if (mode == Mode.CANCELLED || mode == Mode.ABSORBED || mode == Mode.INVULNERABLE
                        || mode == Mode.UNOWNED && observed.conventional) {
                    h.assertTrue(guard.getHealth() == observed.health, "The original rejected or absorbed arrow changes no health for " + mode);
                    if (mode == Mode.CANCELLED) h.assertTrue(observed.fixtureCancellations > 0 && observed.finallyCancelledIncoming > 0,
                            "The fixture cancelled an otherwise admitted native incoming-damage event");
                    if (mode == Mode.ABSORBED) h.assertTrue(guard.getAbsorptionAmount() < observed.absorption,
                            "Actual native absorption paid for the projectile instead of a missing or fabricated impact");
                    if (mode == Mode.UNOWNED) h.assertTrue(observed.initiallyCancelledIncoming > 0
                                    && observed.finallyCancelledIncoming > 0 && observed.fixtureCancellations == 0
                                    && MagicalBeastImmunity.isMagicalBeast(guard),
                            "Original conventional-weapon immunity rejects the actual ownerless impact without fixture cancellation or learning; this is not an accepted-wound attribution claim");
                } else h.assertTrue(observed.incoming > 0 && observed.posts > 0 && observed.accepted >= .5F && guard.getHealth() < observed.health,
                        "The original accepted health write and native post observation witness this real projectile wound for " + mode);
                int after = state().adaptation().memory(individual).map(MonsterAdaptation.ProjectileMemory::observations).orElse(0);
                h.assertTrue(after == (mode == Mode.VALID ? count + 1 : count),
                        "Only an original eligible projectile wound adds one observation: " + mode + " before=" + count + " after=" + after);
                arrow.discard(); shot = null; clearContext(); assertConserved(1); next.run();
            });
        }

        void clearContext() {
            if (observer == null || guard == null) return;
            observer.player.setInvisible(false); observer.player.setGameMode(GameType.SURVIVAL);
            observer.player.getPersistentData().remove("huntersgates_mastery_farm"); guard.setInvulnerable(false);
            guard.setAbsorptionAmount(0); guard.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(0);
            if (team != null) {
                var scoreboard = server.getScoreboard(); scoreboard.removePlayerTeam(team); team = null;
                if (previousTeam != null && scoreboard.getPlayerTeam(previousTeam.getName()) == previousTeam)
                    scoreboard.addPlayerToTeam(observer.player.getScoreboardName(), previousTeam);
                previousTeam = null;
            }
            for (int x = -1; x <= 1; x++) for (int z = 3; z <= 5; z++) for (int y = 0; y < 3; y++)
                block(x, y, z, Blocks.AIR.defaultBlockState());
            if (!EvolutionPolicyServer.monsterGrowthEnabled(server)) enabled(true);
        }

        void learnThree(Runnable next) {
            fire(Mode.VALID, () -> later((int) MonsterAdaptation.MIN_OBSERVATION_TICKS + 2,
                    () -> fire(Mode.VALID, () -> later((int) MonsterAdaptation.MIN_OBSERVATION_TICKS + 2,
                            () -> fire(Mode.VALID, next)))));
        }

        Goal adaptationGoal() {
            try {
                var field = Mob.class.getDeclaredField("goalSelector"); field.setAccessible(true);
                var goals = (GoalSelector) field.get(guard);
                return goals.getAvailableGoals().stream().map(wrapped -> wrapped.getGoal())
                        .filter(goal -> goal.getClass().getName().equals("com.huntersandgates.monster.MonsterAdaptationGoal")).findFirst().orElseThrow();
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Original native goal registration changed", failure); }
        }

        long adaptationNextAttempt() {
            Goal goal = adaptationGoal();
            try {
                Field field = goal.getClass().getDeclaredField("nextAttempt"); field.setAccessible(true);
                return field.getLong(goal);
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Original native goal retry field changed", failure); }
        }

        String routeDiagnostic(net.minecraft.world.level.pathfinder.Path path) {
            if (path == null) return "absent";
            var nodes = new ArrayList<String>();
            for (int n = 0; n < Math.min(128, path.getNodeCount()); n++) {
                var pos = path.getNodePos(n); var relative = pos.subtract(guard.getRestrictCenter());
                nodes.add(n + ":" + relative.getX() + "," + relative.getY() + "," + relative.getZ()
                        + "/inside=" + guard.isWithinRestriction(pos) + "/loaded=" + MonsterTerrain.loadedArea(level, pos, 2));
            }
            return "reachable=" + path.canReach() + "/target=" + path.getTarget() + "/next=" + path.getNextNodeIndex()
                    + "/count=" + path.getNodeCount() + "/nodes=" + nodes;
        }

        void assertRoute(net.minecraft.world.level.pathfinder.Path path) {
            h.assertTrue(path != null && path.canReach() && path.getNodeCount() >= 2, "The actual learned native navigation owns a reachable path");
            for (int n = 0; n < path.getNodeCount(); n++) {
                var node = path.getNodePos(n);
                h.assertTrue(guard.isWithinRestriction(node) && level.getWorldBorder().isWithinBounds(node)
                                && MonsterTerrain.loadedArea(level, node, 2),
                        "Every actual admitted route node remains in the original home, border and loaded native terrain: " + node);
            }
        }

        void assertConserved(int projections) {
            var progress = state().evolution().individual(individual).orElseThrow();
            h.assertTrue(state().colony(home).orElseThrow().lastDay() == day && LivingTimeServer.ecologyDay(server).orElseThrow() == day,
                    "This bounded actual-tick fixture remains in its declared original ecological day");
            h.assertTrue(state().totalRegionPopulation(home) == population && state().colony(home).orElseThrow().stock() == stock - projections
                            && progress.equals(originalGrowth),
                    "Learning and navigation create no XP, practice, victories, population or supplies; only each original projection paid one supply");
        }

        void reopenAndReproject() {
            var learned = memory(); UUID lease = guard.lease().id(); float health = guard.getHealth() / guard.getMaxHealth();
            guard.setTarget(null); guard.setNoAi(true);
            h.assertTrue(MonsterGuardRuntime.finish(state(), guard), "The original native owner settles the actual surviving body");
            guard.discard(); MonsterGuardRuntime.tick(server, saved); guard = null;
            try {
                if (directory == null) directory = Files.createTempDirectory("hg-native-adaptation-");
                var registries = server.registryAccess(); byte[] expected = state().encode();
                var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
                saved.setDirty(); writer.set(MonsterSocietySavedData.NAME, saved); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
                var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
                var restored = reader.get(new SavedData.Factory<>(MonsterSocietySavedData::unreadable, MonsterSocietySavedData::load, null), MonsterSocietySavedData.NAME);
                h.assertTrue(Files.isRegularFile(directory.resolve(MonsterSocietySavedData.NAME + ".dat")) && restored != null
                                && restored.healthy(level.getSeed()) && Arrays.equals(expected, restored.state().encode())
                                && restored.state().adaptation().memory(individual).orElseThrow().equals(learned),
                        "A fresh original native file owner reopens the exact learned memory, actual wounds and finite resources together");
                saved = restored; ecologyCache.put(server, restored); placeObserver(0, 0); admit(); guard.setNoAi(true);
                h.assertTrue(!guard.lease().id().equals(lease) && guard.individualId().equals(individual) && memory().equals(learned)
                                && Math.abs(guard.getHealth() / guard.getMaxHealth() - health) <= Math.ulp(health) * 3,
                        "Original reprojection replaces only the lease and physical body, retaining the same surviving individual, memory and actual wounds");
            } catch (java.io.IOException failure) { throw new AssertionError("Original native adaptation file reopen failed", failure); }
        }

        void await(BooleanSupplier condition, int remaining, String reason, Runnable next) {
            later(1, () -> {
                if (condition.getAsBoolean()) next.run();
                else { h.assertTrue(remaining > 0, reason + ": " + diagnostic()); await(condition, remaining - 1, reason, next); }
            });
        }

        void later(int ticks, Runnable action) {
            h.runAfterDelay(ticks, () -> {
                if (closed) return;
                try { action.run(); } catch (RuntimeException | Error failure) { close(); throw failure; }
            });
        }

        String diagnostic() {
            return "tick=" + level.getGameTime() + " body=" + (guard == null ? "absent" : guard.position() + "/hp=" + guard.getHealth()
                    + "/ai=" + !guard.isNoAi() + "/route=" + guard.adaptingRoute() + "/target=" + guard.getTarget())
                    + " memory=" + state().adaptation().memory(individual)
                    + " projectile=" + (shot == null ? "none" : shot.mode + "/position=" + shot.arrow.position() + "/impacts=" + shot.impacts);
        }
        void log(String phase) { LOGGER.info("HG_NATIVE_ADAPTATION phase={} individual={} {}", phase, individual, diagnostic()); }

        @Override public void close() {
            if (closed) return; closed = true;
            if (listening) { NeoForge.EVENT_BUS.unregister(impact); NeoForge.EVENT_BUS.unregister(incoming); NeoForge.EVENT_BUS.unregister(finalIncoming); NeoForge.EVENT_BUS.unregister(post); }
            projectiles.forEach(Entity::discard);
            if (team != null) server.getScoreboard().removePlayerTeam(team);
            if (guard != null) { MonsterGuardRuntime.finish(state(), guard); guard.discard(); }
            if (observer != null) observer.close();
            for (var iterator = restores.listIterator(restores.size()); iterator.hasPrevious();) iterator.previous().run();
            blocks.forEach((position, block) -> level.setBlock(position, block, 3));
            if (directory != null) {
                IOUtilities.waitUntilIOWorkerComplete();
                try (var paths = Files.walk(directory)) {
                    for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                } catch (java.io.IOException failure) { throw new AssertionError("Could not remove private native adaptation storage", failure); }
            }
        }
    }

    private NativeSocietyMonsterAdaptationGameTests() {}
}
