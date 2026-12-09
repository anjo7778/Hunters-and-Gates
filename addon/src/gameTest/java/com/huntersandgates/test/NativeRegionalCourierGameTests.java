package com.huntersandgates.test;

import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodRegionalCourierRoute;
import com.huntersandgates.food.world.FoodRegionalTransfer;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native movement component on one explicitly placed original warehouse.
 * The initial body represents an earlier saved local-delivery cell outside
 * its district. It must first walk home, then resume the terminal round trip
 * with that same original body. This is not a process-restart, primary-file,
 * generated-district commissioning or regional settlement proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalCourierGameTests {
    private static final TicketType<UUID> TICKET = TicketType.create("hg_regional_courier_fixture", UUID::compareTo);
    private NativeRegionalCourierGameTests() {}

    @GameTest(template="food_street", batch="huntersgates_regional_courier_resume",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+900)
    public static void olderSourceBodyResumesOriginalLanesAndPhysicallyReturnsBeforeHome(GameTestHelper helper) {
        var fixture = new Fixture(helper, false);
        NativeFixtureReadiness.run(helper, "regional_courier_resume", fixture::ready, 900,
                fixture::step, fixture::close, fixture::diagnostic);
    }

    @GameTest(template="food_street", batch="huntersgates_regional_courier_east",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+900)
    public static void easternTerminalUsesOriginalLaneForExactTwentyFourBlockRoundTrip(GameTestHelper helper) {
        var fixture = new Fixture(helper, true);
        NativeFixtureReadiness.run(helper, "regional_courier_east", fixture::ready, 900,
                fixture::step, fixture::close, fixture::diagnostic);
    }

    private static final class Fixture {
        private final GameTestHelper helper;
        private final FoodDistrictPlan plan;
        private final FoodDistrictPlan.Site site;
        private final BlockPos transfer, terminal, outlying;
        private final boolean eastern;
        private final UUID ticket = UUID.randomUUID(), driver = UUID.randomUUID();
        private final List<ChunkPos> searchChunks = new ArrayList<>();
        private final List<Long> walkingChunks = new ArrayList<>();
        private final Map<BlockPos, BlockState> previousBlocks = new LinkedHashMap<>();
        private final long started = System.nanoTime();
        private Villager actor;
        private Vec3 previous, initial;
        private boolean resumedAtDock, returning, closed;
        private double walked, roundTripStart;

        Fixture(GameTestHelper helper, boolean eastern) {
            this.helper = helper;
            this.eastern = eastern;
            var origin = helper.absolutePos(new BlockPos(eastern ? 120 : 40, 8, 6));
            plan = FoodDistrictPlan.plan(origin, List.of(new FoodDistrictPlan.BusinessSpec(
                    eastern ? "regional-courier-east-warehouse" : "regional-courier-warehouse", "WAREHOUSE", "Original courier warehouse")));
            site = plan.sites().getFirst();
            var legacy = new BlockPos(origin.getX() - 2, site.loadingDock().getY(), site.loadingDock().getZ());
            terminal = eastern ? origin.offset(FoodDistrictPlan.SITE_SPACING - 4 + 24, 1, -2) : legacy.west(24);
            transfer = FoodRegionalTransfer.select(plan, site.loadingDock(), terminal).orElseThrow();
            outlying = eastern ? site.loadingDock().west(18) : site.loadingDock().east(12);
            for (int x = Math.floorDiv(Math.min(terminal.getX(), outlying.getX()) - 48, 16);
                    x <= Math.floorDiv(Math.max(terminal.getX(), outlying.getX()) + 1 + 48, 16); x++)
                for (int z = Math.floorDiv(origin.getZ() - 5 - 48, 16); z <= Math.floorDiv(origin.getZ() + 16 + 48, 16); z++) {
                    var chunk = new ChunkPos(x, z); searchChunks.add(chunk);
                    helper.getLevel().getChunkSource().addRegionTicket(TICKET, chunk, 2, ticket, true);
                }
            for (int x = Math.floorDiv(Math.min(terminal.getX(), outlying.getX()) - 1, 16);
                    x <= Math.floorDiv(Math.max(terminal.getX(), outlying.getX()) + 1, 16); x++)
                for (int z = Math.floorDiv(origin.getZ() - 5, 16); z <= Math.floorDiv(origin.getZ() + 16, 16); z++)
                    walkingChunks.add(ChunkPos.asLong(x, z));
        }

        boolean ready() {
            var level = helper.getLevel();
            return searchChunks.stream().allMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) != null)
                    && NativeFixtureReadiness.ready(level, walkingChunks, site.loadingDock().getY());
        }

        void prepare() {
            var level = helper.getLevel();
            helper.assertTrue(FoodDistrictBuilder.preflight(level, plan).allowed(), "The original warehouse is placed only in its clear fixture volume");
            for (var placement : plan.placements()) remember(placement.position());
            int cursor = 0;
            while (cursor < plan.placements().size()) {
                var progress = FoodDistrictBuilder.placeStep(level, plan, cursor, 512);
                helper.assertTrue(progress.pausedReason().isEmpty() && progress.nextBlock() > cursor,
                        "The bounded original Food builder must place the declared warehouse");
                cursor = progress.nextBlock();
            }
            // Explicit local-walk fixture ground only. All space must
            // already be clear; no external or original structure is cleared.
            // The original plan's existing lane blocks remain unchanged.
            if (eastern) {
                corridor(transfer.getX(), terminal.getX() + 1);
                corridor(outlying.getX() - 1, site.loadingDock().getX());
            } else {
                corridor(terminal.getX() - 1, transfer.getX());
                corridor(site.loadingDock().getX(), outlying.getX() + 1);
            }
            helper.assertTrue(transfer.distSqr(terminal) == 24 * 24,
                    "The original external walk is exactly24 blocks in both fixture directions");
            helper.assertTrue(transfer.equals(site.floorOrigin().offset(eastern ? FoodDistrictPlan.SITE_SPACING - 4 : -2, 1, -2)),
                    "Enrollment and native movement use the same existing outer lane, never a new or relocated dock");
            helper.assertTrue(FoodDistrictBuilder.ready(level, site), "Original warehouse stations and its dock remain ready");
            var created = FoodWorldActors.ensureOnce(level, driver, "Original regional courier", site.id(), "DRIVER", outlying, true);
            helper.assertTrue(created.created() && created.actor() != null, "The fixture initially publishes exactly one original native driver");
            actor = created.actor(); initial = actor.position(); previous = initial;
            actor.getPersistentData().putString("regional_courier_control", driver.toString());
            helper.assertTrue(actor.distanceToSqr(Vec3.atBottomCenterOf(transfer)) > 24 * 24
                            && actor.distanceToSqr(Vec3.atBottomCenterOf(terminal)) > 24 * 24
                            && actor.distanceToSqr(Vec3.atBottomCenterOf(site.loadingDock())) <= 24 * 24,
                    "The declared older body is beyond both regional local endpoints but within24 of its exact original dock");
            var retry = FoodRegionalCourierRoute.next(plan, site.id(), terminal, actor.position(), FoodRegionalCourierRoute.Goal.TERMINAL);
            helper.assertTrue(retry.path() == FoodRegionalCourierRoute.Path.LOCAL && retry.target().equals(site.loadingDock())
                            && !retry.finalDestination(), "Only the original dock admits this outlying body back to its district");
            helper.assertTrue(FoodWorldActors.moveCityCourier(level, driver, site.id(), terminal) == FoodWorldActors.Status.BLOCKED,
                    "The earlier local-delivery cell is beyond the unchanged 24-block terminal walker");
            helper.assertTrue(FoodWorldActors.moveRegionalCourier(level, driver, "foreign", plan, terminal, FoodRegionalCourierRoute.Goal.TERMINAL)
                            == FoodWorldActors.Status.FOREIGN, "Another employer cannot redirect this original employee");
            var absent = UUID.randomUUID();
            helper.assertTrue(FoodWorldActors.moveRegionalCourier(level, absent, site.id(), plan, terminal, FoodRegionalCourierRoute.Goal.TERMINAL)
                            == FoodWorldActors.Status.MISSING && level.getEntity(absent) == null,
                    "A missing established body is held, never recreated from its saved cargo leg");
            actor.setNoAi(true);
            helper.assertTrue(move(FoodRegionalCourierRoute.Goal.TERMINAL) == FoodWorldActors.Status.BLOCKED && actor.position().equals(initial),
                    "An unavailable native body cannot move or claim arrival");
            actor.setNoAi(false);
            helper.assertTrue(move(FoodRegionalCourierRoute.Goal.TERMINAL) != FoodWorldActors.Status.ARRIVED && actor.position().equals(initial),
                    "Issuing a retry neither teleports the original body nor accepts the saved terminal phase as arrival");
        }

        void step() {
            if (actor == null) { prepare(); return; }
            var level = helper.getLevel();
            helper.assertTrue(level.getEntity(driver) == actor && actor.isAlive() && !actor.isRemoved()
                            && driver.toString().equals(actor.getPersistentData().getString("regional_courier_control")),
                    "Both directions keep the same original loaded UUID and native object");
            double distance = actor.position().distanceTo(previous);
            helper.assertTrue(distance < 1, "Every observed displacement must be native walking, not relocation");
            walked += distance; previous = actor.position();
            var goal = !resumedAtDock || returning ? FoodRegionalCourierRoute.Goal.DOCK : FoodRegionalCourierRoute.Goal.TERMINAL;
            if (move(goal) != FoodWorldActors.Status.ARRIVED) return;
            if (!resumedAtDock) {
                helper.assertTrue(actor.distanceToSqr(Vec3.atBottomCenterOf(site.loadingDock())) <= 1.3 * 1.3 && walked > 10,
                        "An outlying older body must physically walk back before source HOME can be observed");
                resumedAtDock = true; initial = actor.position(); roundTripStart = walked;
                helper.assertTrue(move(FoodRegionalCourierRoute.Goal.TERMINAL) != FoodWorldActors.Status.ARRIVED && actor.position().equals(initial),
                        "Resuming the saved terminal target keeps the same body at its actually reached dock");
                return;
            }
            if (!returning) {
                helper.assertTrue(actor.distanceToSqr(Vec3.atBottomCenterOf(terminal)) <= 1.4 * 1.4
                                && actor.position().distanceToSqr(initial) > 20 * 20,
                        "Only actual native arrival after district and local travel completes the terminal target");
                var blocked = terminal.above(); remember(blocked); var state = level.getBlockState(blocked);
                level.setBlock(blocked, Blocks.STONE.defaultBlockState(), 2);
                helper.assertTrue(move(goal) != FoodWorldActors.Status.ARRIVED,
                        "Even an adjacent body cannot claim arrival through a newly blocked terminal");
                level.setBlock(blocked, state, 2);
                returning = true;
                helper.assertTrue(move(FoodRegionalCourierRoute.Goal.DOCK) != FoodWorldActors.Status.ARRIVED,
                        "Saved HOME or RETURN_DOCK cannot release the source while this same body remains at the terminal");
                return;
            }
            helper.assertTrue(actor.distanceToSqr(Vec3.atBottomCenterOf(site.loadingDock())) <= 1.3 * 1.3 && walked - roundTripStart > 40,
                    "The source can observe HOME only after the original body physically walks back to its exact dock");
            helper.succeed();
        }

        private FoodWorldActors.Status move(FoodRegionalCourierRoute.Goal goal) {
            return FoodWorldActors.moveRegionalCourier(helper.getLevel(), driver, site.id(), plan, terminal, goal);
        }

        private void corridor(int fromX, int toX) {
            var level = helper.getLevel();
            for (int x = fromX; x <= toX; x++) for (int z = transfer.getZ() - 1; z <= transfer.getZ() + 1; z++) {
                var floor = new BlockPos(x, transfer.getY() - 1, z);
                if (plan.placements().stream().noneMatch(p -> p.position().equals(floor))) {
                    helper.assertTrue(level.getBlockState(floor).isAir(), "New declared corridor ground cannot replace an existing block");
                    remember(floor); level.setBlock(floor, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                }
                for (int y = 1; y <= 3; y++) helper.assertTrue(level.getBlockState(floor.above(y)).isAir(),
                        "The local retry fixture must already have clear walking space");
            }
        }

        private void remember(BlockPos at) {
            if (previousBlocks.containsKey(at)) return;
            helper.assertTrue(helper.getLevel().getBlockEntity(at) == null, "The declared native fixture cannot replace an existing inventory");
            previousBlocks.put(at.immutable(), helper.getLevel().getBlockState(at));
        }

        String diagnostic() {
            return NativeFixtureReadiness.describe(helper.getLevel(), walkingChunks, site.loadingDock().getY(), started)
                    + "/source=" + (actor == null ? "absent" : actor.position()) + "/resumed_at_dock=" + resumedAtDock
                    + "/returning=" + returning + "/walked=" + walked + "/eastern=" + eastern;
        }

        void close() {
            if (closed) return; closed = true;
            if (actor != null && !actor.isRemoved()) actor.discard();
            var entries = new ArrayList<>(previousBlocks.entrySet());
            for (var entry : entries.reversed()) helper.getLevel().setBlock(entry.getKey(), entry.getValue(), 2);
            searchChunks.forEach(chunk -> helper.getLevel().getChunkSource().removeRegionTicket(TICKET, chunk, 2, ticket, true));
        }
    }
}
