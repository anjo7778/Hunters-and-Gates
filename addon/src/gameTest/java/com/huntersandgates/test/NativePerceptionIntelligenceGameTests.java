package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.MonsterMind;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual target-entity navigation and live native chase owners across lost and regained sight. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativePerceptionIntelligenceGameTests {
    private static final TicketType<UUID> TICKET = TicketType.create("hg_intelligence_perception_fixture", UUID::compareTo);
    private NativePerceptionIntelligenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 12_000, batch = "monster_perception_ground")
    public static void nativeGroundChaseUsesRememberedPointAndReacquiresActualSight(GameTestHelper helper) {
        run(helper, EntityType.HUSK, false);
    }

    @GameTest(template = "empty", timeoutTicks = 12_000, batch = "monster_perception_climber")
    public static void nativeClimberChaseCannotUseHiddenTargetFallbackAndReacquiresSight(GameTestHelper helper) {
        run(helper, EntityType.CAVE_SPIDER, true);
    }

    private static void run(GameTestHelper helper, EntityType<? extends Mob> type, boolean climber) {
        var fixture = new Encounter(helper, type, climber);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        fixture.requestTerrain();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                        MonsterTerrain.loadedArea(fixture.level, fixture.center, 48), "The finite perception arena is loaded"))
                .thenExecute(fixture::prepare).thenWaitUntil(fixture::initialSight)
                .thenExecute(fixture::hideTarget).thenExecuteFor(12, fixture::hiddenTick)
                .thenExecute(fixture::revealTarget).thenWaitUntil(fixture::reacquiredSight)
                .thenExecute(fixture::finish).thenSucceed();
    }

    private static final class Encounter implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos center;
        final EntityType<? extends Mob> type;
        final boolean climber;
        final UUID ticketOwner = UUID.randomUUID();
        final List<ChunkPos> tickets = new ArrayList<>();
        final IntelligenceSettings original;
        TestHunters target;
        Mob observer;
        WrappedGoal nativeChase;
        MonsterMind.TargetMemory lastSeen;
        Vec3 hiddenPosition, beforeSearch;
        long hiddenAt, revealedAt;
        boolean searched, closed;
        String phase = "terrain";

        Encounter(GameTestHelper helper, EntityType<? extends Mob> type, boolean climber) {
            this.helper = helper; this.level = helper.getLevel(); this.type = type; this.climber = climber;
            center = helper.absolutePos(new BlockPos(4, 40, 4));
            original = MonsterIntelligenceRuntime.settings(level);
        }

        void requestTerrain() {
            for (int x = Math.floorDiv(center.getX() - 48, 16); x <= Math.floorDiv(center.getX() + 48, 16); x++)
                for (int z = Math.floorDiv(center.getZ() - 48, 16); z <= Math.floorDiv(center.getZ() + 48, 16); z++) {
                    var chunk = new ChunkPos(x, z); tickets.add(chunk);
                    level.getChunkSource().addRegionTicket(TICKET, chunk, 2, ticketOwner, true);
                }
        }

        void prepare() {
            phase = "initial native sight and chase";
            MonsterIntelligenceRuntime.data(level).settings(new IntelligenceSettings(
                    IntelligenceSettings.Sophistication.BASIC, original.retention(), original.maxOpponents(),
                    original.maxCuesPerOpponent(), original.maxReceipts(), 16, 1, original.maxMinds(), original.maxReports()));
            for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
                level.setBlock(center.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 0; y < 5; y++) level.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
            target = TestHunters.unawakened(helper);
            target.player.setPos(Vec3.atBottomCenterOf(center.offset(0, 0, 4)));
            target.player.setNoGravity(true); target.player.setInvulnerable(true);
            level.addNewPlayer(target.player);
            observer = type.create(level);
            helper.assertTrue(observer != null, "The exact native hostile exists");
            observer.setPos(Vec3.atBottomCenterOf(center.offset(0, 0, 10)));
            observer.setYRot(180); observer.setYHeadRot(180); observer.setYBodyRot(180);
            helper.assertTrue(level.addFreshEntity(observer), "The observer joins ordinary native AI ticking");
            observer.setTarget(target.player);
            helper.assertTrue((observer.getNavigation() instanceof WallClimberNavigation) == climber,
                    "The fixture exercises its intended real navigation implementation");
            helper.runAfterDelay(200, () -> {
                if (!closed) helper.fail("The finite native perception scenario did not finish: " + phase
                        + "; decision=" + MonsterIntelligenceRuntime.lastDecision(observer)
                        + "; movement=" + MonsterIntelligenceRuntime.movementDiagnostics(observer));
            });
        }

        void initialSight() {
            helper.assertTrue(!observer.isNoAi() && observer.onGround() && MonsterIntelligenceRuntime.canSee(observer, target.player),
                    "The ordinary native body initially sees the actual target");
            var memory = MonsterIntelligenceRuntime.mind(observer).flatMap(mind -> mind.target(
                    target.player.getUUID(), level.getGameTime(), MonsterIntelligenceRuntime.settings(level)));
            helper.assertTrue(memory.isPresent(), "Actual normal ticks learned the visible target position");
            nativeChase = observer.goalSelector.getAvailableGoals().stream()
                    .filter(goal -> goal.getGoal() instanceof MeleeAttackGoal && goal.isRunning()).findFirst().orElse(null);
            helper.assertTrue(nativeChase != null && observer.getNavigation().getPath() != null,
                    "A real native melee/chase owner and navigation path are already running");
            lastSeen = memory.orElseThrow();
        }

        void hideTarget() {
            phase = "opaque wall and physically moved target";
            beforeSearch = observer.position(); hiddenAt = level.getGameTime();
            wall(true); // The old observed point stays on this side of the newly closed cover.
            hiddenPosition = Vec3.atBottomCenterOf(center.offset(6, 0, 0));
            target.player.setPos(hiddenPosition);
            helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, target.player),
                    "The moved body is genuinely behind opaque terrain");
            helper.assertTrue(!nativeChase.getGoal().canUse() && !nativeChase.getGoal().canContinueToUse(),
                    "The actual native chase cannot restart or continue from unseen current coordinates");
            helper.assertTrue(observer.getNavigation().createPath(target.player, 0) == null
                            && !observer.getNavigation().moveTo(target.player, 1.0),
                    "Native target-entity path APIs, including the wall-climber fallback, reject the unseen destination");
            helper.assertTrue(observer.getTarget() == target.player,
                    "Perception does not replace or clear the native combat target owner");
        }

        void hiddenTick() {
            helper.assertTrue(!observer.isNoAi() && observer.getTarget() == target.player
                            && !MonsterIntelligenceRuntime.canSee(observer, target.player),
                    "The native owner and physical occlusion persist during ordinary search ticks");
            var memory = MonsterIntelligenceRuntime.mind(observer).flatMap(mind -> mind.target(
                    target.player.getUUID(), level.getGameTime(), MonsterIntelligenceRuntime.settings(level)));
            helper.assertTrue(memory.isPresent() && memory.orElseThrow().position().equals(lastSeen.position())
                            && memory.orElseThrow().observedTick() == lastSeen.observedTick(),
                    "A live moving enemy never refreshes its private last-seen point through a wall");
            var decision = MonsterIntelligenceRuntime.lastDecision(observer);
            searched |= decision.isPresent() && decision.orElseThrow().action() == Action.SEARCH
                    && MonsterIntelligenceRuntime.lastDecisionTick(observer) >= hiddenAt;
            var path = observer.getNavigation().getPath();
            helper.assertTrue(path == null || !path.getTarget().equals(BlockPos.containing(hiddenPosition)),
                    "No native or intelligence path silently targets the new hidden location");
            var move = observer.getMoveControl();
            helper.assertTrue(!move.hasWanted() || new Vec3(move.getWantedX(), move.getWantedY(), move.getWantedZ())
                            .distanceToSqr(hiddenPosition) > .01,
                    "An embedded native movement fallback cannot bypass the perception boundary");
        }

        void revealTarget() {
            phase = "reopening actual line of sight";
            Vec3 known = vec(lastSeen.position());
            helper.assertTrue(searched && beforeSearch.distanceTo(known) - observer.position().distanceTo(known) > .25,
                    "Ordinary native navigation physically searches toward the old observed point; searched="
                            + searched + "; start=" + beforeSearch + "; current=" + observer.position()
                            + "; known=" + known + "; movement=" + MonsterIntelligenceRuntime.movementDiagnostics(observer));
            wall(false); revealedAt = level.getGameTime();
            helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, target.player),
                    "Opening the real cover makes the target visible again without changing the observer's gaze");
        }

        void reacquiredSight() {
            var memory = MonsterIntelligenceRuntime.mind(observer).flatMap(mind -> mind.target(
                    target.player.getUUID(), level.getGameTime(), MonsterIntelligenceRuntime.settings(level)));
            helper.assertTrue(memory.isPresent() && memory.orElseThrow().observedTick() >= revealedAt
                            && vec(memory.orElseThrow().position()).distanceToSqr(hiddenPosition) < .0001,
                    "Only actual reacquisition updates the remembered point to the target's new location");
            helper.assertTrue(observer.goalSelector.getAvailableGoals().stream()
                            .anyMatch(goal -> goal.getGoal() instanceof MeleeAttackGoal && goal.isRunning()),
                    "The real native chase resumes after legitimate reacquisition");
            var path = observer.getNavigation().getPath();
            helper.assertTrue(path != null && path.getTarget().equals(BlockPos.containing(hiddenPosition)),
                    "Resumed actual native navigation now uses the newly observed position");
        }

        void finish() {
            helper.assertTrue(observer.getTarget() == target.player && !observer.isNoAi()
                            && observer.getNavigation().createPath(target.player, 0) != null,
                    "Visible target pathfinding and the original native combat owner remain functional");
        }

        void wall(boolean present) {
            for (int x = -18; x <= 18; x++) for (int y = 0; y < 5; y++)
                level.setBlock(center.offset(x, y, 2), (present ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }

        @Override public void close() {
            if (closed) return; closed = true;
            MonsterIntelligenceRuntime.data(level).settings(original);
            if (observer != null) observer.discard();
            if (target != null) target.close();
            for (var chunk : tickets) level.getChunkSource().removeRegionTicket(TICKET, chunk, 2, ticketOwner, true);
        }
        static Vec3 vec(com.huntersandgates.monster.intelligence.model.Observation.Point point) {
            return new Vec3(point.x(), point.y(), point.z());
        }
    }
}
