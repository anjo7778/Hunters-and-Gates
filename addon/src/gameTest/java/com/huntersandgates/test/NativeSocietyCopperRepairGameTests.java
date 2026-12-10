package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact finite copper-variant intake, carried custody and reconstruction.
 * NoAI bodies, supplied items and endpoint placement are declared component
 * inputs. In-process native SavedData readback is not a new-JVM restart,
 * and these cases do not claim a walked trip or autonomous aged production. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCopperRepairGameTests {
    private static final String BATCH="huntersgates_citylife_copper_repair";
    private NativeSocietyCopperRepairGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void exposedCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.EXPOSED_COPPER);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void weatheredCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.WEATHERED_COPPER);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void oxidizedCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.OXIDIZED_COPPER);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void waxedCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.WAXED_COPPER_BLOCK);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void waxedExposedCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.WAXED_EXPOSED_COPPER);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void waxedWeatheredCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.WAXED_WEATHERED_COPPER);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void waxedOxidizedCopperUsesItsExactFiniteNativeItem(GameTestHelper h)throws Exception{exactVariant(h,Blocks.WAXED_OXIDIZED_COPPER);}

    private static void exactVariant(GameTestHelper h,Block block)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.unawakened(h)){
            var cell=MunicipalPowerFixtures.cells(f.shop).stream().filter(c->c.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow();
            var point=cell.position();var item=block.asItem();String key=BuiltInRegistries.ITEM.getKey(item).toString();
            h.assertTrue(ModernFacilityTemplates.block(f.shop,point.getX(),point.getY(),point.getZ()).is(Blocks.COPPER_BLOCK)
                    &&f.origin.isEmpty()&&f.destination.isEmpty(),"The declared damaged variant occupies an original copper meter cell with empty original native stock");
            var job=f.damage(point,block.defaultBlockState());var id=job.id();var records=job.blocks();
            h.assertTrue(records.size()==1&&records.getFirst().block().equals(key),"The repair owner records the actual aged or waxed block, not an inferred fresh-copper replacement");
            f.origin.setItem(0,new ItemStack(Items.COPPER_BLOCK));f.destination.setItem(0,new ItemStack(Items.COPPER_BLOCK));
            seller.state().golds=100;seller.player.setPos(Vec3.atCenterOf(f.source.terminal()));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold(),wallet=PlayerGuildFunds.balance(seller.player),
                    cash=f.company().cash(),sales=f.company().totalSales(),wages=f.company().totalWages(),gold=f.worker.gold(),
                    outflow=f.state.externalOutflow(),joined=money+wallet;
            f.advance();
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(point).isAir()&&count(f.origin,Items.COPPER_BLOCK)==1&&count(f.destination,Items.COPPER_BLOCK)==1
                    &&f.prepare(point,block.defaultBlockState())==null&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,
                    "Fresh copper at both real inventories cannot satisfy the recorded aged or waxed material, even with available public money");

            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals(key)&&quote.count()==1&&quote.total()==9,
                    "Exactly one actual matching native player item has the original nine-gold funded intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "The original supplier intake transfers that real item and native player payment");
            h.assertTrue(seller.player.getMainHandItem().isEmpty()&&count(f.origin,item)==1&&count(f.origin,Items.COPPER_BLOCK)==1
                    &&f.state.publicBalance(0)==treasury-9&&f.state.totalGold()==money-9&&PlayerGuildFunds.balance(seller.player)==wallet+9
                    &&f.state.externalOutflow()==outflow+9&&f.company().cash()==cash&&f.company().totalSales()==sales
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Nine gold leaves only the original treasury for the actual player item; both unrelated fresh-copper inputs remain intact");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "A stale intake quote cannot sell the already-transferred native item again");

            f.endpoint(f.source,MunicipalRepairSupply.locker(f.source));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker()),"The original repair owner reserves the existing supplier engineer");
            f.duty();var cargo=job.repairCargo();
            h.assertTrue(cargo!=null&&cargo.item().equals(key)&&cargo.cursor()==0&&cargo.carrier().equals(f.worker.id())
                    &&cargo.supplier().equals(f.source.id())&&count(f.origin,item)==0&&count(f.destination,item)==0
                    &&count(f.origin,Items.COPPER_BLOCK)==1&&count(f.destination,Items.COPPER_BLOCK)==1
                    &&f.state.publicBalance(0)==treasury-9&&f.company().cash()==cash&&f.company().totalWages()==wages,
                    "Actual source attendance removes exactly the matching variant into the existing unpaid single-item cargo without an early fee or wage");

            f.reopen();job=f.job(id);
            h.assertTrue(job.blocks().equals(records)&&cargo.equals(job.repairCargo())&&f.worker.id().equals(job.repairWorker())
                    &&f.level.getEntity(f.worker.id())==f.body&&f.level.getBlockEntity(MunicipalRepairSupply.locker(f.source))==f.origin
                    &&f.level.getBlockEntity(MunicipalRepairSupply.locker(f.shop))==f.destination
                    &&count(f.origin,item)==0&&count(f.destination,item)==0&&f.level.getBlockState(point).isAir()
                    &&f.state.publicBalance(0)==treasury-9&&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Native Society save decoding and the exact existing codec retain the same original carrier, variant, record, money and untouched native inventories");

            f.endpoint(f.shop,MunicipalRepairSupply.locker(f.shop));f.duty();
            h.assertTrue(job.repairCargo()==null&&count(f.destination,item)==1&&count(f.origin,item)==0
                    &&count(f.origin,Items.COPPER_BLOCK)==1&&count(f.destination,Items.COPPER_BLOCK)==1
                    &&f.state.publicBalance(0)==treasury-27&&f.company().cash()==cash+18&&f.company().totalSales()==sales+18
                    &&f.company().totalWages()==wages&&f.worker.gold()==gold&&job.cursor()==0&&job.restored()==0
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Actual destination attendance settles only the original eighteen-gold delivery and leaves one exact real repair input");
            f.endpoint(f.shop,point);f.advance();
            long wage=CityLifeState.wage(CityLifeState.Job.ENGINEER);
            h.assertTrue(job.complete()&&job.cursor()==1&&job.restored()==1&&job.repairCargo()==null
                    &&f.level.getBlockState(point).equals(block.defaultBlockState())&&count(f.destination,item)==0&&count(f.origin,item)==0
                    &&count(f.origin,Items.COPPER_BLOCK)==1&&count(f.destination,Items.COPPER_BLOCK)==1
                    &&f.state.publicBalance(0)==treasury-28&&f.company().cash()==cash+19-wage&&f.company().totalSales()==sales+18
                    &&f.company().totalWages()==wages+wage&&f.worker.gold()==gold+wage&&wage==45
                    &&f.state.totalGold()==money-9&&PlayerGuildFunds.balance(seller.player)==wallet+9
                    &&f.state.externalOutflow()==outflow+9&&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "One exact variant repairs the original copper cell for eighteen delivery plus one labor gold, with one ordinary engineer wage and fully joined money");

            f.advance();f.advance();f.duty();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));
            var after=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            f.record(key,job,seller.player,joined);
            h.assertTrue(!after.available()&&seller.player.getMainHandItem().getCount()==1&&job.repairCargo()==null&&job.complete()
                    &&f.level.getBlockState(point).equals(block.defaultBlockState())&&count(f.origin,item)==0&&count(f.destination,item)==0
                    &&count(f.origin,Items.COPPER_BLOCK)==1&&count(f.destination,Items.COPPER_BLOCK)==1
                    &&f.state.publicBalance(0)==treasury-28&&f.company().cash()==cash+19-wage&&f.company().totalSales()==sales+18
                    &&f.company().totalWages()==wages+wage&&f.worker.gold()==gold+wage
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Completed work cannot re-quote, reacquire, charge or pay wages again; both unrelated original fresh-copper items remain native stock");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void matchingAgedStockCannotReplaceOriginalIronOrRedstoneCells(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.unawakened(h)){
            var government=InfrastructureServer.planFor(f.level).orElseThrow().powerFacilities().stream()
                    .filter(x->x.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var targets=List.of(new WrongCell(f.shop,Blocks.IRON_BLOCK,Blocks.EXPOSED_COPPER),
                    new WrongCell(government,Blocks.REDSTONE_BLOCK,Blocks.WAXED_OXIDIZED_COPPER));
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0),cash=f.company().cash(),wages=f.company().totalWages();
            f.origin.setItem(0,new ItemStack(Items.COPPER_BLOCK));
            seller.player.setPos(Vec3.atCenterOf(f.source.terminal()));
            for(var target:targets){
                var point=MunicipalPowerFixtures.cells(target.facility()).stream().filter(c->c.block()==target.original()).findFirst().orElseThrow().position();
                h.assertTrue(ModernFacilityTemplates.block(target.facility(),point.getX(),point.getY(),point.getZ()).is(target.original()),
                        "The exclusion control uses an actual original non-copper utility coordinate");
                var job=f.damage(point,target.changed().defaultBlockState());
                var locker=MunicipalRepairSupply.locker(target.facility());
                f.level.setBlock(locker,ModernFacilityTemplates.block(target.facility(),locker.getX(),locker.getY(),locker.getZ()),18);
                var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
                h.assertTrue(stock!=null&&stock.isEmpty(),"The rejected work has an original native worksite barrel");
                stock.setItem(0,new ItemStack(target.changed().asItem()));
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(target.changed().asItem()));
                Object required=invoke(MunicipalRepairSupply.class,"requiredItem",
                        new Class<?>[]{InfrastructurePlan.Facility.class,BlockPos.class,BlockState.class},target.facility(),point,target.changed().defaultBlockState());
                Object demand=invoke(Class.forName("com.huntersandgates.citylife.CityRepairProcurement"),"destination",
                        new Class<?>[]{ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class},f.level,f.state,job);
                f.advance();
                h.assertTrue(required==null&&demand==null&&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available()
                        &&!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                        &&f.level.getBlockState(point).isAir()&&count(stock,target.changed().asItem())==1
                        &&count(f.origin,Items.COPPER_BLOCK)==1&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money
                        &&f.company().cash()==cash&&f.company().totalWages()==wages
                        &&CityReconstruction.supplyStatus(f.level,f.state,target.facility()).stream().anyMatch(s->s.contains("Repair held")),
                        "Matching aged material and public money cannot convert an original iron or redstone utility cell into copper or authorize intake for that invalid record");
            }
        }h.succeed();
    }

    private record WrongCell(InfrastructurePlan.Facility facility,Block original,Block changed){}
    /** Reuse original fixture admission and cleanup. This wrapper deliberately
     * uses the decoded owner after readback instead of mutating the fixture's
     * final old state or creating a second saved domain. */
    private static final class Fixture implements AutoCloseable{
        final AutoCloseable owner;final NativeSocietyCityLifeGameTests.Fixture original;final GameTestHelper helper;
        final ServerLevel level;CityLifeState state;CityLifeState.Civilian worker;
        final InfrastructurePlan.Facility shop,source;final BarrelBlockEntity origin,destination;final Villager body;final long cycle;
        Fixture(GameTestHelper h)throws Exception{
            helper=h;var type=Class.forName(NativeSocietyMaterialReconstructionGameTests.class.getName()+"$Fixture");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);var fixture=constructor.newInstance(h);
            owner=(AutoCloseable)fixture;original=(NativeSocietyCityLifeGameTests.Fixture)read(fixture,"original");
            level=(ServerLevel)read(fixture,"level");state=(CityLifeState)read(fixture,"state");worker=(CityLifeState.Civilian)read(fixture,"worker");
            shop=(InfrastructurePlan.Facility)read(fixture,"shop");source=(InfrastructurePlan.Facility)read(fixture,"source");
            origin=(BarrelBlockEntity)read(fixture,"origin");destination=(BarrelBlockEntity)read(fixture,"destination");
            body=(Villager)read(fixture,"body");cycle=((Number)read(fixture,"cycle")).longValue();
            var terminal=source.terminal();level.setBlock(terminal,ModernFacilityTemplates.block(source,terminal.getX(),terminal.getY(),terminal.getZ()),18);
        }
        CityLifeState.Business company(){return state.business(source.id());}
        CityLifeState.RepairJob job(UUID id){return state.repairs().stream().filter(j->j.id().equals(id)).findFirst().orElseThrow();}
        CityLifeState.RepairJob damage(BlockPos point,BlockState block){
            level.setBlock(point,block,18);var before=state.repairs().stream().map(CityLifeState.RepairJob::id).collect(Collectors.toSet());
            CityReconstruction.observe(level,List.of(point));var job=state.repairs().stream().filter(j->!before.contains(j.id())).findFirst().orElseThrow();
            level.setBlock(point,Blocks.AIR.defaultBlockState(),18);return job;
        }
        Object prepare(BlockPos point,BlockState block)throws Exception{
            return invoke(MunicipalRepairSupply.class,"prepare",new Class<?>[]{ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,BlockPos.class,BlockState.class},
                    level,state,shop,point,block);
        }
        void advance(){CityReconstruction.advance(level,state,cycle+1,8);}
        void duty()throws Exception{invoke(Class.forName("com.huntersandgates.citylife.CityRepairCrew"),"duty",
                new Class<?>[]{ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class},level,state,worker);}
        void endpoint(InfrastructurePlan.Facility facility,BlockPos point)throws Exception{
            helper.assertTrue(worker.trip()==null,"A declared component endpoint cannot discard an active native trip");
            field(worker,"location",facility.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var standing=point.north(2);level.setBlock(standing.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            level.setBlock(standing,Blocks.AIR.defaultBlockState(),18);level.setBlock(standing.above(),Blocks.AIR.defaultBlockState(),18);
            body.setPos(Vec3.atBottomCenterOf(standing));body.setDeltaMovement(Vec3.ZERO);
        }
        void reopen()throws Exception{
            String before=CityLifeCodec.encode(state);long tick=level.getGameTime(),nativeCycle=CityLifeService.cycle(level.getServer());
            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(original.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(loaded.hg$getServices()!=null&&CityLifeCodec.encode(loaded.hg$getServices().cityLife()).equals(before),
                    "The authoritative native Society payload reads back the exact carried city owner");
            original.carrier.hg$setServices(loaded.hg$getServices());state=CityLifeService.state(level.getServer());worker=state.civilian(body.getUUID());
            helper.assertTrue(state==original.carrier.hg$getServices().cityLife()&&worker!=null&&level.getGameTime()==tick
                    &&CityLifeService.cycle(level.getServer())==nativeCycle,
                    "The one existing native carrier uses the decoded owner without changing either native clock");
        }
        void record(String item,CityLifeState.RepairJob job,net.minecraft.server.level.ServerPlayer seller,long joined)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Declared finite endpoint component and in-process SavedData readback; no walked trip or process restart");
            row.put("item",item);row.put("job",job.id());row.put("records",job.blocks().toString());row.put("cursor",job.cursor());row.put("restored",job.restored());
            row.put("cargo",job.repairCargo());row.put("engineer",worker.id());row.put("same_native_body",level.getEntity(worker.id())==body);
            row.put("native_tick",level.getGameTime());row.put("native_cycle",CityLifeService.cycle(level.getServer()));
            row.put("source_fresh_copper",count(origin,Items.COPPER_BLOCK));row.put("destination_fresh_copper",count(destination,Items.COPPER_BLOCK));
            row.put("intake_gold",9);row.put("delivery_gold",18);row.put("labor_gold",1);row.put("treasury",state.publicBalance(0));
            row.put("provider_cash",company().cash());row.put("provider_sales",company().totalSales());row.put("provider_wages",company().totalWages());
            row.put("worker_gold",worker.gold());row.put("native_player_gold",PlayerGuildFunds.balance(seller));row.put("city_gold",state.totalGold());
            row.put("joined_gold",state.totalGold()+PlayerGuildFunds.balance(seller));row.put("initial_joined_gold",joined);
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("copper-repair-evidence").resolve(item.substring(item.indexOf(':')+1)+".json");
            Files.createDirectories(path.getParent());if(Files.exists(path))throw new IllegalStateException("A copper repair receipt cannot overwrite previous evidence");
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        @Override public void close()throws Exception{owner.close();}
    }
    private static int count(BarrelBlockEntity barrel,Item item){int n=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))n+=barrel.getItem(i).getCount();return n;}
    private static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static Object invoke(Class<?> owner,String name,Class<?>[] parameters,Object...arguments)throws Exception{
        var method=owner.getDeclaredMethod(name,parameters);method.setAccessible(true);return method.invoke(null,arguments);
    }
}
