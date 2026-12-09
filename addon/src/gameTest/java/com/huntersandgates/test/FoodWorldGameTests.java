package com.huntersandgates.test;

import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native placement, safe replay and real-navigation checks for the isolated food feature. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodWorldGameTests {
    private static final TicketType<UUID> CITY_FIXTURE_TICKET=TicketType.create("hg_city_food_fixture",UUID::compareTo);

    @GameTest(template="empty",timeoutTicks=40)
    public static void automaticCitySupplyPolicyPreservesLegacyAndFiniteDeliveryAuthority(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();
        var fresh=new FoodSavedData();var original=fresh.save(new CompoundTag(),registries);
        helper.assertTrue(!fresh.automaticCitySupply()&&!fresh.citySupplyActivated()
                &&!original.contains("automatic_city_supply")&&!original.contains("city_supply_activated"),
                "Existing worlds keep their original explicit supply policy");
        fresh.automaticCitySupply(true);
        var enabled=fresh.save(new CompoundTag(),registries);
        var reopened=FoodSavedData.load(enabled,registries);
        helper.assertTrue(reopened.healthy()&&reopened.automaticCitySupply()&&reopened.citySupplyActivated(),"Automatic and delivery authority must survive native save");
        reopened.automaticCitySupply(false);
        var stopped=FoodSavedData.load(reopened.save(new CompoundTag(),registries),registries);
        helper.assertTrue(stopped.healthy()&&!stopped.automaticCitySupply()&&stopped.citySupplyActivated()
                &&stopped.economy().toJson().equals(fresh.economy().toJson()),"Stopping selection retains finite deliveries and exact original stock and money");
        for(String key:List.of("automatic_city_supply","city_supply_activated"))for(int value:List.of(-1,2)){
            var invalid=enabled.copy();invalid.putByte(key,(byte)value);
            var held=FoodSavedData.load(invalid,registries);
            helper.assertTrue(!held.healthy()&&!held.automaticCitySupply()&&!held.citySupplyActivated()
                    &&held.save(new CompoundTag(),registries).equals(invalid),"Invalid policy quarantines and preserves original NBT");
        }
        var incomplete=enabled.copy();incomplete.remove("city_supply_activated");
        helper.assertTrue(!FoodSavedData.load(incomplete,registries).healthy(),"Selection cannot reopen without saved delivery authority");
        helper.succeed();
    }

    @GameTest(template="food_site",timeoutTicks=40)
    public static void foodPerimeterLogisticsLayoutKeepsCompleteDistrictAndOriginalSavedGeometry(GameTestHelper helper){
        var origin=new BlockPos(1000,100,1000);String id="perimeter_native";
        var old=new FoodSavedData.District(id,"minecraft:overworld",origin);
        var current=new FoodSavedData.District(id,"minecraft:overworld",origin,FoodSavedData.PERIMETER_LOGISTICS_LAYOUT);
        helper.assertTrue(old.plan().sites().size()==19&&current.plan().sites().size()==19,"Both layouts must retain every original food premise");
        helper.assertTrue(old.plan().sites().stream().map(FoodDistrictPlan.Site::id).collect(java.util.stream.Collectors.toSet())
                .equals(current.plan().sites().stream().map(FoodDistrictPlan.Site::id).collect(java.util.stream.Collectors.toSet())),"Layout cannot create new business identities");
        helper.assertTrue(!old.fingerprint.equals(current.fingerprint),"Changed physical geometry requires a distinct exact fingerprint");
        for(String kind:List.of("WAREHOUSE","AGRICULTURAL_CENTER")){
            var source=current.plan().sites().stream().filter(s->s.kind().equals(kind)).findFirst().orElseThrow();
            var door=source.loadingDock().north(6);
            int edge=current.plan().placements().stream().mapToInt(p->p.position().getZ()).min().orElseThrow();
            helper.assertTrue(source.floorOrigin().getZ()==origin.getZ()&&door.getZ()<edge
                    &&source.loadingDock().distSqr(door)>9&&source.loadingDock().distSqr(door)<=FoodWorldActors.MAX_CITY_WALK*FoodWorldActors.MAX_CITY_WALK,
                    "A whole district must expose each actual source dock to an external receiver within the unchanged local bound");
        }
        for(var district:List.of(old,current)){
            var tag=new FoodSavedData().save(new CompoundTag(),helper.getLevel().registryAccess());
            var row=new CompoundTag();row.putString("id",district.id);row.putString("dimension",district.dimension);
            row.putLong("origin",district.origin.asLong());row.putString("fingerprint",district.fingerprint);row.putInt("cursor",0);row.putBoolean("commissioned",false);
            if(district.layout!=FoodSavedData.ORIGINAL_LAYOUT)row.putInt("layout",district.layout);
            tag.getList("districts",net.minecraft.nbt.Tag.TAG_COMPOUND).add(row);
            var loaded=FoodSavedData.load(tag,helper.getLevel().registryAccess());
            helper.assertTrue(loaded.healthy()&&loaded.districts().size()==1
                    &&loaded.districts().getFirst().layout==district.layout&&loaded.districts().getFirst().fingerprint.equals(district.fingerprint),
                    "Each saved layout must reopen its exact original definition without relocation or commissioning");
            if(district.layout==FoodSavedData.ORIGINAL_LAYOUT)helper.assertTrue(!loaded.save(new CompoundTag(),helper.getLevel().registryAccess())
                    .getList("districts",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).contains("layout"),"Historical district encoding must remain unchanged");
            row.putInt("layout",3);var held=FoodSavedData.load(tag,helper.getLevel().registryAccess());
            helper.assertTrue(!held.healthy()&&held.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(tag),"Unknown layout must preserve the original owner without rebuilding it");
        }
        helper.succeed();
    }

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
        var floor=helper.absolutePos(new BlockPos(1,4,1));
        citySearchFixture(helper,floor,()->cityFoodLocalArrivalReady(helper,floor));
    }

    private static void cityFoodLocalArrivalReady(GameTestHelper helper,BlockPos floor){
        var level=helper.getLevel();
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

    @GameTest(template = "food_site", timeoutTicks = 160)
    public static void cityFoodDriverClosesTheGapBetweenWorkAndPickupRadii(GameTestHelper helper){
        var floor=helper.absolutePos(new BlockPos(1,4,1));
        citySearchFixture(helper,floor,()->cityFoodDockRadiusReady(helper,floor));
    }

    private static void cityFoodDockRadiusReady(GameTestHelper helper,BlockPos floor){
        var level=helper.getLevel();
        for(int x=0;x<13;x++)for(int z=0;z<5;z++)level.setBlock(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        var dock=floor.offset(4,1,2);var destination=floor.offset(11,1,2);UUID id=UUID.randomUUID();
        // An isolated native envelope supplies the real commissioned-site
        // lookup used by NativeGate. It is never installed in the world's
        // live FoodRuntime owner and declares no actual shipment or receipt.
        String districtId="city_dock_radius",dimension=level.dimension().location().toString();
        var zeroDock=FoodSavedData.createPlan(districtId,BlockPos.ZERO).sites().stream()
                .filter(site->site.kind().equals("WAREHOUSE")).findFirst().orElseThrow().loadingDock();
        var district=new FoodSavedData.District(districtId,dimension,dock.subtract(zeroDock));
        var site=district.plan().sites().stream().filter(candidate->candidate.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
        var pos=new FoodEconomy.Position(dimension,site.counter().getX(),site.counter().getY(),site.counter().getZ());
        var original=new FoodSavedData();original.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));
        original.economy().addBusiness(site.id(),FoodEconomy.BusinessKind.WAREHOUSE,"Dock fixture",pos,100,128,0);
        original.economy().addCitizen(id,"Dock approach courier",FoodEconomy.CitizenKind.CIVILIAN,pos,30);
        original.economy().assignWorker(id,site.id(),FoodEconomy.WorkerRole.DRIVER,0,0);
        original.economy().tick(0,128,FoodEconomy.UNLOADED);
        var envelope=original.save(new CompoundTag(),level.registryAccess());var row=new CompoundTag();
        row.putString("id",district.id);row.putString("dimension",district.dimension);row.putLong("origin",district.origin.asLong());
        row.putString("fingerprint",district.fingerprint);row.putInt("cursor",district.plan().placements().size());row.putBoolean("commissioned",true);
        envelope.getList("districts",net.minecraft.nbt.Tag.TAG_COMPOUND).add(row);
        var saved=FoodSavedData.load(envelope,level.registryAccess());
        helper.assertTrue(saved.healthy()&&saved.districts().size()==1,"The isolated native site fixture must decode normally");
        var worker=saved.economy().business(site.id()).workers().getFirst();
        helper.assertTrue(worker.onDuty(),"The original worker must actually be paid and on duty");
        var gate=new FoodRuntime.NativeGate(level.getServer(),saved);
        var spawned=FoodWorldActors.ensureOnce(level,id,"Dock approach courier",site.id(),"DRIVER",dock.offset(-2,0,0),true);
        helper.assertTrue(spawned.created()&&spawned.actor()!=null,"The fixture owns one original driver");
        // Setup places the body in the real gap: ordinary work considers it
        // arrived, but the stricter city pickup must still reject it.
        var dockCenter=net.minecraft.world.phys.Vec3.atBottomCenterOf(dock);
        spawned.actor().setPos(dockCenter.x-1.5,dockCenter.y,dockCenter.z);
        var before=spawned.actor().position();
        helper.assertTrue(FoodWorldActors.move(level,id,dock,1.7)==FoodWorldActors.Status.ARRIVED
                        &&!FoodWorldActors.cityCourierAtDock(level,id,site.id(),dock,destination),
                "An ordinary work stop 1.5 blocks away cannot authorize city pickup");
        // The pilot is a JVM-start option. Run this same production-call
        // regression both with its default false value and in an explicitly
        // opted-in disposable server; never toggle the live server's property.
        if(!Boolean.getBoolean("huntersgates.cityFoodLocalPilot")
                ||!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){
            helper.assertTrue(gate.canWork(worker)&&spawned.actor().position().equals(before)
                            &&!FoodWorldActors.cityCourierAtDock(level,id,site.id(),dock,destination),
                    "A disabled or unavailable pilot preserves ordinary work's original stopping distance");
            helper.succeed();return;
        }
        helper.assertTrue(!gate.canWork(worker)&&spawned.actor().position().equals(before),
                "The actual work gate must continue the strict approach without relocating the body");
        helper.succeedWhen(()->{
            helper.assertTrue(gate.canWork(worker),"The production work gate must observe physical docking before reporting arrival");
            helper.assertTrue(FoodWorldActors.cityCourierAtDock(level,id,site.id(),dock,destination)
                            &&level.getEntity(id)==spawned.actor()&&spawned.actor().position().distanceToSqr(before)>.001,
                    "Only actual movement of the original driver can make the next pickup eligible");
        });
    }

    /** A local movement round trip, not scheduler, invoice or process-restart qualification. */
    @GameTest(template = "food_site", timeoutTicks = 600)
    public static void cityFoodCourierReturnsToDockBeforeAnotherLocalTrip(GameTestHelper helper){
        var floor=helper.absolutePos(new BlockPos(1,4,1));
        citySearchFixture(helper,floor,()->cityFoodRoundTripReady(helper,floor));
    }

    private static void cityFoodRoundTripReady(GameTestHelper helper,BlockPos floor){
        var level=helper.getLevel();
        for(int x=0;x<13;x++)for(int z=0;z<5;z++)level.setBlock(floor.offset(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        var dock=floor.offset(1,1,2);var destination=floor.offset(10,1,2);UUID id=UUID.randomUUID();
        var spawned=FoodWorldActors.ensureOnce(level,id,"Returning city courier","warehouse","DRIVER",dock,true);
        helper.assertTrue(spawned.created()&&spawned.actor()!=null,"The fixture owns one original driver");
        var previous=new net.minecraft.world.phys.Vec3[]{spawned.actor().position()};
        helper.assertTrue(FoodWorldActors.cityCourierAtDock(level,id,"warehouse",dock,destination),
                "The original driver starts physically docked: "+cityDockDiagnostic(level,spawned.actor(),dock,destination));
        helper.startSequence().thenWaitUntil(()->{
            helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",destination)==FoodWorldActors.Status.ARRIVED,
                    "The first outward leg must physically arrive");
            helper.assertTrue(level.getEntity(id)==spawned.actor()&&spawned.actor().position().distanceToSqr(previous[0])>25
                            &&!FoodWorldActors.cityCourierAtDock(level,id,"warehouse",dock,destination),
                    "Arrival at the city leaves the same driver unavailable for another source pickup");
        }).thenExecute(()->{
            previous[0]=spawned.actor().position();
            helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",dock)!=FoodWorldActors.Status.ARRIVED
                            &&spawned.actor().position().equals(previous[0])
                            &&!FoodWorldActors.cityCourierAtDock(level,id,"warehouse",dock,destination),
                    "Issuing the return path cannot itself authorize the next pickup");
        }).thenWaitUntil(()->{
            helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",dock)==FoodWorldActors.Status.ARRIVED,
                    "The original driver must actually walk back to the source");
            helper.assertTrue(level.getEntity(id)==spawned.actor()&&spawned.actor().position().distanceToSqr(previous[0])>25
                            &&FoodWorldActors.cityCourierAtDock(level,id,"warehouse",dock,destination),
                    "A second local trip becomes eligible only after physical return to the dock");
        }).thenExecute(()->previous[0]=spawned.actor().position()).thenWaitUntil(()->{
            helper.assertTrue(FoodWorldActors.moveCityCourier(level,id,"warehouse",destination)==FoodWorldActors.Status.ARRIVED,
                    "The same native body can complete a second outward leg");
            helper.assertTrue(level.getEntity(id)==spawned.actor()&&spawned.actor().position().distanceToSqr(previous[0])>25
                            &&!FoodWorldActors.cityCourierAtDock(level,id,"warehouse",dock,destination),
                    "The second arrival follows native displacement and preserves original identity");
        }).thenSucceed();
    }

    /** Test-only preparation for the native 40-block path-search precondition.
     * The fixture owns and releases each ticket; production movement remains
     * read-only with respect to chunk loading. The existing test timeout still
     * bounds preparation and the unmodified movement assertions together. */
    private static void citySearchFixture(GameTestHelper helper,BlockPos floor,Runnable scenario){
        var level=helper.getLevel();UUID owner=UUID.randomUUID();var requested=new ArrayList<ChunkPos>();
        helper.testInfo.addListener(new GameTestListener(){
            private boolean closed;
            private void close(){
                if(closed)return;closed=true;
                requested.forEach(chunk->level.getChunkSource().removeRegionTicket(CITY_FIXTURE_TICKET,chunk,2,owner,true));
            }
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
            @Override public void testAddedForRerun(GameTestInfo previous,GameTestInfo next,GameTestRunner runner){close();}
        });
        // Both endpoints and every possible actor position on this 13x5
        // fixture floor need their surrounding search area, including edges
        // that an adjacent GameTest may not have loaded at this world origin.
        for(int x=Math.floorDiv(floor.getX()-48,16);x<=Math.floorDiv(floor.getX()+12+48,16);x++)
            for(int z=Math.floorDiv(floor.getZ()-48,16);z<=Math.floorDiv(floor.getZ()+4+48,16);z++){
                var chunk=new ChunkPos(x,z);requested.add(chunk);
                level.getChunkSource().addRegionTicket(CITY_FIXTURE_TICKET,chunk,2,owner,true);
            }
        var floorChunks=new ArrayList<Long>();
        for(int x=Math.floorDiv(floor.getX(),16);x<=Math.floorDiv(floor.getX()+12,16);x++)
            for(int z=Math.floorDiv(floor.getZ(),16);z<=Math.floorDiv(floor.getZ()+4,16);z++)floorChunks.add(ChunkPos.asLong(x,z));
        long started=System.nanoTime();
        long initiallyMissing=requested.stream().filter(chunk->level.getChunkSource().getChunkNow(chunk.x,chunk.z)==null).count();
        com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_FIXTURE_PREPARE floor={} search_chunks={} initially_missing={}",floor,requested.size(),initiallyMissing);
        helper.startSequence().thenWaitUntil(()->{
            long missing=requested.stream().filter(chunk->level.getChunkSource().getChunkNow(chunk.x,chunk.z)==null).count();
            helper.assertTrue(missing==0,"City courier fixture awaits real loaded search chunks: missing="+missing+"/"+requested.size());
            helper.assertTrue(NativeFixtureReadiness.ready(level,floorChunks,floor.getY()+1),
                    "City courier fixture awaits native entity ticking: "+NativeFixtureReadiness.describe(level,floorChunks,floor.getY()+1,started));
        }).thenExecute(()->{
            com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_FIXTURE_READY floor={} setup_ticks={} search_chunks={} initially_missing={}",floor,helper.getTick(),requested.size(),initiallyMissing);
            scenario.run();
        });
    }

    private static String cityDockDiagnostic(net.minecraft.server.level.ServerLevel level,net.minecraft.world.entity.npc.Villager actor,
                                            BlockPos dock,BlockPos destination){
        int missing=0;
        for(int x=Math.floorDiv(Math.min(actor.getBlockX()-40,destination.getX()-8),16);
            x<=Math.floorDiv(Math.max(actor.getBlockX()+40,destination.getX()+8),16);x++)
            for(int z=Math.floorDiv(Math.min(actor.getBlockZ()-40,destination.getZ()-8),16);
                z<=Math.floorDiv(Math.max(actor.getBlockZ()+40,destination.getZ()+8),16);z++)
                if(level.getChunkSource().getChunkNow(x,z)==null)missing++;
        return "alive="+actor.isAlive()+", passenger="+actor.isPassenger()+", noAi="+actor.isNoAi()
                +", panic="+actor.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC)
                +", supplier="+FoodWorldActors.businessId(actor)+", role="+FoodWorldActors.role(actor)
                +", dock_distance_squared="+actor.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(dock))
                +", destination_distance_squared="+actor.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(destination))
                +", missing_search_chunks="+missing+", dock_walkable="+FoodDistrictBuilder.walkable(level,dock)
                +", destination_walkable="+FoodDistrictBuilder.walkable(level,destination);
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

    /** Authored captured-pose component, without any shipment, account or
     * claimed generated-world acceptance. Only native navigation may move. */
    @GameTest(template="food_site",timeoutTicks=1000)
    public static void foodBlockedCachedWaypointReplansFromTheActualWarehouseInterior(GameTestHelper helper){
        var level=helper.getLevel();var plan=single(helper,"WAREHOUSE");place(helper,plan);
        var site=plan.sites().getFirst();var base=site.floorOrigin();
        // The retained generated scene has continuous original ground outside
        // this building. Author only that fixture ground, preserving all of
        // the original warehouse walls, furnishings, doorway and service lane.
        for(int x=-4;x<=23;x++)for(int z=-4;z<=23;z++){
            var pos=base.offset(x,0,z);if(level.getBlockState(pos).isAir())level.setBlock(pos,Blocks.SMOOTH_STONE.defaultBlockState(),2);
        }
        var start=base.offset(15,1,15);var dock=site.loadingDock();UUID id=UUID.randomUUID();
        var spawned=FoodWorldActors.ensureOnce(level,id,"Retained-route courier",site.id(),"DRIVER",start,true);
        helper.assertTrue(spawned.created()&&spawned.actor()!=null,"One declared original native body starts inside the captured warehouse corner");
        var actor=spawned.actor();var initial=actor.position();var tags=actor.getPersistentData();
        var blocked=base.offset(18,1,21);
        helper.assertTrue(FoodDistrictBuilder.walkable(level,blocked),"The old waypoint is on real clear ground beyond the unchanged warehouse wall");
        tags.putString("huntersgates_food_route_target",plan.fingerprint()+":"+dock.asLong());
        tags.putLongArray("huntersgates_food_route",new long[]{blocked.asLong()});tags.putInt("huntersgates_food_route_index",0);
        final net.minecraft.world.phys.Vec3[] previous={initial};final double[] walked={0};final boolean[] replanned={false};
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){actor.discard();}
            public void testFailed(GameTestInfo t,GameTestRunner r){actor.discard();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner r){actor.discard();}
        });
        helper.succeedWhen(()->{
            var status=FoodWorldActors.moveAlongDistrict(level,id,plan,dock,1.7);
            double step=actor.position().distanceTo(previous[0]);
            helper.assertTrue(step<=1.5&&level.getEntity(id)==actor&&actor.isAlive(),"All recovery movement retains one actual UUID/body and ordinary continuous native steps");
            previous[0]=actor.position();walked[0]+=step;
            var points=tags.getLongArray("huntersgates_food_route");
            if(points.length!=1||points[0]!=blocked.asLong())replanned[0]=true;
            helper.assertTrue(status==FoodWorldActors.Status.ARRIVED,"The original courier must recover its native dock approach; "+routeDiagnostics(actor));
            helper.assertTrue(replanned[0]&&walked[0]>8&&actor.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(dock))<=1.7*1.7,
                    "Only an actual replanned native walk and final dock position authorize arrival");
        });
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

    @GameTest(template="food_street",timeoutTicks=600)
    public static void foodWorkerAtOwnEntranceUsesNativeDoorWithoutDistrictCircuit(GameTestHelper helper){
        var level=helper.getLevel();
        var plan=FoodDistrictPlan.plan(helper.absolutePos(new BlockPos(5,8,6)),List.of(
                new FoodDistrictPlan.BusinessSpec("own-door-warehouse","WAREHOUSE","Door route warehouse"),
                new FoodDistrictPlan.BusinessSpec("own-door-agriculture","AGRICULTURAL_CENTER","Door route agriculture"),
                new FoodDistrictPlan.BusinessSpec("own-door-factory","FOOD_FACTORY","Door route factory")));
        helper.assertTrue(FoodDistrictBuilder.preflight(level,plan).allowed(),"The declared original three-site compound is clear");place(helper,plan);
        var site=plan.sites().getLast();var destination=site.workStation("CHEF");UUID id=UUID.randomUUID();
        helper.assertTrue(!site.contains(site.entrance()),"The original native doorway is just outside its own site bounds");
        var result=FoodWorldActors.ensureOnce(level,id,"Own-door chef",site.id(),"CHEF",site.entrance(),true);
        helper.assertTrue(result.created()&&result.actor()!=null,"One declared native chef starts at the original factory entrance");
        var actor=result.actor();var initial=actor.position();final net.minecraft.world.phys.Vec3[] previous={initial};final double[] walked={0};
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){actor.discard();}
            public void testFailed(GameTestInfo t,GameTestRunner r){actor.discard();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner r){actor.discard();}
        });
        helper.succeedWhen(()->{
            double step=actor.position().distanceTo(previous[0]);walked[0]+=step;previous[0]=actor.position();
            helper.assertTrue(level.getEntity(id)==actor&&actor.isAlive()&&!actor.isNoAi()&&step<=1.5,
                    "Only continuous native movement of the same ordinary chef may reach work");
            helper.assertTrue(walked[0]<=40,"An actor outside its own doorway must not take a complete district circuit before entering: "+routeDiagnostics(actor));
            var status=FoodWorldActors.moveAlongDistrict(level,id,plan,destination,1.4);
            helper.assertTrue(status==FoodWorldActors.Status.ARRIVED,"The original native doorway and interior must reach the actual work station: "+routeDiagnostics(actor));
            helper.assertTrue(actor.position().distanceToSqr(initial)>3&&walked[0]>3,"Arrival requires actual native walking through the unchanged original doorway");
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
