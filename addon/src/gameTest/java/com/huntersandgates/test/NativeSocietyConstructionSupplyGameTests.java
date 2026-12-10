package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServicesState;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared finite native input components. Recipe-manager preflight is
 * read-only; the separate furnace case waits for ordinary native elapsed
 * time, and the concrete case uses actual water, blocks and saved custody.
 * These do not claim natural regional producers or traveled procurement. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyConstructionSupplyGameTests {
    private NativeSocietyConstructionSupplyGameTests(){}
    private record Case(Item output,int count,List<ItemStack> inputs){}
    private static ItemStack stack(Item item,int count){return new ItemStack(item,count);}
    private static Case recipe(Item output,int count,ItemStack... inputs){return new Case(output,count,List.of(inputs));}
    private static List<Case> cases(){return List.of(
            recipe(Items.WHITE_CONCRETE,1,stack(Items.SAND,4),stack(Items.GRAVEL,4),stack(Items.BONE_MEAL,1)),
            recipe(Items.GRAY_CONCRETE,1,stack(Items.SAND,4),stack(Items.GRAVEL,4),stack(Items.BLACK_DYE,1),stack(Items.WHITE_DYE,1)),
            recipe(Items.LIGHT_BLUE_STAINED_GLASS,8,stack(Items.SAND,8),stack(Items.LIGHT_BLUE_DYE,1)),
            recipe(Items.SMOOTH_QUARTZ,1,stack(Items.QUARTZ,4)),
            recipe(Items.SMOOTH_QUARTZ_SLAB,6,stack(Items.QUARTZ,12)),
            recipe(Items.SMOOTH_QUARTZ_STAIRS,4,stack(Items.QUARTZ,24)),
            recipe(Items.SMOOTH_STONE_SLAB,6,stack(Items.COBBLESTONE,3)),
            recipe(Items.IRON_DOOR,3,stack(Items.IRON_INGOT,6)),
            recipe(Items.IRON_BARS,16,stack(Items.IRON_INGOT,6)),
            recipe(Items.SEA_LANTERN,1,stack(Items.PRISMARINE_SHARD,4),stack(Items.PRISMARINE_CRYSTALS,5)),
            recipe(Items.COPPER_BLOCK,1,stack(Items.COPPER_INGOT,9)),
            recipe(Items.IRON_BLOCK,1,stack(Items.IRON_INGOT,9)),
            recipe(Items.BARREL,1,stack(Items.OAK_LOG,3)),
            recipe(Items.SMOKER,1,stack(Items.OAK_LOG,4),stack(Items.COBBLESTONE,8)),
            recipe(Items.CRAFTING_TABLE,1,stack(Items.OAK_LOG,1)),
            recipe(Items.LECTERN,1,stack(Items.OAK_LOG,3),stack(Items.SUGAR_CANE,9),stack(Items.LEATHER,3)),
            recipe(Items.LIGHT_BLUE_BED,1,stack(Items.WHITE_WOOL,3),stack(Items.OAK_LOG,1),stack(Items.LIGHT_BLUE_DYE,1)),
            recipe(Items.CAULDRON,1,stack(Items.IRON_INGOT,7)),
            recipe(Items.OAK_FENCE,3,stack(Items.OAK_LOG,2)),
            recipe(Items.OAK_PRESSURE_PLATE,1,stack(Items.OAK_LOG,1)),
            recipe(Items.FURNACE,1,stack(Items.COBBLESTONE,8)),
            recipe(Items.SMOOTH_STONE,1,stack(Items.COBBLESTONE,1)),
            recipe(Items.STONE_BRICKS,4,stack(Items.COBBLESTONE,4)),
            recipe(Items.YELLOW_CONCRETE,1,stack(Items.SAND,4),stack(Items.GRAVEL,4),stack(Items.DANDELION,1)),
            recipe(Items.POLISHED_BLACKSTONE_SLAB,6,stack(Items.BLACKSTONE,4)));
    }
    @GameTest(template="empty",batch="huntersgates_construction_recipe_catalog",timeoutTicks=300)
    public static void closedCatalogVerifiesEveryNativeConstructionRecipeWithoutCreatingStock(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true)){
            var first=method("MunicipalConstructionRecipes","firstStep",ServerLevel.class,String.class,List.class);
            var catalog=method("DevelopmentPolicy","prices");
            @SuppressWarnings("unchecked") var prices=(Map<String,Long>)catalog.invoke(null);
            var covered=cases().stream().map(c->BuiltInRegistries.ITEM.getKey(c.output()).toString()).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(covered.containsAll(prices.keySet()),"The finite catalog fixture covers every current original building material");
            var barrel=f.stock(0);long money=f.state.totalGold();
            for(var c:cases()){
                barrel.clearContent();for(int i=0;i<c.inputs().size();i++)barrel.setItem(i,c.inputs().get(i).copy());
                barrel.setItem(26,stack(Items.GOLD_INGOT,5));
                var before=snapshot(barrel);var forecast=before;String product=BuiltInRegistries.ITEM.getKey(c.output()).toString();
                int batches=0;boolean physical=false;
                while(count(forecast,c.output())==0&&batches++<64){
                    var step=first.invoke(null,f.level,product,forecast);
                    h.assertTrue(step!=null,"Every selected finite input path is accepted by the actual native recipe manager: "+product+" batch "+batches);
                    physical|=!value(step,"kind").toString().equals("CRAFT");
                    @SuppressWarnings("unchecked") var after=(List<ItemStack>)value(step,"after");forecast=after;
                }
                h.assertTrue(count(forecast,c.output())==c.count()&&batches<=64
                                &&count(forecast,Items.GOLD_INGOT)==5&&same(before,snapshot(barrel))&&f.state.totalGold()==money,
                        "Detached recipe planning conserves its exact native batch and never writes a future item or pays for work: "+product);
                if(physical)h.assertTrue(count(snapshot(barrel),c.output())==0,
                        "A forecast smelt or hydration result cannot appear in native storage before physical processing: "+product);
            }
        }h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_construction_recipe_admission",timeoutTicks=300)
    public static void completeFiniteRecipePathsRejectMissingModifiedAndBlockedInputs(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true)){
            var first=method("MunicipalConstructionRecipes","firstStep",ServerLevel.class,String.class,List.class);
            var stock=f.stock(0);
            for(var c:List.of(recipe(Items.SEA_LANTERN,1,stack(Items.PRISMARINE_SHARD,4),stack(Items.PRISMARINE_CRYSTALS,4)),
                    recipe(Items.SMOKER,1,stack(Items.OAK_LOG,4),stack(Items.COBBLESTONE,7)),
                    recipe(Items.LIGHT_BLUE_BED,1,stack(Items.WHITE_WOOL,3),stack(Items.OAK_PLANKS,2),stack(Items.LIGHT_BLUE_DYE,1)))){
                stock.clearContent();for(int i=0;i<c.inputs().size();i++)stock.setItem(i,c.inputs().get(i).copy());
                var held=snapshot(stock);
                h.assertTrue(first.invoke(null,f.level,BuiltInRegistries.ITEM.getKey(c.output()).toString(),held)==null&&same(held,snapshot(stock)),
                        "A missing actual secondary ingredient cannot be replaced by a recursive promise: "+c.output());
            }
            stock.clearContent();var modified=stack(Items.OAK_LOG,1);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Owned custom timber"));stock.setItem(0,modified);
            h.assertTrue(first.invoke(null,f.level,"minecraft:crafting_table",snapshot(stock))==null&&ItemStack.matches(stock.getItem(0),modified),
                    "Modified stock is preserved and cannot be laundered into ordinary construction inputs");
            for(int i=0;i<stock.getContainerSize();i++)stock.setItem(i,stack(Items.GOLD_INGOT,64));stock.setItem(0,stack(Items.OAK_LOG,64));
            var full=snapshot(stock);
            h.assertTrue(first.invoke(null,f.level,"minecraft:crafting_table",full)==null&&same(full,snapshot(stock)),
                    "A full native barrel cannot destroy logs or hide an intermediate plank output");
            stock.clearContent();stock.setItem(0,stack(Items.IRON_DOOR,1));stock.setItem(1,stack(Items.IRON_INGOT,6));
            h.assertTrue(first.invoke(null,f.level,"minecraft:iron_door",snapshot(stock))==null,
                    "Existing actual finished stock wins over another native batch");
        }h.succeed();
    }
    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="huntersgates_construction_partial_repair",timeoutTicks=160)
    public static void originalDoorUpperRepairFeedsFiniteNativeFurnaceWithItsLowerHalfIntact(GameTestHelper h)throws Exception{
        var fixtureType=Class.forName("com.huntersandgates.test.NativeSocietyOriginalRepairGameTests$Fixture");
        var constructor=fixtureType.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
        try(var fixture=(AutoCloseable)constructor.newInstance(h)){
            var level=(ServerLevel)read(fixture,"level");var state=(CityLifeState)read(fixture,"state");
            var source=(InfrastructurePlan.Facility)read(fixture,"source");var worker=(Civilian)read(fixture,"worker");
            var owner=(Civilian)read(fixture,"owner");var company=(Business)read(fixture,"company");
            var stock=(BarrelBlockEntity)read(fixture,"stock");
            var steps=(List<DevelopmentBlueprint.Step>)read(read(fixture,"original"),"steps");
            var door=steps.stream().filter(step->step.item()==Items.IRON_DOOR).findFirst().orElseThrow();
            var lower=door.position();var upper=door.cells().getLast().position();var originalLower=level.getBlockState(lower);
            var damage=fixtureType.getDeclaredMethod("damage",List.class);damage.setAccessible(true);
            var job=(RepairJob)damage.invoke(fixture,List.of(upper));
            var point=MunicipalOreYard.furnace(source);var furnace=(FurnaceBlockEntity)level.getBlockEntity(point);
            h.assertTrue(stock.isEmpty()&&furnace!=null&&furnace.isEmpty(),"The original native workshop barrel and furnace start without hidden input or output");
            stock.setItem(0,stack(Items.RAW_IRON,6));stock.setItem(1,stack(Items.COAL,1));
            // The original procurement owner reserves an engineer only once
            // these actual finite inputs make an upstream native task real.
            var advance=fixtureType.getDeclaredMethod("advance");advance.setAccessible(true);advance.invoke(fixture);
            h.assertTrue(job.repairWorker()!=null&&job.repairWorker().equals(worker.id())&&level.getBlockState(lower).equals(originalLower)
                            &&level.getBlockState(upper).isAir()&&count(snapshot(stock),Items.RAW_IRON)==6&&count(snapshot(stock),Items.COAL)==1,
                    "Only the observed original upper door cell is missing; its exact owner and engineer retain the compatible native lower half and unconsumed finite inputs");
            var endpoint=fixtureType.getDeclaredMethod("endpoint",InfrastructurePlan.Facility.class,BlockPos.class);endpoint.setAccessible(true);
            endpoint.invoke(fixture,source,point);
            var destinationType=Class.forName("com.huntersandgates.citylife.CityRepairProcurement$Destination");
            var destination=method("CityRepairProcurement","destination",ServerLevel.class,CityLifeState.class,RepairJob.class).invoke(null,level,state,job);
            var work=method("MunicipalRawSupply","work",ServerLevel.class,CityLifeState.class,destinationType,InfrastructurePlan.Facility.class,Civilian.class);
            long money=state.totalGold(),ownerGold=owner.gold(),supplier=company.cash(),treasury=state.publicBalance(source.countryId());
            h.assertTrue(destination!=null&&(Boolean)work.invoke(null,level,state,destination,source,worker)
                            &&stock.isEmpty()&&furnace.getItem(0).is(Items.RAW_IRON)&&furnace.getItem(0).getCount()==6
                            &&furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty(),
                    "Actual original furnace attendance moves six finite raw iron and one coal into native custody despite the retained lower door half; no elapsed cooking is claimed");
            h.assertTrue(job.cursor()==0&&!job.complete()&&job.repairCargo()==null&&job.repairPayment()==null&&job.repairEscrow()==0
                            &&level.getBlockState(lower).equals(originalLower)&&level.getBlockState(upper).isAir()
                            &&state.totalGold()==money&&owner.gold()==ownerGold&&company.cash()==supplier&&state.publicBalance(source.countryId())==treasury,
                    "Upstream material preparation earns no repaired cell, finished item, cargo or owner invoice");
            level.setBlock(lower,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            h.assertTrue(!(Boolean)work.invoke(null,level,state,destination,source,worker)&&stock.isEmpty()
                            &&furnace.getItem(0).getCount()==6&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty()
                            &&level.getBlockState(lower).is(Blocks.DIAMOND_BLOCK)&&state.totalGold()==money&&owner.gold()==ownerGold,
                    "A foreign canonical counterpart invalidates that exact original demand; stale work cannot consume more input or adopt the replacement block");
        }h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_construction_concrete_custody",timeoutTicks=300)
    public static void concreteUsesFiniteCisternPowderAndSavedOriginalSupplierCustody(GameTestHelper h)throws Exception{
        ItemEntity heldOutput=null,heldTool=null;boolean mobGriefing=h.getLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true)){
            f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,f.level.getServer());
            f.fundRetailDemand(h,0);CityDevelopment.advance(f.level,f.state,3);
            var source=f.site(0,FacilityKind.WORKSHOP);var target=f.site(0,FacilityKind.SHOP);
            var project=f.state.development(target.id());declareBefore(h,f,0,target,Items.WHITE_CONCRETE);
            var stock=f.stock(0);stock.setItem(0,stack(Items.WHITE_CONCRETE_POWDER,2));stock.setItem(1,stack(Items.BUCKET,1));
            stock.setItem(2,stack(Items.IRON_PICKAXE,1));stock.setItem(3,stack(Items.GOLD_INGOT,5));
            var basin=MunicipalConstructionYard.water(source);var cell=MunicipalConstructionYard.work(source);
            var cistern=MunicipalWaterReservoir.cells(source).getFirst();
            var body=f.body(f.worker(0),MunicipalConstructionYard.approach(source));
            var work=method("MunicipalRawSupply","workDevelopment",ServerLevel.class,CityLifeState.class,DevelopmentProject.class,InfrastructurePlan.Facility.class,Civilian.class);
            long money=f.state.totalGold(),escrow=project.escrow();int cursor=project.cursor();
            h.assertTrue(source.municipalConstructionWorkshop()&&f.level.getBlockState(basin).isAir()&&f.level.getBlockState(cell).isAir(),
                    "Only the fresh construction policy authors an initially dry contained native work cell");
            h.assertTrue(!(Boolean)work.invoke(null,f.level,f.state,project,source,f.worker(0))&&count(snapshot(stock),Items.BUCKET)==1
                            &&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(cistern))==3,
                    "An engineer at the concrete yard cannot remotely draw the real separate cistern");
            // Explicit endpoint positioning is a component fixture, not a
            // claim that this test proves travel or native pathfinding.
            body.setPos(cistern.getX()+.5,cistern.getY(),cistern.getZ()+2.5);
            h.assertTrue((Boolean)work.invoke(null,f.level,f.state,project,source,f.worker(0))
                            &&f.level.getBlockState(cistern).is(Blocks.CAULDRON)&&count(snapshot(stock),Items.WATER_BUCKET)==1
                            &&count(snapshot(stock),Items.BUCKET)==0&&count(snapshot(stock),Items.WHITE_CONCRETE_POWDER)==2,
                    "Actual cistern attendance exchanges one existing empty bucket for its finite original native water");
            var approach=MunicipalConstructionYard.approach(source);body.setPos(approach.getX()+.5,approach.getY(),approach.getZ()+.5);
            h.assertTrue((Boolean)work.invoke(null,f.level,f.state,project,source,f.worker(0))
                            &&f.level.getBlockState(basin).is(Blocks.WATER)&&f.level.getFluidState(basin).isSource()
                            &&count(snapshot(stock),Items.WATER_BUCKET)==0&&count(snapshot(stock),Items.BUCKET)==1
                            &&count(snapshot(stock),Items.WHITE_CONCRETE_POWDER)==2&&f.level.getBlockState(cell).isAir(),
                    "Native bucket placement fills the dry basin once and returns its exact empty container");
            h.assertTrue((Boolean)work.invoke(null,f.level,f.state,project,source,f.worker(0))
                            &&f.level.getBlockState(cell).is(Blocks.WHITE_CONCRETE)&&count(snapshot(stock),Items.WHITE_CONCRETE_POWDER)==1
                            &&count(snapshot(stock),Items.WHITE_CONCRETE)==0&&receipt(f.state,source).phase()==ConstructionWork.Phase.BLOCK,
                    "Native powder placement touches actual water and transfers one real input into a saved physical block receipt");
            var state=installDecoded(f);var restored=state.development(target.id());var worker=state.civilian(f.worker(0).id());
            h.assertTrue(receipt(state,source).phase()==ConstructionWork.Phase.BLOCK&&state.totalGold()==money,
                    "Reload preserves the original native block owner without creating a finished inventory item");
            var removedTool=stock.removeItem(2,1);heldTool=new ItemEntity(f.level,body.getX(),body.getY(),body.getZ(),removedTool);
            h.assertTrue(f.level.addFreshEntity(heldTool),"The unavailable original tool remains a separate actual fixture item");
            stock.setItem(4,stack(Items.IRON_INGOT,3));stock.setItem(5,stack(Items.STICK,2));
            h.assertTrue(!(Boolean)work.invoke(null,f.level,state,restored,source,worker)
                            &&receipt(state,source).phase()==ConstructionWork.Phase.BLOCK&&f.level.getBlockState(cell).is(Blocks.WHITE_CONCRETE)
                            &&count(snapshot(stock),Items.IRON_INGOT)==3,
                    "An active concrete receipt cannot craft its missing tool remotely from the basin or lose its original block");
            var bench=new BlockPos(source.footprint().minX()+9,source.groundY()+1,source.footprint().maxZ()-4);
            body.setPos(bench.getX()+.5,bench.getY(),bench.getZ()-1.5);
            h.assertTrue((Boolean)work.invoke(null,f.level,state,restored,source,worker)&&stock.getItem(2).is(Items.IRON_PICKAXE)
                            &&stock.getItem(2).getDamageValue()==0&&count(snapshot(stock),Items.IRON_INGOT)==0&&count(snapshot(stock),Items.STICK)==0
                            &&receipt(state,source).phase()==ConstructionWork.Phase.BLOCK&&heldTool.getItem().getCount()==1,
                    "Actual original bench attendance consumes the finite replacement ingredients through the native tool recipe while retaining the same concrete receipt");
            body.setPos(approach.getX()+.5,approach.getY(),approach.getZ()+.5);
            h.assertTrue((Boolean)work.invoke(null,f.level,state,restored,source,worker)
                            &&f.level.getBlockState(cell).isAir()&&receipt(state,source).phase()==ConstructionWork.Phase.COLLECTED
                            &&stock.getItem(2).getDamageValue()==1&&count(snapshot(stock),Items.WHITE_CONCRETE)==0,
                    "Native correct-tool collection removes the exact owned block once and retains its pending item receipt with real tool wear");
            state=installDecoded(f);restored=state.development(target.id());worker=state.civilian(worker.id());
            h.assertTrue(!(Boolean)work.invoke(null,f.level,state,restored,source,worker)
                            &&receipt(state,source).phase()==ConstructionWork.Phase.COLLECTED&&count(snapshot(stock),Items.WHITE_CONCRETE)==0,
                    "The collected unit cannot remotely deposit from the basin; its original worker must reach the original native locker");
            var locker=MunicipalRepairSupply.locker(source);body.setPos(locker.getX()+2.5,locker.getY(),locker.getZ()+.5);
            h.assertTrue((Boolean)work.invoke(null,f.level,state,restored,source,worker)
                            &&receipt(state,source).phase()==ConstructionWork.Phase.IDLE&&count(snapshot(stock),Items.WHITE_CONCRETE)==1
                            &&!(Boolean)work.invoke(null,f.level,state,restored,source,worker),
                    "Reload settles the one existing collected item into its original native barrel; repeated work cannot duplicate it");
            h.assertTrue(restored.cursor()==cursor&&restored.escrow()==escrow&&((Number)read(restored,"cargoCount")).intValue()==0
                            &&state.totalGold()==money&&count(snapshot(stock),Items.GOLD_INGOT)==5&&f.stock(1).isEmpty()
                            &&f.level.getBlockState(MunicipalConstructionYard.water(f.site(1,FacilityKind.WORKSHOP))).isAir(),
                    "Material processing cannot earn a construction fee, advance its funded prefix, create carried cargo or use another city's basin");
            int outputSlot=-1;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.WHITE_CONCRETE)){outputSlot=i;break;}
            var actual=stock.removeItem(outputSlot,1);heldOutput=new ItemEntity(f.level,body.getX(),body.getY(),body.getZ(),actual);
            h.assertTrue(f.level.addFreshEntity(heldOutput),"The produced item remains in a separate real fixture drop during the foreign-block control");
            f.level.setBlock(cell,Blocks.WHITE_CONCRETE.defaultBlockState(),18);
            body.setPos(approach.getX()+.5,approach.getY(),approach.getZ()+.5);
            h.assertTrue(!(Boolean)work.invoke(null,f.level,state,restored,source,worker)&&f.level.getBlockState(cell).is(Blocks.WHITE_CONCRETE)
                            &&count(snapshot(stock),Items.WHITE_CONCRETE)==0&&count(snapshot(stock),Items.WHITE_CONCRETE_POWDER)==1
                            &&receipt(state,source).phase()==ConstructionWork.Phase.IDLE&&heldOutput.getItem().getCount()==1,
                    "A declared foreign unreceipted concrete block cannot be collected, adopted or exchanged for fresh output");
        }finally{if(heldOutput!=null)heldOutput.discard();if(heldTool!=null)heldTool.discard();h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing,h.getLevel().getServer());}h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_construction_native_furnace",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+261)
    public static void constructionGlassUsesRealNativeFurnaceTimeAndFiniteFuel(GameTestHelper h)throws Exception{
        new FurnaceWork(h).start();
    }
    private static final class FurnaceWork implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMultiCityDevelopmentGameTests.Fixture f;
        final InfrastructurePlan.Facility source,target;final DevelopmentProject project;final FurnaceBlockEntity furnace;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();final Method work;final TestHunters observer;
        final long money,escrow;final int cursor,cookTicks;Villager body;long loaded=-1;boolean closed;
        FurnaceWork(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true);
            try{
                f.fundRetailDemand(h,0);CityDevelopment.advance(f.level,f.state,3);
                source=f.site(0,FacilityKind.WORKSHOP);target=f.site(0,FacilityKind.SHOP);project=f.state.development(target.id());
                declareBefore(h,f,0,target,Items.LIGHT_BLUE_STAINED_GLASS);
                f.stock(0).setItem(0,stack(Items.SAND,8));f.stock(0).setItem(1,stack(Items.LIGHT_BLUE_DYE,1));f.stock(0).setItem(2,stack(Items.COAL,1));
                furnace=(FurnaceBlockEntity)f.level.getBlockEntity(MunicipalOreYard.furnace(source));
                h.assertTrue(furnace!=null&&furnace.isEmpty(),"Original native workshop furnace starts empty without a loaded recipe or fabricated progress");
                var nativeRecipe=f.level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,new SingleRecipeInput(stack(Items.SAND,1)),f.level).orElseThrow();
                cookTicks=nativeRecipe.value().getCookingTime();h.assertTrue(cookTicks==200,"The pinned native glass recipe owns its unchanged ordinary two-hundred-tick process");
                for(var facility:f.plan.facilities()){
                    var b=facility.footprint();for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
                        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)retain(x,z);
                }
                var box=source.footprint();for(int x=Math.floorDiv(box.minX(),16)-1;x<=Math.floorDiv(box.maxX(),16)+1;x++)
                    for(int z=Math.floorDiv(box.minZ(),16)-1;z<=Math.floorDiv(box.maxZ(),16)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);var entry=source.entrance().east(3);observer.player.setPos(entry.getX()+.5,entry.getY(),entry.getZ()+.5);f.level.addNewPlayer(observer.player);
                work=method("MunicipalRawSupply","workDevelopment",ServerLevel.class,CityLifeState.class,DevelopmentProject.class,InfrastructurePlan.Facility.class,Civilian.class);
                money=f.state.totalGold();escrow=project.escrow();cursor=project.cursor();
            }catch(Exception|Error failure){f.close();throw failure;}
        }
        private void retain(int x,int z){long key=ChunkPos.asLong(x,z);chunks.add(key);f.level.getChunk(x,z);if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);forced.add(key);}}
        void start(){NativeFixtureReadiness.run(h,"construction_native_glass_furnace",()->NativeFixtureReadiness.ready(f.level,chunks,81),260,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                ()->"tick="+f.level.getGameTime()+",loaded="+loaded+",input="+furnace.getItem(0)+",fuel="+furnace.getItem(1)+",output="+furnace.getItem(2)+",stockGlass="+count(snapshot(f.stock(0)),Items.GLASS));}
        void step()throws Exception{
            if(closed)return;
            if(body==null){body=f.body(f.worker(0),MunicipalOreYard.furnace(source).north(2));body.setPersistenceRequired();f.state.density(2);}
            h.assertTrue(CityLifeService.transitBody(f.level,f.worker(0).id())==body&&body.isAlive(),"The original existing engineer retains one native body under normal observer admission");
            work.invoke(null,f.level,f.state,project,source,f.worker(0));work.invoke(null,f.level,f.state,project,source,f.worker(0));
            long now=f.level.getGameTime();if(loaded<0&&!furnace.getItem(0).isEmpty())loaded=now;
            int glass=count(snapshot(f.stock(0)),Items.GLASS)+count(List.of(furnace.getItem(2)),Items.GLASS);
            h.assertTrue(project.cursor()==cursor&&project.escrow()==escrow&&f.state.totalGold()==money
                            &&((Number)read(project,"cargoCount")).intValue()==0,
                    "Native upstream furnace work cannot claim a construction cell, carried finished material or labor credit");
            if(glass==0)return;
            h.assertTrue(loaded>=0&&now-loaded>=cookTicks-1&&glass==1&&count(snapshot(f.stock(0)),Items.SAND)==0
                            &&furnace.getItem(0).is(Items.SAND)&&furnace.getItem(0).getCount()==7
                            &&count(snapshot(f.stock(0)),Items.COAL)==0&&furnace.getItem(1).isEmpty()
                            &&count(snapshot(f.stock(0)),Items.LIGHT_BLUE_DYE)==1,
                    "One real glass output follows ordinary native cook time; seven sand remain in the native machine and the finite fuel was actually consumed");
            close();h.succeed();
        }
        @Override public void close(){if(closed)return;closed=true;if(observer!=null)observer.close();for(long key:forced){var p=new ChunkPos(key);f.level.setChunkForced(p.x,p.z,false);}f.close();}
    }
    /** Declare and consume only the finite original native prefix required
     * to select the tested current item. Each fixture placement pays exactly
     * its existing labor escrow; no runtime clock or work condition is changed. */
    private static void declareBefore(GameTestHelper h,NativeSocietyMultiCityDevelopmentGameTests.Fixture f,int city,
                                      InfrastructurePlan.Facility target,Item product)throws Exception{
        var project=f.state.development(target.id());var steps=DevelopmentBlueprint.steps(target);int end=0;
        while(end<steps.size()&&steps.get(end).item()!=product)end++;
        h.assertTrue(end<steps.size()&&project!=null&&project.cursor()==0&&f.stock(city).isEmpty(),"Finite prefix selects an actual current original blueprint item");
        var inputs=new LinkedHashMap<Item,Integer>();for(int i=0;i<end;i++)inputs.merge(steps.get(i).item(),1,Integer::sum);
        var stock=f.stock(city);int slot=0;for(var entry:inputs.entrySet())for(int left=entry.getValue();left>0;){int n=Math.min(left,entry.getKey().getDefaultMaxStackSize());
            h.assertTrue(slot<stock.getContainerSize(),"Finite prefix stock fits the original workshop inventory");stock.setItem(slot++,stack(entry.getKey(),n));left-=n;}
        var company=f.state.business(project.supplier());long money=f.state.totalGold();
        for(int i=0;i<end;i++){
            var step=steps.get(i);boolean removed=false;for(int j=0;j<stock.getContainerSize();j++)if(stock.getItem(j).is(step.item())){removed=stock.removeItem(j,1).getCount()==1;break;}
            h.assertTrue(removed&&InfrastructureGeneration.placeDevelopmentStep(f.level,target,step),"Finite paid fixture prefix installs one actual native input per original step");
            field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
        }
        stock.setChanged();h.assertTrue(stock.isEmpty()&&f.state.totalGold()==money,"Declared native prefix conserves actual inputs and the original existing economy");
    }
    private static CityLifeState installDecoded(NativeSocietyMultiCityDevelopmentGameTests.Fixture f){
        var services=f.original.carrier.hg$getServices();var restored=CityLifeCodec.decode(CityLifeCodec.encode(services.cityLife()));
        f.original.carrier.hg$setServices(new SocietyServicesState(services.life(),services.commerce(),services.civic(),0,restored,services.transport()));return restored;
    }
    @SuppressWarnings("unchecked") private static ConstructionWork receipt(CityLifeState state,InfrastructurePlan.Facility source)throws Exception{
        return ((Map<String,ConstructionWork>)read(state,"constructionWorks")).get(source.id());
    }
    private static Method method(String owner,String name,Class<?>... parameters)throws Exception{
        var method=Class.forName("com.huntersandgates.citylife."+owner).getDeclaredMethod(name,parameters);method.setAccessible(true);return method;
    }
    private static Object value(Object target,String name)throws Exception{var method=target.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(target);}
    private static Object read(Object target,String name)throws Exception{return NativeSocietyMultiCityDevelopmentGameTests.read(target,name);}
    private static void field(Object target,String name,Object value)throws Exception{NativeSocietyMultiCityDevelopmentGameTests.field(target,name,value);}
    private static List<ItemStack> snapshot(BarrelBlockEntity stock){var result=new ArrayList<ItemStack>();for(int i=0;i<stock.getContainerSize();i++)result.add(stock.getItem(i).copy());return result;}
    private static int count(List<ItemStack> stock,Item item){return stock.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
    private static boolean same(List<ItemStack> first,List<ItemStack> second){if(first.size()!=second.size())return false;for(int i=0;i<first.size();i++)if(!ItemStack.matches(first.get(i),second.get(i)))return false;return true;}
}
