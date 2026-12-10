package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit native endpoint components. Stock, demand, native precipitation
 * callbacks and positioned NoAI worker views are declared fixture inputs.
 * These tests do not claim ordinary walking, elapsed rainfall or JVM restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalWaterReturnGameTests {
    private static final String BATCH="huntersgates_municipal_water_return";
    // The shared GameTest grid can reuse an origin between batches. Each
    // municipal fixture owns a distinct remote native lane for its lifetime
    // and subsequent evidence, including when the same helper is reused.
    // These test-only addresses remain within the infrastructure bounds.
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_LANE=new java.util.concurrent.atomic.AtomicInteger();
    private static BlockPos nextLane(){
        int lane=NEXT_LANE.getAndIncrement();
        if(lane<0||lane>=4096)throw new IllegalStateException("Exhausted distinct municipal fixture lanes");
        return new BlockPos(-1_900_000+(lane%64)*1024,80,-1_900_000+(lane/64)*1024);
    }
    private NativeSocietyMunicipalWaterReturnGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void repeatedMunicipalFixtureOriginsKeepIndependentNativeStock(GameTestHelper h)throws Exception{
        BlockPos previousSource,previousDestination;
        CompoundTag sourceInventory,destinationInventory;
        try(var first=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,false)){
            previousSource=MunicipalRepairSupply.locker(first.source);
            previousDestination=MunicipalRepairSupply.locker(first.civic);
            first.origin.setItem(0,new ItemStack(Items.BUCKET));
            first.destination.setItem(0,new ItemStack(Items.WATER_BUCKET));
            sourceInventory=first.origin.saveWithFullMetadata(first.level.registryAccess());
            destinationInventory=first.destination.saveWithFullMetadata(first.level.registryAccess());
        }
        try(var second=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,false)){
            var currentSource=MunicipalRepairSupply.locker(second.source);
            var currentDestination=MunicipalRepairSupply.locker(second.civic);
            h.assertTrue(!currentSource.equals(previousSource)&&!currentSource.equals(previousDestination)
                    &&!currentDestination.equals(previousSource)&&!currentDestination.equals(previousDestination)
                    &&(Math.abs((long)currentSource.getX()-previousSource.getX())>=1024
                        ||Math.abs((long)currentSource.getZ()-previousSource.getZ())>=1024),
                    "Even the same GameTest helper must obtain a different non-overlapping native municipal lane");
            h.assertTrue(count(second.origin,Items.GOLD_INGOT)==5&&count(second.origin,Items.BUCKET)==0
                    &&count(second.origin,Items.WATER_BUCKET)==0&&second.destination.isEmpty(),
                    "The second fixture starts with only its original declared stock, not the prior fixture's inventory");
            for(var position:List.of(previousSource,previousDestination))
                second.level.getChunk(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
            var oldSource=second.level.getBlockEntity(previousSource);
            var oldDestination=second.level.getBlockEntity(previousDestination);
            h.assertTrue(oldSource instanceof BarrelBlockEntity sourceBarrel
                    &&oldDestination instanceof BarrelBlockEntity destinationBarrel
                    &&sourceInventory.equals(sourceBarrel.saveWithFullMetadata(second.level.registryAccess()))
                    &&destinationInventory.equals(destinationBarrel.saveWithFullMetadata(second.level.registryAccess())),
                    "The earlier actual native inventory owners and contents are not cleared, replaced or consumed to make a new fixture pass");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void oneNativeBucketReturnsThroughSavedCargoAndSuppliesBothFiniteReservoirs(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY)){
            f.origin.setItem(0,new ItemStack(Items.BUCKET));var before=f.accounts();
            var job=f.dry(f.tanks.getFirst());f.collectDeliverRefill(job,f.tanks.getFirst());
            h.assertTrue(job.complete()&&job.restored()==1&&job.bucketReturn()&&job.repairWorker()==null
                    &&count(f.destination,Items.BUCKET)==1&&count(f.origin,Items.BUCKET)==0,
                    "Original work completion releases its crew and retains one actual native empty container with one return receipt");
            job=f.checkpoint(job);
            h.assertTrue(job.bucketReturn()&&job.repairCargo()==null&&job.repairWorker()==null,
                    "Native Society decoding preserves a pending locker pickup without inventing carried material");
            f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&f.worker.trip()==null&&f.worker.location().equals(f.civic.id())
                    &&job.repairCargo()==null&&count(f.destination,Items.BUCKET)==1,
                    "The original civilian duty claims its on-site return before an empty-handed commute; cistern attendance still cannot counterfeit distant locker pickup");
            f.at(f.civic,MunicipalRepairSupply.locker(f.civic));f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:bucket")
                    &&job.repairCargo().supplier().equals(f.source.id())&&job.repairCargo().carrier().equals(f.worker.id())
                    &&job.repairCargo().cursor()==0&&count(f.destination,Items.BUCKET)==0,
                    "Exactly the physically removed empty bucket enters the existing original courier custody without a second fee");
            job=f.checkpoint(job);f.at(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(!job.bucketReturn()&&job.repairCargo()==null&&job.repairWorker()==null
                    &&count(f.origin,Items.BUCKET)==1&&count(f.destination,Items.BUCKET)==0,
                    "Actual native supplier deposit clears saved custody and receipt only once");
            var afterFirst=f.accounts();f.duty();f.advance();
            h.assertTrue(f.accounts().equals(afterFirst)&&count(f.origin,Items.BUCKET)==1,
                    "Repeated return processing cannot replay inventory, wages, sales or labor");
            var second=f.dry(f.tanks.getLast());f.collectDeliverRefill(second,f.tanks.getLast());f.returnContainer(second);
            var after=f.accounts();
            h.assertTrue(f.reservoirs.stream().allMatch(p->f.level.getBlockState(p).is(Blocks.CAULDRON))
                    &&f.tanks.stream().allMatch(p->MunicipalWaterFixtures.waterLevel(f.level.getBlockState(p))==3)
                    &&count(f.origin,Items.BUCKET)==1&&count(f.destination,Items.BUCKET)==0
                    &&count(f.origin,Items.WATER_BUCKET)==0&&count(f.destination,Items.WATER_BUCKET)==0
                    &&f.origin.getItem(4).is(Items.GOLD_INGOT)&&f.origin.getItem(4).getCount()==5,
                    "Two finite source fills reuse one physical bucket and preserve unrelated stock; no second container or source water appears");
            h.assertTrue(after.treasury()==before.treasury()-54&&after.total()==before.total()
                    &&after.cash()+after.wages()==before.cash()+before.wages()+54
                    &&after.sales()==before.sales()+52&&after.wages()==before.wages()+45
                    &&after.workerGold()==before.workerGold()+45,
                    "Two original26-gold deliveries and two1-gold refills conserve every account, with one ordinary wage in the same cycle and free container returns");
            h.assertTrue(MunicipalWaterService.reading(f.level.getServer(),f.original.shop.id()).available(),
                    "The actual refilled civic tanks restore ordinary water allocation");
            var exhausted=f.dry(f.tanks.getFirst());f.advance();f.duty();
            h.assertTrue(!exhausted.complete()&&exhausted.repairCargo()==null&&count(f.origin,Items.BUCKET)==1
                    &&f.accounts().equals(after),"Exhausted legacy reservoirs do not synthesize water or sell a nonexistent third fill");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void emptyReturnRequiresActualAttendancePublicStorageAndRoomWithoutAnotherFee(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY);var player=TestHunters.unawakened(h)){
            f.origin.setItem(0,new ItemStack(Items.BUCKET));var job=f.dry(f.tanks.getFirst());
            f.collectDeliverRefill(job,f.tanks.getFirst());var money=f.accounts();
            f.body.setPos(Vec3.atBottomCenterOf(f.civic.entrance().offset(100,0,0)));f.advance();f.duty();
            h.assertTrue(job.repairCargo()==null&&count(f.destination,Items.BUCKET)==1&&f.accounts().equals(money),
                    "A saved worksite location alone cannot remove the native return bucket");
            var worksite=f.state.property(f.civic.id());field(worksite,"locked",true);f.advance();
            f.at(f.civic,MunicipalRepairSupply.locker(f.civic));f.duty();
            h.assertTrue(job.bucketReturn()&&job.repairCargo()==null&&count(f.destination,Items.BUCKET)==1,
                    "A locked worksite retains its actual container and pending receipt");
            field(worksite,"locked",false);f.advance();f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:bucket"),"Reopened original locker permits the real pickup");
            for(int i=0;i<f.origin.getContainerSize();i++)if(f.origin.getItem(i).isEmpty())f.origin.setItem(i,new ItemStack(Items.COBBLESTONE,64));
            f.at(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(job.bucketReturn()&&job.repairCargo()!=null&&count(f.origin,Items.BUCKET)==0&&f.accounts().equals(money),
                    "Full native supplier storage cannot silently discard or duplicate a held container");
            var source=f.state.property(f.source.id());var owner=source.owner();field(source,"owner",CityLifeState.Owner.player(player.player.getUUID()));
            f.duty();h.assertTrue(job.repairCargo()!=null&&count(f.origin,Items.BUCKET)==0,
                    "Returning custody cannot write into newly private native supplier stock");
            field(source,"owner",owner);
            var moved=f.origin.removeItem(0,64);h.assertTrue(moved.is(Items.COBBLESTONE)&&moved.getCount()==64
                    &&player.player.getInventory().add(moved)&&moved.isEmpty(),
                    "Room is made by physically transferring the declared native stone into a real player inventory");
            // Move existing public funds into existing provider cash. Container
            // recovery must work even when there is no treasury labor reserve.
            long funds=f.state.publicBalance(0);@SuppressWarnings("unchecked")
            var treasury=(java.util.Map<Integer,Long>)read(f.state,"publicFunds");treasury.put(0,0L);
            field(f.company(),"cash",f.company().cash()+funds);var unfunded=f.accounts();
            f.duty();
            h.assertTrue(!job.bucketReturn()&&job.repairCargo()==null&&count(f.origin,Items.BUCKET)==1
                    &&f.accounts().equals(unfunded)&&unfunded.total()==money.total(),
                    "Physical empty-container deposit needs no new funds, supplier sale, labor payment or wage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void exceptionalVerifiedRefillRetainsReturnReceiptWithoutPayingOrReentering(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)){
            f.destination.setItem(0,new ItemStack(Items.WATER_BUCKET));var job=f.dry(f.tanks.getFirst());
            f.advance();f.at(f.civic,f.tanks.getFirst());var before=f.accounts();f.original.data.setDirty(false);
            boolean[] fired={false};int[] nested={-1};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.tanks.getFirst())
                        &&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(event.getPos()))==3){
                    fired[0]=true;nested[0]=CityReconstruction.advance(f.level,f.state,f.cycle+1,8);
                    try{f.duty();}catch(Exception failure){throw new IllegalStateException(failure);}
                    throw new IllegalStateException("Declared callback after actual native cistern fill");
                }
            };
            Throwable caught=null;NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.advance();}catch(RuntimeException failure){caught=failure;}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&caught!=null&&nested[0]==0&&job.complete()&&job.restored()==0
                    &&job.bucketReturn()&&job.repairWorker()==null&&job.repairCargo()==null
                    &&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(f.tanks.getFirst()))==3
                    &&count(f.destination,Items.BUCKET)==1&&count(f.destination,Items.WATER_BUCKET)==0
                    &&f.accounts().equals(before)&&!(boolean)read(f.state,"reconstructionCommit")&&f.original.data.isDirty(),
                    "A verified exceptional native transfer keeps exactly its empty container, persists its original return receipt and pays no work while shared reentry is blocked");
            job=f.checkpoint(job);f.returnContainer(job);
            h.assertTrue(count(f.origin,Items.BUCKET)==1&&!job.bucketReturn()&&job.restored()==0&&f.accounts().equals(before),
                    "Decoded exceptional custody returns physically without upgrading unpaid failed work into a restored record");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void freshRainShaftsPreserveLegacyGeometryAndNativePrecipitationOwnsWater(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)){
            var legacy=new InfrastructurePlan.Facility(f.source.id(),f.source.site(),f.source.kind(),f.source.footprint(),
                    f.source.groundY(),f.source.facing(),InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,f.source.rooms());
            var box=f.source.footprint();int changed=0;
            for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)
                for(int y=f.source.minimumY();y<=f.source.maximumY();y++){
                    var old=ModernFacilityTemplates.block(legacy,x,y,z);var rain=ModernFacilityTemplates.block(f.source,x,y,z);
                    if(!java.util.Objects.equals(old,rain)){
                        changed++;h.assertTrue(y>f.source.groundY()+1&&z==box.minZ()+12
                                &&(x==box.minX()+12||x==box.minX()+14)&&rain.isAir(),
                                "Only the two fresh-policy shafts differ; every legacy floor, wall, entrance, fixture and finite source cell is unchanged");
                    }
                    if(rain!=null)f.level.setBlock(new BlockPos(x,y,z),rain,18);
                }
            h.assertTrue(changed>0&&!legacy.municipalRainWaterSupplier()&&f.source.municipalRainWaterSupplier(),
                    "Rain collection is an explicit separate template policy, not a saved finite-store roof rewrite");
            f.origin=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(f.source));
            f.origin.setItem(0,new ItemStack(Items.BUCKET));f.origin.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            for(var p:f.reservoirs)f.level.setBlock(p,Blocks.CAULDRON.defaultBlockState(),18);
            var catcher=f.reservoirs.getFirst();h.assertTrue(f.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    catcher.getX(),catcher.getZ())==catcher.getY()+1,
                    "The native precipitation heightmap reaches the exposed catcher through its authored shaft instead of the original covered roof");
            var job=f.dry(f.tanks.getFirst());var before=f.accounts();f.advance();
            h.assertTrue(job.repairWorker()==null&&count(f.origin,Items.WATER_BUCKET)==0,
                    "An empty rain catcher is not a reserved water supply");
            // Explicit callback-level weather input. Do not call a city timer,
            // force world weather, write water levels or claim natural cadence.
            int callbacks=0;
            while(MunicipalWaterFixtures.waterLevel(f.level.getBlockState(catcher))<3&&callbacks++<2048){
                var actual=f.level.getBlockState(catcher);
                actual.getBlock().handlePrecipitation(actual,f.level,catcher,Biome.Precipitation.RAIN);
            }
            h.assertTrue(callbacks<=2048&&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(catcher))==3
                    &&f.level.getBlockState(f.reservoirs.getLast()).is(Blocks.CAULDRON)&&f.accounts().equals(before)
                    &&count(f.origin,Items.BUCKET)==1&&count(f.origin,Items.WATER_BUCKET)==0,
                    "Only the actual vanilla precipitation handler fills the exposed native catcher; observation alone creates neither inventory nor money");
            f.advance();f.at(f.source,catcher);f.duty();
            h.assertTrue(f.level.getBlockState(catcher).is(Blocks.CAULDRON)&&count(f.origin,Items.WATER_BUCKET)==1
                    &&count(f.origin,Items.BUCKET)==0&&job.repairCargo()==null&&f.accounts().equals(before),
                    "Actual engineer attendance drains the native rainwater into the one real bucket, without adding a production payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nativeInventoryNotificationFailureRefundsBeforeAnyCisternWrite(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.civic);
            // The native barrel implementation still owns every slot and
            // setter. This declared fault injects one exception after its
            // normal inventory notification, before any reservoir write.
            class FailingNotificationBarrel extends BarrelBlockEntity{
                boolean armed;
                FailingNotificationBarrel(){super(locker,f.level.getBlockState(locker));}
                @Override public void setChanged(){
                    super.setChanged();
                    if(armed){armed=false;throw new IllegalStateException("Declared native inventory notification failure");}
                }
            }
            var stock=new FailingNotificationBarrel();f.level.setBlockEntity(stock);
            stock.setItem(0,new ItemStack(Items.WATER_BUCKET));
            var job=f.dry(f.tanks.getFirst());f.advance();f.at(f.civic,f.tanks.getFirst());
            var before=f.accounts();stock.armed=true;Throwable caught=null;
            try{f.advance();}catch(RuntimeException failure){caught=failure;}
            h.assertTrue(caught!=null&&!stock.armed&&!job.complete()&&job.cursor()==0&&job.restored()==0
                    &&!job.bucketReturn()&&job.repairCargo()==null&&count(stock,Items.WATER_BUCKET)==1
                    &&count(stock,Items.BUCKET)==0&&f.level.getBlockState(f.tanks.getFirst()).is(Blocks.CAULDRON)
                    &&f.accounts().equals(before)&&!(boolean)read(f.state,"reconstructionCommit"),
                    "The actually removed water input is refunded once when its native inventory notification throws; no world write, fee, wage or return receipt begins");
            f.advance();var after=f.accounts();
            h.assertTrue(job.complete()&&job.restored()==1&&job.bucketReturn()&&count(stock,Items.WATER_BUCKET)==0
                    &&count(stock,Items.BUCKET)==1&&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(f.tanks.getFirst()))==3
                    &&after.total()==before.total()&&after.treasury()==before.treasury()-1
                    &&after.cash()+after.wages()==before.cash()+before.wages()+1
                    &&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45,
                    "The next ordinary sequential attempt uses the same refunded item and settles exactly one successful native refill and ordinary wage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void firstWaterContainerUsesNativeThreeIronRecipeAtActualBench(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            f.origin.setItem(0,new ItemStack(Items.IRON_INGOT,2));var job=f.dry(f.tanks.getFirst());
            var bench=new BlockPos(f.source.footprint().minX()+9,f.source.groundY()+1,f.source.footprint().maxZ()-4);
            author(f.level,f.source,bench);author(f.level,f.source,f.source.terminal());
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_INGOT));
            long joined=f.state.totalGold()+PlayerGuildFunds.balance(seller.player);
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:iron_ingot")&&quote.count()==1,
                    "A full native source and missing actual bucket admit only the third real iron input through existing intake");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().isEmpty()&&count(f.origin,Items.IRON_INGOT)==3
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "The exact final iron ingot and its real payment change custody once, without a second budget");
            f.advance();f.at(f.source,f.reservoirs.getFirst());var before=f.accounts();f.duty();
            h.assertTrue(count(f.origin,Items.IRON_INGOT)==3&&count(f.origin,Items.BUCKET)==0,
                    "Reservoir attendance cannot counterfeit the original native crafting bench");
            f.at(f.source,bench);f.duty();
            h.assertTrue(count(f.origin,Items.IRON_INGOT)==0&&count(f.origin,Items.BUCKET)==1
                    &&count(f.origin,Items.WATER_BUCKET)==0&&job.repairCargo()==null&&f.accounts().equals(before)
                    &&f.reservoirs.stream().allMatch(p->MunicipalWaterFixtures.waterLevel(f.level.getBlockState(p))==3),
                    "The registered native3iron recipe makes exactly one container at the actual bench and changes no water, fee, wage or cargo");
            f.duty();h.assertTrue(count(f.origin,Items.BUCKET)==1&&f.accounts().equals(before),"Same-tick bench repeats do not manufacture another bucket or skip reservoir attendance");
            f.at(f.source,f.reservoirs.getFirst());f.duty();
            h.assertTrue(count(f.origin,Items.WATER_BUCKET)==1&&count(f.origin,Items.BUCKET)==0
                    &&f.level.getBlockState(f.reservoirs.getFirst()).is(Blocks.CAULDRON)&&f.accounts().equals(before),
                    "The actual crafted bucket enters the same finite native water exchange only after separate reservoir attendance");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void legacyFiniteSourceDisasterCannotReconstructWaterFromTreasury(GameTestHelper h)throws Exception{
        sourceContainerRepair(h,InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY);h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void freshRainSourceDisasterNeedsOneActualCauldronAndRestoresItDry(GameTestHelper h)throws Exception{
        sourceContainerRepair(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY);h.succeed();
    }

    private static void sourceContainerRepair(GameTestHelper h,String policy)throws Exception{
        try(var f=new Fixture(h,policy)){
            var tank=f.reservoirs.getFirst();var other=f.reservoirs.getLast();var before=f.accounts();
            h.assertTrue(MunicipalWaterFixtures.waterLevel(f.level.getBlockState(tank))==3,
                    "The damage fixture records an actual original full supplier reservoir before its loss");
            CityReconstruction.observe(f.level,List.of(tank));f.level.setBlock(tank,Blocks.AIR.defaultBlockState(),18);
            var job=f.state.repairs().stream().filter(j->j.facility().equals(f.source.id())&&!j.complete()).findFirst().orElseThrow();
            f.advance();f.advance();
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&f.level.getBlockState(tank).isAir()
                    &&f.accounts().equals(before)&&count(f.origin,Items.CAULDRON)==0
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.source).stream().anyMatch(s->s.contains("minecraft:cauldron")),
                    "Existing treasury and a recorded full source cannot mint a replacement vessel or water; its exact missing material remains visibly pending");
            // One declared finite native component input. This is not a claim
            // of self-courier delivery or upstream cauldron production.
            f.origin.setItem(0,new ItemStack(Items.CAULDRON));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));f.advance();
            h.assertTrue(!job.complete()&&count(f.origin,Items.CAULDRON)==1&&f.level.getBlockState(tank).isAir()
                    &&f.accounts().equals(before),"A real replacement item still cannot substitute for actual engineer attendance");
            f.at(f.source,tank);f.advance();var after=f.accounts();
            h.assertTrue(job.complete()&&job.restored()==1&&!job.bucketReturn()&&job.repairCargo()==null
                    &&f.level.getBlockState(tank).is(Blocks.CAULDRON)&&count(f.origin,Items.CAULDRON)==0
                    &&count(f.origin,Items.BUCKET)==0&&count(f.origin,Items.WATER_BUCKET)==0
                    &&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(other))==3
                    &&f.origin.getItem(4).is(Items.GOLD_INGOT)&&f.origin.getItem(4).getCount()==5,
                    "The typed native repair consumes exactly one actual vessel and restores it dry, preserving the unrelated finite source and all other stock");
            h.assertTrue(after.treasury()==before.treasury()-1&&after.cash()+after.wages()==before.cash()+before.wages()+1
                    &&after.sales()==before.sales()&&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                    &&after.total()==before.total(),"Only original labor and one ordinary wage settle; source water and a second delivery sale are never purchased into existence");
            f.advance();h.assertTrue(f.accounts().equals(after)&&f.level.getBlockState(tank).is(Blocks.CAULDRON),
                    "Completed source repair cannot replay a fee, material or saved full-water level");
        }
    }

    private record Accounts(long treasury,long total,long cash,long sales,long wages,long workerGold){}
    static final class Fixture implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyCityLifeGameTests.Fixture original;final ServerLevel level;
        CityLifeState state;CityLifeState.Civilian worker;
        final InfrastructurePlan plan;final InfrastructurePlan.Facility source,civic;
        final List<BlockPos> reservoirs,tanks;final long cycle;Villager body;
        BarrelBlockEntity origin;final BarrelBlockEntity destination;
        Fixture(GameTestHelper helper,String supplierPolicy)throws Exception{
            this(helper,supplierPolicy,true);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody)throws Exception{
            this(helper,supplierPolicy,publishBody,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,manufacturing,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing,boolean extraction)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,manufacturing,extraction,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing,boolean extraction,boolean forestry)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,manufacturing,extraction,forestry,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing,boolean extraction,boolean forestry,boolean smelting)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,manufacturing,extraction,forestry,smelting,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing,boolean extraction,boolean forestry,boolean smelting,boolean ore)throws Exception{
            this(helper,supplierPolicy,publishBody,timber,regional,manufacturing,extraction,forestry,smelting,ore,false);
        }
        Fixture(GameTestHelper helper,String supplierPolicy,boolean publishBody,boolean timber,boolean regional,boolean manufacturing,boolean extraction,boolean forestry,boolean smelting,boolean ore,boolean cane)throws Exception{
            h=helper;original=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                    supplierPolicy,nextLane(),timber,regional,manufacturing,extraction,forestry,smelting,ore,cane,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
            level=original.level;state=original.state;
            try{
            state.density(0);plan=InfrastructureServer.planFor(level).orElseThrow();
            source=plan.repairSupplier().orElseThrow();civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            for(var f:plan.powerFacilities())for(var c:MunicipalPowerFixtures.cells(f))author(level,f,c.position());
            for(var f:plan.waterFacilities())for(var c:MunicipalWaterFixtures.cells(f))author(level,f,c.position());
            reservoirs=MunicipalWaterReservoir.cells(source);for(var p:reservoirs)author(level,source,p);
            tanks=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).map(MunicipalWaterFixtures.Cell::position).toList();
            origin=locker(level,source);destination=locker(level,civic);
            h.assertTrue(origin.isEmpty()&&destination.isEmpty(),"Declared original native lockers begin empty: source="
                    +MunicipalRepairSupply.locker(source)+", destination="+MunicipalRepairSupply.locker(civic)
                    +", sourceEmpty="+origin.isEmpty()+", destinationEmpty="+destination.isEmpty());
            origin.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
            worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(state.employ(worker.id(),source.id()),"The component uses an existing original supplier engineer");
            field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
            cycle=CityLifeService.cycle(level.getServer());
            body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"A native endpoint worker exists");
            body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            at(source,MunicipalRepairSupply.locker(source));
            if(publishBody)h.assertTrue(level.addFreshEntity(body),"The explicit endpoint body is bound to the original worker UUID");
            }catch(Exception|Error failure){if(body!=null)body.discard();original.close();throw failure;}
        }
        CityLifeState.Business company(){return state.business(source.id());}
        Accounts accounts(){var c=company();return new Accounts(state.publicBalance(0),state.totalGold(),c.cash(),c.totalSales(),c.totalWages(),worker.gold());}
        CityLifeState.RepairJob dry(BlockPos pos)throws Exception{
            level.setBlock(pos,Blocks.CAULDRON.defaultBlockState(),18);
            invoke(MunicipalWaterMaintenance.class,"observe",new Class<?>[]{ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class},level,state,plan,cycle);
            return state.repairs().stream().filter(j->!j.complete()&&j.work()==CityLifeState.RepairWork.WATER_REFILL
                    &&j.blocks().getFirst().position().equals(new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ()))).findFirst().orElseThrow();
        }
        void advance(){CityReconstruction.advance(level,state,cycle+1,8);}
        void duty()throws Exception{invoke(Class.forName("com.huntersandgates.citylife.CityRepairCrew"),"duty",
                new Class<?>[]{ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class},level,state,worker);}
        void at(InfrastructurePlan.Facility facility,BlockPos point)throws Exception{
            h.assertTrue(worker.trip()==null,"Explicit endpoint setup cannot discard an original active native trip");
            field(worker,"location",facility.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var stand=point.north(2);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            for(int y=0;y<2;y++)for(int z=0;z<2;z++)level.setBlock(stand.offset(0,y,z),Blocks.AIR.defaultBlockState(),18);
            body.setPos(Vec3.atBottomCenterOf(stand));body.setDeltaMovement(Vec3.ZERO);
        }
        void collectDeliverRefill(CityLifeState.RepairJob job,BlockPos tank)throws Exception{
            advance();h.assertTrue(worker.id().equals(job.repairWorker()),"Finite real source reserves the existing engineer");
            var sourceCell=reservoirs.stream().filter(p->MunicipalWaterFixtures.waterLevel(level.getBlockState(p))==3).findFirst().orElseThrow();
            at(source,sourceCell);duty();h.assertTrue(count(origin,Items.WATER_BUCKET)==1,"Actual finite source collection produced the one carried input");
            at(source,MunicipalRepairSupply.locker(source));duty();h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:water_bucket"),"Original actual water pickup owns cargo");
            at(civic,MunicipalRepairSupply.locker(civic));duty();h.assertTrue(job.repairCargo()==null&&count(destination,Items.WATER_BUCKET)==1,"Actual endpoint delivery settles the existing original quote");
            at(civic,tank);advance();
        }
        void returnContainer(CityLifeState.RepairJob job)throws Exception{
            advance();at(civic,MunicipalRepairSupply.locker(civic));duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:bucket"),"Actual empty container is picked up for return");
            at(source,MunicipalRepairSupply.locker(source));duty();
        }
        CityLifeState.RepairJob checkpoint(CityLifeState.RepairJob job)throws Exception{
            var id=job.id();var workerId=worker.id();long money=state.totalGold();
            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(original.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            original.carrier.hg$setServices(loaded.hg$getServices());state=loaded.hg$getServices().cityLife();worker=state.civilian(workerId);
            h.assertTrue(state.totalGold()==money&&level.getEntity(workerId)==body
                    &&level.getBlockEntity(MunicipalRepairSupply.locker(source))==origin
                    &&level.getBlockEntity(MunicipalRepairSupply.locker(civic))==destination,
                    "Only original Society save decoding changes the logical reference; original native body and both inventory owners remain untouched");
            return state.repairs().stream().filter(j->j.id().equals(id)).findFirst().orElseThrow();
        }
        @Override public void close(){if(body!=null)body.discard();original.close();}
    }
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos p){level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),18);}
    private static BarrelBlockEntity locker(ServerLevel level,InfrastructurePlan.Facility f){var p=MunicipalRepairSupply.locker(f);author(level,f,p);return (BarrelBlockEntity)level.getBlockEntity(p);}
    static int count(BarrelBlockEntity barrel,Item item){int n=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))n+=barrel.getItem(i).getCount();return n;}
    static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    static Object invoke(Class<?> type,String name,Class<?>[] signature,Object...args)throws Exception{Method m=type.getDeclaredMethod(name,signature);m.setAccessible(true);return m.invoke(null,args);}
}
