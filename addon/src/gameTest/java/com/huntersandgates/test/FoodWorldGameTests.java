package com.huntersandgates.test;

import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.economy.FoodCatalog;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native placement, safe replay and real-navigation checks for the isolated food feature. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodWorldGameTests {
    @GameTest(template = "food_site", timeoutTicks = 40)
    public static void foodPremisesContainNativeStationsAndSafeEmptyStorage(GameTestHelper helper) {
        var level = helper.getLevel(); var plan = single(helper, "KOREAN_RESTAURANT");
        helper.assertTrue(FoodDistrictBuilder.preflight(level, plan).allowed(), "Clear restaurant site must be admitted before writes");
        int cursor = 0;
        while (cursor < plan.placements().size()) {
            var progress = FoodDistrictBuilder.placeStep(level, plan, cursor, 512);
            helper.assertTrue(progress.pausedReason().isEmpty() && progress.nextBlock() > cursor, "Approved bounded placement must progress");
            helper.assertTrue(progress.changedBlocks() <= 512, "The native writer must respect its block budget"); cursor = progress.nextBlock();
        }
        var site = plan.sites().getFirst();
        helper.assertTrue(FoodDistrictBuilder.ready(level, site), "Restaurant must expose a walkable entrance, counter, loading dock and native storage");
        var container = (Container) level.getBlockEntity(site.floorOrigin().offset(3, 1, 15));
        helper.assertTrue(container.isEmpty(), "Building construction must never manufacture food inventory");
        helper.assertTrue(site.tables().size() == 6 && site.seats().size() == 12, "Restaurant must have six physical tables and twelve seats");
        for (var seat : site.seats()) helper.assertTrue(level.getBlockState(seat).is(Blocks.SPRUCE_STAIRS), "Dining seats must be physical blocks");
        var sign = (SignBlockEntity) level.getBlockEntity(plan.signs().getFirst().position());
        helper.assertTrue(sign != null && sign.isWaxed() && sign.getFrontText().getMessage(2, false).getString().equals("Food menu"), "Menu sign must contain actual native text");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 40)
    public static void foodConstructionRefusesOccupiedSiteWithoutAnyPartialPlacement(GameTestHelper helper) {
        var level = helper.getLevel(); var plan = single(helper, "SUPERMARKET");
        BlockPos blocked = plan.sites().getFirst().floorOrigin().offset(8, 2, 8);
        level.setBlockAndUpdate(blocked, Blocks.DIAMOND_BLOCK.defaultBlockState());
        var approval = FoodDistrictBuilder.preflight(level, plan);
        helper.assertTrue(!approval.allowed() && blocked.equals(approval.obstruction()), "Interior solids must reject the whole plan before mutation");
        helper.assertTrue(level.getBlockState(plan.sites().getFirst().floorOrigin()).isAir(), "Read-only preflight must leave the foundation untouched");
        helper.assertTrue(level.getBlockState(blocked).is(Blocks.DIAMOND_BLOCK), "The existing owner block must remain intact");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 40)
    public static void foodPlacementReplayPreservesRealContainerContents(GameTestHelper helper) {
        var level = helper.getLevel(); var plan = single(helper, "WAREHOUSE");
        helper.assertTrue(FoodDistrictBuilder.preflight(level, plan).allowed(), "Clear warehouse site must be admitted");
        place(helper, plan);
        BlockPos barrel = plan.sites().getFirst().floorOrigin().offset(3, 1, 15);
        var inventory = (Container) level.getBlockEntity(barrel);
        inventory.setItem(0, new ItemStack(Items.BREAD, 7));
        // A world-save can finish just before its queue cursor save. Replay must preserve rather than refill storage.
        place(helper, plan);
        helper.assertTrue(inventory.getItem(0).is(Items.BREAD) && inventory.getItem(0).getCount() == 7,
                "Replaying matching construction must keep all seven physical loaves and never reset a block entity");
        helper.assertTrue(!FoodDistrictBuilder.preflight(level, plan).allowed(), "An existing district cannot qualify as a fresh empty site");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 60)
    public static void foodActorsKeepIdentityAndNeverTeleportForDelivery(GameTestHelper helper) {
        var level = helper.getLevel(); BlockPos floor = helper.absolutePos(new BlockPos(1, 4, 1));
        for (int x = 0; x < 13; x++) for (int z = 0; z < 3; z++) level.setBlock(floor.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
        BlockPos start = floor.offset(1, 1, 1), destination = floor.offset(10, 1, 1); UUID id = UUID.randomUUID();
        var spawned = FoodWorldActors.ensureOnce(level, id, "Test courier", "food-native-test", "COURIER", start, true);
        helper.assertTrue(spawned.created() && spawned.actor() != null, "A first materialization must create one real native actor");
        var before = spawned.actor().position();
        var moving = FoodWorldActors.move(level, id, destination, 1.2);
        helper.assertTrue(moving != FoodWorldActors.Status.ARRIVED && spawned.actor().position().equals(before),
                "A distant courier must not be delivered or teleported by issuing a route");
        var again = FoodWorldActors.ensureOnce(level, id, "Test courier", "food-native-test", "COURIER", start, true);
        helper.assertTrue(!again.created() && again.actor() == spawned.actor(), "Repeated ensure must retain exactly the existing UUID and entity");
        var missingId = UUID.randomUUID();
        helper.assertTrue(!FoodWorldActors.ensureOnce(level, missingId, "Absent", "food-native-test", "COURIER", start, false).created()
                        && level.getEntity(missingId) == null, "A missing established identity must never respawn as a replacement");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 260)
    public static void foodCourierCompletesOnlyAfterNativeNavigationArrives(GameTestHelper helper) {
        var level = helper.getLevel(); BlockPos floor = helper.absolutePos(new BlockPos(1, 4, 1));
        for (int x = 0; x < 10; x++) for (int z = 0; z < 5; z++) level.setBlock(floor.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
        BlockPos start = floor.offset(1, 1, 2), destination = floor.offset(7, 1, 2); UUID id = UUID.randomUUID();
        var spawned = FoodWorldActors.ensureOnce(level, id, "Arrival courier", "food-native-arrival", "COURIER", start, true);
        helper.assertTrue(spawned.created(), "Native courier fixture must spawn");
        var initial = spawned.actor().position();
        helper.succeedWhen(() -> {
            helper.assertTrue(FoodWorldActors.move(level, id, destination, 1.4) == FoodWorldActors.Status.ARRIVED, "Courier must physically reach the dock");
            helper.assertTrue(spawned.actor().position().distanceToSqr(initial) > 12, "Arrival must follow observable native displacement");
            helper.assertTrue(spawned.actor().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(destination)) <= 1.4 * 1.4,
                    "Arrival evidence must refer to actual current entity coordinates");
        });
    }

    /** Native movement component, not a naturally generated city or shipment receipt. */
    @GameTest(template = "food_site", timeoutTicks = 300)
    public static void cityFoodCourierUsesOriginalDriverAndActualLocalArrival(GameTestHelper helper){
        var level=helper.getLevel();BlockPos floor=helper.absolutePos(new BlockPos(1,4,1));
        for(int x=0;x<13;x++)for(int z=0;z<5;z++)level.setBlock(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        var start=floor.offset(1,1,2);var destination=floor.offset(10,1,2);
        UUID id=UUID.randomUUID();
        var spawned=FoodWorldActors.ensureOnce(level,id,"City courier","warehouse", "DRIVER",start,true);
        helper.assertTrue(spawned.created()&&spawned.actor()!=null,"One original native driver owns the movement");
        var before=spawned.actor().position();
        helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"wrong-owner",destination)==FoodWorldActors.Status.FOREIGN,
                "A different business cannot use this original driver");
        helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",start.offset(40,0,0))==FoodWorldActors.Status.BLOCKED,
                "Unqualified distant delivery cannot use the local walking adapter");
        helper.assertTrue(FoodWorldActors.moveCityCourier(level,UUID.randomUUID(),"warehouse",destination)!=FoodWorldActors.Status.ARRIVED,
                "An absent body cannot deliver");
        level.setBlock(destination,Blocks.STONE.defaultBlockState(),3);
        helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",destination)!=FoodWorldActors.Status.ARRIVED
                &&spawned.actor().position().equals(before),"A blocked endpoint cannot be reached by teleport or timer");
        level.setBlock(destination,Blocks.AIR.defaultBlockState(),3);
        helper.succeedWhen(()->{
            helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",destination)==FoodWorldActors.Status.ARRIVED,
                    "The original driver must reach the actual endpoint through native navigation");
            helper.assertTrue(level.getEntity(id)==spawned.actor()&&spawned.actor().position().distanceToSqr(before)>25
                    &&spawned.actor().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(destination))<=1.4*1.4,
                    "Actual displacement and exact original UUID are necessary for arrival");
        });
    }

    @GameTest(template = "food_site", timeoutTicks = 40)
    public static void foodCropCommitRequiresMaturityAndCannotHarvestTheSamePlantsTwice(GameTestHelper helper) {
        var level = helper.getLevel(); var plan = single(helper, "FARM"); place(helper, plan);
        var site = plan.sites().getFirst();
        helper.assertTrue(FoodProductionSites.ready(level, site), "Uncommissioned optional plots must not block established crops");
        var recipe = FoodCatalog.recipes().stream().filter(r -> r.id().equals("huntersgates:food_wheat")).findFirst().orElseThrow();
        helper.assertTrue(!FoodProductionSites.commitProduction(level, site, recipe), "Young plants cannot satisfy a ready production job");
        var wheat = site.cropPlots().stream().filter(p -> level.getBlockState(p).is(Blocks.WHEAT)).limit(4).toList();
        for (BlockPos p : wheat) level.setBlock(p, Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7), 2);
        helper.assertTrue(FoodProductionSites.commitProduction(level, site, recipe), "Four actual mature wheat plants must satisfy the four-unit harvest");
        helper.assertTrue(wheat.stream().allMatch(p -> level.getBlockState(p).getValue(net.minecraft.world.level.block.CropBlock.AGE) == 0), "Consumed plots must visibly return to seedlings");
        helper.assertTrue(!FoodProductionSites.commitProduction(level, site, recipe), "The same plants cannot be harvested a second time before growth");
        helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, site.bounds()).isEmpty(), "Ledger harvest must not also create duplicate dropped food stacks");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 40)
    public static void foodLivestockHarvestConsumesOnePersistentAnimalAndDoesNotRespawnIt(GameTestHelper helper) {
        var level = helper.getLevel(); var plan = single(helper, "LIVESTOCK"); place(helper, plan);
        var site = plan.sites().getFirst();
        helper.assertTrue(FoodProductionSites.synchronizePopulation(level, site, 9, true) == 9, "The one-time funded foundation must materialize nine real animals across cows, chickens and pigs");
        var ids = FoodProductionSites.animals(level, site).stream().map(net.minecraft.world.entity.Entity::getUUID).toList();
        var harvest = FoodCatalog.recipes().stream().filter(r -> r.id().equals("huntersgates:herd_harvest")).findFirst().orElseThrow();
        helper.assertTrue(FoodProductionSites.commitProduction(level, site, harvest) && FoodProductionSites.population(level, site) == 8, "A meat job must physically consume one of its finite reserved animals");
        helper.assertTrue(!FoodProductionSites.commitProduction(level, site, harvest), "The native minimum breeding population must stop a second unfunded harvest");
        helper.assertTrue(FoodProductionSites.synchronizePopulation(level, site, 9, false) == 8, "Missing established animals cannot be recreated from a stale projection count");
        helper.assertTrue(FoodProductionSites.animals(level, site).stream().allMatch(a -> ids.contains(a.getUUID())), "Remaining animals must retain their original persisted identities");
        helper.succeed();
    }

    @GameTest(template = "food_street", timeoutTicks = 1400)
    public static void foodLongDeliveryWalksServiceLanesAndWaitsAtPhysicalRoadBlock(GameTestHelper helper) {
        var level = helper.getLevel();
        var plan = FoodDistrictPlan.plan(helper.absolutePos(new BlockPos(5, 8, 6)), List.of(
                new FoodDistrictPlan.BusinessSpec("route-warehouse", "WAREHOUSE", "Route warehouse"),
                new FoodDistrictPlan.BusinessSpec("route-cafe", "CAFE", "Route cafe"),
                new FoodDistrictPlan.BusinessSpec("route-shop", "SUPERMARKET", "Route supermarket")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level, plan).allowed(), "Three-site route fixture must preflight as empty");
        place(helper, plan);
        var source = plan.sites().getFirst(); var target = plan.sites().getLast();
        UUID id = UUID.randomUUID(); var spawned = FoodWorldActors.ensureOnce(level, id, "Long-route courier", source.id(), "DRIVER", source.loadingDock(), true);
        helper.assertTrue(spawned.created(), "Long-route courier must be a native entity");
        var before = spawned.actor().position(); var barriers = new java.util.ArrayList<BlockPos>();
        for (int z = -5; z < 0; z++) for (int y = 1; y <= 3; y++) {
            BlockPos p = plan.origin().offset(34, y, z); level.setBlock(p, Blocks.GLASS.defaultBlockState(), 2); barriers.add(p);
        }
        final boolean[] barrierRemoved = {false};
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(spawned.actor().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(target.loadingDock())) > 4,
                    "A physical service-road obstruction must prevent final delivery arrival: "+routeDiagnostics(spawned.actor()));
            helper.assertTrue(spawned.actor().getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty()
                            &&spawned.actor().getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE).isEmpty(),
                    "Nearby warehouse barrels and restaurant smokers must not recruit an assigned courier into a second native job: "+routeDiagnostics(spawned.actor()));
            barriers.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3)); barrierRemoved[0] = true;
        });
        helper.succeedWhen(() -> {
            var status = FoodWorldActors.moveAlongDistrict(level, id, plan, target.loadingDock(), 1.4);
            helper.assertTrue(barrierRemoved[0] && status == FoodWorldActors.Status.ARRIVED,
                    "Courier must walk the complete cleared service route; status="+status+", barrierRemoved="+barrierRemoved[0]+", "+routeDiagnostics(spawned.actor()));
            helper.assertTrue(spawned.actor().position().distanceToSqr(before) > 32 * 32, "The real entity must travel more than thirty-two blocks");
        });
    }

    private static String routeDiagnostics(net.minecraft.world.entity.npc.Villager actor) {
        var data=actor.getPersistentData();var brain=actor.getBrain();var path=actor.getNavigation().getPath();
        return "position="+actor.blockPosition().toShortString()+", alive="+actor.isAlive()+", health="+actor.getHealth()
                +", waypoint="+data.getInt("huntersgates_food_route_index")+"/"+data.getLongArray("huntersgates_food_route").length
                +", activity="+brain.getActiveNonCoreActivity().map(Object::toString).orElse("none")
                +", nativeTarget="+brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
                        .map(w->w.getTarget().currentBlockPosition().toShortString()).orElse("none")
                +", path="+(path==null?"none":path.getNextNodeIndex()+"/"+path.getNodeCount()+", canReach="+path.canReach())
                +", navigationDone="+actor.getNavigation().isDone()+", stuck="+actor.getNavigation().isStuck();
    }

    private static FoodDistrictPlan single(GameTestHelper helper, String kind) {
        return FoodDistrictPlan.plan(helper.absolutePos(new BlockPos(5, 8, 6)),
                List.of(new FoodDistrictPlan.BusinessSpec("native-" + kind, kind, "Native food test")));
    }
    private static void place(GameTestHelper helper, FoodDistrictPlan plan) {
        int cursor = 0;
        while (cursor < plan.placements().size()) {
            var result = FoodDistrictBuilder.placeStep(helper.getLevel(), plan, cursor, 512);
            helper.assertTrue(result.pausedReason().isEmpty() && result.nextBlock() > cursor, "Native placement must finish without a hidden skip"); cursor = result.nextBlock();
        }
    }
}
