package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.city.infrastructure.MunicipalTimberYard;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import com.huntersandgates.citylife.MunicipalSupplyIntake;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.count;
import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.field;
import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.read;

/** Finite native endpoint components for the two original workshop assets.
 * Authored damage, exact stock and a positioned NoAI engineer are declared
 * inputs. These cases do not certify natural demand, walking, elapsed native
 * cooking, process restart, or recovery after the source locker is lost. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopAssetRepairGameTests {
    private static final String BATCH="huntersgates_workshop_asset_repair";
    private NativeSocietyWorkshopAssetRepairGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void workshopRepairRejectsForeignNativeSupplyMetadata(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var point=bench(f.source);var locker=MunicipalRepairSupply.locker(f.source);
            var job=damage(f,point);var before=accounts(f);
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE,2));
            var registries=f.level.registryAccess();
            var plain=f.origin.saveWithFullMetadata(registries);
            var locked=plain.copy();locked.putString("Lock","Declared foreign workshop lock");
            var named=plain.copy();named.putString("CustomName","{\"text\":\"Declared foreign workshop stock\"}");
            var loot=plain.copy();loot.remove("Items");
            loot.putString("LootTable","minecraft:chests/simple_dungeon");loot.putLong("LootTableSeed",1337L);
            for(var tag:List.of(locked,named,loot)){
                var foreign=new BarrelBlockEntity(locker,f.level.getBlockState(locker));
                foreign.loadWithComponents(tag,registries);f.level.setBlockEntity(foreign);f.origin=foreign;
                var snapshot=foreign.saveWithoutMetadata(registries);
                h.assertTrue(f.level.getBlockEntity(locker)==foreign
                        &&(snapshot.contains("LootTable")||snapshot.contains("CustomName")||!snapshot.getString("Lock").isEmpty()),
                        "The original workshop locker really contains foreign native metadata");
                f.at(f.source,point);f.advance();f.duty();
                // Never read the loot-backed slots, including in the assertion.
                h.assertTrue(foreign.saveWithoutMetadata(registries).equals(snapshot)
                        &&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                        &&f.level.getBlockState(point).isAir()&&accounts(f).equals(before),
                        "Ordinary workshop demand cannot read, realize, consume or pay for foreign native stock");
            }
            var replacement=new BarrelBlockEntity(locker,f.level.getBlockState(locker));
            replacement.loadWithComponents(plain,registries);f.level.setBlockEntity(replacement);f.origin=replacement;
            f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(point).is(Blocks.CRAFTING_TABLE)
                    &&count(replacement,Items.CRAFTING_TABLE)==1,
                    "The same original plain public stock still supports exactly one paid repair");
            var paid=accounts(f);f.advance();f.duty();
            h.assertTrue(job.complete()&&count(replacement,Items.CRAFTING_TABLE)==1&&accounts(f).equals(paid),
                    "The ordinary repair cannot replay its material or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalOreAndCoalRequireCompleteNativeToolBootstrap(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true,true,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var smelter=com.huntersandgates.city.infrastructure.MunicipalRegionalSmelter.furnace(remote);
            var iron=com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.cells(remote,
                    com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.Resource.IRON);
            var coal=com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.cells(remote,
                    com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.Resource.COAL);
            h.assertTrue(remote.regionalOre()&&remote.regionalSmelting()&&iron.size()==8&&coal.size()==4
                    &&f.plan.withRegionalRecoveryOre()==f.plan,"Frozen bounded new regional ore reserves");
            for(var pos:List.of(locker,station,smelter))
                f.level.setBlock(pos,ModernFacilityTemplates.block(remote,pos.getX(),pos.getY(),pos.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(smelter);
            for(var cell:iron){
                h.assertTrue(ModernFacilityTemplates.block(remote,cell.getX(),cell.getY(),cell.getZ()).is(Blocks.IRON_ORE),"Exact original iron cell");
                f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            }
            for(var cell:coal){
                h.assertTrue(ModernFacilityTemplates.block(remote,cell.getX(),cell.getY(),cell.getZ()).is(Blocks.COAL_ORE),"Exact original coal cell");
                f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            }
            var stones=com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard.cells(remote);
            for(var cell:stones)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            for(var cell:stones.subList(0,3))f.level.setBlock(cell,Blocks.STONE.defaultBlockState(),18);
            f.level.setBlock(iron.get(1),Blocks.IRON_ORE.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.COBBLESTONE,5));stock.setItem(1,new ItemStack(Items.IRON_INGOT,2));
            stock.setItem(2,new ItemStack(Items.STICK,2));
            var worn=new ItemStack(Items.IRON_PICKAXE);worn.setDamageValue(worn.getMaxDamage()-2);stock.setItem(3,worn.copy());
            var job=damage(f,MunicipalOreYard.furnace(f.source));var before=accounts(f);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional clerk");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);
            var supply=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply");
            var task=supply.getDeclaredMethod("oreTask",net.minecraft.server.level.ServerLevel.class,InfrastructurePlan.Facility.class,
                    List.class,net.minecraft.world.item.Item.class);task.setAccessible(true);
            var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            var snapshot=raw.getDeclaredMethod("snapshot",BarrelBlockEntity.class);snapshot.setAccessible(true);
            h.assertTrue(task.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.FURNACE)==null,
                    "Missing actual coal denies speculative iron extraction");
            f.level.setBlock(coal.getFirst(),Blocks.COAL_ORE.defaultBlockState(),18);
            var almostBroken=worn.copy();almostBroken.setDamageValue(almostBroken.getMaxDamage()-1);stock.setItem(3,almostBroken);
            h.assertTrue(task.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.FURNACE)==null,
                    "An insufficient original tool cannot assume its replacement exists");
            stock.setItem(3,worn.copy());
            h.assertTrue(coal.getFirst().equals(task.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.FURNACE)),
                    "Complete actual ore and fuel with exactly sufficient original durability unlock coal first");
            stock.setItem(4,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(task.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.FURNACE)==null,
                    "An adequate existing later-slot tool makes upstream extraction unnecessary");
            stock.setItem(4,ItemStack.EMPTY);
            CityReconstruction.observe(f.level,List.of(iron.get(1),coal.getFirst()));
            h.assertTrue(f.state.repairs().size()==1&&!job.complete(),"Finite ore cells cannot become free repair stock");
            attendRegionalPoint(f,body,coal.getFirst());
            long now=f.level.getGameTime();var server=f.level.getServer();
            for(int n=0;n<80;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.level.getGameTime()==now&&f.level.getBlockState(coal.getFirst()).is(Blocks.COAL_ORE)
                    &&f.level.getBlockState(iron.get(1)).is(Blocks.IRON_ORE)&&ItemStack.matches(stock.getItem(3),worn)
                    &&count(stock,Items.IRON_INGOT)==2&&count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0
                    &&furnace.isEmpty()&&job.cursor()==0&&f.state.parcels().isEmpty()&&accounts(f).equals(before),
                    "Same-tick work cannot mine, smelt, manufacture a tool or pay freight");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalIronSmelterReservesActualRawAndFuelWithoutInstantIngots(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true,true,true);
                var contributor=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var smelter=com.huntersandgates.city.infrastructure.MunicipalRegionalSmelter.furnace(remote);
            h.assertTrue(remote.regionalSmelting()&&remote.regionalForestry()&&f.plan.withRegionalRecoverySmelting()==f.plan,
                    "Only the frozen new regional template owns the smelter");
            var expected=ModernFacilityTemplates.block(remote,smelter.getX(),smelter.getY(),smelter.getZ());
            h.assertTrue(expected.is(Blocks.FURNACE),"Original native furnace cell");
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            f.level.setBlock(smelter,expected,18);
            var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(smelter);
            var cells=com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard.cells(remote);
            for(var cell:cells)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(cells.get(0),Blocks.STONE.defaultBlockState(),18);
            f.level.setBlock(cells.get(1),Blocks.STONE.defaultBlockState(),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var job=damage(f,MunicipalOreYard.furnace(f.source));var before=accounts(f);
            stock.setItem(0,new ItemStack(Items.COBBLESTONE,6));
            stock.setItem(1,new ItemStack(Items.STICK,2));stock.setItem(2,new ItemStack(Items.RAW_IRON,3));
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional employee");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);var server=f.level.getServer();
            contributor.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));contributor.player.setShiftKeyDown(true);
            contributor.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COAL,2));
            long wallet=PlayerGuildFunds.balance(contributor.player);
            f.level.setBlock(cells.get(1),Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==2,"Incomplete downstream stone supply cannot authorize fuel");
            f.level.setBlock(cells.get(1),Blocks.STONE.defaultBlockState(),18);
            f.level.setBlock(smelter,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok(),
                    "Destroyed original smelter cannot request fuel");
            f.level.setBlock(smelter,expected,18);furnace=(FurnaceBlockEntity)f.level.getBlockEntity(smelter);
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==1&&count(stock,Items.COAL)==1
                    &&PlayerGuildFunds.balance(contributor.player)==wallet,"Only one missing ordinary fuel charge enters native stock");
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok(),
                    "Existing complete finite smelting path refuses additional fuel");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(furnace.isEmpty()&&count(stock,Items.RAW_IRON)==3&&count(stock,Items.COAL)==1,
                    "Remote clerk cannot load the actual native machine");
            attendRegionalPoint(f,body,smelter);
            furnace.setItem(0,new ItemStack(Items.RAW_COPPER));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(furnace.getItem(0).is(Items.RAW_COPPER)&&count(stock,Items.COAL)==1&&count(stock,Items.RAW_IRON)==3,
                    "Foreign recipe in the original machine is retained untouched");
            furnace.setItem(0,ItemStack.EMPTY);
            long now=f.level.getGameTime();
            for(int n=0;n<10;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(f.level.getGameTime()==now&&furnace.getItem(0).is(Items.RAW_IRON)&&furnace.getItem(0).getCount()==3
                    &&furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1
                    &&furnace.getItem(2).isEmpty()&&count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0
                    &&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.IRON_PICKAXE)==0&&job.cursor()==0
                    &&f.state.parcels().isEmpty()&&accounts(f).equals(before),
                    "Only real raw and fuel custody moves; same-tick calls cannot create ingots, tools, shipments or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalReplacementPickaxeRequiresCompleteFiniteFurnacePath(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true);
                var contributor=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var cells=com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard.cells(remote);
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            for(var cell:cells)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var point=MunicipalOreYard.furnace(f.source);var job=damage(f,point);var before=accounts(f);
            var worn=new ItemStack(Items.IRON_PICKAXE);worn.setDamageValue(worn.getMaxDamage()-1);
            stock.setItem(0,worn.copy());stock.setItem(1,new ItemStack(Items.COBBLESTONE,6));
            stock.setItem(2,new ItemStack(Items.IRON_INGOT,2));stock.setItem(3,new ItemStack(Items.OAK_LOG));
            f.level.setBlock(cells.get(0),Blocks.STONE.defaultBlockState(),18);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional employee");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);var server=f.level.getServer();
            contributor.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));contributor.player.setShiftKeyDown(true);
            contributor.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_INGOT,2));
            long wallet=PlayerGuildFunds.balance(contributor.player);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==2&&count(stock,Items.IRON_INGOT)==2,
                    "An incomplete original stone stockpile cannot authorize speculative tool inputs");
            f.level.setBlock(cells.get(1),Blocks.STONE.defaultBlockState(),18);
            stock.setItem(4,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==2,
                    "The suitable later-slot pickaxe takes precedence over a needless replacement");
            stock.setItem(4,ItemStack.EMPTY);
            f.level.setBlock(station,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==2,"Missing original station denies tool inputs");
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok()
                    &&contributor.player.getMainHandItem().getCount()==1&&count(stock,Items.IRON_INGOT)==3
                    &&PlayerGuildFunds.balance(contributor.player)==wallet&&accounts(f).equals(before),
                    "Only one actual missing iron ingot completes the entire tool and furnace path");
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(contributor.player,remote.id()).ok(),
                    "A complete existing plan refuses another tool contribution");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.OAK_LOG)==1&&count(stock,Items.OAK_PLANKS)==0,
                    "A remote clerk cannot manufacture a replacement tool");
            attendRegionalPoint(f,body,station);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.OAK_LOG)==0&&count(stock,Items.OAK_PLANKS)==4
                    &&count(stock,Items.IRON_INGOT)==3&&count(stock,Items.IRON_PICKAXE)==1,"First finite native plank batch");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(count(stock,Items.OAK_PLANKS)==2&&count(stock,Items.STICK)==4
                    &&count(stock,Items.IRON_INGOT)==3&&count(stock,Items.IRON_PICKAXE)==1,"Second finite native stick batch");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            h.assertTrue(ItemStack.matches(stock.getItem(0),worn)&&count(stock,Items.IRON_PICKAXE)==2
                    &&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==2&&count(stock,Items.OAK_PLANKS)==2,
                    "Three iron and two sticks make one actual replacement; earlier worn tool remains intact");
            var supply=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply");
            var task=supply.getDeclaredMethod("task",net.minecraft.server.level.ServerLevel.class,InfrastructurePlan.Facility.class,List.class);task.setAccessible(true);
            var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            var snapshot=raw.getDeclaredMethod("snapshot",BarrelBlockEntity.class);snapshot.setAccessible(true);
            h.assertTrue(cells.getFirst().equals(task.invoke(null,f.level,remote,snapshot.invoke(null,stock))),
                    "The newly available adequate later pickaxe unlocks actual stone work");
            attendRegionalPoint(f,body,cells.getFirst());
            long now=f.level.getGameTime();
            for(int n=0;n<20;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+5,8);
            h.assertTrue(f.level.getGameTime()==now&&cells.subList(0,2).stream().allMatch(cell->f.level.getBlockState(cell).is(Blocks.STONE))
                    &&count(stock,Items.COBBLESTONE)==6&&count(stock,Items.FURNACE)==0&&count(stock,Items.IRON_PICKAXE)==2
                    &&ItemStack.matches(stock.getItem(0),worn)&&job.cursor()==0&&f.state.parcels().isEmpty()&&accounts(f).equals(before),
                    "No accelerated mining, extra tools, material replay, freight or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalAxeBootstrapRetainsActualPickaxeAndTheSameFiniteTimberDemand(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true,true,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var stock=prepareTimberPlot(h,f,remote);
            var smelter=com.huntersandgates.city.infrastructure.MunicipalRegionalSmelter.furnace(remote);
            f.level.setBlock(smelter,ModernFacilityTemplates.block(remote,smelter.getX(),smelter.getY(),smelter.getZ()),18);
            for(var resource:com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.Resource.values())
                for(var cell:com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.cells(remote,resource))
                    f.level.setBlock(cell,resource.block.defaultBlockState(),18);
            var root=MunicipalTimberYard.root(remote);f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.OAK_SAPLING));stock.setItem(1,new ItemStack(Items.IRON_INGOT,3));
            stock.setItem(2,new ItemStack(Items.STICK,4));
            var worn=new ItemStack(Items.IRON_PICKAXE);worn.setDamageValue(worn.getMaxDamage()-3);stock.setItem(3,worn.copy());
            var job=damage(f,bench(f.source));
            var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            var snapshot=raw.getDeclaredMethod("snapshot",BarrelBlockEntity.class);snapshot.setAccessible(true);
            var supply=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply");
            var batch=supply.getDeclaredMethod("timberReplacementBatch",net.minecraft.server.level.ServerLevel.class,
                    InfrastructurePlan.Facility.class,List.class,net.minecraft.world.item.Item.class);batch.setAccessible(true);
            h.assertTrue(batch.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.CRAFTING_TABLE)!=null,
                    "The same current missing bench can preserve its last viable mining path before spending actual iron on an axe");
            stock.setItem(4,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(batch.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.CRAFTING_TABLE)==null,
                    "An existing real adequate later pickaxe prevents unnecessary replacement");
            stock.setItem(4,ItemStack.EMPTY);stock.setItem(2,new ItemStack(Items.STICK,3));
            h.assertTrue(batch.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.CRAFTING_TABLE)==null,
                    "Incomplete actual sticks cannot authorize a hypothetical pickaxe followed by an impossible axe");
            stock.setItem(2,new ItemStack(Items.STICK,4));
            var coal=com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.cells(remote,
                    com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.Resource.COAL);
            for(var cell:coal)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(batch.invoke(null,f.level,remote,snapshot.invoke(null,stock),Items.CRAFTING_TABLE)==null,
                    "A missing actual fuel source cannot justify preempting the current axe with an incomplete replacement path");
            for(var cell:coal)f.level.setBlock(cell,Blocks.COAL_ORE.defaultBlockState(),18);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Declared original component clerk");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);var before=accounts(f);
            // The current final product is a hand-crafted table, but this
            // intermediate pickaxe still requires the original 3x3 bench.
            // Close enough to the locker, outside the existing six-block
            // native bench attendance radius; no production limit changes.
            attendRegionalPoint(f,body,MunicipalRepairSupply.locker(remote).west(2));
            com.huntersandgates.citylife.CityFreightService.advance(f.level.getServer(),f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.IRON_INGOT)==3&&count(stock,Items.IRON_PICKAXE)==1,
                    "Locker attendance cannot counterfeit a native 3x3 pickaxe recipe");
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            attendRegionalPoint(f,body,station);
            com.huntersandgates.citylife.CityFreightService.advance(f.level.getServer(),f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.IRON_PICKAXE)==2&&ItemStack.matches(stock.getItem(3),worn)
                            &&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==2&&count(stock,Items.IRON_AXE)==0
                            &&count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0&&job.cursor()==0
                            &&f.state.parcels().isEmpty()&&accounts(f).equals(before),
                    "Only the first actual pickaxe recipe commits; the same demand must still physically mine, cook and craft its axe without invented inputs or payments");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalForestryPlantsRealSeedAndReusesNativeToolAndAttendance(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();
            var root=MunicipalTimberYard.root(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var cap=root.above(MunicipalTimberYard.CAP-1);
            h.assertTrue(remote.regionalForestry()&&remote.regionalExtraction()&&remote.regionalManufacturing()
                    &&!remote.municipalPowerPilot()&&f.plan.withRegionalRecoveryForestry()==f.plan
                    &&ModernFacilityTemplates.block(remote,cap.getX(),cap.getY()+2,cap.getZ()).isAir(),
                    "Fresh-only regional greenhouse has daylight access above its cap");
            var stock=prepareTimberPlot(h,f,remote);var job=damage(f,bench(f.source));var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.OAK_SAPLING));stock.setItem(1,new ItemStack(Items.IRON_INGOT,3));
            stock.setItem(2,new ItemStack(Items.STICK,2));
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional employee");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);var server=f.level.getServer();
            attendRegionalPoint(f,body,station);
            f.level.setBlock(cap,Blocks.AIR.defaultBlockState(),18);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.IRON_AXE)==0&&count(stock,Items.IRON_INGOT)==3
                    &&count(stock,Items.OAK_SAPLING)==1&&f.level.getBlockState(root).isAir(),
                    "A damaged cap refuses even a feasible replacement tool");
            f.level.setBlock(cap,ModernFacilityTemplates.block(remote,cap.getX(),cap.getY(),cap.getZ()),18);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.IRON_AXE)==1&&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==0
                    &&count(stock,Items.OAK_SAPLING)==1&&f.level.getBlockState(root).isAir(),
                    "The attending clerk consumes the native axe recipe without planting remotely");
            attendRegionalPoint(f,body,root);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(f.level.getBlockState(root).is(Blocks.OAK_SAPLING)&&count(stock,Items.OAK_SAPLING)==0
                    &&count(stock,Items.OAK_LOG)==0&&count(stock,Items.CRAFTING_TABLE)==0,
                    "Native planting consumes exactly one held seed; no instant tree or output");
            CityReconstruction.observe(f.level,List.of(root,root));
            h.assertTrue(f.state.repairs().size()==1&&!job.complete(),"Regional saplings are resources, not reconstructable building cells");
            // Declare a real grown log for the negative attendance component;
            // this does not claim that native growth elapsed in this fixture.
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            long now=f.level.getGameTime();
            for(int n=0;n<80;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            h.assertTrue(f.level.getGameTime()==now&&f.level.getBlockState(root).is(Blocks.OAK_LOG)
                    &&count(stock,Items.OAK_LOG)==0&&count(stock,Items.CRAFTING_TABLE)==0
                    &&accounts(f).equals(before)&&f.state.parcels().isEmpty()&&job.cursor()==0,
                    "Repeated same-tick work cannot mint wood, finish hardware, advance repairs or pay freight");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalStoneStockpileRequiresFiniteSupplyAndElapsedAttendance(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var cells=com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard.cells(remote);
            h.assertTrue(remote.regionalExtraction()&&remote.regionalManufacturing()&&cells.size()==16
                    &&f.plan.withRegionalRecoveryExtraction()==f.plan&&!remote.regionalForestry()&&!remote.municipalPowerPilot(),"Exact bounded fresh regional stockpile; old v9 does not receive a greenhouse");
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            for(var cell:cells){h.assertTrue(ModernFacilityTemplates.block(remote,cell.getX(),cell.getY(),cell.getZ()).is(Blocks.STONE),"Original finite stone cell");f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);}
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);var point=MunicipalOreYard.furnace(f.source);
            var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing employee");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);var cell=cells.getFirst();
            f.level.setBlock(cell,Blocks.STONE.defaultBlockState(),18);attendRegionalPoint(f,body,cell);
            stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));
            var supply=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply");
            var task=supply.getDeclaredMethod("task",net.minecraft.server.level.ServerLevel.class,InfrastructurePlan.Facility.class,List.class);task.setAccessible(true);
            var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            var snapshot=raw.getDeclaredMethod("snapshot",BarrelBlockEntity.class);snapshot.setAccessible(true);
            h.assertTrue(task.invoke(null,f.level,remote,snapshot.invoke(null,stock))==null,"One stone cannot authorize speculative incomplete furnace mining");
            stock.setItem(1,new ItemStack(Items.COBBLESTONE,7));
            var named=new ItemStack(Items.IRON_PICKAXE);named.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign tool"));stock.setItem(0,named);
            h.assertTrue(task.invoke(null,f.level,remote,snapshot.invoke(null,stock))==null,"Modified tool is refused");
            stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(cell.equals(task.invoke(null,f.level,remote,snapshot.invoke(null,stock))),"Complete remaining native shortage admits exactly one original stone");
            CityReconstruction.observe(f.level,List.of(cell,cell));
            h.assertTrue(f.state.repairs().size()==1&&!job.complete(),"Stockpile stone is never reconstructable building material");
            long now=f.level.getGameTime();
            for(int n=0;n<80;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.level.getGameTime()==now&&f.level.getBlockState(cell).is(Blocks.STONE)
                    &&stock.getItem(0).getDamageValue()==0&&count(stock,Items.COBBLESTONE)==7
                    &&count(stock,Items.FURNACE)==0&&accounts(f).equals(before)&&f.state.parcels().isEmpty(),
                    "Same-tick calls cannot extract stone, wear tools, make hardware or pay freight");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalFurnaceRecipeRequiresVersionedIntactNativeStation(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true);
                var seller=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            h.assertTrue(remote.regionalManufacturing()&&!remote.municipalPowerPilot()
                    &&ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()).is(Blocks.CRAFTING_TABLE)
                    &&f.plan.withRegionalRecoveryManufacturing()==f.plan,"A new frozen policy owns the native bench without changing utility enrollment");
            var point=MunicipalOreYard.furnace(f.source);var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,Blocks.AIR.defaultBlockState(),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional employee");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));seller.player.setShiftKeyDown(true);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE,9));
            long wallet=PlayerGuildFunds.balance(seller.player);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==9&&stock.isEmpty(),"Destroyed original station refuses raw intake");
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(stock,Items.COBBLESTONE)==8
                    &&PlayerGuildFunds.balance(seller.player)==wallet&&accounts(f).equals(before),"Only the minimum eight actual stones enter stock");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.COBBLESTONE)==8&&count(stock,Items.FURNACE)==0,"Remote clerk cannot manufacture");
            attendRegionalPoint(f,body,station);
            f.level.setBlock(station,Blocks.AIR.defaultBlockState(),18);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.COBBLESTONE)==8&&count(stock,Items.FURNACE)==0,"Missing workbench cannot run a 3x3 recipe");
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(count(stock,Items.COBBLESTONE)==0&&count(stock,Items.FURNACE)==1&&job.cursor()==0
                    &&accounts(f).equals(before),"One attended exact native furnace recipe consumes eight cobblestone");
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/regional_crafted_furnace",remote.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,9,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(parcel.municipalPublicSupply()&&parcel.origin().equals(remote.id())&&stock.isEmpty(),"Real produced furnace enters original public escrow");
            transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+5,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&count(f.origin,Items.FURNACE)==1
                    &&f.state.publicBalance(0)==before.treasury()-9,"Matching arrival settles once");
            var paid=accounts(f);job=f.checkpoint(job);f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,paid,1);
            h.assertTrue(count(f.origin,Items.FURNACE)==0&&stock.isEmpty(),"Native repair consumes actual delivered item");
        }h.succeed();
    }

    /** Declared endpoint stock and registered routes exercise demand arbitration.
     * No physical movement, arrival or elapsed production is asserted here. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalLeatherFreightPrefersOnlyDeliverableFinishedStock(GameTestHelper h)throws Exception{
        for(boolean directFinishedRoute:List.of(true,false)){
            try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true)){
                author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
                var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
                var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
                prepareTerminalBoundary(h,f);var job=damage(f,f.source.terminal());var before=accounts(f);
                for(var pos:List.of(locker,station))
                    f.level.setBlock(pos,ModernFacilityTemplates.block(remote,pos.getX(),pos.getY(),pos.getZ()),18);
                var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
                stock.setItem(0,new ItemStack(Items.OAK_PLANKS,9));stock.setItem(1,new ItemStack(Items.SUGAR_CANE,9));
                f.destination.setItem(0,new ItemStack(Items.LEATHER,5));f.destination.setItem(1,new ItemStack(Items.LECTERN));
                var server=f.level.getServer();var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
                transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/municipal_finished_return",remote.id(),f.source.id(),
                        com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,13,1,1,
                        com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
                com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
                h.assertTrue(f.state.parcels().isEmpty()&&count(f.destination,Items.LEATHER)==5
                        &&count(f.destination,Items.LECTERN)==1&&count(stock,Items.LEATHER)==0&&accounts(f).equals(before),
                        "Missing incoming route cannot consume public stock or charge a speculative fare");
                transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/municipal_leather_fallback",f.civic.id(),remote.id(),
                        com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,9,1,1,
                        com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
                if(directFinishedRoute)
                    transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/municipal_finished_priority",f.civic.id(),f.source.id(),
                            com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,7,1,1,
                            com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
                var quote=com.huntersandgates.transport.service.TransportService.quote(server,f.civic.id(),f.source.id(),100,
                        java.util.EnumSet.of(com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD));
                h.assertTrue(quote.available()&&quote.legs().size()==(directFinishedRoute?1:2),
                        "Declared finished-stock service is direct only in the priority control; the fallback has two legs");
                com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
                com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
                h.assertTrue(f.state.parcels().size()==1,
                        directFinishedRoute?"Ready direct finished stock retains priority":"An unavailable direct finished-stock route must not suppress feasible leather freight");
                var parcel=f.state.parcels().iterator().next();var trip=transport.trip(parcel.trip());
                int fare=directFinishedRoute?7:9;
                h.assertTrue(parcel.municipalPublicSupply()&&parcel.municipalRegionalLeather()!=directFinishedRoute
                        &&parcel.origin().equals(f.civic.id())&&parcel.destination().equals(directFinishedRoute?f.source.id():remote.id())
                        &&trip!=null&&trip.paid()==fare&&f.state.publicBalance(0)==before.treasury()-fare
                        &&count(f.destination,Items.LEATHER)==(directFinishedRoute?5:2)
                        &&count(f.destination,Items.LECTERN)==(directFinishedRoute?0:1)
                        &&count(stock,Items.LEATHER)==0&&count(stock,Items.OAK_PLANKS)==9&&count(stock,Items.SUGAR_CANE)==9
                        &&job.cursor()==0&&!job.complete(),
                        "One original paid public parcel debits only its exact native stock; the unrelated lectern and unfinished repair remain intact");
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalLeatherFreightMovesOnlyExactRealPublicBookInputs(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var point=f.source.terminal();prepareTerminalBoundary(h,f);var job=damage(f,point);var before=accounts(f);
            for(var pos:List.of(locker,station))
                f.level.setBlock(pos,ModernFacilityTemplates.block(remote,pos.getX(),pos.getY(),pos.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            stock.setItem(0,new ItemStack(Items.OAK_PLANKS,9));
            var server=f.level.getServer();var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/municipal_leather",f.civic.id(),remote.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,9,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
            f.destination.setItem(0,new ItemStack(Items.LEATHER,5));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&f.destination.getItem(0).getCount()==5&&accounts(f).equals(before),
                    "Missing actual paper ingredients cannot authorize paid speculative leather freight");
            stock.setItem(1,new ItemStack(Items.SUGAR_CANE,9));
            var modified=new ItemStack(Items.LEATHER,5);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign leather"));
            f.destination.setItem(0,modified);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&ItemStack.matches(f.destination.getItem(0),modified)&&accounts(f).equals(before),
                    "Modified public stock does not authorize paid freight");
            f.destination.setItem(0,new ItemStack(Items.LEATHER,2));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&f.destination.getItem(0).getCount()==2,"Incomplete single source does not dispatch");
            f.destination.setItem(0,new ItemStack(Items.LEATHER,5));
            var owner=f.state.property(f.civic.id());field(owner,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&f.destination.getItem(0).getCount()==5,"Locked source is not public cargo");
            field(owner,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(f.state.parcels().size()==1&&parcel.municipalPublicSupply()&&parcel.municipalRegionalLeather()
                    &&parcel.origin().equals(f.civic.id())&&parcel.destination().equals(remote.id())
                    &&trip.paid()==9&&f.state.publicBalance(0)==before.treasury()-9
                    &&count(f.destination,Items.LEATHER)==2&&count(stock,Items.LEATHER)==0,
                    "One real exact three-leather parcel with the original paid public trip");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.parcel(parcel.id()).municipalRegionalLeather()
                    &&decoded.parcel(parcel.id()).trip().equals(trip.id()),"The same original parcel and raw destination survive decoding");
            var targetOwner=f.state.property(remote.id());field(targetOwner,"locked",true);
            transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.READY&&count(stock,Items.LEATHER)==0,"Locked receiver retains actual parcel custody");
            field(targetOwner,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&transport.trip(trip.id())==null
                    &&count(stock,Items.LEATHER)==3&&count(f.destination,Items.LEATHER)==2&&job.cursor()==0
                    &&f.state.publicBalance(0)==before.treasury()-9,"Native receiver obtains actual leather once without an extra sale or work fee");
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing clerk");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);attendRegionalPoint(f,body,station);
            var afterFreight=accounts(f);
            for(int n=0;n<12;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4+n,8);
            h.assertTrue(count(stock,Items.LECTERN)==1&&count(stock,Items.LEATHER)==0&&count(stock,Items.SUGAR_CANE)==0
                    &&count(stock,Items.OAK_SLAB)==2&&count(f.destination,Items.LEATHER)==2
                    &&accounts(f).equals(afterFreight)&&job.cursor()==0,"The same finite delivered leather becomes one actual lectern");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalCaneUsesNativeRootsAndHarvestsOnlyGrownUpperStalks(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true,true,true,true,true,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var roots=com.huntersandgates.city.infrastructure.MunicipalRegionalCaneYard.roots(remote);
            h.assertTrue(remote.regionalCane()&&remote.regionalOre()&&roots.size()==3&&f.plan.withRegionalRecoveryCane()==f.plan,
                    "Fresh bounded regional cultivation policy");
            for(var pos:List.of(locker,station))
                f.level.setBlock(pos,ModernFacilityTemplates.block(remote,pos.getX(),pos.getY(),pos.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            for(var root:roots){
                var water=com.huntersandgates.city.infrastructure.MunicipalRegionalCaneYard.water(root);
                h.assertTrue(ModernFacilityTemplates.block(remote,root.getX(),root.getY(),root.getZ()).is(Blocks.SUGAR_CANE)
                        &&ModernFacilityTemplates.block(remote,root.getX(),root.getY()+1,root.getZ()).isAir()
                        &&ModernFacilityTemplates.block(remote,water.getX(),water.getY(),water.getZ()).is(Blocks.WATER),
                        "Only one original stem is authored; upper stalks must grow");
                f.level.setBlock(root.below(),Blocks.DIRT.defaultBlockState(),18);
                f.level.setBlock(water,Blocks.AIR.defaultBlockState(),18);
                for(int y=0;y<=3;y++)f.level.setBlock(root.above(y),Blocks.AIR.defaultBlockState(),18);
            }
            var root=roots.getFirst();var water=com.huntersandgates.city.infrastructure.MunicipalRegionalCaneYard.water(root);
            stock.setItem(0,new ItemStack(Items.SUGAR_CANE,8));stock.setItem(1,new ItemStack(Items.LEATHER,3));
            stock.setItem(2,new ItemStack(Items.OAK_PLANKS,9));
            var point=f.source.terminal();prepareTerminalBoundary(h,f);
            var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional worker");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);attendRegionalPoint(f,body,root);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.level.getBlockState(root).isAir()&&count(stock,Items.SUGAR_CANE)==8,
                    "Dry original plot cannot consume a seed");
            f.level.setBlock(water,Blocks.WATER.defaultBlockState(),18);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(f.level.getBlockState(root).is(Blocks.SUGAR_CANE)&&count(stock,Items.SUGAR_CANE)==7,
                    "One actual held cane restores a lost irrigated base");
            long now=f.level.getGameTime();
            for(int n=0;n<20;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(f.level.getGameTime()==now&&f.level.getBlockState(root.above()).isAir()
                    &&count(stock,Items.SUGAR_CANE)==7&&count(stock,Items.PAPER)==0,"Repeated work cannot create upper growth");
            // Declared native mature stalks isolate the harvest endpoint;
            // this fixture does not claim that random growth elapsed.
            f.level.setBlock(root.above(),Blocks.SUGAR_CANE.defaultBlockState(),18);
            f.level.setBlock(root.above(2),Blocks.SUGAR_CANE.defaultBlockState(),18);
            CityReconstruction.observe(f.level,List.of(root,root.above(),root.above(2)));
            h.assertTrue(f.state.repairs().size()==1,"Cane is native resource stock, never a paid building repair");
            field(clerk,"routine",CityLifeState.Routine.HOME);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            h.assertTrue(count(stock,Items.SUGAR_CANE)==7&&f.level.getBlockState(root.above(2)).is(Blocks.SUGAR_CANE),
                    "Off-duty staff cannot harvest");
            field(clerk,"routine",CityLifeState.Routine.WORKING);
            attendRegionalPoint(f,body,root);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+5,8);
            h.assertTrue(count(stock,Items.SUGAR_CANE)==8&&f.level.getBlockState(root.above(2)).isAir()
                    &&f.level.getBlockState(root.above()).is(Blocks.SUGAR_CANE)&&f.level.getBlockState(root).is(Blocks.SUGAR_CANE),
                    "Only the real top stalk is harvested");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+6,8);
            h.assertTrue(count(stock,Items.SUGAR_CANE)==9&&f.level.getBlockState(root.above()).isAir()
                    &&f.level.getBlockState(root).is(Blocks.SUGAR_CANE),"Second real harvest preserves renewable root");
            attendRegionalPoint(f,body,station);
            for(int n=0;n<12;n++)com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+7+n,8);
            h.assertTrue(count(stock,Items.LECTERN)==1&&count(stock,Items.SUGAR_CANE)==0&&count(stock,Items.LEATHER)==0
                    &&count(stock,Items.OAK_SLAB)==2&&f.level.getBlockState(root).is(Blocks.SUGAR_CANE)
                    &&job.cursor()==0&&f.state.parcels().isEmpty()&&accounts(f).equals(before),
                    "Only the native harvested cane and actual remaining ingredients become one lectern");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalPaperAndBooksUseActualFiniteLecternIngredients(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true);
                var seller=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var point=f.source.terminal();prepareTerminalBoundary(h,f);
            var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing regional clerk");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);attendRegionalPoint(f,body,station);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));seller.player.setShiftKeyDown(true);
            long wallet=PlayerGuildFunds.balance(seller.player);
            var modified=new ItemStack(Items.SUGAR_CANE,9);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign paper inputs"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,modified);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&ItemStack.matches(seller.player.getMainHandItem(),modified)&&stock.isEmpty(),"Modified cane cannot enter public native stock");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SUGAR_CANE,8));
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&stock.isEmpty()&&seller.player.getMainHandItem().getCount()==8,"Incomplete staged cane quantity is not accepted");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SUGAR_CANE,10));
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&count(stock,Items.SUGAR_CANE)==9&&seller.player.getMainHandItem().getCount()==1,
                    "One bounded lectern admits exactly nine real cane, not a general stockpile");
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok(),
                    "Already supplied cane cannot be contributed twice");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.SUGAR_CANE)==9&&count(stock,Items.PAPER)==0&&count(stock,Items.BOOK)==0,
                    "Detached staged feasibility cannot create paper while the actual complete path is missing");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LEATHER,2));
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==2,"Partial leather stage is refused");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LEATHER,4));
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&count(stock,Items.LEATHER)==3&&seller.player.getMainHandItem().getCount()==1,"Exact real three-leather stage");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.PAPER)==0&&count(stock,Items.BOOK)==0,"Missing actual wood still holds every batch");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_PLANKS,10));
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&count(stock,Items.OAK_PLANKS)==9&&seller.player.getMainHandItem().getCount()==1,
                    "The complete real native path admits exactly nine planks");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(count(stock,Items.OAK_SLAB)==6&&count(stock,Items.OAK_PLANKS)==6
                    &&count(stock,Items.SUGAR_CANE)==9,"First exact native slab recipe");
            for(int book=0;book<3;book++){
                com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4+2*book,8);
                h.assertTrue(count(stock,Items.PAPER)==3&&count(stock,Items.SUGAR_CANE)==6-3*book
                        &&count(stock,Items.BOOK)==book&&count(stock,Items.LEATHER)==3-book,
                        "Each native paper batch consumes three actual cane");
                com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+5+2*book,8);
                h.assertTrue(count(stock,Items.PAPER)==0&&count(stock,Items.BOOK)==book+1
                        &&count(stock,Items.LEATHER)==2-book,"Each native book consumes three paper and one leather");
            }
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+10,8);
            h.assertTrue(count(stock,Items.BOOKSHELF)==1&&count(stock,Items.BOOK)==0
                    &&count(stock,Items.OAK_PLANKS)==0,"Three real books and six planks make one bookshelf");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+11,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+12,8);
            h.assertTrue(count(stock,Items.LECTERN)==1&&count(stock,Items.OAK_SLAB)==2&&count(stock,Items.BOOKSHELF)==0
                    &&count(stock,Items.LEATHER)==0&&count(stock,Items.PAPER)==0&&count(stock,Items.SUGAR_CANE)==0
                    &&job.cursor()==0&&f.state.parcels().isEmpty()&&PlayerGuildFunds.balance(seller.player)==wallet&&accounts(f).equals(before),
                    "One complete native lectern and two surplus slabs; no payment, shipment, or material replay");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalLecternManufactureRequiresCompleteFiniteRecipePath(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true,true);
                var seller=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var locker=MunicipalRepairSupply.locker(remote);
            var station=new BlockPos(remote.footprint().minX()+8,remote.groundY()+1,remote.footprint().maxZ()-4);
            var point=f.source.terminal();prepareTerminalBoundary(h,f);
            var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            f.level.setBlock(locker,ModernFacilityTemplates.block(remote,locker.getX(),locker.getY(),locker.getZ()),18);
            f.level.setBlock(station,ModernFacilityTemplates.block(remote,station.getX(),station.getY(),station.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id()),"Existing clerk");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);attendRegionalPoint(f,body,station);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));seller.player.setShiftKeyDown(true);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_PLANKS,10));
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==10&&stock.isEmpty(),"Wood alone cannot complete the mixed lectern path");
            stock.setItem(0,new ItemStack(Items.BOOK,3));
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(stock,Items.OAK_PLANKS)==9,"Exactly nine ordinary planks complete the detached path");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.OAK_PLANKS)==6&&count(stock,Items.OAK_SLAB)==6&&count(stock,Items.BOOK)==3,
                    "First actual native slab batch");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.OAK_PLANKS)==0&&count(stock,Items.BOOK)==0&&count(stock,Items.BOOKSHELF)==1
                    &&count(stock,Items.OAK_SLAB)==6,"Second native bookshelf batch");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(count(stock,Items.BOOKSHELF)==0&&count(stock,Items.OAK_SLAB)==2&&count(stock,Items.LECTERN)==1
                    &&job.cursor()==0&&accounts(f).equals(before),"One lectern, two genuine surplus slabs, no new payment");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            h.assertTrue(count(stock,Items.LECTERN)==1&&count(stock,Items.OAK_SLAB)==2,"Finished regional stock prevents duplicate manufacture");
        }h.succeed();
    }

    private static net.minecraft.world.entity.npc.Villager regionalClerkBody(GameTestHelper h,
            NativeSocietyMunicipalWaterReturnGameTests.Fixture f,CityLifeState.Civilian clerk,InfrastructurePlan.Facility remote){
        // Declared component employee, not an autonomous employment proof.
        // Its original employer must actually transfer the existing salary.
        long cycle=CityLifeService.cycle(f.level.getServer()),total=f.state.totalGold();
        try{
            var donor=Class.forName("com.huntersandgates.citylife.MunicipalRegionalProduction").getDeclaredMethod("donor",
                    net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,CityLifeState.Civilian.class);
            donor.setAccessible(true);
            h.assertTrue(!f.state.hasFundedWork(clerk.id(),cycle)&&donor.invoke(null,f.level,f.state,f.plan,clerk)==null,
                    "A working but unpaid original employee cannot mine or manufacture");
            h.assertTrue(f.state.payWork(clerk.id(),cycle)&&f.state.hasFundedWork(clerk.id(),cycle)
                            &&f.state.totalGold()==total&&remote.equals(donor.invoke(null,f.level,f.state,f.plan,clerk)),
                    "The original employer funds this same component clerk exactly once before production");
        }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        var body=net.minecraft.world.entity.EntityType.VILLAGER.create(f.level);
        h.assertTrue(body!=null,"Actual regional employee body");
        body.setUUID(clerk.id());body.setNoAi(true);body.setNoGravity(true);
        body.getPersistentData().putBoolean(com.huntersandgates.citylife.CityLifeService.CIVILIAN_TAG,true);
        body.setPos(Vec3.atBottomCenterOf(remote.entrance().offset(100,0,0)));
        h.assertTrue(f.level.addFreshEntity(body),"Existing regional employee body published");
        return body;
    }

    private static void attendRegionalPoint(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,
            net.minecraft.world.entity.npc.Villager body,BlockPos point){
        var stand=point.north(2);
        f.level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
        for(int y=0;y<2;y++)for(int z=0;z<2;z++)f.level.setBlock(stand.offset(0,y,z),Blocks.AIR.defaultBlockState(),18);
        body.setPos(Vec3.atBottomCenterOf(stand));
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalReserveCraftsFiniteContributedBenchWithAttendedClerk(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true);
                var seller=TestHunters.unawakened(h)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var position=MunicipalRepairSupply.locker(remote);
            var point=bench(f.source);var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            f.level.setBlock(position,ModernFacilityTemplates.block(remote,position.getX(),position.getY(),position.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(position);
            var clerk=f.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT
                    &&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(clerk.id(),remote.id())&&clerk.job()==CityLifeState.Job.CLERK,
                    "Existing government clerk, not a generated engineer or separate worker");
            field(clerk,"location",remote.id());field(clerk,"routine",CityLifeState.Routine.WORKING);
            var body=regionalClerkBody(h,f,clerk,remote);
            seller.player.setPos(Vec3.atBottomCenterOf(position.north(2)));seller.player.setShiftKeyDown(true);
            long wallet=PlayerGuildFunds.balance(seller.player);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_PLANKS,3));
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==3&&stock.isEmpty(),"Incomplete inputs cannot enter the reserve");
            var modified=new ItemStack(Items.OAK_LOG);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign log"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,modified);
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&ItemStack.matches(seller.player.getMainHandItem(),modified)&&stock.isEmpty(),"Modified raw stock is refused");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_LOG,2));
            h.assertTrue(com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(stock,Items.OAK_LOG)==1
                    &&PlayerGuildFunds.balance(seller.player)==wallet&&accounts(f).equals(before),"Exact voluntary raw contribution, no payment");
            h.assertTrue(!com.huntersandgates.citylife.MunicipalRegionalProduction.contribute(seller.player,remote.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1,"Complete recipe refuses a second contribution");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.OAK_LOG)==1&&count(stock,Items.OAK_PLANKS)==0,"Remote employee does not craft");
            var stand=position.north(2);
            f.level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            for(int y=0;y<2;y++)for(int z=0;z<2;z++)f.level.setBlock(stand.offset(0,y,z),Blocks.AIR.defaultBlockState(),18);
            body.setPos(Vec3.atBottomCenterOf(stand));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(count(stock,Items.OAK_LOG)==0&&count(stock,Items.OAK_PLANKS)==4&&count(stock,Items.CRAFTING_TABLE)==0,
                    "First attended native batch converts the actual log");
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(count(stock,Items.OAK_PLANKS)==0&&count(stock,Items.CRAFTING_TABLE)==1
                    &&job.cursor()==0&&accounts(f).equals(before),"Second batch consumes four real planks and makes one replacement");
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            transport.register(new com.huntersandgates.transport.service.TransportState.Route("fixture/regional_crafted_bench",remote.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,9,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of()));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(parcel.municipalPublicSupply()&&parcel.origin().equals(remote.id())&&count(stock,Items.CRAFTING_TABLE)==0
                    &&f.state.publicBalance(0)==before.treasury()-9,"The existing public freight owns the actual crafted item and fare");
            transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+4,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&count(f.origin,Items.CRAFTING_TABLE)==1
                    &&stock.isEmpty(),"Exact regional delivery consumes the finite produced stock");
            var paid=accounts(f);job=f.checkpoint(job);f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,paid,1);
            h.assertTrue(stock.isEmpty()&&count(f.origin,Items.CRAFTING_TABLE)==0,"No recurring stock seed or material replay");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void regionalPublicReserveSuppliesOnlyEnrolledNativeIntercityStock(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,false,true)){
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());
            var remote=f.plan.regionalRecoveryDonors().getFirst();var position=MunicipalRepairSupply.locker(remote);
            var point=bench(f.source);var job=damage(f,point);var before=accounts(f);var server=f.level.getServer();
            h.assertTrue(remote.cityId()!=f.source.cityId()&&remote.countryId()==f.source.countryId()
                    &&!remote.municipalPowerPilot()&&!remote.municipalMaterialRepairPilot()
                    &&f.plan.municipalFreightOrigin(remote)&&f.plan.withRegionalRecoveryDonors()==f.plan
                    &&!remote.regionalManufacturing()&&f.plan.withRegionalRecoveryManufacturing()==f.plan,
                    "Regional stock is separately enrolled without a second utility cohort");
            h.assertTrue(ModernFacilityTemplates.block(remote,position.getX(),position.getY(),position.getZ()).is(Blocks.BARREL),
                    "The saved regional template owns a distinct native reserve cell");
            f.level.setBlock(position,ModernFacilityTemplates.block(remote,position.getX(),position.getY(),position.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(position);
            h.assertTrue(stock!=null&&stock.isEmpty(),"Declared endpoint fixture has an empty actual native locker");
            stock.setItem(0,new ItemStack(Items.CRAFTING_TABLE,2));
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            var route=new com.huntersandgates.transport.service.TransportState.Route("fixture/regional_municipal_freight",remote.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,512,9,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of());
            transport.register(route);
            var owner=f.state.property(remote.id());field(owner,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&stock.getItem(0).getCount()==2&&accounts(f).equals(before),
                    "A locked regional public stock owner cannot initiate a shipment");
            field(owner,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(parcel.municipalPublicSupply()&&parcel.origin().equals(remote.id())&&trip.paid()==9
                    &&f.state.publicBalance(0)==before.treasury()-9&&stock.getItem(0).getCount()==1
                    &&count(f.origin,Items.CRAFTING_TABLE)==0,"One finite intercity item and actual treasury fare own the parcel");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.parcel(parcel.id()).municipalPublicSupply()&&decoded.parcel(parcel.id()).origin().equals(remote.id())
                    &&decoded.property(remote.id()).city()==remote.cityId(),"Original city identities and public cargo survive decoding");
            transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&transport.trip(trip.id())==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&stock.getItem(0).getCount()==1&&job.cursor()==0,
                    "Only the matching arrived parcel moves one regional item into workshop stock");
            var afterFreight=accounts(f);job=f.checkpoint(job);f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,afterFreight,1);
            h.assertTrue(stock.getItem(0).getCount()==1&&count(f.origin,Items.CRAFTING_TABLE)==0,"Original paid repair consumes one delivered item without reseeding the remote locker");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void publicFreightFundsOneFiniteWorkshopReplacement(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var point=bench(f.source);var job=damage(f,point);var before=accounts(f);
            var server=f.level.getServer();
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            var route=new com.huntersandgates.transport.service.TransportState.Route("fixture/public_municipal_freight",f.civic.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,96,7,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of());
            transport.register(route);
            var named=new ItemStack(Items.CRAFTING_TABLE);named.set(DataComponents.CUSTOM_NAME,Component.literal("Foreign reserve"));
            f.destination.setItem(0,named);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&accounts(f).equals(before)&&ItemStack.matches(f.destination.getItem(0),named),
                    "Modified public inventory does not fund a shipment");
            f.destination.setItem(1,new ItemStack(Items.CRAFTING_TABLE,2));
            var property=f.state.property(f.civic.id());field(property,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcels().isEmpty()&&accounts(f).equals(before),"Locked donor does not fund freight");
            field(property,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(f.state.parcels().size()==1&&parcel.municipalPublicSupply()&&trip.actor().kind()==com.huntersandgates.transport.service.TransportState.ActorKind.PUBLIC
                    &&trip.paid()==7&&f.state.publicBalance(0)==before.treasury()-7
                    &&f.destination.getItem(1).getCount()==1&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&com.huntersandgates.citylife.CityFreightService.carriesParcel(server,trip),
                    "One genuine public item and original paid freight owner; no duplicate dispatch");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.parcel(parcel.id()).municipalPublicSupply()&&decoded.parcel(parcel.id()).trip().equals(trip.id()),"Exact public ownership survives decoding");
            transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            var destination=f.state.property(f.source.id());field(destination,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.READY&&count(f.origin,Items.CRAFTING_TABLE)==0,"Arrived cargo waits for safe public receiving stock");
            field(destination,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&transport.trip(trip.id())==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&f.destination.getItem(1).getCount()==1
                    &&ItemStack.matches(f.destination.getItem(0),named)&&job.cursor()==0,"One paid parcel becomes real repair stock once");
            var afterFreight=accounts(f);job=f.checkpoint(job);f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,afterFreight,1);
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void cancelledPublicFreightRetainsOriginalMaterialAndRefund(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var point=bench(f.source);var job=damage(f,point);var before=accounts(f);
            var server=f.level.getServer();
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            var route=new com.huntersandgates.transport.service.TransportState.Route("fixture/public_municipal_return",f.civic.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,96,7,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of());
            transport.register(route);f.destination.setItem(0,new ItemStack(Items.CRAFTING_TABLE,2));
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            var parcel=f.state.parcels().stream().findFirst().orElseThrow();var trip=transport.trip(parcel.trip());
            h.assertTrue(parcel.municipalPublicSupply()&&f.destination.getItem(0).getCount()==1,"Original paid parcel exists");
            // External repair supersedes the request; cancel only the undispatched native trip.
            author(f,point);f.advance();
            h.assertTrue(job.complete()&&job.restored()==0,"External native restoration earns no work");
            h.assertTrue(com.huntersandgates.transport.service.TransportService.cancelTrip(server,trip.actor().id(),trip.id()).ok(),"Original cancellation refunds unused service");
            var owner=f.state.property(f.civic.id());field(owner,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.RETURNED&&f.destination.getItem(0).getCount()==1
                    &&f.state.publicBalance(0)==before.treasury(),"Refund returns once; locked origin retains custody");
            field(owner,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(parcel.status()==CityLifeState.ParcelStatus.CLAIMED&&transport.trip(trip.id())==null
                    &&f.destination.getItem(0).getCount()==2&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&accounts(f).equals(before),"Returned material and original unused fare settle once without new demand");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void municipalFreightDonationUnloadsOnlyMatchingArrivedParcel(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var sender=TestHunters.unawakened(h)){
            f.original.registerPlayer(sender.player);sender.state().golds=1000;
            var origin=f.original.shop;var point=bench(f.source);var job=damage(f,point);var before=accounts(f);
            var server=f.level.getServer();
            var transport=com.huntersandgates.society.SocietyServices.state(server).transport();
            var route=new com.huntersandgates.transport.service.TransportState.Route("fixture/municipal_freight",origin.id(),f.source.id(),
                    com.huntersandgates.transport.service.TransportState.Mode.FREIGHT_ROAD,0,96,7,1,1,
                    com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of());
            transport.register(route);sender.player.setPos(Vec3.atCenterOf(origin.entrance()));
            var named=new ItemStack(Items.CRAFTING_TABLE);named.set(DataComponents.CUSTOM_NAME,Component.literal("Modified donation"));
            sender.player.setItemInHand(InteractionHand.MAIN_HAND,named);
            h.assertTrue(!com.huntersandgates.citylife.CityFreightService.sendMunicipalSupply(sender.player,origin.id(),f.source.id(),20).ok()
                    &&ItemStack.matches(sender.player.getMainHandItem(),named)&&PlayerGuildFunds.balance(sender.player)==1000,
                    "Modified stock is refused before fare or custody");
            sender.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE,2));
            h.assertTrue(!com.huntersandgates.citylife.CityFreightService.sendMunicipalSupply(sender.player,origin.id(),f.source.id(),20).ok()
                    &&sender.player.getMainHandItem().getCount()==2,"Demand cannot admit two hardware replacements");
            sender.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE));
            var sent=com.huntersandgates.citylife.CityFreightService.sendMunicipalSupply(sender.player,origin.id(),f.source.id(),20);
            h.assertTrue(sent.ok()&&sender.player.getMainHandItem().isEmpty()&&PlayerGuildFunds.balance(sender.player)==993,
                    "Existing paid freight owns exactly the donated material");
            var id=java.util.UUID.fromString(sent.id());var tripId=f.state.parcel(id).trip();
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+1,8);
            h.assertTrue(f.state.parcel(id).status()==CityLifeState.ParcelStatus.IN_TRANSIT&&count(f.origin,Items.CRAFTING_TABLE)==0,
                    "No unloading before matching arrival");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.parcel(id).municipalDonation()&&decoded.parcel(id).trip().equals(tripId),"Saved parcel retains explicit donation intent");
            transport.advanceOffscreen(tripId,com.huntersandgates.transport.service.TransportService.clock(server)+2);
            var property=f.state.property(f.source.id());field(property,"locked",true);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+2,8);
            h.assertTrue(f.state.parcel(id).status()==CityLifeState.ParcelStatus.READY&&count(f.origin,Items.CRAFTING_TABLE)==0,
                    "Arrived original stock is retained while the destination is locked");
            field(property,"locked",false);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            com.huntersandgates.citylife.CityFreightService.advance(server,f.state,f.cycle+3,8);
            h.assertTrue(f.state.parcel(id).status()==CityLifeState.ParcelStatus.CLAIMED&&count(f.origin,Items.CRAFTING_TABLE)==1
                    &&transport.trip(tripId)==null&&job.cursor()==0&&accounts(f).equals(before)
                    &&PlayerGuildFunds.balance(sender.player)==993,"Exact stock receipt retires the matching parcel once without work payment or sale");
            sender.player.setPos(Vec3.atCenterOf(f.source.entrance()));
            h.assertTrue(!com.huntersandgates.citylife.CityFreightService.claim(sender.player,id).ok(),"The delivered material cannot be claimed again");
            job=f.checkpoint(job);f.at(f.source,point);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(point).is(Blocks.CRAFTING_TABLE)&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&f.state.parcel(id).status()==CityLifeState.ParcelStatus.CLAIMED,"Original paid repair consumes the real delivered item after reload");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void benchRepairRequiresExactStockAttendanceAndFundingAcrossOriginalSave(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var bench=bench(f.source);var job=damage(f,bench);var before=accounts(f);
            f.origin.setItem(1,new ItemStack(Items.OAK_PLANKS,3));
            f.advance();f.duty();
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(bench).isAir()&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.OAK_PLANKS)==3&&accounts(f).equals(before)
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.source).stream().anyMatch(s->s.contains("minecraft:crafting_table")),
                    "Missing original bench hardware remains visible; insufficient raw planks cannot manufacture a replacement or a self-delivery sale");
            f.origin.setItem(1,new ItemStack(Items.OAK_PLANKS,4));
            var named=new ItemStack(Items.CRAFTING_TABLE);named.set(DataComponents.CUSTOM_NAME,Component.literal("Declared modified bench"));
            f.origin.setItem(0,named);f.at(f.source,bench);f.advance();
            h.assertTrue(!job.complete()&&f.origin.getItem(0).getCount()==1&&ItemStack.matches(f.origin.getItem(0),named)&&accounts(f).equals(before)
                    &&f.level.getBlockState(bench).isAir(),"A modified native item cannot satisfy the exact ordinary hardware input");
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));f.advance();
            h.assertTrue(!job.complete()&&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(before),
                    "Saved workplace and a real item cannot replace the engineer's actual native attendance");
            f.at(f.source,bench);
            long publicFunds=f.state.publicBalance(0),cash=f.company().cash();
            @SuppressWarnings("unchecked") var treasury=(Map<Integer,Long>)read(f.state,"publicFunds");
            treasury.put(0,0L);field(f.company(),"cash",cash+publicFunds);var unfunded=accounts(f);f.advance();
            h.assertTrue(!job.complete()&&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(unfunded)
                    &&unfunded.total()==before.total(),"Unfunded original labor cannot consume hardware or move the cursor");
            treasury.put(0,publicFunds);field(f.company(),"cash",cash);
            job=f.checkpoint(job);
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(before),
                    "The original Society codec retains the pending hardware record while native stock and money remain their original owners");
            f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.OAK_PLANKS)==4&&f.origin.getItem(4).is(Items.GOLD_INGOT)
                    &&f.origin.getItem(4).getCount()==5,"One exact native bench replaces the lost hardware without using or changing unrelated finite stock");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&accounts(f).equals(paid)&&count(f.origin,Items.CRAFTING_TABLE)==0,
                    "Reloading and repeating completed work cannot replay its item, labor payment, sale or wage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedBenchCanBeHandCraftedAtSurvivingNativeStock(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var bench=bench(f.source);var job=damage(f,bench);var before=accounts(f);
            var named=new ItemStack(Items.OAK_LOG);named.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified log"));
            f.origin.setItem(0,new ItemStack(Items.OAK_PLANKS,3));f.origin.setItem(2,named);
            f.advance();f.duty();
            h.assertTrue(job.cursor()==0&&job.repairWorker()==null&&job.repairCargo()==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&count(f.origin,Items.OAK_PLANKS)==3
                    &&ItemStack.matches(f.origin.getItem(2),named)&&accounts(f).equals(before),
                    "Incomplete plain inputs and a modified log cannot authorize any intermediate production");
            f.origin.setItem(1,new ItemStack(Items.OAK_LOG));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));
            f.advance();f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.cursor()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&count(f.origin,Items.OAK_PLANKS)==3
                    &&count(f.origin,Items.OAK_LOG)==2&&accounts(f).equals(before),
                    "A complete recipe path reserves the actual engineer but remote attendance cannot change stock");
            f.at(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&count(f.origin,Items.OAK_PLANKS)==7
                    &&count(f.origin,Items.OAK_LOG)==1&&ItemStack.matches(f.origin.getItem(2),named)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&accounts(f).equals(before),
                    "One native hand-crafting batch consumes only the ordinary log without work credit");
            job=f.checkpoint(job);
            f.at(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.OAK_PLANKS)==3&&count(f.origin,Items.CRAFTING_TABLE)==1
                    &&ItemStack.matches(f.origin.getItem(2),named)&&f.level.getBlockState(bench).isAir()
                    &&accounts(f).equals(before),
                    "The native 2x2 recipe crafts only one replacement at the original locker, without placement or payment");
            f.duty();
            h.assertTrue(count(f.origin,Items.CRAFTING_TABLE)==1&&count(f.origin,Items.OAK_PLANKS)==3
                    &&accounts(f).equals(before),"Finished hardware prevents duplicate production");
            f.at(f.source,bench);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&count(f.origin,Items.OAK_PLANKS)==3
                    &&ItemStack.matches(f.origin.getItem(2),named),
                    "Only the original paid reconstruction installs the replacement and preserves surplus and modified stock");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&accounts(f).equals(paid)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&count(f.origin,Items.OAK_PLANKS)==3,
                    "Reopened completed work cannot replay the recipe, item or settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedWorkshopReservoirCraftsItsOwnDryReplacement(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var tank=f.reservoirs.getFirst();var other=f.reservoirs.getLast();var job=damage(f,tank);var before=accounts(f);
            var named=new ItemStack(Items.IRON_INGOT);named.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified iron"));
            f.origin.setItem(0,new ItemStack(Items.IRON_INGOT,6));f.origin.setItem(2,named);
            f.advance();f.duty();
            h.assertTrue(job.cursor()==0&&job.repairWorker()==null&&job.repairCargo()==null
                    &&count(f.origin,Items.CAULDRON)==0&&f.origin.getItem(0).getCount()==6
                    &&ItemStack.matches(f.origin.getItem(2),named)&&accounts(f).equals(before),
                    "Six plain ingots and modified stock cannot manufacture a replacement reservoir");
            f.origin.setItem(0,new ItemStack(Items.IRON_INGOT,14));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));f.advance();f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.cursor()==0
                    &&count(f.origin,Items.CAULDRON)==0&&f.origin.getItem(0).getCount()==14&&accounts(f).equals(before),
                    "A complete native recipe reserves the existing engineer without remote crafting");
            f.at(f.source,bench(f.source));f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.CAULDRON)==1&&count(f.origin,Items.IRON_INGOT)==8
                    &&ItemStack.matches(f.origin.getItem(2),named)&&f.level.getBlockState(tank).isAir()
                    &&accounts(f).equals(before),"One actual registered recipe consumes seven plain ingots with no work credit or payment");
            job=f.checkpoint(job);f.duty();
            h.assertTrue(count(f.origin,Items.CAULDRON)==1&&count(f.origin,Items.IRON_INGOT)==8
                    &&accounts(f).equals(before),"Finished stock prevents repeated production after original Society decoding");
            f.at(f.source,tank);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(tank).is(Blocks.CAULDRON)
                    &&f.level.getBlockState(other).is(Blocks.WATER_CAULDRON)
                    &&count(f.origin,Items.CAULDRON)==0&&count(f.origin,Items.IRON_INGOT)==8
                    &&count(f.origin,Items.BUCKET)==0&&count(f.origin,Items.WATER_BUCKET)==0
                    &&ItemStack.matches(f.origin.getItem(2),named),
                    "The original paid repair consumes the actual vessel and restores it dry; no water is replayed or other reservoir consumed");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&accounts(f).equals(paid)
                    &&count(f.origin,Items.CAULDRON)==0&&count(f.origin,Items.IRON_INGOT)==8,
                    "Completed source recovery cannot replay stock or money");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedWorkshopReservoirUsesOriginalNativeFurnaceForMissingIron(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var tank=f.reservoirs.getFirst();var job=damage(f,tank);var before=accounts(f);
            var point=MunicipalOreYard.furnace(f.source);var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(point);
            f.origin.setItem(0,new ItemStack(Items.IRON_INGOT,6));
            f.origin.setItem(1,new ItemStack(Items.RAW_IRON));f.origin.setItem(2,new ItemStack(Items.COAL));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));f.advance();f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.cursor()==0&&furnace.isEmpty()
                    &&count(f.origin,Items.RAW_IRON)==1&&count(f.origin,Items.COAL)==1
                    &&count(f.origin,Items.CAULDRON)==0&&accounts(f).equals(before),
                    "Missing iron admits the original finite upstream duty but no remote furnace loading");
            f.at(f.source,point);f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&furnace.getItem(0).is(Items.RAW_IRON)&&furnace.getItem(0).getCount()==1
                    &&furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty()
                    &&count(f.origin,Items.RAW_IRON)==0&&count(f.origin,Items.COAL)==0
                    &&count(f.origin,Items.IRON_INGOT)==6&&count(f.origin,Items.CAULDRON)==0&&accounts(f).equals(before),
                    "Actual local engineer attendance moves one finite raw iron and coal into the native machine, not a minted ingot");
            // One explicitly declared native callback observes the cooking start.
            // Elapsed native cooking remains covered by the independent original case.
            FurnaceBlockEntity.serverTick(f.level,point,f.level.getBlockState(point),furnace);
            var process=furnace.saveWithoutMetadata(f.level.registryAccess());f.duty();f.advance();
            h.assertTrue(process.getInt("BurnTime")>0&&process.getInt("CookTime")>0&&furnace.getItem(2).isEmpty()
                    &&job.cursor()==0&&job.restored()==0&&f.level.getBlockState(tank).isAir()
                    &&count(f.origin,Items.IRON_INGOT)==6&&count(f.origin,Items.CAULDRON)==0&&accounts(f).equals(before),
                    "Native process is underway; repeated repair duties cannot bypass actual cooking or settle reconstruction");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void furnaceRepairDoesNotReplayDestroyedInventoryFuelOrCooking(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var original=(FurnaceBlockEntity)f.level.getBlockEntity(position);
            original.setItem(0,new ItemStack(Items.RAW_IRON));original.setItem(1,new ItemStack(Items.COAL));
            // One explicitly invoked native callback creates the pre-damage
            // process input. This is not an elapsed-time cooking assertion.
            FurnaceBlockEntity.serverTick(f.level,position,f.level.getBlockState(position),original);
            var oldProcess=original.saveWithoutMetadata(f.level.registryAccess());
            h.assertTrue(oldProcess.getInt("BurnTime")>0&&oldProcess.getInt("CookTime")>0
                    &&f.level.getBlockState(position).getValue(FurnaceBlock.LIT),
                    "The threatened native original actually contains raw material and an active cooking process");
            var job=damage(f,position);var before=accounts(f);f.advance();
            h.assertTrue(!job.complete()&&f.level.getBlockState(position).isAir()&&accounts(f).equals(before),
                    "Recorded lit state and old furnace contents do not supply missing replacement hardware");
            f.origin.setItem(0,new ItemStack(Items.FURNACE));job=f.checkpoint(job);f.at(f.source,position);f.advance();
            assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(position) instanceof FurnaceBlockEntity,
                    "The actual native writer creates a new ordinary furnace block entity");
            var rebuilt=(FurnaceBlockEntity)f.level.getBlockEntity(position);var rebuiltTag=rebuilt.saveWithoutMetadata(f.level.registryAccess());
            h.assertTrue(rebuilt!=original&&rebuilt.isEmpty()&&!f.level.getBlockState(position).getValue(FurnaceBlock.LIT)
                    &&f.level.getBlockState(position).equals(ModernFacilityTemplates.block(f.source,position.getX(),position.getY(),position.getZ()))
                    &&rebuiltTag.getInt("BurnTime")==0&&rebuiltTag.getInt("CookTime")==0
                    &&rebuiltTag.getCompound("RecipesUsed").isEmpty()&&count(f.origin,Items.FURNACE)==0
                    &&count(f.origin,Items.RAW_IRON)==0&&count(f.origin,Items.COAL)==0&&count(f.origin,Items.IRON_INGOT)==0,
                    "One real hardware item produces only an empty unlit correctly oriented native furnace; no destroyed input, fuel, output, progress or recipe credit is replayed");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();
            h.assertTrue(job.complete()&&accounts(f).equals(paid)&&f.level.getBlockEntity(position)==rebuilt
                    &&rebuiltTag.equals(rebuilt.saveWithoutMetadata(f.level.registryAccess())),
                    "Original save decoding and later inspection preserve the rebuilt native object without inventory or payment replay");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedWorkshopFurnaceIsCraftedFromFiniteNativeStock(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var furnace=MunicipalOreYard.furnace(f.source);var job=damage(f,furnace);var before=accounts(f);
            var named=new ItemStack(Items.COBBLESTONE,8);named.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified stone"));
            f.origin.setItem(0,new ItemStack(Items.COBBLESTONE,7));f.origin.setItem(2,named);
            f.advance();f.duty();
            h.assertTrue(job.cursor()==0&&job.repairWorker()==null&&job.repairCargo()==null
                    &&count(f.origin,Items.FURNACE)==0&&f.origin.getItem(0).getCount()==7
                    &&ItemStack.matches(f.origin.getItem(2),named)&&accounts(f).equals(before),
                    "Seven plain inputs and modified stock cannot supply the registered eight-stone recipe");
            f.origin.setItem(0,new ItemStack(Items.COBBLESTONE,16));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));
            f.advance();f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.cursor()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.FURNACE)==0&&f.origin.getItem(0).getCount()==16
                    &&accounts(f).equals(before),"The original engineer is reserved but no native bench attendance means no crafting");
            f.at(f.source,bench(f.source));f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.FURNACE)==1&&count(f.origin,Items.COBBLESTONE)==16
                    &&ItemStack.matches(f.origin.getItem(2),named)&&f.level.getBlockState(furnace).isAir()
                    &&accounts(f).equals(before),
                    "One registered native recipe consumes eight ordinary cobblestone, keeps modified stock and grants no repair, fee, wage or sale");
            job=f.checkpoint(job);f.duty();
            h.assertTrue(job.cursor()==0&&count(f.origin,Items.FURNACE)==1&&count(f.origin,Items.COBBLESTONE)==16
                    &&accounts(f).equals(before),"Saved state and repeated duty cannot craft another batch while the needed replacement is already retained");
            f.at(f.source,furnace);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(furnace) instanceof FurnaceBlockEntity restored&&restored.isEmpty()
                    &&f.level.getBlockState(furnace).equals(ModernFacilityTemplates.block(f.source,furnace.getX(),furnace.getY(),furnace.getZ()))
                    &&count(f.origin,Items.FURNACE)==0&&count(f.origin,Items.COBBLESTONE)==16
                    &&ItemStack.matches(f.origin.getItem(2),named)&&count(f.origin,Items.GOLD_INGOT)==5,
                    "Only the subsequent original attended repair consumes the crafted hardware and installs the pristine furnace");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&count(f.origin,Items.FURNACE)==0
                    &&count(f.origin,Items.COBBLESTONE)==16&&accounts(f).equals(paid),
                    "Completed recovery cannot consume surplus cobblestone or replay the material or settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void finishedHardwareIntakePaysItsActualSellerWithoutSupplierSelfSales(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FURNACE));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Intact hardware cannot create a speculative replacement purchase");
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player),joined=before.total()+wallet;
            var bench=bench(f.source);var benchJob=damage(f,bench);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE,2));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:crafting_table")&&quote.count()==1&&quote.total()==4,
                    "One actual lost canonical bench admits one finished item at the existing four-gold intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.CRAFTING_TABLE)==1,
                    "A successful ordinary sale transfers exactly one real held bench into the original supplier barrel");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "The consumed demand cannot replay a stale intake quote");
            f.at(f.source,bench);f.advance();
            var furnace=MunicipalOreYard.furnace(f.source);var furnaceJob=damage(f,furnace);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FURNACE,2));
            quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:furnace")&&quote.count()==1&&quote.total()==16,
                    "One actual lost canonical furnace admits one finished item at the existing sixteen-gold intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.FURNACE)==1,
                    "The native seller retains its surplus and only the purchased furnace reaches original stock");
            f.at(f.source,furnace);f.advance();var after=accounts(f);
            h.assertTrue(benchJob.complete()&&benchJob.restored()==1&&furnaceJob.complete()&&furnaceJob.restored()==1
                    &&benchJob.repairCargo()==null&&furnaceJob.repairCargo()==null&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.FURNACE)==0&&after.treasury()==before.treasury()-22
                    &&after.cash()+after.wages()==before.cash()+before.wages()+2&&after.sales()==before.sales()
                    &&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                    &&PlayerGuildFunds.balance(seller.player)==wallet+20&&after.total()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Two real purchases cost four plus sixteen gold, two attended repairs cost one each, and the same-cycle engineer is paid once; no supplier self-sale or second cargo owner exists");
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Completed native hardware no longer admits another finished furnace purchase");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nativeCallbackPopulatedFurnaceKeepsConsumedInputWithoutWorkCredit(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var job=damage(f,position);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));f.at(f.source,position);var before=accounts(f);
            boolean[] fired={false};int[] nested={-1};FurnaceBlockEntity[] changed={null};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(position)
                        &&f.level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace){
                    fired[0]=true;changed[0]=furnace;furnace.setItem(2,new ItemStack(Items.DIAMOND));furnace.setChanged();
                    nested[0]=CityReconstruction.advance(f.level,f.state,f.cycle+1,8);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.advance();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nested[0]==0&&!job.complete()&&job.cursor()==0&&job.restored()==0
                    &&count(f.origin,Items.FURNACE)==0&&f.level.getBlockEntity(position)==changed[0]
                    &&changed[0].getItem(2).is(Items.DIAMOND)&&changed[0].getItem(2).getCount()==1
                    &&accounts(f).equals(before)&&!(boolean)read(f.state,"reconstructionCommit"),
                    "A synchronous native inventory change blocks successful repair and nested work; conservative rollback preserves the changed block entity and its consumed hardware without any payment");
            var contents=changed[0].saveWithoutMetadata(f.level.registryAccess());job=f.checkpoint(job);f.advance();f.advance();
            h.assertTrue(job.restored()==0&&job.repairCargo()==null&&count(f.origin,Items.FURNACE)==0
                    &&f.level.getBlockEntity(position)==changed[0]&&contents.equals(changed[0].saveWithoutMetadata(f.level.registryAccess()))
                    &&accounts(f).equals(before),
                    "Saved inspection may skip occupied work but cannot promote it to restored credit, duplicate the retained item, erase the native inventory or replay fees");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nonzeroNativeIntegerProcessStateCannotMasqueradeAsPristine(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var job=damage(f,position);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));f.at(f.source,position);var before=accounts(f);
            boolean[] fired={false};FurnaceBlockEntity[] changed={null};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(position)
                        &&f.level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace){
                    fired[0]=true;changed[0]=furnace;
                    // Declared synchronous native-state fault. NeoForge saves
                    // these fields as integers; a narrowing short read would
                    // mistake this nonzero process for a fresh empty machine.
                    var nativeState=furnace.saveWithFullMetadata(f.level.registryAccess());
                    nativeState.putInt("BurnTime",65_536);nativeState.putInt("CookTime",65_536);
                    furnace.loadWithComponents(nativeState,f.level.registryAccess());furnace.setChanged();
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.advance();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&changed[0].isEmpty()&&!f.level.getBlockState(position).getValue(FurnaceBlock.LIT)
                    &&changed[0].saveWithoutMetadata(f.level.registryAccess()).getInt("BurnTime")==65_536
                    &&changed[0].saveWithoutMetadata(f.level.registryAccess()).getInt("CookTime")==65_536,
                    "The control keeps native inventory empty and orientation unchanged while its actual full-width process counters remain nonzero");
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockEntity(position)==changed[0]&&count(f.origin,Items.FURNACE)==0&&accounts(f).equals(before),
                    "Nonzero native integer progress cannot be narrowed into a pristine paid repair; the changed machine retains its consumed item without fees or wage");
            var nativeState=changed[0].saveWithoutMetadata(f.level.registryAccess());job=f.checkpoint(job);f.advance();
            h.assertTrue(job.restored()==0&&f.level.getBlockEntity(position)==changed[0]
                    &&nativeState.equals(changed[0].saveWithoutMetadata(f.level.registryAccess()))
                    &&count(f.origin,Items.FURNACE)==0&&accounts(f).equals(before),
                    "The existing saved owner does not reset a surviving native process, refund its retained material or promote it to paid work");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void survivingFurnaceAndForeignContainerAreNeverRewrittenOrCharged(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var bench=bench(f.source);var furnacePos=MunicipalOreYard.furnace(f.source);
            var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(furnacePos);
            furnace.setItem(0,new ItemStack(Items.RAW_IRON,3));furnace.setItem(1,new ItemStack(Items.COAL,2));
            var originalContents=furnace.saveWithoutMetadata(f.level.registryAccess());
            CityReconstruction.observe(f.level,List.of(bench,furnacePos));
            var job=pending(f,bench);f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(bench,Blocks.BARREL.defaultBlockState(),18);var foreign=(BarrelBlockEntity)f.level.getBlockEntity(bench);
            foreign.setItem(0,new ItemStack(Items.EMERALD,7));var foreignContents=foreign.saveWithoutMetadata(f.level.registryAccess());
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE));f.origin.setItem(1,new ItemStack(Items.FURNACE));var before=accounts(f);
            f.advance();f.advance();
            h.assertTrue(job.complete()&&job.restored()==0&&job.repairCargo()==null&&accounts(f).equals(before)
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&count(f.origin,Items.FURNACE)==1
                    &&f.level.getBlockEntity(furnacePos)==furnace&&originalContents.equals(furnace.saveWithoutMetadata(f.level.registryAccess()))
                    &&f.level.getBlockEntity(bench)==foreign&&foreignContents.equals(foreign.saveWithoutMetadata(f.level.registryAccess())),
                    "Observation alone and a foreign occupied work cell cannot authorize a new item write, reset a surviving furnace, erase native storage or earn work and delivery payments");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void onlyOriginalPublicHardwareCanBeRecordedByTheFreshPolicy(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var player=TestHunters.unawakened(h)){
            var position=MunicipalOreYard.furnace(f.source);var other=position.east();var bench=bench(f.source);
            h.assertTrue(f.source.municipalWorkshopAssetRepair()&&f.source.municipalRainWaterSupplier()
                    &&f.source.municipalWaterSupplier()&&f.source.municipalOreSupplier()&&f.source.municipalRepairSupplier()
                    &&!f.source.municipalStructuralRepairPilot()&&!f.source.municipalPowerPilot(),
                    "The new supplier retains its existing finite production capabilities without becoming a structural or utility repair cohort");
            f.level.setBlock(position,f.level.getBlockState(position).setValue(FurnaceBlock.FACING,Direction.EAST),18);
            f.level.setBlock(other,Blocks.FURNACE.defaultBlockState(),18);f.level.setBlock(bench,Blocks.STONE.defaultBlockState(),18);
            var foreignLocker=MunicipalRepairSupply.locker(f.source).east();
            f.level.setBlock(foreignLocker,Blocks.BARREL.defaultBlockState(),18);
            CityReconstruction.observe(f.level,List.of(position,other,bench,foreignLocker));
            h.assertTrue(f.state.repairs().isEmpty(),
                    "Wrong orientation, a noncanonical furnace, a changed bench block and a foreign storage cell cannot become original repair records");
            author(f,position);author(f,bench);var property=f.state.property(f.source.id());
            field(property,"owner",CityLifeState.Owner.player(player.player.getUUID()));
            CityReconstruction.observe(f.level,List.of(position,bench,MunicipalRepairSupply.locker(f.source)));
            h.assertTrue(f.state.repairs().isEmpty(),"A fresh template policy does not grant repair authority over newly private native assets or storage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void olderSupplierKeepsItsOriginalRepairContract(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)){
            var bench=bench(f.source);var furnace=MunicipalOreYard.furnace(f.source);var before=accounts(f);
            CityReconstruction.observe(f.level,List.of(bench,furnace));
            var job=pending(f,bench);
            h.assertTrue(!f.source.municipalWorkshopAssetRepair()&&job.blocks().size()==1
                    &&job.blocks().getFirst().block().equals("minecraft:crafting_table"),
                    "The saved earlier supplier contract still excludes native furnace inventory from observation");
            f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);f.advance();var after=accounts(f);
            h.assertTrue(job.complete()&&job.restored()==1&&f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&after.treasury()==before.treasury()-1
                    &&after.cash()==before.cash()+1&&after.sales()==before.sales()&&after.wages()==before.wages()
                    &&after.workerGold()==before.workerGold()&&after.total()==before.total(),
                    "The versioned change preserves the earlier gold-funded noncontainer contract instead of silently changing saved-world materials or wages");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void destroyedSourceLockerHasNoHardwareBootstrapOrInventoryReplay(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var furnace=MunicipalOreYard.furnace(f.source);var locker=MunicipalRepairSupply.locker(f.source);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));var before=accounts(f);
            CityReconstruction.observe(f.level,List.of(furnace,locker));var job=pending(f,furnace);
            f.level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);
            f.at(f.source,furnace);f.advance();f.advance();
            h.assertTrue(job.blocks().size()==1&&!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(furnace).isAir()&&f.level.getBlockState(locker).isAir()
                    &&f.level.getBlockEntity(locker)==null&&accounts(f).equals(before),
                    "A lost original stock owner cannot be regenerated or replaced by a snapshot, item drops, treasury or self-delivery; hardware remains visibly pending");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void civicReserveBarrelRestoresOriginalWorkshopStockWithoutReplay(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.source);var donor=MunicipalRepairSupply.locker(f.civic);
            var furnace=MunicipalOreYard.furnace(f.source);var before=accounts(f);var lost=f.origin;
            lost.setItem(0,new ItemStack(Items.FURNACE));
            CityReconstruction.observe(f.level,List.of(furnace,locker,locker));
            var job=pending(f,locker);var hardware=pending(f,furnace);
            h.assertTrue(!job.id().equals(hardware.id())&&job.blocks().size()==1&&hardware.blocks().size()==1
                    &&f.state.repairs().size()==2,"The exact stock owner has one independent original claim; earlier hardware cannot deadlock it");
            f.level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);
            var modified=new ItemStack(Items.BARREL);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified reserve"));
            f.destination.setItem(0,modified);f.advance();f.duty();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&ItemStack.matches(f.destination.getItem(0),modified)
                    &&f.level.getBlockEntity(locker)==null&&accounts(f).equals(before),
                    "Modified reserve and lost inventory cannot supply the missing original storage");
            f.destination.setItem(1,new ItemStack(Items.BARREL,2));var property=f.state.property(f.civic.id());
            field(property,"locked",true);f.advance();
            h.assertTrue(job.repairWorker()==null&&f.destination.getItem(1).getCount()==2&&accounts(f).equals(before),
                    "Locked civic native stock cannot admit reserve collection");
            field(property,"locked",false);f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&f.destination.getItem(1).getCount()==2,
                    "The existing engineer is reserved without extracting remotely");
            f.at(f.civic,donor);f.body.setPos(Vec3.atBottomCenterOf(f.civic.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(1).getCount()==2&&accounts(f).equals(before),
                    "Logical arrival cannot replace actual civic locker attendance");
            f.at(f.civic,donor);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().supplier().equals(f.civic.id())
                    &&job.repairCargo().carrier().equals(f.worker.id())&&job.repairCargo().item().equals("minecraft:barrel")
                    &&f.destination.getItem(1).getCount()==1&&ItemStack.matches(f.destination.getItem(0),modified)
                    &&accounts(f).equals(before),"One genuine plain barrel changes custody; no transfer sale or wage");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            var loaded=decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(job.repairCargo().equals(loaded.repairCargo())&&f.worker.id().equals(loaded.repairWorker())
                    &&loaded.cursor()==0&&decoded.totalGold()==before.total(),"The existing Society codec retains exact donor and carrier without inventing stock");
            f.advance();
            h.assertTrue(f.level.getBlockEntity(locker)==null&&job.repairCargo()!=null&&accounts(f).equals(before),
                    "A real carried barrel cannot install remotely");
            f.at(f.source,locker);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(locker) instanceof BarrelBlockEntity replacement&&replacement!=lost&&replacement.isEmpty()
                    &&f.level.getBlockState(furnace).isAir()&&!hardware.complete()
                    &&f.destination.getItem(1).getCount()==1&&ItemStack.matches(f.destination.getItem(0),modified),
                    "Original reconstruction consumes the carried barrel and installs a distinct empty native inventory, without replaying gold or furnace stock");
            var paid=accounts(f);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.repairCargo()==null&&f.destination.getItem(1).getCount()==1&&accounts(f).equals(paid),
                    "Completed replacement cannot claim another reserve or replay payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void finitePublicRetailWoodProducesOneEmergencyReserveBarrel(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.source);var job=damage(f,locker);var before=accounts(f);
            var retail=f.plan.powerFacilities().stream().filter(v->v.kind().name().equals("SUPERMARKET")).findFirst().orElseThrow();
            var donor=MunicipalRepairSupply.locker(retail);
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            f.level.setBlock(donor,ModernFacilityTemplates.block(retail,donor.getX(),donor.getY(),donor.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(donor);
            h.assertTrue(stock!=null&&stock.isEmpty()&&f.destination.isEmpty(),"Original public repair lockers start independently empty");
            f.level.setBlock(table,ModernFacilityTemplates.block(retail,table.getX(),table.getY(),table.getZ()),18);
            var modified=new ItemStack(Items.OAK_LOG);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified log"));
            stock.setItem(0,new ItemStack(Items.OAK_LOG,2));stock.setItem(2,modified);
            f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&stock.getItem(0).getCount()==2
                    &&ItemStack.matches(stock.getItem(2),modified)&&count(stock,Items.BARREL)==0&&accounts(f).equals(before),
                    "An incomplete finite recipe cannot initiate speculative reserve production");
            stock.setItem(0,new ItemStack(Items.OAK_LOG,3));
            f.level.setBlock(table,Blocks.AIR.defaultBlockState(),18);f.advance();
            h.assertTrue(job.repairWorker()==null&&stock.getItem(0).getCount()==3&&accounts(f).equals(before),
                    "No missing or imaginary station can authorize the native barrel recipe");
            f.level.setBlock(table,ModernFacilityTemplates.block(retail,table.getX(),table.getY(),table.getZ()),18);
            var property=f.state.property(retail.id());field(property,"locked",true);f.advance();
            h.assertTrue(job.repairWorker()==null&&stock.getItem(0).getCount()==3&&accounts(f).equals(before),
                    "A locked public donor cannot admit an engineer or change stock");
            field(property,"locked",false);f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&stock.getItem(0).getCount()==3,
                    "The exact complete recipe reserves the original engineer");
            f.at(retail,table);f.body.setPos(Vec3.atBottomCenterOf(retail.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(stock.getItem(0).getCount()==3&&count(stock,Items.OAK_PLANKS)==0
                    &&count(stock,Items.BARREL)==0&&accounts(f).equals(before),
                    "Logical arrival without native attendance cannot process materials");
            f.at(retail,table);
            int[] logs={2,2,1,0,0},planks={4,1,5,9,3},slabs={0,6,6,6,4},barrels={0,0,0,0,1};
            for(int i=0;i<logs.length;i++){
                f.duty();
                h.assertTrue(count(stock,Items.OAK_LOG)==logs[i]+1&&count(stock,Items.OAK_PLANKS)==planks[i]
                        &&count(stock,Items.OAK_SLAB)==slabs[i]&&count(stock,Items.BARREL)==barrels[i]
                        &&ItemStack.matches(stock.getItem(2),modified)&&job.cursor()==0&&job.restored()==0
                        &&job.repairCargo()==null&&accounts(f).equals(before),
                        "Exact native reserve recipe batch "+i+" preserves surplus, modified stock, original job and money");
            }
            f.at(retail,donor);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().supplier().equals(retail.id())
                    &&job.repairCargo().item().equals("minecraft:barrel")&&count(stock,Items.BARREL)==0
                    &&f.destination.isEmpty()&&accounts(f).equals(before),
                    "Only physical pickup transfers the finished real reserve to original cargo");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            var loaded=decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(job.repairCargo().equals(loaded.repairCargo())&&decoded.totalGold()==before.total(),
                    "Existing Society codec preserves the newly permitted exact public donor and carrier");
            f.at(f.source,locker);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(locker) instanceof BarrelBlockEntity restored&&restored.isEmpty()
                    &&count(stock,Items.OAK_PLANKS)==3&&count(stock,Items.OAK_SLAB)==4
                    &&ItemStack.matches(stock.getItem(2),modified)&&count(stock,Items.BARREL)==0,
                    "Original paid reconstruction consumes one finite reserve without replaying destroyed contents");
            var paid=accounts(f);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.repairCargo()==null&&accounts(f).equals(paid)
                    &&count(stock,Items.BARREL)==0&&count(stock,Items.OAK_PLANKS)==3,
                    "Completed work cannot manufacture or collect another emergency reserve");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void timberReservePlantsOneRealSeedAndWaitsForNativeGrowth(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.IRON_AXE));
            var modified=new ItemStack(Items.OAK_SAPLING);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified seed"));
            stock.setItem(2,modified);f.advance();
            h.assertTrue(job.repairWorker()==null&&f.level.getBlockState(root).isAir()
                    &&ItemStack.matches(stock.getItem(2),modified)&&accounts(f).equals(before),
                    "No ordinary finite seed means no autonomous planting assignment");
            stock.setItem(1,new ItemStack(Items.OAK_SAPLING));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&f.level.getBlockState(root).isAir(),
                    "The pending original loss reserves an existing engineer for an actual seed");
            f.at(retail,root);f.body.setPos(Vec3.atBottomCenterOf(retail.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(f.level.getBlockState(root).isAir()&&stock.getItem(1).getCount()==1&&accounts(f).equals(before),
                    "A logical location does not substitute for native planting attendance");
            f.at(retail,root);f.duty();
            h.assertTrue(f.level.getBlockState(root).is(Blocks.OAK_SAPLING)
                    &&stock.getItem(1).isEmpty()&&ItemStack.matches(stock.getItem(2),modified)
                    &&stock.getItem(0).getDamageValue()==0&&count(stock,Items.OAK_LOG)==0
                    &&count(stock,Items.BARREL)==0&&job.repairCargo()==null&&accounts(f).equals(before),
                    "The original native writer consumes exactly one ordinary seed and places a real sapling, without creating wood or paying work");
            CityReconstruction.observe(f.level,List.of(root));f.advance();f.duty();
            h.assertTrue(f.state.repairs().size()==1&&!job.complete()&&job.restored()==0
                    &&f.level.getBlockState(root).is(Blocks.OAK_SAPLING)
                    &&count(stock,Items.OAK_LOG)==0&&ItemStack.matches(stock.getItem(2),modified)&&accounts(f).equals(before),
                    "The sapling is not a reconstructable building asset; native growth must occur before timber becomes available");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void timberReserveRequiresActualToolCapAndElapsedAttendance(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var before=accounts(f);
            // A declared native log is the positive input for the cadence
            // control, not proof of a naturally grown tree.
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            stock.setItem(1,new ItemStack(Items.OAK_SAPLING));
            var modified=new ItemStack(Items.IRON_AXE);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified axe"));
            stock.setItem(0,modified);f.advance();
            h.assertTrue(job.repairWorker()==null&&ItemStack.matches(stock.getItem(0),modified)&&accounts(f).equals(before),
                    "A modified axe is not the ordinary finite public stock tool");
            stock.setItem(0,new ItemStack(Items.IRON_AXE));
            var cap=new BlockPos(root.getX(),retail.groundY()+MunicipalTimberYard.CAP,root.getZ());
            f.level.setBlock(cap,Blocks.AIR.defaultBlockState(),18);f.advance();
            h.assertTrue(job.repairWorker()==null&&f.level.getBlockState(root).is(Blocks.OAK_LOG),
                    "A damaged native growth cap cannot admit bounded timber harvesting");
            f.level.setBlock(cap,Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),18);f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null,
                    "An actual bounded log and ordinary axe admit the original existing engineer");
            f.at(retail,root);
            long tick=f.level.getGameTime();
            for(int i=0;i<80;i++)f.duty();
            h.assertTrue(f.level.getGameTime()==tick&&f.level.getBlockState(root).is(Blocks.OAK_LOG)
                    &&stock.getItem(0).getDamageValue()==0&&count(stock,Items.OAK_LOG)==0
                    &&count(stock,Items.BARREL)==0&&job.repairCargo()==null&&accounts(f).equals(before),
                    "Repeating a duty eighty times in the same native tick grants no harvest, tool wear, cargo or payment");
            CityReconstruction.observe(f.level,List.of(root,root));
            h.assertTrue(f.state.repairs().size()==1&&!job.complete(),
                    "Repeated damage observations cannot turn the native timber into a building repair or free resource");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void timberReserveManufacturesOneActualReplacementAxe(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            var before=accounts(f);
            var modified=new ItemStack(Items.IRON_AXE);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified axe"));
            var namedIron=new ItemStack(Items.IRON_INGOT);namedIron.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified iron"));
            stock.setItem(0,modified);stock.setItem(1,new ItemStack(Items.OAK_SAPLING));
            stock.setItem(2,new ItemStack(Items.IRON_INGOT,3));stock.setItem(3,new ItemStack(Items.OAK_LOG));
            stock.setItem(4,new ItemStack(Items.OAK_PLANKS));stock.setItem(5,namedIron);f.advance();
            h.assertTrue(job.repairWorker()==null&&stock.getItem(2).getCount()==3&&stock.getItem(3).getCount()==1,
                    "An already planted sapling with no actionable harvest cannot request speculative replacement tools");
            // Declared native tree input; this is not proof of natural growth.
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            stock.setItem(2,new ItemStack(Items.IRON_INGOT,2));f.advance();
            h.assertTrue(job.repairWorker()==null&&stock.getItem(2).getCount()==2&&stock.getItem(3).getCount()==1
                    &&ItemStack.matches(stock.getItem(5),namedIron)&&accounts(f).equals(before),
                    "Two ordinary ingots and one modified ingot cannot authorize native axe manufacturing");
            stock.setItem(2,new ItemStack(Items.IRON_INGOT,3));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&accounts(f).equals(before),
                    "A complete finite tool path for actual harvest reserves only the existing engineer");
            f.at(retail,table);f.body.setPos(Vec3.atBottomCenterOf(retail.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(stock.getItem(2).getCount()==3&&stock.getItem(3).getCount()==1&&count(stock,Items.STICK)==0,
                    "Logical arrival without native station attendance cannot craft intermediates");
            f.at(retail,table);f.duty();
            h.assertTrue(count(stock,Items.OAK_LOG)==0&&count(stock,Items.OAK_PLANKS)==5
                    &&stock.getItem(2).getCount()==3&&count(stock,Items.STICK)==0&&accounts(f).equals(before),
                    "One genuine log becomes four native planks, preserving the existing plank and iron");
            f.duty();
            h.assertTrue(count(stock,Items.OAK_PLANKS)==3&&count(stock,Items.STICK)==4
                    &&stock.getItem(2).getCount()==3&&accounts(f).equals(before),
                    "The registered stick recipe consumes exactly two plain planks");
            f.duty();
            int plainAxes=0;
            for(int i=0;i<stock.getContainerSize();i++)if(ItemStack.matches(stock.getItem(i),new ItemStack(Items.IRON_AXE)))plainAxes++;
            h.assertTrue(plainAxes==1&&count(stock,Items.IRON_AXE)==2&&stock.getItem(2).getCount()!=3
                    &&count(stock,Items.IRON_INGOT)==1&&count(stock,Items.STICK)==2
                    &&count(stock,Items.OAK_PLANKS)==3&&ItemStack.matches(stock.getItem(0),modified)
                    &&ItemStack.matches(stock.getItem(5),namedIron)&&job.cursor()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(root).is(Blocks.OAK_LOG)&&accounts(f).equals(before),
                    "One ordinary native axe consumes three real ingots and two sticks; no modified material, payment or harvest is fabricated");
            f.at(retail,root);long tick=f.level.getGameTime();
            for(int i=0;i<80;i++)f.duty();
            h.assertTrue(f.level.getGameTime()==tick&&count(stock,Items.IRON_AXE)==2&&count(stock,Items.OAK_LOG)==0
                    &&f.level.getBlockState(root).is(Blocks.OAK_LOG)&&job.repairCargo()==null&&accounts(f).equals(before),
                    "The replacement tool enables the existing elapsed work path without duplicate tools or same-tick timber");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void combinedTimberShortageRequiresCompleteRealSeedAndIronSupply(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var origin=MunicipalRepairSupply.locker(f.civic);var destination=MunicipalRepairSupply.locker(retail);
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.STICK,2));
            var named=new ItemStack(Items.IRON_INGOT);named.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified iron"));
            f.destination.setItem(0,new ItemStack(Items.OAK_SAPLING,2));
            f.destination.setItem(1,new ItemStack(Items.IRON_INGOT,2));f.destination.setItem(2,named);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&f.destination.getItem(0).getCount()==2
                    &&f.destination.getItem(1).getCount()==2&&ItemStack.matches(f.destination.getItem(2),named)
                    &&accounts(f).equals(before),"A seed and insufficient ordinary iron cannot authorize speculative custody");
            f.destination.setItem(1,new ItemStack(Items.IRON_INGOT,4));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null,"A fully feasible finite path admits existing engineer");
            f.at(f.civic,origin);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:oak_sapling")
                    &&f.destination.getItem(0).getCount()==1&&count(stock,Items.OAK_SAPLING)==0,"Seed is the first prerequisite");
            // Withdraw part of the independent upstream stock as a declared external change.
            f.destination.setItem(1,new ItemStack(Items.IRON_INGOT,2));f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==2
                    &&count(stock,Items.OAK_SAPLING)==0&&accounts(f).equals(before),"A vanished complete iron offer supersedes seed custody; return at actual origin");
            f.destination.setItem(1,new ItemStack(Items.IRON_INGOT,4));f.advance();f.duty();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null
                    &&f.worker.location().equals(f.civic.id())&&f.destination.getItem(0).getCount()==2
                    &&f.destination.getItem(1).getCount()==4&&ItemStack.matches(f.destination.getItem(2),named)
                    &&count(stock,Items.OAK_SAPLING)==0&&accounts(f).equals(before),
                    "Restored stock cannot re-reserve the released engineer away from its original employer or authorize offsite pickup");
            // Declared endpoint component: re-entry supplies original employer
            // attendance explicitly; this does not assert a physical return journey.
            f.at(f.source,MunicipalRepairSupply.locker(f.source));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&accounts(f).equals(before),
                    "Original employer attendance permits a new reservation without consuming stock or payment");
            f.at(f.civic,origin);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:oak_sapling"),"Restored full stock permits a new real collection");
            f.at(retail,destination);f.duty();
            h.assertTrue(job.repairCargo()==null&&count(stock,Items.OAK_SAPLING)==1&&f.destination.getItem(0).getCount()==1
                    &&count(stock,Items.IRON_AXE)==0&&accounts(f).equals(before),"Seed is delivered without tool, planting or payment");
            f.advance();
            for(int n=0;n<3;n++){
                f.at(f.civic,origin);f.duty();
                h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:iron_ingot")
                        &&f.destination.getItem(1).getCount()==3-n&&count(stock,Items.IRON_INGOT)==n,"One exact upstream ingot enters custody");
                f.at(retail,destination);f.duty();
                h.assertTrue(job.repairCargo()==null&&count(stock,Items.IRON_INGOT)==n+1&&accounts(f).equals(before),"One attended iron delivery");
                f.advance();
            }
            f.at(retail,table);f.duty();
            h.assertTrue(count(stock,Items.IRON_AXE)==1&&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==0
                    &&count(stock,Items.OAK_SAPLING)==1&&f.destination.getItem(1).getCount()==1
                    &&ItemStack.matches(f.destination.getItem(2),named)&&accounts(f).equals(before),"Three real ingots and two sticks create one ordinary axe");
            f.advance();f.at(retail,root);f.duty();
            h.assertTrue(f.level.getBlockState(root).is(Blocks.OAK_SAPLING)&&count(stock,Items.OAK_SAPLING)==0
                    &&count(stock,Items.OAK_LOG)==0&&count(stock,Items.BARREL)==0&&job.cursor()==0
                    &&job.repairCargo()==null&&accounts(f).equals(before),"One delivered seed is planted, without forced growth or work payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void seedDeliveryAllowsCompleteLocalAxeRecipe(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var origin=MunicipalRepairSupply.locker(f.civic);var destination=MunicipalRepairSupply.locker(retail);
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.IRON_INGOT,3));f.destination.setItem(0,new ItemStack(Items.OAK_SAPLING,2));
            f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&f.destination.getItem(0).getCount()==2,
                    "Missing local sticks prevent a complete recipe path");
            stock.setItem(1,new ItemStack(Items.STICK,2));f.advance();
            f.at(f.civic,origin);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:oak_sapling"),"A complete local tool recipe permits one actual seed pickup");
            f.at(retail,destination);f.duty();f.advance();
            h.assertTrue(job.repairCargo()==null&&count(stock,Items.OAK_SAPLING)==1,"Actual seed delivery settles custody");
            f.at(retail,table);f.duty();f.advance();
            h.assertTrue(count(stock,Items.IRON_AXE)==1&&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==0
                    &&count(stock,Items.OAK_SAPLING)==1,"Original native recipe consumes only local inputs");
            f.at(retail,root);f.duty();
            h.assertTrue(f.level.getBlockState(root).is(Blocks.OAK_SAPLING)&&count(stock,Items.OAK_SAPLING)==0
                    &&count(stock,Items.OAK_LOG)==0&&f.destination.getItem(0).getCount()==1
                    &&job.repairCargo()==null&&job.cursor()==0&&accounts(f).equals(before),"No extra seed, upstream iron, free wood or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void publicSeedDeliveryUnlocksOneNativeTimberPlanting(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var origin=MunicipalRepairSupply.locker(f.civic);var destination=MunicipalRepairSupply.locker(retail);
            var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.IRON_AXE));
            var modified=new ItemStack(Items.OAK_SAPLING);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified seed"));
            f.destination.setItem(2,modified);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&ItemStack.matches(f.destination.getItem(2),modified)
                    &&f.level.getBlockState(root).isAir()&&accounts(f).equals(before),"Modified seeds cannot authorize custody");
            f.destination.setItem(0,new ItemStack(Items.OAK_SAPLING,2));
            var property=f.state.property(f.civic.id());field(property,"locked",true);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&f.destination.getItem(0).getCount()==2,"Locked stock cannot be collected");
            field(property,"locked",false);
            var cap=new BlockPos(root.getX(),retail.groundY()+MunicipalTimberYard.CAP,root.getZ());
            f.level.setBlock(cap,Blocks.AIR.defaultBlockState(),18);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&f.destination.getItem(0).getCount()==2,"Unsafe plot cannot request seed");
            f.level.setBlock(cap,Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),18);f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null,"Actionable planting reserves existing engineer");
            f.at(f.civic,origin);f.body.setPos(Vec3.atBottomCenterOf(f.civic.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==2,"Remote body cannot collect seed");
            f.at(f.civic,origin);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:oak_sapling")
                    &&job.repairCargo().supplier().equals(f.civic.id())&&job.repairCargo().carrier().equals(f.worker.id())
                    &&f.destination.getItem(0).getCount()==1&&count(stock,Items.OAK_SAPLING)==0&&accounts(f).equals(before),"One actual seed changes custody");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            var loaded=decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(job.repairCargo().equals(loaded.repairCargo())&&decoded.totalGold()==before.total(),"Exact seed custody survives decoding");
            f.at(retail,destination);f.body.setPos(Vec3.atBottomCenterOf(retail.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(job.repairCargo()!=null&&count(stock,Items.OAK_SAPLING)==0,"Remote body cannot deposit seed");
            f.at(retail,destination);f.duty();
            h.assertTrue(job.repairCargo()==null&&count(stock,Items.OAK_SAPLING)==1
                    &&f.level.getBlockState(root).isAir()&&accounts(f).equals(before),"One attended delivery settles custody");
            f.advance();f.at(retail,root);f.duty();
            h.assertTrue(f.level.getBlockState(root).is(Blocks.OAK_SAPLING)&&count(stock,Items.OAK_SAPLING)==0
                    &&count(stock,Items.OAK_LOG)==0&&count(stock,Items.BARREL)==0
                    &&f.destination.getItem(0).getCount()==1&&ItemStack.matches(f.destination.getItem(2),modified)
                    &&job.repairCargo()==null&&job.cursor()==0&&accounts(f).equals(before),"Planting consumes delivered seed without minting wood or money");
            f.advance();f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==1
                    &&f.level.getBlockState(root).is(Blocks.OAK_SAPLING)&&accounts(f).equals(before),"Existing sapling waits for actual growth");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void supersededTimberSeedReturnsToOriginalPublicStock(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var locker=MunicipalRepairSupply.locker(f.source);
            var origin=MunicipalRepairSupply.locker(f.civic);var job=damage(f,locker);var before=accounts(f);
            f.level.setBlock(root,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.IRON_AXE));f.destination.setItem(0,new ItemStack(Items.OAK_SAPLING,2));
            f.advance();f.at(f.civic,origin);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:oak_sapling")
                    &&f.destination.getItem(0).getCount()==1&&count(stock,Items.OAK_SAPLING)==0,"One seed held by original cargo");
            author(f,locker);f.advance();
            h.assertTrue(job.complete()&&job.restored()==0&&job.repairWorker()==null&&job.repairCargo()!=null
                    &&accounts(f).equals(before),"External restoration preserves custody without payment");
            var property=f.state.property(f.civic.id());field(property,"locked",true);f.duty();
            h.assertTrue(job.repairCargo()!=null&&f.destination.getItem(0).getCount()==1&&accounts(f).equals(before),"Locked return owner holds custody pending");
            field(property,"locked",false);f.at(f.civic,origin);f.duty();f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==2
                    &&count(stock,Items.OAK_SAPLING)==0&&f.level.getBlockState(root).isAir()&&accounts(f).equals(before),"Unused seed returns once without payment or planting");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void publicIronTransfersUnlockOneFiniteTimberTool(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var job=damage(f,MunicipalRepairSupply.locker(f.source));
            var source=MunicipalRepairSupply.locker(f.civic);var destination=MunicipalRepairSupply.locker(retail);
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            var before=accounts(f);
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.STICK,2));stock.setItem(1,new ItemStack(Items.OAK_SAPLING));
            var named=new ItemStack(Items.IRON_INGOT);named.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated modified iron"));
            f.destination.setItem(0,new ItemStack(Items.IRON_INGOT,2));f.destination.setItem(2,named);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&count(stock,Items.IRON_INGOT)==0
                    &&f.destination.getItem(0).getCount()==2&&ItemStack.matches(f.destination.getItem(2),named)
                    &&accounts(f).equals(before),"An insufficient plain reserve cannot initiate a partial speculative delivery");
            f.destination.setItem(0,new ItemStack(Items.IRON_INGOT,4));
            var property=f.state.property(f.civic.id());field(property,"locked",true);f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null&&f.destination.getItem(0).getCount()==4,
                    "Locked public reserve is not an eligible iron source");
            field(property,"locked",false);f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null&&accounts(f).equals(before),
                    "The complete actual shortfall admits the original engineer");
            f.at(f.civic,source);f.body.setPos(Vec3.atBottomCenterOf(f.civic.entrance().offset(100,0,0)));f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==4,
                    "Logical source location cannot replace actual native pickup");
            for(int n=0;n<3;n++){
                f.at(f.civic,source);f.duty();
                h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:iron_ingot")
                        &&job.repairCargo().supplier().equals(f.civic.id())&&job.repairCargo().carrier().equals(f.worker.id())
                        &&f.destination.getItem(0).getCount()==3-n&&count(stock,Items.IRON_INGOT)==n
                        &&accounts(f).equals(before),"One real ordinary ingot is held by the existing cargo owner at pickup "+n);
                var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
                var loaded=decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
                h.assertTrue(job.repairCargo().equals(loaded.repairCargo())&&decoded.totalGold()==before.total(),
                        "The original Society codec retains the exact reserve ingredient and carrier");
                f.at(retail,destination);f.body.setPos(Vec3.atBottomCenterOf(retail.entrance().offset(100,0,0)));f.duty();
                h.assertTrue(job.repairCargo()!=null&&count(stock,Items.IRON_INGOT)==n,
                        "No remote deposit at a logical timber destination");
                f.at(retail,destination);f.duty();
                h.assertTrue(job.repairCargo()==null&&count(stock,Items.IRON_INGOT)==n+1
                        &&job.cursor()==0&&job.restored()==0&&accounts(f).equals(before),
                        "Actual physical deposit transfers one finite ingot without paying work");
                f.advance();
            }
            f.at(retail,table);f.duty();
            h.assertTrue(count(stock,Items.IRON_AXE)==1&&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==0
                    &&f.destination.getItem(0).getCount()==1&&ItemStack.matches(f.destination.getItem(2),named)
                    &&f.level.getBlockState(root).is(Blocks.OAK_LOG)&&job.repairCargo()==null&&job.cursor()==0
                    &&accounts(f).equals(before),"Three delivered ingots and two real sticks become one axe; source surplus, modified stock and original job are preserved");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void reserveIronReceiptSurvivesUnrelatedNativeNotification(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var locker=MunicipalRepairSupply.locker(f.source);
            var destination=MunicipalRepairSupply.locker(retail);var source=MunicipalRepairSupply.locker(f.civic);
            var job=damage(f,locker);var before=accounts(f);
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            // Native barrel setters remain authoritative. Inject one
            // synchronous unrelated mutation after actual insertion.
            class ChangingNotificationBarrel extends BarrelBlockEntity{
                boolean armed;
                ChangingNotificationBarrel(){super(destination,f.level.getBlockState(destination));}
                @Override public void setChanged(){
                    super.setChanged();
                    if(armed&&NativeSocietyMunicipalWaterReturnGameTests.count(this,Items.IRON_INGOT)==1){
                        armed=false;
                        getItem(8).shrink(1);
                        throw new IllegalStateException("Declared notification after reserve deposit");
                    }
                }
            }
            var stock=new ChangingNotificationBarrel();f.level.setBlockEntity(stock);
            stock.setItem(0,new ItemStack(Items.STICK,2));stock.setItem(1,new ItemStack(Items.OAK_SAPLING));
            stock.setItem(8,new ItemStack(Items.GOLD_INGOT,2));
            f.destination.setItem(0,new ItemStack(Items.IRON_INGOT,4));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker()),"Actual complete shortfall reserves the original worker");
            f.at(f.civic,source);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:iron_ingot")
                    &&f.destination.getItem(0).getCount()==3&&count(stock,Items.IRON_INGOT)==0,
                    "One actual source ingot is in existing saved cargo");
            f.at(retail,destination);stock.armed=true;Throwable caught=null;
            try{f.duty();}catch(java.lang.reflect.InvocationTargetException failure){caught=failure.getCause();}
            h.assertTrue(caught instanceof IllegalStateException&&!stock.armed
                    &&count(stock,Items.IRON_INGOT)==1&&count(stock,Items.GOLD_INGOT)==1
                    &&job.repairCargo()==null&&job.cursor()==0&&job.restored()==0
                    &&!(boolean)read(f.state,"reconstructionCommit")&&accounts(f).equals(before),
                    "The actual changed receiving slot settles custody even when another slot changes and native notification throws");
            var decoded=com.huntersandgates.citylife.CityLifeCodec.decode(com.huntersandgates.citylife.CityLifeCodec.encode(f.state));
            var loaded=decoded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(loaded.repairCargo()==null&&loaded.cursor()==0&&decoded.totalGold()==before.total(),
                    "Saved original repair cannot replay the accepted ingot");
            // Hold the next real source visit while checking that no
            // stale retained cargo can deposit again at the timber locker.
            var property=f.state.property(f.civic.id());field(property,"locked",true);
            f.duty();
            h.assertTrue(count(stock,Items.IRON_INGOT)==1&&count(stock,Items.GOLD_INGOT)==1
                    &&f.destination.getItem(0).getCount()==3&&job.repairCargo()==null&&accounts(f).equals(before),
                    "Repeated duty cannot deposit an ingot whose actual custody has ended");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void supersededTimberIronReturnsToOriginalPublicStock(GameTestHelper h)throws Exception{
        try(var f=timberFixture(h)){
            var retail=timberRetail(f);var stock=prepareTimberPlot(h,f,retail);
            var root=MunicipalTimberYard.root(retail);var locker=MunicipalRepairSupply.locker(f.source);
            var job=damage(f,locker);var before=accounts(f);var source=MunicipalRepairSupply.locker(f.civic);
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(Items.STICK,2));stock.setItem(1,new ItemStack(Items.OAK_SAPLING));
            stock.setItem(2,new ItemStack(Items.IRON_INGOT,2));
            f.destination.setItem(0,new ItemStack(Items.IRON_INGOT,2));f.advance();
            f.at(f.civic,source);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:iron_ingot")
                    &&f.destination.getItem(0).getCount()==1&&count(stock,Items.IRON_INGOT)==2,
                    "One genuine shortfall ingot changes custody");
            // External native restoration is a declared component input.
            author(f,locker);f.advance();
            h.assertTrue(job.complete()&&job.restored()==0&&job.repairWorker()==null&&job.repairCargo()!=null
                    &&accounts(f).equals(before),"An externally restored workshop earns no paid work or duplicate stock");
            var property=f.state.property(f.civic.id());field(property,"locked",true);f.duty();
            h.assertTrue(job.repairCargo()!=null&&f.destination.getItem(0).getCount()==1&&accounts(f).equals(before),
                    "A locked return owner holds exact cargo instead of deleting or duplicating it");
            field(property,"locked",false);f.at(f.civic,source);f.duty();f.duty();
            h.assertTrue(job.repairCargo()==null&&f.destination.getItem(0).getCount()==2
                    &&count(stock,Items.IRON_INGOT)==2&&count(stock,Items.IRON_AXE)==0&&accounts(f).equals(before),
                    "Unused reserve iron returns once to its actual original owner, not to timber or a new ledger");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void finishedGovernmentReserveWinsOverRetailRecipe(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.source);var job=damage(f,locker);var before=accounts(f);
            var retail=f.plan.powerFacilities().stream().filter(v->v.kind().name().equals("SUPERMARKET")).findFirst().orElseThrow();
            var donor=MunicipalRepairSupply.locker(retail);
            var table=new BlockPos(retail.footprint().minX()+8,retail.groundY()+1,retail.footprint().maxZ()-4);
            f.level.setBlock(donor,ModernFacilityTemplates.block(retail,donor.getX(),donor.getY(),donor.getZ()),18);
            f.level.setBlock(table,ModernFacilityTemplates.block(retail,table.getX(),table.getY(),table.getZ()),18);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(donor);
            stock.setItem(0,new ItemStack(Items.OAK_PLANKS,6));stock.setItem(1,new ItemStack(Items.OAK_SLAB,2));
            f.destination.setItem(0,new ItemStack(Items.BARREL));f.advance();
            f.at(f.civic,MunicipalRepairSupply.locker(f.civic));f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().supplier().equals(f.civic.id())
                    &&f.destination.isEmpty()&&count(stock,Items.OAK_PLANKS)==6&&count(stock,Items.OAK_SLAB)==2
                    &&count(stock,Items.BARREL)==0&&accounts(f).equals(before),
                    "A real finished government spare keeps priority over speculative retail production");
            f.at(f.source,locker);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(locker) instanceof BarrelBlockEntity restored&&restored.isEmpty()
                    &&count(stock,Items.OAK_PLANKS)==6&&count(stock,Items.OAK_SLAB)==2,
                    "Installing the original reserve leaves alternative materials untouched");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void reserveRecoveryRejectsForeignNativeContainerMetadata(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.source);var donor=MunicipalRepairSupply.locker(f.civic);
            var job=damage(f,locker);var before=accounts(f);
            f.destination.setItem(0,new ItemStack(Items.BARREL,2));
            var registries=f.level.registryAccess();
            var ordinary=f.destination.saveWithFullMetadata(registries);
            // Preserve actual native metadata, rather than fabricating a
            // second inventory or checking only the logical property lock.
            var locked=ordinary.copy();locked.putString("Lock","Declared foreign lock");
            var lockedStock=new BarrelBlockEntity(donor,f.level.getBlockState(donor));
            lockedStock.loadWithComponents(locked,registries);f.level.setBlockEntity(lockedStock);
            h.assertTrue(f.level.getBlockEntity(donor)==lockedStock
                    &&!lockedStock.saveWithoutMetadata(registries).getString("Lock").isEmpty(),
                    "The native barrel really carries a foreign inventory lock");
            f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null
                    &&count(lockedStock,Items.BARREL)==2&&accounts(f).equals(before),
                    "Even an otherwise public original cell cannot admit locked native reserve stock");
            var named=ordinary.copy();named.putString("CustomName","{\"text\":\"Declared foreign reserve\"}");
            var namedStock=new BarrelBlockEntity(donor,f.level.getBlockState(donor));
            namedStock.loadWithComponents(named,registries);f.level.setBlockEntity(namedStock);
            h.assertTrue(f.level.getBlockEntity(donor)==namedStock
                    &&namedStock.saveWithoutMetadata(registries).contains("CustomName"),
                    "The original cell really carries a named foreign native inventory");
            f.advance();
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()==null
                    &&count(namedStock,Items.BARREL)==2&&accounts(f).equals(before),
                    "Named native reserve stock is not an eligible ordinary municipal owner");
            var loot=ordinary.copy();loot.remove("Items");
            loot.putString("LootTable","minecraft:chests/simple_dungeon");loot.putLong("LootTableSeed",937L);
            var lootStock=new BarrelBlockEntity(donor,f.level.getBlockState(donor));
            lootStock.loadWithComponents(loot,registries);f.level.setBlockEntity(lootStock);
            var pending=lootStock.saveWithoutMetadata(registries);
            h.assertTrue(pending.contains("LootTable")&&pending.getLong("LootTableSeed")==937L,
                    "The declared native barrel genuinely holds an unrealized loot table");
            f.advance();
            var stillPending=lootStock.saveWithoutMetadata(registries);
            // No native slot inspection in this assertion: a slot read
            // would itself realize the loot table we are testing.
            h.assertTrue(stillPending.equals(pending)&&job.repairWorker()==null&&job.repairCargo()==null
                    &&f.level.getBlockState(locker).isAir()&&accounts(f).equals(before),
                    "Reserve search never realizes native loot or claims a free replacement");
            // Restore the declared genuine plain stock, not loot output.
            var plainStock=new BarrelBlockEntity(donor,f.level.getBlockState(donor));
            plainStock.loadWithComponents(ordinary,registries);f.level.setBlockEntity(plainStock);
            f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.repairCargo()==null
                    &&count(plainStock,Items.BARREL)==2,
                    "Removing foreign metadata restores the ordinary finite reserve path");
            f.at(f.civic,donor);f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:barrel")
                    &&count(plainStock,Items.BARREL)==1&&accounts(f).equals(before),
                    "Actual plain public stock and attended collection retain their original behavior");
            f.at(f.source,locker);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(locker) instanceof BarrelBlockEntity restored&&restored.isEmpty()
                    &&count(plainStock,Items.BARREL)==1,
                    "One actual reserve is consumed only at the original empty replacement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void unusedCivicReserveReturnsToOriginalDonorAfterExternalRestoration(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var locker=MunicipalRepairSupply.locker(f.source);var donor=MunicipalRepairSupply.locker(f.civic);
            var job=damage(f,locker);var before=accounts(f);
            f.destination.setItem(0,new ItemStack(Items.BARREL));f.advance();
            f.at(f.civic,donor);f.duty();
            h.assertTrue(job.repairCargo()!=null&&f.destination.isEmpty()&&accounts(f).equals(before),
                    "One actual public reserve is retained by the original carrier");
            // External native restoration is declared; the preceding player
            // contribution regression independently covers its real placement.
            author(f,locker);var restored=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            restored.setItem(0,new ItemStack(Items.GOLD_INGOT,2));
            f.advance();
            h.assertTrue(job.complete()&&job.restored()==0&&job.repairWorker()==null&&job.repairCargo()!=null
                    &&count(restored,Items.GOLD_INGOT)==2&&accounts(f).equals(before),
                    "External storage is not overwritten or paid; unused reserve keeps its return obligation");
            var property=f.state.property(f.civic.id());field(property,"locked",true);f.duty();
            h.assertTrue(job.repairCargo()!=null&&f.destination.isEmpty()&&accounts(f).equals(before),
                    "Locked original donor cannot silently discard or deposit the retained item");
            field(property,"locked",false);f.at(f.civic,donor);f.duty();
            h.assertTrue(job.repairCargo()==null&&count(f.destination,Items.BARREL)==1
                    &&count(restored,Items.GOLD_INGOT)==2&&accounts(f).equals(before),
                    "The same actual carrier returns exactly one unused reserve to the original public owner without a sale");
            f.duty();f.advance();
            h.assertTrue(count(f.destination,Items.BARREL)==1&&count(restored,Items.GOLD_INGOT)==2&&accounts(f).equals(before),
                    "The original completed receipt prevents repeated return or reconstruction");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedOriginalTerminalCanBeRebuiltThroughOneRestrictedNativeSale(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();var locker=MunicipalRepairSupply.locker(f.source);
            prepareTerminalBoundary(h,f);
            var expected=f.level.getBlockState(terminal);
            h.assertTrue(expected.is(Blocks.LECTERN)&&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity,
                    "The real authored original terminal has a native lectern owner");
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN,2));
            seller.player.setShiftKeyDown(true);
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before)&&count(f.origin,Items.LECTERN)==0,
                    "An intact terminal cannot authorize emergency stock");
            var original=(LecternBlockEntity)f.level.getBlockEntity(terminal);
            original.setBook(new ItemStack(Items.WRITABLE_BOOK));
            f.level.setBlock(terminal,expected.setValue(LecternBlock.HAS_BOOK,true),18);
            h.assertTrue(!original.getBook().isEmpty(),"The original native terminal actually holds a book before damage");
            var job=damage(f,terminal);
            h.assertTrue(job.blocks().size()==1&&job.blocks().getFirst().block().equals("minecraft:lectern")
                    &&f.level.getBlockState(terminal).isAir()&&f.level.getBlockEntity(terminal)==null,
                    "The original block record survives, not its native book inventory");
            seller.player.setShiftKeyDown(false);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A lost terminal cannot authorize ordinary intake or an unrequested emergency sale");
            seller.player.setShiftKeyDown(true);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.offset(100,0,0)));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),"Remote recovery sale is denied");
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));
            var modified=new ItemStack(Items.LECTERN);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Declared modified terminal"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,modified);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet,
                    "Modified replacement stock is denied without paying or consuming it");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN,2));
            var sale=MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id());
            h.assertTrue(sale.ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.LECTERN)==1
                    &&f.state.publicBalance(0)==before.treasury()-12&&PlayerGuildFunds.balance(seller.player)==wallet+12,
                    "The surviving original stock owner buys exactly one plain replacement at the existing development intake price: result="
                    +sale+", hand="+seller.player.getMainHandItem().getCount()+", stock="+count(f.origin,Items.LECTERN)
                    +", treasuryDelta="+(f.state.publicBalance(0)-before.treasury())+", walletDelta="+(PlayerGuildFunds.balance(seller.player)-wallet)
                    +", shift="+seller.player.isShiftKeyDown()+", status="+CityReconstruction.supplyStatus(f.level,f.state,f.source));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&count(f.origin,Items.LECTERN)==1,"Retained stock prevents repeating the emergency purchase");
            attendTerminal(h,f);f.advance();var after=accounts(f);
            h.assertTrue(job.complete()&&job.restored()==1&&job.repairCargo()==null&&count(f.origin,Items.LECTERN)==0
                    &&f.level.getBlockState(terminal).equals(expected)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored
                    &&restored!=original&&restored.getBook().isEmpty()
                    &&after.treasury()==before.treasury()-13&&after.cash()+after.wages()==before.cash()+before.wages()+1
                    &&after.sales()==before.sales()&&after.wages()==before.wages()+45
                    &&after.workerGold()==before.workerGold()+45
                    &&after.total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "The original engineer consumes one actual lectern and restores an empty terminal, settling the existing fee and wage once without book or cash duplication");
            f.advance();h.assertTrue(accounts(f).equals(after)&&!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),
                    "A completed terminal repair cannot replay the sale, replacement or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedTerminalIsCraftedFromFiniteMixedNativeStock(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var terminal=f.source.terminal();prepareTerminalBoundary(h,f);var expected=f.level.getBlockState(terminal);
            var original=(LecternBlockEntity)f.level.getBlockEntity(terminal);
            original.setBook(new ItemStack(Items.WRITABLE_BOOK));
            f.level.setBlock(terminal,expected.setValue(LecternBlock.HAS_BOOK,true),18);
            h.assertTrue(!original.getBook().isEmpty(),"The destroyed original owns a real book before damage");
            var job=damage(f,terminal);var before=accounts(f);
            var namedSlabs=new ItemStack(Items.OAK_SLAB,4);namedSlabs.set(DataComponents.CUSTOM_NAME,Component.literal("Modified slabs"));
            var namedShelf=new ItemStack(Items.BOOKSHELF);namedShelf.set(DataComponents.CUSTOM_NAME,Component.literal("Modified bookshelf"));
            f.origin.setItem(0,new ItemStack(Items.OAK_SLAB,3));f.origin.setItem(1,new ItemStack(Items.BOOKSHELF,2));f.origin.setItem(2,namedSlabs);
            f.advance();f.duty();
            h.assertTrue(job.cursor()==0&&job.repairWorker()==null&&job.repairCargo()==null
                    &&f.origin.getItem(0).getCount()==3&&f.origin.getItem(1).getCount()==2
                    &&ItemStack.matches(f.origin.getItem(2),namedSlabs)&&count(f.origin,Items.LECTERN)==0&&accounts(f).equals(before),
                    "Insufficient plain slabs cannot authorize a partial mixed recipe or consume the other ingredient");
            f.origin.setItem(0,new ItemStack(Items.OAK_SLAB,8));f.origin.setItem(1,namedShelf);
            f.advance();f.duty();
            h.assertTrue(job.repairWorker()==null&&f.origin.getItem(0).getCount()==8
                    &&ItemStack.matches(f.origin.getItem(1),namedShelf)&&count(f.origin,Items.LECTERN)==0&&accounts(f).equals(before),
                    "A modified bookshelf cannot substitute for the exact ordinary recipe ingredient");
            f.origin.setItem(1,new ItemStack(Items.BOOKSHELF,2));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));
            f.advance();f.duty();
            h.assertTrue(f.worker.id().equals(job.repairWorker())&&job.cursor()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.LECTERN)==0&&f.origin.getItem(0).getCount()==8
                    &&f.origin.getItem(1).getCount()==2&&accounts(f).equals(before),
                    "Ready ingredients reserve the original engineer but do not substitute for actual bench attendance");
            f.at(f.source,bench(f.source));f.duty();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.origin.getItem(0).getCount()==4&&f.origin.getItem(1).getCount()==1
                    &&ItemStack.matches(f.origin.getItem(2),namedSlabs)&&count(f.origin,Items.LECTERN)==1
                    &&f.level.getBlockState(terminal).isAir()&&accounts(f).equals(before),
                    "Exactly four plain slabs and one plain bookshelf become one registered native lectern without payment or placement");
            job=f.checkpoint(job);f.duty();
            h.assertTrue(job.cursor()==0&&count(f.origin,Items.LECTERN)==1&&f.origin.getItem(0).getCount()==4
                    &&f.origin.getItem(1).getCount()==1&&accounts(f).equals(before),
                    "Intermediate save decoding and repeated duty cannot craft another replacement despite surplus ingredients");
            attendTerminal(h,f);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(terminal).equals(expected)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored&&restored!=original&&restored.getBook().isEmpty()
                    &&count(f.origin,Items.LECTERN)==0&&f.origin.getItem(0).getCount()==4
                    &&f.origin.getItem(1).getCount()==1&&ItemStack.matches(f.origin.getItem(2),namedSlabs)
                    &&count(f.origin,Items.WRITABLE_BOOK)==0&&count(f.origin,Items.GOLD_INGOT)==5,
                    "The original attended repair installs one empty terminal without recovering destroyed contents or consuming surplus ingredients");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&count(f.origin,Items.LECTERN)==0
                    &&f.origin.getItem(0).getCount()==4&&f.origin.getItem(1).getCount()==1&&accounts(f).equals(paid),
                    "Completed recovery cannot replay either recipe or settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedTerminalCanProcessFiniteUpstreamIngredients(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var terminal=f.source.terminal();prepareTerminalBoundary(h,f);var expected=f.level.getBlockState(terminal);
            var job=damage(f,terminal);var before=accounts(f);
            var namedBooks=new ItemStack(Items.BOOK,3);namedBooks.set(DataComponents.CUSTOM_NAME,Component.literal("Modified books"));
            f.origin.setItem(0,new ItemStack(Items.OAK_LOG,2));f.origin.setItem(1,new ItemStack(Items.BOOK,3));
            f.at(f.source,bench(f.source));f.advance();f.duty();
            h.assertTrue(job.cursor()==0&&job.repairWorker()==null&&count(f.origin,Items.OAK_LOG)==2
                    &&count(f.origin,Items.OAK_PLANKS)==0&&count(f.origin,Items.BOOK)==3&&accounts(f).equals(before),
                    "Two logs cannot finish the nine-plank prerequisite chain; no speculative intermediate production");
            f.origin.setItem(0,new ItemStack(Items.OAK_LOG,3));f.origin.setItem(1,namedBooks);
            f.advance();f.duty();
            h.assertTrue(job.repairWorker()==null&&count(f.origin,Items.OAK_LOG)==3
                    &&count(f.origin,Items.OAK_PLANKS)==0&&ItemStack.matches(f.origin.getItem(1),namedBooks)&&accounts(f).equals(before),
                    "The entire chain must have actual ordinary books, not modified substitutes");
            f.origin.setItem(1,new ItemStack(Items.BOOK,3));
            for(int i=0;i<f.origin.getContainerSize();i++)if(f.origin.getItem(i).isEmpty())
                f.origin.setItem(i,new ItemStack(Items.STONE,64));
            f.advance();f.duty();
            h.assertTrue(job.repairWorker()==null&&count(f.origin,Items.OAK_LOG)==3
                    &&count(f.origin,Items.OAK_PLANKS)==0&&count(f.origin,Items.BOOK)==3&&accounts(f).equals(before),
                    "No output space for the first plank batch means no live material or monetary mutation");
            for(int i=0;i<f.origin.getContainerSize();i++)if(f.origin.getItem(i).is(Items.STONE))f.origin.setItem(i,ItemStack.EMPTY);
            f.advance();h.assertTrue(f.worker.id().equals(job.repairWorker()),"Complete finite chain reserves the same original engineer");
            // Ordered expectations: log, slab, log, log, bookshelf, lectern.
            int[][] expectedStock={{2,4,0,3,0,0},{2,1,6,3,0,0},{1,5,6,3,0,0},
                    {0,9,6,3,0,0},{0,3,6,0,1,0},{0,3,2,0,0,1}};
            var items=List.of(Items.OAK_LOG,Items.OAK_PLANKS,Items.OAK_SLAB,Items.BOOK,Items.BOOKSHELF,Items.LECTERN);
            for(int stage=0;stage<expectedStock.length;stage++){
                f.duty();
                for(int i=0;i<items.size();i++)h.assertTrue(count(f.origin,items.get(i))==expectedStock[stage][i],
                        "Exactly one native batch at stage "+stage+" for "+items.get(i));
                h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                        &&f.worker.id().equals(job.repairWorker())&&f.level.getBlockState(terminal).isAir()
                        &&accounts(f).equals(before),"Intermediate production never counts as reconstruction, sale or paid work");
                if(stage==1)job=f.checkpoint(job);
            }
            f.duty();h.assertTrue(count(f.origin,Items.LECTERN)==1&&count(f.origin,Items.OAK_PLANKS)==3
                    &&count(f.origin,Items.OAK_SLAB)==2&&accounts(f).equals(before),"Finished stock prevents production replay");
            attendTerminal(h,f);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(terminal).equals(expected)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored&&restored.getBook().isEmpty()
                    &&count(f.origin,Items.LECTERN)==0&&count(f.origin,Items.OAK_PLANKS)==3
                    &&count(f.origin,Items.OAK_SLAB)==2&&count(f.origin,Items.GOLD_INGOT)==5,
                    "Only original attended placement consumes the one completed terminal, preserving all real surplus");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&accounts(f).equals(paid)
                    &&count(f.origin,Items.OAK_PLANKS)==3&&count(f.origin,Items.OAK_SLAB)==2,
                    "Original job completion and save decoding cannot replay production or settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void emergencyIntakeBuysOnlyFinalMissingRecipeIngredient(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();prepareTerminalBoundary(h,f);var expected=f.level.getBlockState(terminal);
            var job=damage(f,terminal);var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            f.origin.setItem(0,new ItemStack(Items.OAK_LOG,3));
            seller.player.setPos(Vec3.atBottomCenterOf(MunicipalRepairSupply.locker(f.source).north(2)));
            seller.player.setShiftKeyDown(true);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK,2));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==2&&count(f.origin,Items.BOOK)==0
                    &&accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet,
                    "An incomplete offered ingredient cannot unlock the entire terminal recipe; no partial purchase");
            var named=new ItemStack(Items.BOOK,3);named.set(DataComponents.CUSTOM_NAME,Component.literal("Modified books"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,named);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&ItemStack.matches(seller.player.getMainHandItem(),named)&&accounts(f).equals(before),
                    "Modified ingredients are not eligible stock");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE,8));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before),"An unrelated hardware input cannot authorize a purchase");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK,5));
            h.assertTrue(MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==2&&count(f.origin,Items.BOOK)==3
                    &&count(f.origin,Items.OAK_LOG)==3&&f.state.publicBalance(0)==before.treasury()-6
                    &&PlayerGuildFunds.balance(seller.player)==wallet+6,
                    "The original treasury buys exactly the three offered books that unlock the feasible native recipe chain");
            var purchased=accounts(f);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(purchased)&&seller.player.getMainHandItem().getCount()==2,
                    "Once the full recipe is feasible, emergency ingredient demand cannot replay");
            f.at(f.source,bench(f.source));f.advance();
            h.assertTrue(f.worker.id().equals(job.repairWorker()),"The actual purchased inputs make the existing repair production eligible");
            for(int stage=0;stage<6;stage++)f.duty();
            h.assertTrue(count(f.origin,Items.LECTERN)==1&&count(f.origin,Items.BOOK)==0
                    &&count(f.origin,Items.OAK_LOG)==0&&count(f.origin,Items.OAK_PLANKS)==3
                    &&count(f.origin,Items.OAK_SLAB)==2&&job.cursor()==0&&accounts(f).equals(purchased),
                    "Only original native batches turn actual bought and retained stock into one replacement");
            attendTerminal(h,f);f.advance();assertPaidOnce(h,f,job,purchased,1);
            var after=accounts(f);
            h.assertTrue(f.level.getBlockState(terminal).equals(expected)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored&&restored.getBook().isEmpty()
                    &&count(f.origin,Items.LECTERN)==0&&after.total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "Actual reconstruction restores empty intake and conserves total money");
            f.advance();h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(after),"Restored terminal closes its scoped emergency sale");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void ordinaryIntakeBuysOnlyMissingFurnaceCobblestone(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var furnace=MunicipalOreYard.furnace(f.source);var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE,4));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "An intact furnace cannot authorize a recovery-only ingredient quote");
            var job=damage(f,furnace);f.origin.setItem(0,new ItemStack(Items.COBBLESTONE,7));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:cobblestone")&&quote.count()==1&&quote.total()==1,
                    "Only the one actually missing cobblestone is needed");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==3&&count(f.origin,Items.COBBLESTONE)==8
                    &&f.state.publicBalance(0)==before.treasury()-1&&PlayerGuildFunds.balance(seller.player)==wallet+1,
                    "The existing wallet and stock transaction buys one actual ordinary input");
            var purchased=accounts(f);
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&accounts(f).equals(purchased),"The original quote cannot replay after recipe readiness");
            f.at(f.source,bench(f.source));f.advance();f.duty();
            h.assertTrue(count(f.origin,Items.COBBLESTONE)==0&&count(f.origin,Items.FURNACE)==1
                    &&job.cursor()==0&&accounts(f).equals(purchased),"Original engineer crafts the exact actual purchased and retained stock");
            f.at(f.source,furnace);f.advance();assertPaidOnce(h,f,job,purchased,1);
            h.assertTrue(f.level.getBlockEntity(furnace) instanceof FurnaceBlockEntity restored&&restored.isEmpty()
                    &&count(f.origin,Items.FURNACE)==0&&accounts(f).total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "Actual repair installs the pristine furnace with conserved funds");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void donatedNativeBarrelRestartsIntakeWithoutReplayingDestroyedStock(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var locker=MunicipalRepairSupply.locker(f.source);var floor=locker.below();
            var original=f.origin;var furnace=MunicipalOreYard.furnace(f.source);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));var before=accounts(f);
            long wallet=PlayerGuildFunds.balance(seller.player);
            CityReconstruction.observe(f.level,List.of(furnace,locker));var job=pending(f,furnace);
            f.level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);
            f.at(f.source,furnace);
            f.advance();
            h.assertTrue(f.level.getBlockEntity(locker)==null&&!job.complete()&&accounts(f).equals(before),
                    "A lost stock owner remains absent until an explicit real contribution");
            h.assertTrue(CityReconstruction.supplyStatus(f.level,f.state,f.source).stream().anyMatch(s->s.contains("Stock barrel destroyed")),
                    "The original supplier status explains the physical bootstrap");
            // Declare a supported native placement face. No replacement storage
            // or contents are installed by the fixture after the damage.
            f.level.setBlock(floor,Blocks.SMOOTH_STONE.defaultBlockState(),18);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.south(2)));
            seller.player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BARREL,2));
            seller.player.setShiftKeyDown(false);
            h.assertTrue(!nativePlaceBarrel(seller.player,floor).consumesAction()&&seller.player.getMainHandItem().getCount()==2
                    &&f.level.getBlockState(locker).isAir(),"Ordinary unauthorized placement remains canceled with native item rollback");
            seller.player.setShiftKeyDown(true);
            var named=new ItemStack(Items.BARREL);named.set(DataComponents.CUSTOM_NAME,Component.literal("Declared modified barrel"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,named);
            h.assertTrue(!nativePlaceBarrel(seller.player,floor).consumesAction()&&ItemStack.matches(seller.player.getMainHandItem(),named)
                    &&f.level.getBlockState(locker).isAir(),"Modified container placement cannot enter the municipal inventory owner");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BARREL,2));
            seller.player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.STICK));
            h.assertTrue(!nativePlaceBarrel(seller.player,floor).consumesAction()&&seller.player.getMainHandItem().getCount()==2
                    &&f.level.getBlockState(locker).isAir(),"An ambiguous nonempty offhand cannot authorize the bootstrap");
            seller.player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            h.assertTrue(nativePlaceBarrel(seller.player,floor).consumesAction()&&seller.player.getMainHandItem().getCount()==1
                    &&f.level.getBlockEntity(locker) instanceof BarrelBlockEntity replacement&&replacement!=original&&replacement.isEmpty(),
                    "A genuine native block-item placement consumes one real barrel and creates a distinct empty inventory");
            f.origin=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            h.assertTrue(accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet
                    &&count(f.origin,Items.FURNACE)==0&&count(f.origin,Items.GOLD_INGOT)==0,
                    "No lost furnace, stored gold, fee, wage or purchase is created by the contribution");
            job=f.checkpoint(job);
            h.assertTrue(!job.complete()&&f.origin.isEmpty(),"Native Society decoding keeps the pending repair and new empty native storage");
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FURNACE,2));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==16
                    &&MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&count(f.origin,Items.FURNACE)==1,
                    "Ordinary intake uses the restored original inventory and one newly purchased real furnace");
            f.at(f.source,furnace);f.advance();var after=accounts(f);
            h.assertTrue(job.complete()&&job.restored()==1&&count(f.origin,Items.FURNACE)==0
                    &&f.level.getBlockEntity(furnace) instanceof FurnaceBlockEntity restored&&restored.isEmpty()
                    &&after.treasury()==before.treasury()-17&&after.cash()+after.wages()==before.cash()+before.wages()+1
                    &&after.sales()==before.sales()&&PlayerGuildFunds.balance(seller.player)==wallet+16
                    &&after.total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "Existing reconstruction resumes with actual new materials and the original conserved accounts");
        }h.succeed();
    }

    private static net.minecraft.world.InteractionResult nativePlaceBarrel(net.minecraft.server.level.ServerPlayer player,BlockPos floor){
        var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false);
        return net.neoforged.neoforge.common.CommonHooks.onPlaceItemIntoWorld(
                new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void orderedWorkshopDamageCanRecoverIntakeWithoutSkippingAnyRepair(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var furnace=MunicipalOreYard.furnace(f.source);var bench=bench(f.source);var terminal=f.source.terminal();
            prepareTerminalBoundary(h,f);
            var locker=MunicipalRepairSupply.locker(f.source);
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));
            seller.player.setShiftKeyDown(true);
            CityReconstruction.observe(f.level,List.of(furnace,bench,terminal));
            var job=pending(f,furnace);var originalId=job.id();var records=List.copyOf(job.blocks());
            h.assertTrue(f.state.repairs().size()==1&&records.size()==3
                    &&records.stream().map(CityLifeState.RepairBlock::block).toList().equals(List.of("minecraft:furnace","minecraft:crafting_table","minecraft:lectern")),
                    "A mixed incident preserves one original ordered record with its intake terminal last");
            for(var position:List.of(furnace,bench,terminal))f.level.setBlock(position,Blocks.AIR.defaultBlockState(),18);
            f.advance();
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN,2));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==2,
                    "A future terminal record cannot bypass the current furnace or reserve premature stock");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_INGOT,8));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet,
                    "Recorded terminal loss does not create general material intake or payments");
            var positions=List.of(furnace,bench,terminal);
            var items=List.of(Items.FURNACE,Items.CRAFTING_TABLE,Items.LECTERN);
            long[] prices={16,4,12};long purchased=0;
            for(int i=0;i<positions.size();i++){
                var item=items.get(i);var point=positions.get(i);
                seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item,2));
                purchased+=prices[i];
                h.assertTrue(MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                        &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,item)==1
                        &&f.state.publicBalance(0)==before.treasury()-purchased-i
                        &&PlayerGuildFunds.balance(seller.player)==wallet+purchased,
                        "One exact current hardware input enters the surviving stock at its original quote");
                h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                        &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,item)==1,
                        "An existing replacement reservation denies replay of the emergency sale");
                if(point.equals(terminal))attendTerminal(h,f);else f.at(f.source,point);
                f.advance();
                h.assertTrue(job.cursor()==i+1&&job.restored()==i+1&&count(f.origin,item)==0
                        &&job.blocks().equals(records)&&job.id().equals(originalId),
                        "The same engineer consumes the actual material and advances exactly one original record");
                if(i<positions.size()-1){
                    h.assertTrue(f.level.getBlockState(terminal).isAir()&&!job.complete(),
                            "Restoring earlier hardware does not pretend the terminal is restored");
                    job=f.checkpoint(job);
                    h.assertTrue(job.id().equals(originalId)&&job.blocks().equals(records)&&job.cursor()==i+1,
                            "Saved decoding retains the original ordered paid prefix and remaining dependency");
                }
            }
            var after=accounts(f);
            h.assertTrue(job.complete()&&job.repairWorker()==null&&job.repairCargo()==null
                    &&f.level.getBlockEntity(furnace) instanceof FurnaceBlockEntity restoredFurnace&&restoredFurnace.isEmpty()
                    &&f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restoredTerminal&&restoredTerminal.getBook().isEmpty()
                    &&after.treasury()==before.treasury()-35&&after.cash()+after.wages()==before.cash()+before.wages()+3
                    &&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                    &&after.sales()==before.sales()&&count(f.origin,Items.GOLD_INGOT)==5
                    &&after.total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "Three real replacements restore the complete original order with three fees, one ordinary wage and conserved funds");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN));
            f.advance();h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(after),"Restored terminal closes emergency intake without a second payment");
        }h.succeed();
    }

    /** The existing component fixture loads the exact footprint, not the
     * external neighbors of a north-edge terminal. Declare the original
     * inspection halo as setup; production still never forces chunks. */
    private static void prepareTerminalBoundary(GameTestHelper h,NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        var terminal=f.source.terminal();
        for(int dx:new int[]{-2,0,2})for(int dz:new int[]{-2,0,2}){
            var position=terminal.offset(dx,0,dz);
            f.level.getChunk(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
            h.assertTrue(f.level.hasChunkAt(position),"Original native placement inspection halo is loaded");
        }
        author(f,terminal.below());
        var stand=terminal.relative(f.source.facing().getOpposite());
        author(f,stand.below());author(f,stand);author(f,stand.above());
        // The template facade remains at the original two-block inward cell.
        var wall=stand.relative(f.source.facing().getOpposite());
        author(f,wall);author(f,wall.above());
    }
    /** This is declared endpoint attendance, not a walked route. Stand at
     * the real one-block interior forecourt rather than outside the deed. */
    private static void attendTerminal(GameTestHelper h,NativeSocietyMunicipalWaterReturnGameTests.Fixture f)throws Exception{
        var stand=f.source.terminal().relative(f.source.facing().getOpposite());
        h.assertTrue(f.worker.trip()==null&&f.source.usableBounds().contains(Vec3.atBottomCenterOf(stand))
                &&f.level.getBlockState(stand).isAir()&&f.level.getBlockState(stand.above()).isAir(),
                "Actual supported original forecourt stance is inside the usable property");
        field(f.worker,"location",f.source.id());field(f.worker,"destination","");
        field(f.worker,"routine",CityLifeState.Routine.WORKING);
        f.body.setPos(Vec3.atBottomCenterOf(stand));f.body.setDeltaMovement(Vec3.ZERO);
    }

    private record Accounts(long treasury,long total,long cash,long sales,long wages,long workerGold){}
    private static Accounts accounts(NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        var company=f.company();return new Accounts(f.state.publicBalance(0),f.state.totalGold(),company.cash(),company.totalSales(),company.totalWages(),f.worker.gold());
    }
    private static void assertPaidOnce(GameTestHelper h,NativeSocietyMunicipalWaterReturnGameTests.Fixture f,
                                      CityLifeState.RepairJob job,Accounts before,int records){
        var after=accounts(f);
        h.assertTrue(job.complete()&&job.restored()==records&&job.repairWorker()==null&&job.repairCargo()==null&&!job.bucketReturn()
                &&after.treasury()==before.treasury()-records&&after.cash()+after.wages()==before.cash()+before.wages()+records
                &&after.sales()==before.sales()&&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                &&after.total()==before.total(),
                "Exactly the original attended work fees and one ordinary wage settle once while all original gold is conserved; local hardware has no courier sale or cargo");
    }
    private static NativeSocietyMunicipalWaterReturnGameTests.Fixture fixture(GameTestHelper h,String policy)throws Exception{
        var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,policy);
        try{
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());return f;
        }catch(Exception|Error failure){f.close();throw failure;}
    }
    private static NativeSocietyMunicipalWaterReturnGameTests.Fixture timberFixture(GameTestHelper h)throws Exception{
        var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true,true);
        try{author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());return f;}
        catch(Exception|Error failure){f.close();throw failure;}
    }
    private static InfrastructurePlan.Facility timberRetail(NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        return f.plan.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalTimberSupplier).findFirst().orElseThrow();
    }
    private static BarrelBlockEntity prepareTimberPlot(GameTestHelper h,NativeSocietyMunicipalWaterReturnGameTests.Fixture f,
                                                       InfrastructurePlan.Facility retail){
        var b=retail.footprint();var donor=MunicipalRepairSupply.locker(retail);
        var table=new BlockPos(b.minX()+8,retail.groundY()+1,b.maxZ()-4);
        f.level.setBlock(donor,ModernFacilityTemplates.block(retail,donor.getX(),donor.getY(),donor.getZ()),18);
        f.level.setBlock(table,ModernFacilityTemplates.block(retail,table.getX(),table.getY(),table.getZ()),18);
        for(int x=MunicipalTimberYard.MIN_X;x<=MunicipalTimberYard.MAX_X;x++)
            for(int z=MunicipalTimberYard.MIN_Z;z<=MunicipalTimberYard.MAX_Z;z++)
                for(int y=retail.groundY();y<=retail.groundY()+MunicipalTimberYard.CAP;y++){
                    var pos=new BlockPos(b.minX()+x,y,b.minZ()+z);
                    f.level.setBlock(pos,ModernFacilityTemplates.block(retail,pos.getX(),pos.getY(),pos.getZ()),18);
                }
        var stock=(BarrelBlockEntity)f.level.getBlockEntity(donor);
        h.assertTrue(stock!=null&&stock.isEmpty()&&f.destination.isEmpty()
                &&f.level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING),
                "The declared native timber component uses independent stock and ordinary NPC block-work rules");
        return stock;
    }
    private static BlockPos bench(InfrastructurePlan.Facility source){
        return new BlockPos(source.footprint().minX()+9,source.groundY()+1,source.footprint().maxZ()-4);
    }
    private static void author(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        f.level.setBlock(position,ModernFacilityTemplates.block(f.source,position.getX(),position.getY(),position.getZ()),18);
    }
    private static CityLifeState.RepairJob damage(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        CityReconstruction.observe(f.level,List.of(position));f.level.setBlock(position,Blocks.AIR.defaultBlockState(),18);return pending(f,position);
    }
    private static CityLifeState.RepairJob pending(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        var point=new CityLifeState.Position(position.getX(),position.getY(),position.getZ());
        return f.state.repairs().stream().filter(j->j.facility().equals(f.source.id())&&!j.complete()
                &&j.blocks().stream().anyMatch(b->b.position().equals(point))).findFirst().orElseThrow();
    }
}
