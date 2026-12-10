package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import com.huntersandgates.citylife.MunicipalSupplyIntake;
import com.huntersandgates.citylife.MunicipalWaterMaintenance;
import com.huntersandgates.citylife.MunicipalWaterService;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Deliberate native endpoint fixtures verify custody, refill and restart
 * serialization. Positioning a worker here does not certify its commute. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalWaterMaintenanceGameTests {
    private static final String BATCH = "huntersgates_municipalwatermaintenance";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 240)
    public static void fundedWaterBucketCourierRefillsCisternAndReopensRetail(GameTestHelper helper) throws Exception {
        try (var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, true,
                    InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY, true,
                    FacilityKind.GOVERNMENT, FacilityKind.SUPERMARKET, FacilityKind.RESTAURANT);
                var seller = TestHunters.unawakened(helper)) {
            var level = fixture.level; var state = fixture.state; var server = level.getServer();
            var plan = InfrastructureServer.planFor(level).orElseThrow();
            var source = plan.repairSupplier().orElseThrow();
            var civic = plan.waterFacilities().stream().filter(f -> f.kind() == FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            for (var f : plan.powerFacilities()) for (var cell : MunicipalPowerFixtures.cells(f)) author(level, f, cell.position());
            for (var f : plan.waterFacilities()) for (var cell : MunicipalWaterFixtures.cells(f)) author(level, f, cell.position());
            var tank = MunicipalWaterFixtures.cells(civic).stream().filter(c -> c.block() == Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            var origin = locker(level, source); var destination = locker(level, civic);
            origin.clearContent(); destination.clearContent();
            origin.setItem(4, new ItemStack(Items.GOLD_INGOT, 5));
            author(level, source, source.terminal());
            seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().offset(0, 0, -2)));
            seller.state().golds = 100;
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WATER_BUCKET));
            long cycle = CityLifeService.cycle(server), treasury = state.publicBalance(0), total = state.totalGold();
            long wallet = PlayerGuildFunds.balance(seller.player);
            helper.assertTrue(!MunicipalSupplyIntake.quote(seller.player, source.id()).available(),
                    "No dry cistern means no municipal water purchase");
            level.setBlock(tank, Blocks.CAULDRON.defaultBlockState(), 3);
            observe(level, state, plan, cycle); observe(level, state, plan, cycle);
            var pending = state.repairs().stream().filter(j -> j.work() == CityLifeState.RepairWork.WATER_REFILL).toList();
            helper.assertTrue(pending.size() == 1 && pending.getFirst().blocks().size() == 1,
                    "Actual dry cistern observation creates one bounded persisted task without replay duplicates");
            var job = pending.getFirst();
            helper.assertTrue(!MunicipalWaterService.reading(server, fixture.shop.id()).available(),
                    "Actual water shortage holds the lowest-priority ordinary shop");
            CityReconstruction.advance(level, state, cycle + 1, 8);
            helper.assertTrue(!job.complete() && level.getBlockState(tank).is(Blocks.CAULDRON)
                    && state.publicBalance(0) == treasury, "Money alone does not create water");
            var quote = MunicipalSupplyIntake.quote(seller.player, source.id());
            helper.assertTrue(quote.available() && quote.count() == 1 && quote.item().equals("minecraft:water_bucket")
                    && quote.total() == 13, "The existing supplier terminal quotes one actual water bucket for current work");
            helper.assertTrue(MunicipalSupplyIntake.sell(seller.player, source.id(), quote.item(), quote.count(), quote.total()).ok()
                    && seller.player.getMainHandItem().isEmpty() && origin.getItem(0).is(Items.WATER_BUCKET)
                    && PlayerGuildFunds.balance(seller.player) == wallet + 13 && state.publicBalance(0) == treasury - 13,
                    "Funded external intake transfers the real bucket and native wallet payment exactly once");
            helper.assertTrue(!MunicipalSupplyIntake.sell(seller.player, source.id(), quote.item(), quote.count(), quote.total()).ok(),
                    "Repeated stale intake cannot pay or create another bucket");
            var engineer = state.civilians().stream().filter(c -> c.job() != CityLifeState.Job.STUDENT && c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(engineer.id(), source.id()), "An existing civilian is employed by the actual public workshop");
            field(engineer, "location", source.id()); field(engineer, "routine", CityLifeState.Routine.WORKING);
            CityReconstruction.advance(level, state, cycle + 1, 8);
            helper.assertTrue(engineer.id().equals(job.repairWorker()) && !job.complete(), "The original work owner reserves one existing engineer");
            var body = EntityType.VILLAGER.create(level); body.setUUID(engineer.id()); body.setNoAi(true); body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG, true);
            stance(level, body, MunicipalRepairSupply.locker(source));
            helper.assertTrue(level.addFreshEntity(body), "Actual worker body attends the supplier endpoint");
            duty(level, state, engineer);
            helper.assertTrue(job.repairCargo() != null && job.repairCargo().item().equals("minecraft:water_bucket")
                    && origin.getItem(0).isEmpty() && state.publicBalance(0) == treasury - 13,
                    "Unpaid original courier custody contains the actual removed bucket, with no pickup sale");
            var saved = (SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var retained = saved.hg$getServices().cityLife().repairs().stream().filter(j -> j.id().equals(job.id())).findFirst().orElseThrow();
            helper.assertTrue(retained.work() == CityLifeState.RepairWork.WATER_REFILL && retained.repairCargo().equals(job.repairCargo()),
                    "Native Society serialization retains the explicit work mode and exact water cargo");
            field(engineer, "location", civic.id()); stance(level, body, MunicipalRepairSupply.locker(civic));
            duty(level, state, engineer);
            helper.assertTrue(job.repairCargo() == null && destination.getItem(0).is(Items.WATER_BUCKET)
                    && state.publicBalance(0) == treasury - 39, "Actual endpoint delivery settles the original supplier once");
            CityReconstruction.advance(level, state, cycle + 1, 8);
            helper.assertTrue(!job.complete() && destination.getItem(0).is(Items.WATER_BUCKET),
                    "Delivery at the locker does not counterfeit attendance at the remote cistern");
            stance(level, body, tank);
            CityReconstruction.advance(level, state, cycle + 1, 8);
            helper.assertTrue(job.complete() && job.repairWorker() == null && job.restored() == 1
                    && MunicipalWaterFixtures.waterLevel(level.getBlockState(tank)) == 3
                    && destination.getItem(0).is(Items.BUCKET) && destination.getItem(0).getCount() == 1
                    && origin.getItem(4).getCount() == 5 && state.publicBalance(0) == treasury - 40
                    && state.totalGold() == total - 13,
                    "Actual attended refill consumes water, preserves one empty bucket and all unrelated stock, and conserves internal money");
            CityReconstruction.advance(level, state, cycle + 1, 8); observe(level, state, plan, cycle + 1);
            helper.assertTrue(state.publicBalance(0) == treasury - 40 && state.repairs().size() == 1,
                    "Full cistern and completed work cannot replay consumption, payment or demand");
            helper.assertTrue(MunicipalWaterService.reading(server, fixture.shop.id()).available(), "Refill restores ordinary retail water allocation");
            seller.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            helper.assertTrue(CityLifeService.buyGoods(seller.player, fixture.shop.id(), "bread", 1).ok()
                    && PlayerGuildFunds.balance(seller.player) == wallet + 9, "The original native shop purchase resumes after real water restoration");
            body.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void partialCisternRefillPreservesBucketsAndRejectsChangedContents(GameTestHelper helper) throws Exception {
        try (var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, true,
                InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY, true, FacilityKind.GOVERNMENT)) {
            var level = fixture.level; var state = fixture.state;
            var plan = InfrastructureServer.planFor(level).orElseThrow();
            var civic = plan.waterFacilities().stream().filter(f -> f.kind() == FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var cells = MunicipalWaterFixtures.cells(civic).stream().filter(c -> c.block() == Blocks.WATER_CAULDRON).toList();
            var tank = cells.getFirst().position(); var second = cells.getLast().position();
            level.setBlock(tank, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1), 3);
            level.setBlock(second, Blocks.LAVA_CAULDRON.defaultBlockState(), 3);
            var barrel = locker(level, civic); barrel.clearContent();
            for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            barrel.setItem(5, new ItemStack(Items.WATER_BUCKET));
            long cycle = CityLifeService.cycle(level.getServer()); observe(level, state, plan, cycle);
            helper.assertTrue(state.repairs().size() == 1, "Only actual partial water produces a task; lava is never treated as missing water");
            var refill = MunicipalWaterMaintenance.class.getDeclaredMethod("refill", ServerLevel.class, CityLifeState.class, InfrastructurePlan.Facility.class, BlockPos.class);
            refill.setAccessible(true);
            var named = new ItemStack(Items.WATER_BUCKET);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Private marked bucket"));
            barrel.setItem(5, named);
            helper.assertTrue(!(boolean)refill.invoke(null, level, state, civic, tank)
                    && MunicipalWaterFixtures.waterLevel(level.getBlockState(tank)) == 1 && ItemStack.matches(barrel.getItem(5), named),
                    "Refill rejects component-bearing material without changing the tank or inventory");
            barrel.setItem(5, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue((boolean)refill.invoke(null, level, state, civic, tank)
                    && MunicipalWaterFixtures.waterLevel(level.getBlockState(tank)) == 3
                    && barrel.getItem(5).is(Items.BUCKET) && barrel.getItem(5).getCount() == 1
                    && barrel.getItem(4).getCount() == 64 && barrel.getItem(6).getCount() == 64,
                    "A full inventory can return the empty bucket in the exact consumed water-bucket slot");
            helper.assertTrue(!(boolean)refill.invoke(null, level, state, civic, second)
                    && level.getBlockState(second).is(Blocks.LAVA_CAULDRON), "No direct refill overwrites lava");
            CityReconstruction.advance(level, state, cycle + 1, 8);
            helper.assertTrue(state.repairs().iterator().next().complete() && state.repairs().iterator().next().restored() == 0,
                    "Externally filled cistern cancels queued work without claiming a worker restoration");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void finiteWorkshopWaterCollectionFeedsOriginalCourierWithoutCreatingBuckets(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var seller=TestHunters.unawakened(helper)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();var source=plan.repairSupplier().orElseThrow();
            var reservoirs=com.huntersandgates.city.infrastructure.MunicipalWaterReservoir.cells(source);
            helper.assertTrue(reservoirs.size()==2,"New supplier owns two finite reservoir cells");
            for(var pos:reservoirs)author(level,source,pos);
            for(var f:plan.powerFacilities())for(var cell:MunicipalPowerFixtures.cells(f))author(level,f,cell.position());
            for(var f:plan.waterFacilities())for(var cell:MunicipalWaterFixtures.cells(f))author(level,f,cell.position());
            var civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var tank=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            var origin=locker(level,source);var destination=locker(level,civic);
            origin.clearContent();destination.clearContent();origin.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            author(level,source,source.terminal());seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().offset(0,0,-2)));
            seller.state().golds=100;seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.BUCKET));
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),money=state.totalGold(),wallet=PlayerGuildFunds.balance(seller.player);
            helper.assertTrue(!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"No dry civic tank means no empty-bucket purchase");
            level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);observe(level,state,plan,cycle);
            var job=state.repairs().stream().filter(j->j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow();
            var engineer=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(engineer.id(),source.id()),"An existing civilian becomes the supplier engineer");
            field(engineer,"location",source.id());field(engineer,"routine",CityLifeState.Routine.WORKING);
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.repairWorker()==null&&state.publicBalance(0)==treasury,"Reservoir water alone cannot create a bucket or reserve nonexistent supply");
            var quote=MunicipalSupplyIntake.quote(seller.player,source.id());
            helper.assertTrue(quote.available()&&quote.count()==1&&quote.total()==6,"Dry tank and full reservoir authorize bounded empty-bucket intake");
            helper.assertTrue(MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&origin.getItem(0).is(Items.BUCKET)&&PlayerGuildFunds.balance(seller.player)==wallet+6
                    &&state.publicBalance(0)==treasury-6,"Real bucket enters stock for one existing public payment");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(engineer.id().equals(job.repairWorker()),"Existing repair duty reserves the supplier engineer");
            var body=EntityType.VILLAGER.create(level);body.setUUID(engineer.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            stance(level,body,source.terminal());helper.assertTrue(level.addFreshEntity(body),"Native worker starts away from the reservoir");
            duty(level,state,engineer);
            helper.assertTrue(origin.getItem(0).is(Items.BUCKET)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(reservoirs.getFirst()))==3,
                    "Assignment without attendance cannot collect water");
            level.setBlock(reservoirs.getFirst(),Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,2),3);
            level.setBlock(reservoirs.getLast(),Blocks.LAVA_CAULDRON.defaultBlockState(),3);
            stance(level,body,reservoirs.getFirst());duty(level,state,engineer);
            helper.assertTrue(origin.getItem(0).is(Items.BUCKET)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(reservoirs.getFirst()))==2,
                    "Partial water and lava cannot supply a full bucket");
            author(level,source,reservoirs.getFirst());author(level,source,reservoirs.getLast());
            duty(level,state,engineer);
            helper.assertTrue(origin.getItem(0).is(Items.WATER_BUCKET)&&level.getBlockState(reservoirs.getFirst()).is(Blocks.CAULDRON)
                    &&MunicipalWaterFixtures.waterLevel(level.getBlockState(reservoirs.getLast()))==3
                    &&job.repairCargo()==null&&state.publicBalance(0)==treasury-6,"Attended collection drains one full reservoir and exchanges one bucket without new payment");
            duty(level,state,engineer);
            helper.assertTrue(origin.getItem(0).is(Items.WATER_BUCKET)&&job.repairCargo()==null
                    &&MunicipalWaterFixtures.waterLevel(level.getBlockState(reservoirs.getLast()))==3,"Repeated source work cannot create another bucket or claim locker attendance");
            stance(level,body,MunicipalRepairSupply.locker(source));duty(level,state,engineer);
            helper.assertTrue(job.repairCargo()!=null&&origin.getItem(0).isEmpty(),"Original courier picks up the real finished water bucket");
            field(engineer,"location",civic.id());stance(level,body,MunicipalRepairSupply.locker(civic));duty(level,state,engineer);
            helper.assertTrue(job.repairCargo()==null&&destination.getItem(0).is(Items.WATER_BUCKET)
                    &&state.publicBalance(0)==treasury-32,"Original paid delivery settles once");
            stance(level,body,tank);CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.complete()&&job.restored()==1&&destination.getItem(0).is(Items.BUCKET)
                    &&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3
                    &&level.getBlockState(reservoirs.getFirst()).is(Blocks.CAULDRON)&&origin.getItem(4).getCount()==5
                    &&state.publicBalance(0)==treasury-33&&state.totalGold()==money-6,
                    "One finite source bucket becomes one restored tank and one retained empty bucket, preserving money and other stock");
            helper.assertTrue(MunicipalWaterService.reading(server,fixture.shop.id()).available(),"Refill restores actual retail service");
            // Native surface evolution at water valves must not falsely disable water.
            var valve=MunicipalWaterFixtures.cells(fixture.shop).stream().filter(c->c.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow().position();
            for(var copper:List.of(Blocks.EXPOSED_COPPER,Blocks.WEATHERED_COPPER,Blocks.OXIDIZED_COPPER,
                    Blocks.WAXED_COPPER_BLOCK,Blocks.WAXED_EXPOSED_COPPER,Blocks.WAXED_WEATHERED_COPPER,Blocks.WAXED_OXIDIZED_COPPER)){
                level.setBlock(valve,copper.defaultBlockState(),3);
                helper.assertTrue(MunicipalWaterService.reading(server,fixture.shop.id()).available(),"Intact full copper valve remains connected");
            }
            level.setBlock(valve,Blocks.CUT_COPPER.defaultBlockState(),3);
            helper.assertTrue(!MunicipalWaterService.reading(server,fixture.shop.id()).available(),"Non-full copper valve remains disconnected");
            body.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingWaterRefillRetainsEmptyBucketInsteadOfDuplicatingWater(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;var plan=InfrastructureServer.planFor(level).orElseThrow();
            var civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var tank=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);
            var barrel=locker(level,civic);barrel.clearContent();barrel.setItem(0,new ItemStack(Items.WATER_BUCKET));
            var refill=MunicipalWaterMaintenance.class.getDeclaredMethod("refill",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,BlockPos.class);
            refill.setAccessible(true);
            boolean[] fired={false};
            java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==level&&event.getPos().equals(tank)
                        &&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3){
                    fired[0]=true;throw new IllegalStateException("Declared water transfer callback failure");
                }
            };
            long money=state.totalGold(),treasury=state.publicBalance(0);
            Throwable caught=null;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent.class,callback);
            try{refill.invoke(null,level,state,civic,tank);}
            catch(java.lang.reflect.InvocationTargetException failure){caught=failure.getCause();}
            finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(callback);}
            helper.assertTrue(fired[0]&&caught!=null&&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3,
                    "Native callback throws only after the actual full cistern exists");
            helper.assertTrue(barrel.getItem(0).is(Items.BUCKET)&&barrel.getItem(0).getCount()==1
                    &&state.totalGold()==money&&state.publicBalance(0)==treasury,
                    "A verified transferred bucket returns only its empty container, with no duplicate water or work payment");
            helper.assertTrue(!(boolean)refill.invoke(null,level,state,civic,tank)&&barrel.getItem(0).is(Items.BUCKET),
                    "A full cistern cannot replay the exchange");
        }helper.succeed();
    }

    private static void observe(ServerLevel level, CityLifeState state, InfrastructurePlan plan, long cycle) throws Exception {
        var method = MunicipalWaterMaintenance.class.getDeclaredMethod("observe", ServerLevel.class, CityLifeState.class, InfrastructurePlan.class, long.class);
        method.setAccessible(true); method.invoke(null, level, state, plan, cycle);
    }
    private static void duty(ServerLevel level, CityLifeState state, CityLifeState.Civilian person) throws Exception {
        var method = Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty", ServerLevel.class, CityLifeState.class, CityLifeState.Civilian.class);
        method.setAccessible(true); method.invoke(null, level, state, person);
    }
    private static void field(Object target, String name, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
    private static void author(ServerLevel level, InfrastructurePlan.Facility f, BlockPos pos) {
        level.setBlock(pos, ModernFacilityTemplates.block(f, pos.getX(), pos.getY(), pos.getZ()), 3);
    }
    private static BarrelBlockEntity locker(ServerLevel level, InfrastructurePlan.Facility facility) {
        var pos = MunicipalRepairSupply.locker(facility); author(level, facility, pos);
        return (BarrelBlockEntity)level.getBlockEntity(pos);
    }
    private static void stance(ServerLevel level, Villager body, BlockPos target) {
        var standing = target.offset(0, 0, -2);
        level.setBlock(standing.below(), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
        for (int height = 0; height < 2; height++) for (int offset = 0; offset < 2; offset++)
            level.setBlock(standing.offset(0, height, offset), Blocks.AIR.defaultBlockState(), 3);
        body.setPos(Vec3.atBottomCenterOf(standing));
    }
}
