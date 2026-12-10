package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite regional extraction components. Authored buildings, paid prefixes,
 * source depletion and endpoint attendance are explicit fixture inputs.
 * These controls do not claim a generated mine, freight journey or a full
 * construction aggregate supply: the original yard has only sixteen cells. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyConstructionStoneSupplyGameTests {
    private NativeSocietyConstructionStoneSupplyGameTests(){}

    @GameTest(template="empty",batch="huntersgates_construction_stone_native",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+91)
    public static void fundedConstructionMinesOriginalStoneWithNativeAttendanceAndCustody(GameTestHelper h)throws Exception{
        new Extraction(h).start();
    }

    @GameTest(template="empty",batch="huntersgates_construction_stone_controls",timeoutTicks=300)
    public static void constructionStonePreservesRecoveryReserveAndRejectsChangedOrForeignDemand(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var cells=MunicipalRegionalStoneYard.cells(f.donor);var stock=f.donorStock;
            stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));
            var original=f.demand();
            h.assertTrue(original!=null&&cells.getFirst().equals(f.task(original))&&f.state.repairs().isEmpty(),
                    "The real current funded stone recipe activates the original regional owner without inventing a repair job");
            f.publishBody(cells.getFirst().north(2));
            h.assertTrue(!f.work(original,cells.getFirst())&&f.attendance()!=null,
                    "The original native employee actually admits the current demand's first observed work tick before the stale-demand control");
            long money=f.state.totalGold();int previous=f.project(0).cursor();
            f.declareOne(0);
            h.assertTrue(f.project(0).cursor()==previous+1&&f.demand()!=null&&!original.equals(f.demand())
                            &&!f.work(original,cells.getFirst())&&stock.getItem(0).getDamageValue()==0
                            &&f.attendance()==null
                            &&f.level.getBlockState(cells.getFirst()).is(Blocks.STONE)&&f.state.totalGold()==money,
                    "A real paid prefix change invalidates the old project work index without mining, wearing a tool or losing its funding");

            var next=DevelopmentBlueprint.steps(f.site(0,FacilityKind.SHOP)).get(f.project(0).cursor()).position();
            f.level.setBlock(next,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            h.assertTrue(CityConstructionSupply.requests(f.level.getServer(),f.site(1,FacilityKind.WORKSHOP).id()).stream()
                            .anyMatch(r->r.item().equals("minecraft:cobblestone"))
                            &&f.demand()==null&&!f.work(original,cells.getFirst())
                            &&f.offer(f.site(1,FacilityKind.WORKSHOP),new ItemStack(Items.COBBLESTONE),1)==0,
                    "A ready second city's current shortage cannot inherit the original regional reserve while the primary project is blocked");
            f.level.setBlock(next,Blocks.AIR.defaultBlockState(),18);

            var furnace=MunicipalOreYard.furnace(f.site(0,FacilityKind.WORKSHOP));var nativeFurnace=f.level.getBlockState(furnace);
            CityReconstruction.observe(f.level,List.of(furnace));f.level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);
            var repair=f.state.repairs().stream().filter(j->j.facility().equals(f.site(0,FacilityKind.WORKSHOP).id())).findFirst().orElseThrow();
            h.assertTrue(f.demand()==null&&method("MunicipalRegionalProduction","currentDemand",ServerLevel.class,
                            CityLifeState.class,InfrastructurePlan.class,Item.class).invoke(null,f.level,f.state,f.plan,Items.FURNACE)==repair,
                    "The actual missing original furnace keeps regional extraction priority over the funded building");
            f.level.setBlock(furnace,nativeFurnace,18);
            CityReconstruction.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer())+1,8);
            h.assertTrue(repair.complete()&&f.demand()!=null,"Observing the externally restored original hardware retires recovery before construction resumes");

            for(var cell:cells.subList(8,cells.size()))f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            var tool=new ItemStack(Items.IRON_PICKAXE);tool.setDamageValue(tool.getMaxDamage()-8);stock.setItem(0,tool);
            h.assertTrue(f.task(f.demand())==null&&cells.subList(0,8).stream().allMatch(p->f.level.getBlockState(p).is(Blocks.STONE)),
                    "Actual remaining eight cells and eight tool uses are retained for furnace recovery; construction cannot consume the last reserve");
            stock.setItem(1,new ItemStack(Items.FURNACE));
            h.assertTrue(f.task(f.demand())!=null,"A real same-donor finished furnace satisfies recovery without an unnecessary eight-use tool hold");
            stock.setItem(1,ItemStack.EMPTY);
            for(var cell:cells)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,ItemStack.EMPTY);stock.setItem(1,new ItemStack(Items.COBBLESTONE,9));
            h.assertTrue(f.task(f.demand())==null&&f.offer(f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),9)==1,
                    "Exhausted source cells cannot replay; eight held cobblestones satisfy recovery with no fictitious replacement tool, leaving exactly one actual surplus");
            stock.setItem(1,new ItemStack(Items.COBBLESTONE,8));
            h.assertTrue(f.offer(f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),8)==0,
                    "Construction freight cannot drain the same donor's eight held recovery units");
            f.dispatch();
            h.assertTrue(count(stock,Items.COBBLESTONE)==8&&f.state.parcels().isEmpty()&&f.state.totalGold()==money,
                    "The original public dispatch pass leaves the actual recovery stock, parcel owner and existing currency untouched");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_tool_controls",timeoutTicks=300)
    public static void constructionPickaxeUsesActualRecipeAtOriginalBenchWithoutHardwareRepair(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var stock=f.donorStock;var bench=new BlockPos(f.donor.footprint().minX()+8,f.donor.groundY()+1,f.donor.footprint().maxZ()-4);
            var originalBench=f.level.getBlockState(bench);
            stock.setItem(0,new ItemStack(Items.FURNACE));
            stock.setItem(1,new ItemStack(Items.IRON_INGOT,3));stock.setItem(2,new ItemStack(Items.STICK,2));
            var demand=f.demand();long money=f.state.totalGold();long escrow=f.project(0).escrow();int cursor=f.project(0).cursor();
            h.assertTrue(demand!=null&&f.state.repairs().isEmpty()&&f.task(demand)==null&&f.replacement(demand)!=null,
                    "The real funded construction shortage alone admits an actual complete pickaxe recipe, even with a held export furnace");
            f.publishBody(bench.north(2));
            f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);f.advance();
            h.assertTrue(count(stock,Items.IRON_INGOT)==3&&count(stock,Items.STICK)==2&&count(stock,Items.IRON_PICKAXE)==0,
                    "Missing original native bench refuses construction tool production without consuming ingredients");
            f.level.setBlock(bench,originalBench,18);f.advance();
            h.assertTrue(count(stock,Items.IRON_PICKAXE)==1&&count(stock,Items.IRON_INGOT)==0&&count(stock,Items.STICK)==0
                            &&count(stock,Items.FURNACE)==1&&f.task(demand)!=null,
                    "Exactly three real ingots and two sticks become one ordinary pickaxe that unlocks the same current shortage");
            f.advance();
            h.assertTrue(count(stock,Items.IRON_PICKAXE)==1&&count(stock,Items.COBBLESTONE)==0&&f.project(0).cursor()==cursor
                            &&f.project(0).escrow()==escrow&&f.state.totalGold()==money&&f.state.parcels().isEmpty(),
                    "A second same-tick pass cannot replay tool production, mine remotely, pay freight or advance construction");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_smelter_controls",timeoutTicks=300)
    public static void constructionSmelterMovesRealInputsAndRejectsStaleProjectWithoutInstantIngots(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var stock=f.donorStock;var point=MunicipalRegionalSmelter.furnace(f.donor);
            var furnace=(net.minecraft.world.level.block.entity.FurnaceBlockEntity)f.level.getBlockEntity(point);
            stock.setItem(0,new ItemStack(Items.FURNACE));stock.setItem(1,new ItemStack(Items.STICK,2));
            stock.setItem(2,new ItemStack(Items.RAW_IRON,3));stock.setItem(3,new ItemStack(Items.COAL));
            var demand=f.demand();var requested=f.smelting(demand);long money=f.state.totalGold();
            h.assertTrue(demand!=null&&requested!=null&&f.state.repairs().isEmpty()&&furnace!=null&&furnace.isEmpty(),
                    "A real current construction recipe and complete finite native tool path admit the original furnace without a synthetic repair");
            f.publishBody(point.north(2));f.declareOne(0);
            h.assertTrue(!demand.equals(f.demand())&&!f.smelt(demand,requested)&&furnace.isEmpty()
                            &&count(stock,Items.RAW_IRON)==3&&count(stock,Items.COAL)==1,
                    "The actual paid project prefix invalidates a previously selected construction furnace operation before either owner is debited");
            long now=f.level.getGameTime();
            for(int n=0;n<20;n++)f.advance();
            h.assertTrue(f.level.getGameTime()==now&&furnace.getItem(0).is(Items.RAW_IRON)&&furnace.getItem(0).getCount()==3
                            &&furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty()
                            &&count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0&&count(stock,Items.IRON_INGOT)==0
                            &&count(stock,Items.IRON_PICKAXE)==0&&f.state.totalGold()==money&&f.state.parcels().isEmpty(),
                    "Only original input custody moves; repeated same-tick scheduling cannot bypass actual native cooking, create a tool or pay freight");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_ore_controls",timeoutTicks=300)
    public static void constructionOrePreservesItsLastRealPickaxePathAndRejectsMissingFuel(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var stock=f.donorStock;stock.setItem(0,new ItemStack(Items.FURNACE));stock.setItem(1,new ItemStack(Items.STICK,2));
            var tool=new ItemStack(Items.IRON_PICKAXE);tool.setDamageValue(tool.getMaxDamage()-4);stock.setItem(2,tool.copy());
            var demand=f.demand();var coal=MunicipalRegionalOreYard.cells(f.donor,MunicipalRegionalOreYard.Resource.COAL);
            h.assertTrue(demand!=null&&f.task(demand)==null&&coal.getFirst().equals(f.ore(demand)),
                    "Construction retains four actual tool uses for three original iron cells and one coal, instead of spending its last replacement path on stone");
            var almost=tool.copy();almost.setDamageValue(almost.getMaxDamage()-3);stock.setItem(2,almost);
            h.assertTrue(f.ore(demand)==null,"Three actual remaining uses cannot assume a fourth use or a future pickaxe");
            stock.setItem(2,tool.copy());
            for(var cell:coal)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(f.ore(demand)==null,"Missing actual coal denies an incomplete construction ore and native fuel path");
            h.assertTrue(count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0&&ItemStack.matches(stock.getItem(2),tool)
                            &&f.state.repairs().isEmpty()&&f.state.parcels().isEmpty(),
                    "Detached upstream feasibility never manufactures stock, tool wear, a repair or a shipment");
        }h.succeed();
    }

    /** Authored finite tree/paid-worker dependency component only. */
    @GameTest(template="empty",batch="huntersgates_construction_timber_controls",timeoutTicks=300)
    public static void constructionAndFurnaceToolsReuseActualTimberWithoutInventingLogs(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var stock=f.donorStock;var root=MunicipalTimberYard.root(f.donor);var cap=root.above(MunicipalTimberYard.CAP-1);
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18); // authored grown-log input, no native growth claim
            stock.setItem(0,new ItemStack(Items.FURNACE));stock.setItem(1,new ItemStack(Items.IRON_INGOT,3));
            stock.setItem(2,new ItemStack(Items.IRON_AXE));stock.setItem(3,new ItemStack(Items.OAK_SAPLING));
            var demand=f.demand();var timber=f.timber(demand);
            h.assertTrue(demand!=null&&f.task(demand)==null&&f.replacement(demand)==null&&timber!=null,
                    "Only missing real tool wood blocks the original funded construction stone shortage; the existing tree and axe admit its same owner");
            h.assertTrue(f.regionalTimber(Items.FURNACE)==null,"A held finished export furnace does not authorize unrelated timber work");
            stock.setItem(0,ItemStack.EMPTY);
            h.assertTrue(f.regionalTimber(Items.FURNACE)!=null,"The actual missing furnace may reuse the existing tree solely for its complete original pickaxe path");
            stock.setItem(0,new ItemStack(Items.FURNACE));
            stock.setItem(1,ItemStack.EMPTY);h.assertTrue(f.timber(demand)==null,"Missing actual iron/fuel cannot justify hypothetical future wood and a speculative tool");
            stock.setItem(1,new ItemStack(Items.IRON_INGOT,3));stock.setItem(2,ItemStack.EMPTY);
            h.assertTrue(f.timber(demand)==null,"No real axe or complete native axe recipe means no invented harvest tool");
            stock.setItem(2,new ItemStack(Items.IRON_AXE));stock.setItem(4,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(f.task(demand)!=null&&f.timber(demand)==null,"An existing usable native stone tool wins without unnecessary tree cutting");
            stock.setItem(4,ItemStack.EMPTY);var originalCap=f.level.getBlockState(cap);
            f.level.setBlock(cap,Blocks.AIR.defaultBlockState(),18);h.assertTrue(f.timber(demand)==null,"The original cap remains mandatory for bounded timber work");
            f.level.setBlock(cap,originalCap,18);f.publishBody(root.north(2));
            long now=f.level.getGameTime(),money=f.state.totalGold();int cursor=f.project(0).cursor();long escrow=f.project(0).escrow();
            for(int n=0;n<80;n++)f.advance();
            h.assertTrue(f.level.getGameTime()==now&&f.level.getBlockState(root).is(Blocks.OAK_LOG)
                            &&count(stock,Items.OAK_LOG)==0&&count(stock,Items.STICK)==0&&count(stock,Items.IRON_PICKAXE)==0
                            &&count(stock,Items.IRON_INGOT)==3&&stock.getItem(2).getDamageValue()==0&&f.state.totalGold()==money
                            &&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow&&f.state.repairs().isEmpty()&&f.state.parcels().isEmpty(),
                    "Repeated same-tick selection never invents wood, wear, a tool, construction, a repair, a freight fare or wages");
            f.declareOne(0);h.assertTrue(!demand.equals(f.demand())&&!f.timberWork(demand),
                    "The changed original paid project prefix invalidates its previous timber attendance scope");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_output_native_inputs",timeoutTicks=300)
    public static void currentConstructionTimberUsesFiniteOreAndOriginalNativeFurnaceBeforeItsAxe(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            f.declareUntil(0,Items.CRAFTING_TABLE);var root=MunicipalTimberYard.root(f.donor);
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18); // explicit finite authored source, no growth qualification
            var stock=f.donorStock;stock.setItem(0,new ItemStack(Items.FURNACE));stock.setItem(1,new ItemStack(Items.STICK,2));
            var pick=new ItemStack(Items.IRON_PICKAXE);pick.setDamageValue(pick.getMaxDamage()-4);stock.setItem(2,pick.copy());
            var demand=f.outputDemand();var coal=MunicipalRegionalOreYard.cells(f.donor,MunicipalRegionalOreYard.Resource.COAL);
            h.assertTrue(demand!=null&&f.outputTask(demand)==null&&f.outputSmelting(demand)==null
                            &&coal.getFirst().equals(f.outputOre(demand))&&f.state.repairs().isEmpty(),
                    "The real current construction log needs an axe; exactly four actual remaining pickaxe uses can acquire its three native iron cells and coal");
            var shortPick=pick.copy();shortPick.setDamageValue(shortPick.getMaxDamage()-3);stock.setItem(2,shortPick);
            h.assertTrue(f.outputOre(demand)==null,"Three remaining real uses cannot assume a fourth use or a future axe/pickaxe");stock.setItem(2,pick.copy());
            var before=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            for(var cell:coal){before.put(cell,f.level.getBlockState(cell));f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);}
            try{h.assertTrue(f.outputOre(demand)==null,"Missing actual coal refuses the complete native axe input path without a hypothetical fuel item");}
            finally{before.forEach((cell,state)->f.level.setBlock(cell,state,18));}
            stock.setItem(3,new ItemStack(Items.RAW_IRON,3));stock.setItem(4,new ItemStack(Items.COAL));
            var point=MunicipalRegionalSmelter.furnace(f.donor);var machine=(net.minecraft.world.level.block.entity.FurnaceBlockEntity)f.level.getBlockEntity(point);
            var requested=f.outputSmelting(demand);h.assertTrue(requested!=null&&machine!=null&&machine.isEmpty(),
                    "Only the original installed native furnace and complete actual axe/downstream tree path admit custody transfer");
            f.publishBody(point.north(2));long now=f.level.getGameTime(),money=f.state.totalGold();int cursor=f.project(0).cursor();long escrow=f.project(0).escrow();
            for(int n=0;n<20;n++)f.advance();
            h.assertTrue(f.level.getGameTime()==now&&machine.getItem(0).is(Items.RAW_IRON)&&machine.getItem(0).getCount()==3
                            &&machine.getItem(1).is(Items.COAL)&&machine.getItem(1).getCount()==1&&machine.getItem(2).isEmpty()
                            &&count(stock,Items.RAW_IRON)==0&&count(stock,Items.COAL)==0&&count(stock,Items.IRON_INGOT)==0
                            &&count(stock,Items.IRON_AXE)==0&&ItemStack.matches(stock.getItem(2),pick)&&f.level.getBlockState(root).is(Blocks.OAK_LOG)
                            &&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow&&f.state.totalGold()==money&&f.state.parcels().isEmpty(),
                    "Only real input custody moved; repeated same-tick work cannot cook ingots, create an axe, harvest wood, wear the ore tool or pay freight");
            f.declareOne(0);h.assertTrue(!f.outputSmelt(demand,requested)&&machine.getItem(0).getCount()==3&&machine.getItem(2).isEmpty(),
                    "A changed actual paid project prefix rejects the prior timber-tool furnace operation without losing native input custody");
        }h.succeed();
    }

    /** Real elapsed native harvest from an explicitly authored finite log;
     * manual component employment is not autonomous worker acceptance. */
    @GameTest(template="empty",batch="huntersgates_construction_timber_output",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+91)
    public static void currentConstructionRecipeReceivesOnlyElapsedRealTimberOutput(GameTestHelper h)throws Exception{
        new TimberExtraction(h).start();
    }
    private static final class TimberExtraction implements AutoCloseable {
        final GameTestHelper h;final Fixture f;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final BlockPos root;final Object demand;final long money,escrow,setupStarted=System.nanoTime();final int cursor;
        TestHunters observer;long started=-1;boolean closed;
        TimberExtraction(GameTestHelper h)throws Exception{
            this.h=h;f=new Fixture(h,true);
            try{
                root=MunicipalTimberYard.root(f.donor);f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
                f.donorStock.setItem(0,new ItemStack(Items.IRON_AXE));f.donorStock.setItem(1,new ItemStack(Items.OAK_SAPLING));
                h.assertTrue(f.outputDemand()==null,"Future wood furniture in the same paid blueprint cannot authorize current timber cutting");
                f.declareUntil(0,Items.CRAFTING_TABLE);demand=f.outputDemand();
                h.assertTrue(demand!=null&&f.demand()==null&&f.outputTask(demand)!=null
                                &&CityConstructionSupply.requests(f.level.getServer(),f.site(0,FacilityKind.WORKSHOP).id()).stream()
                                    .anyMatch(r->r.item().equals("minecraft:oak_log")&&r.count()>0),
                        "Only the original current real native wood recipe now requests an actual log through the existing construction/freight contract");
                for(var facility:f.plan.facilities()){
                    var b=facility.footprint();for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
                        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)retain(x,z);
                }
                var b=f.donor.footprint();for(int x=Math.floorDiv(b.minX(),16)-1;x<=Math.floorDiv(b.maxX(),16)+1;x++)
                    for(int z=Math.floorDiv(b.minZ(),16)-1;z<=Math.floorDiv(b.maxZ(),16)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);var point=root.north(4);
                observer.player.setPos(point.getX()+.5,point.getY(),point.getZ()+.5);f.level.addNewPlayer(observer.player);
                money=f.state.totalGold();escrow=f.project(0).escrow();cursor=f.project(0).cursor();
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"current_construction_native_timber",
                ()->NativeFixtureReadiness.ready(f.level,chunks,81),90,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        void step()throws Exception{
            if(closed)return;
            if(started<0){f.publishBody(root.north(2));f.body.setPersistenceRequired();f.state.density(1);started=f.level.getGameTime();}
            long elapsed=f.level.getGameTime()-started;
            h.assertTrue(CityLifeService.transitBody(f.level,f.clerk.id())==f.body&&f.body.isAlive()&&!f.body.isRemoved(),
                    "The same original already-paid component clerk attends the actual native timber work");
            f.advance();f.advance();int logs=count(f.donorStock,Items.OAK_LOG);
            h.assertTrue(elapsed>=60||logs==0,"Repeated same-tick scheduling cannot shorten sixty actual timber-work ticks");
            h.assertTrue(logs<=1&&f.state.totalGold()==money&&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow
                            &&f.state.repairs().isEmpty()&&f.state.parcels().isEmpty()&&count(f.stock(0),Items.OAK_LOG)==0,
                    "Harvest neither advances the paid construction prefix nor invents a repair, freight, wages or receiver intake");
            if(logs==0)return;
            h.assertTrue(elapsed<=61&&f.level.getBlockState(root).isAir()&&f.donorStock.getItem(0).getDamageValue()==1
                            &&count(f.donorStock,Items.OAK_SAPLING)==1&&f.outputTask(demand)==null,
                    "Exactly one original native log and one real axe wear become one ordinary log in the same original supplier barrel, without replay");
            // Keep the normal27-slot detached consumer inventory for the
            // existing recipe proof; no live transfer or intake is performed.
            var receiver=new ArrayList<>(snapshot(f.stock(0)));
            h.assertTrue(receiver.get(1).isEmpty(),"Declared fixture's original receiving slot remains empty before real freight");
            receiver.set(1,new ItemStack(Items.OAK_LOG));
            var next=method("MunicipalConstructionRecipes","firstStep",ServerLevel.class,String.class,List.class)
                    .invoke(null,f.level,"minecraft:crafting_table",receiver);
            h.assertTrue(next!=null&&count(f.stock(0),Items.CRAFTING_TABLE)==0,
                    "The original receiving workshop's native recipe can use that actual one-log input; no live plank, stick or hardware is granted here");
            f.declareOne(0);h.assertTrue(!f.outputWork(demand)&&f.level.getBlockState(root).isAir()&&count(f.donorStock,Items.OAK_LOG)==1,
                    "Changing the actual paid project prefix invalidates the old timber-output attendance without replay or replant credit");
            close();h.succeed();
        }
        void retain(int x,int z){long key=ChunkPos.asLong(x,z);chunks.add(key);f.level.getChunk(x,z);
            if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);forced.add(key);}}
        String diagnostics(){return NativeFixtureReadiness.describe(f.level,chunks,81,setupStarted)+"/elapsed="+(started<0?-1:f.level.getGameTime()-started)
                +"/stock="+count(f.donorStock,Items.OAK_LOG)+"/root="+f.level.getBlockState(root);}
        @Override public void close(){if(closed)return;closed=true;
            try{if(observer!=null)observer.close();for(long key:forced)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);}
            finally{f.close();}}
    }

    private static final class Extraction implements AutoCloseable {
        final GameTestHelper h;final Fixture f;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final BlockPos cell;final long money,escrow,setupStarted=System.nanoTime();final int cursor,toolDamage;
        TestHunters observer;long started=-1;boolean closed;
        Extraction(GameTestHelper h)throws Exception{
            this.h=h;f=new Fixture(h);
            try{
                var cells=MunicipalRegionalStoneYard.cells(f.donor);cell=cells.getFirst();
                // Seven cells were already exhausted in this declared source;
                // the next extraction reaches the actual eight-cell reserve.
                for(var p:cells.subList(9,cells.size()))f.level.setBlock(p,Blocks.AIR.defaultBlockState(),18);
                var tool=new ItemStack(Items.IRON_PICKAXE);toolDamage=tool.getMaxDamage()-9;tool.setDamageValue(toolDamage);f.donorStock.setItem(0,tool);
                for(var facility:f.plan.facilities()){
                    var b=facility.footprint();for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
                        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)retain(x,z);
                }
                var b=f.donor.footprint();for(int x=Math.floorDiv(b.minX(),16)-1;x<=Math.floorDiv(b.maxX(),16)+1;x++)
                    for(int z=Math.floorDiv(b.minZ(),16)-1;z<=Math.floorDiv(b.maxZ(),16)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);var point=cell.north(4);
                observer.player.setPos(point.getX()+.5,point.getY(),point.getZ()+.5);f.level.addNewPlayer(observer.player);
                money=f.state.totalGold();escrow=f.project(0).escrow();cursor=f.project(0).cursor();
                h.assertTrue(f.demand()!=null&&cell.equals(f.task(f.demand()))&&f.state.repairs().isEmpty(),
                        "The bounded actual current slab recipe sees a recoverable original regional stone cell and no fabricated repair");
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"funded_regional_construction_stone",
                ()->NativeFixtureReadiness.ready(f.level,chunks,81),90,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        void step()throws Exception{
            if(closed)return;
            if(started<0){f.publishBody(cell.north(2));f.body.setPersistenceRequired();f.state.density(1);started=f.level.getGameTime();}
            long elapsed=f.level.getGameTime()-started;
            h.assertTrue(CityLifeService.transitBody(f.level,f.clerk.id())==f.body&&f.body.isAlive()&&!f.body.isRemoved(),
                    "The original paid clerk retains the same real observed native body throughout work");
            f.advance();f.advance();
            int count=count(f.donorStock,Items.COBBLESTONE);
            h.assertTrue(elapsed>=60||count==0,"Repeated same-tick scheduling cannot shorten the original sixty-tick stone work requirement");
            h.assertTrue(count<=1&&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow
                            &&f.state.totalGold()==money&&f.state.parcels().isEmpty()&&f.stock(0).getItem(0).is(Items.COAL),
                    "Extraction alone cannot produce a building, shift its paid prefix, create freight cargo or consume the receiving workshop's fuel");
            if(count==0)return;
            h.assertTrue(elapsed<=61&&f.level.getBlockState(cell).isAir()&&f.donorStock.getItem(0).getDamageValue()==toolDamage+1
                            &&MunicipalRegionalStoneYard.cells(f.donor).stream().filter(p->f.level.getBlockState(p).is(Blocks.STONE)).count()==8,
                    "One original stone cell and one ordinary pickaxe use become exactly one native cobblestone in the same donor barrel");
            var demand=f.demand();
            h.assertTrue(demand!=null&&f.task(demand)==null,
                    "The current building still needs material, but the actual remaining furnace reserve stops further extraction");
            var held=f.donorStock.getItem(1);
            h.assertTrue(held.is(Items.COBBLESTONE)&&f.offer(f.site(0,FacilityKind.WORKSHOP),held,1)==1,
                    "The original freight consumer can offer the one produced surplus while eight real cells and tool uses remain");
            // External source depletion is a separate negative fixture input:
            // it creates no loot and cannot convert the retained output into a grant.
            for(var p:MunicipalRegionalStoneYard.cells(f.donor))if(f.level.getBlockState(p).is(Blocks.STONE))
                f.level.setBlock(p,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(f.task(demand)==null&&f.offer(f.site(0,FacilityKind.WORKSHOP),held,1)==0,
                    "Loss of the remaining physical reserve immediately retains the already extracted native item for recovery");
            f.dispatch();f.advance();
            h.assertTrue(count(f.donorStock,Items.COBBLESTONE)==1&&f.state.parcels().isEmpty()
                            &&f.donorStock.getItem(0).getDamageValue()==toolDamage+1&&f.state.totalGold()==money,
                    "Original dispatch cannot drain the held recovery item after extraction, and exhausted cells cannot replay it");
            close();h.succeed();
        }
        void retain(int x,int z){long key=ChunkPos.asLong(x,z);chunks.add(key);f.level.getChunk(x,z);
            if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);forced.add(key);}}
        String diagnostics(){try{return NativeFixtureReadiness.describe(f.level,chunks,81,setupStarted)+"/elapsed="+(started<0?-1:f.level.getGameTime()-started)
                +"/worker="+f.clerk.routine()+":"+f.clerk.location()+"/body="+(f.body==null?"absent":f.body.position())
                +"/demand="+f.demand()+"/stock="+count(f.donorStock,Items.COBBLESTONE)+"/cell="+f.level.getBlockState(cell);
            }catch(Exception failure){return "diagnostic_error="+failure;}}
        @Override public void close(){if(closed)return;closed=true;
            try{if(observer!=null)observer.close();for(long key:forced)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);}
            finally{f.close();}}
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyCityLifeGameTests.Fixture original;final ServerLevel level;
        final CityLifeState state;final InfrastructurePlan plan;final InfrastructurePlan.Facility donor;
        final BarrelBlockEntity donorStock;final Civilian clerk;final boolean mobGriefing;
        Villager body;boolean closed;
        Fixture(GameTestHelper h)throws Exception{this(h,false);}
        Fixture(GameTestHelper h,boolean ore)throws Exception{
            this.h=h;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            mobGriefing=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            try{
                int x=1_650_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_650_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                for(int city=0;city<2;city++){
                    int dx=x+city*384;String policy=city==0?InfrastructurePlan.HOUSING_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_TEMPLATE_POLICY;
                    facilities.add(facility(city,FacilityKind.GOVERNMENT,dx,z,policy));
                    facilities.add(facility(city,FacilityKind.WORKSHOP,dx+48,z,city==0?InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_SUPPLIER_TEMPLATE_POLICY));
                    facilities.add(facility(city,FacilityKind.SHOP,dx+96,z,policy));
                    facilities.add(facility(city,FacilityKind.SUPERMARKET,dx+128,z,policy));
                    facilities.add(facility(city,FacilityKind.RESTAURANT,dx+176,z,policy));
                    facilities.add(facility(city,FacilityKind.APARTMENT,dx+208,z,InfrastructurePlan.TEMPLATE_POLICY));
                    facilities.add(facility(city,FacilityKind.HOUSE,dx+64,z+48,policy));
                }
                donor=facility(2,FacilityKind.GOVERNMENT,x,z+192,ore?InfrastructurePlan.REGIONAL_ORE_TEMPLATE_POLICY:InfrastructurePlan.REGIONAL_EXTRACTION_TEMPLATE_POLICY);facilities.add(donor);
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                plan=((InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of())).withConstructionWorkshops();
                var saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);h.assertTrue(state.bind(plan.fingerprint()),"Original Society state binds the explicit finite native plan");
                state.density(0);level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,level.getServer());
                for(var f:plan.facilities()){
                    var b=f.footprint();for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)
                        for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){level.getChunk(cx,cz);saved.markComplete(cx,cz);}
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),0,f.cityId(),f.address());
                }
                for(var person:state.civilians())field(person,"routine",Routine.SHELTERED);
                for(int city=0;city<2;city++){
                    int local=city;var worker=state.civilians().stream().filter(c->c.city()==local&&c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                    h.assertTrue(state.employ(worker.id(),site(city,FacilityKind.WORKSHOP).id()),"Existing local engineer belongs to its original workshop");
                    field(worker,"location",worker.workplace());field(worker,"routine",Routine.WORKING);
                    int paid=0;for(var person:state.civilians())if(person.city()==city&&paid<16&&state.purchaseNecessities(person.id(),site(city,FacilityKind.SUPERMARKET).id(),2))paid++;
                    h.assertTrue(paid==16,"Real purchases create the existing city's funded current demand");
                }
                CityDevelopment.advance(level,state,3);
                for(int city=0;city<2;city++){declareBefore(city,Items.SMOOTH_STONE_SLAB);stock(city).setItem(0,new ItemStack(Items.COAL));}
                donorStock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(donor));
                h.assertTrue(donorStock!=null&&donorStock.isEmpty()&&MunicipalRegionalStoneYard.cells(donor).size()==16,
                        "The original regional donor owns an initially empty native locker and only its sixteen existing source cells");
                clerk=state.civilians().stream().filter(c->c.workplace().isEmpty()&&c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
                h.assertTrue(state.employ(clerk.id(),donor.id()),"An existing original identity staffs the regional reserve");
                field(clerk,"location",donor.id());field(clerk,"routine",Routine.WORKING);field(clerk,"lastRoutineSlot",level.getGameTime()/6000);
                h.assertTrue(state.payWork(clerk.id(),CityLifeService.cycle(level.getServer())),"The original employer pays its ordinary existing clerk, without an extraction invoice");
            }catch(Exception|Error failure){close();throw failure;}
        }
        InfrastructurePlan.Facility site(int city,FacilityKind kind){return plan.facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0").orElseThrow();}
        DevelopmentProject project(int city){return state.development(site(city,FacilityKind.SHOP).id());}
        BarrelBlockEntity stock(int city){return (BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(site(city,FacilityKind.WORKSHOP)));}
        void declareBefore(int city,Item item)throws Exception{
            var steps=DevelopmentBlueprint.steps(site(city,FacilityKind.SHOP));var p=project(city);int end=0;
            while(end<steps.size()&&steps.get(end).item()!=item)end++;
            h.assertTrue(p!=null&&end<steps.size()&&stock(city).isEmpty(),"The finite prefix selects an actual current original stone recipe");
            var inputs=new LinkedHashMap<Item,Integer>();for(int i=0;i<end;i++)inputs.merge(steps.get(i).item(),1,Integer::sum);
            int slot=0;for(var input:inputs.entrySet())for(int left=input.getValue();left>0;){int n=Math.min(left,input.getKey().getDefaultMaxStackSize());
                h.assertTrue(slot<27,"Declared prefix inputs fit the original native inventory");stock(city).setItem(slot++,new ItemStack(input.getKey(),n));left-=n;}
            while(p.cursor()<end)consumeDeclaredStep(city);
            h.assertTrue(stock(city).isEmpty(),"Every declared prefix material was consumed by its paid original native cell");
        }
        void declareUntil(int city,Item item)throws Exception{
            var steps=DevelopmentBlueprint.steps(site(city,FacilityKind.SHOP));int end=project(city).cursor();
            while(end<steps.size()&&steps.get(end).item()!=item)end++;
            h.assertTrue(end<steps.size(),"The authored paid-prefix control selects an actual original wood recipe");
            while(project(city).cursor()<end)declareOne(city);
        }
        void declareOne(int city)throws Exception{stock(city).setItem(1,new ItemStack(DevelopmentBlueprint.steps(site(city,FacilityKind.SHOP)).get(project(city).cursor()).item()));consumeDeclaredStep(city);}
        void consumeDeclaredStep(int city)throws Exception{
            var p=project(city);var target=site(city,FacilityKind.SHOP);var step=DevelopmentBlueprint.steps(target).get(p.cursor());boolean removed=false;
            for(int slot=0;slot<27;slot++)if(stock(city).getItem(slot).is(step.item())){removed=stock(city).removeItem(slot,1).getCount()==1;break;}
            h.assertTrue(removed&&InfrastructureGeneration.placeDevelopmentStep(level,target,step),"One declared finite native item installs one paid original prefix unit");
            field(p,"cursor",p.cursor()+1);field(p,"escrow",p.escrow()-1);var company=state.business(p.supplier());field(company,"cash",company.cash()+1);
        }
        void publishBody(BlockPos point){body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The original regional employee has a native body");
            body.setUUID(clerk.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);h.assertTrue(level.addFreshEntity(body),"Original UUID owns the published component attendance body");}
        Object demand()throws Exception{return method("MunicipalRegionalStoneSupply","constructionDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,InfrastructurePlan.Facility.class).invoke(null,level,state,plan,donor);}
        BlockPos task(Object demand)throws Exception{return (BlockPos)method("MunicipalRegionalStoneSupply","constructionTask",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,demandType()).invoke(null,level,donor,snapshot(donorStock),demand);}
        boolean work(Object demand,BlockPos point)throws Exception{return (Boolean)method("MunicipalRegionalStoneSupply","workConstruction",ServerLevel.class,CityLifeState.class,demandType(),InfrastructurePlan.Facility.class,Civilian.class,Villager.class,BarrelBlockEntity.class,List.class,BlockPos.class)
                .invoke(null,level,state,demand,donor,clerk,body,donorStock,snapshot(donorStock),point);}
        BlockPos ore(Object demand)throws Exception{return (BlockPos)method("MunicipalRegionalStoneSupply","constructionOreTask",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,demandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        Object replacement(Object demand)throws Exception{return method("MunicipalRegionalStoneSupply","constructionReplacementBatch",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,demandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        Object smelting(Object demand)throws Exception{return method("MunicipalRegionalIronSupply","constructionPlan",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,demandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        boolean smelt(Object demand,Object requested)throws Exception{return (Boolean)method("MunicipalRegionalIronSupply","workConstruction",ServerLevel.class,CityLifeState.class,demandType(),InfrastructurePlan.Facility.class,Civilian.class,Villager.class,BarrelBlockEntity.class,
                Class.forName("com.huntersandgates.citylife.MunicipalRegionalIronSupply$Plan")).invoke(null,level,state,demand,donor,clerk,body,donorStock,requested);}
        Object outputDemand()throws Exception{return method("MunicipalTimberSupply","constructionOutputDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,InfrastructurePlan.Facility.class)
                .invoke(null,level,state,plan,donor);}
        Object outputTask(Object demand)throws Exception{return method("MunicipalTimberSupply","constructionOutputTaskWithStock",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,outputDemandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        BlockPos outputOre(Object demand)throws Exception{return (BlockPos)method("MunicipalRegionalStoneSupply","constructionOutputOreTask",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,outputDemandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        Object outputSmelting(Object demand)throws Exception{return method("MunicipalRegionalIronSupply","constructionOutputPlan",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,outputDemandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        boolean outputSmelt(Object demand,Object requested)throws Exception{return (Boolean)method("MunicipalRegionalIronSupply","workConstructionOutput",ServerLevel.class,CityLifeState.class,outputDemandType(),InfrastructurePlan.Facility.class,Civilian.class,Villager.class,BarrelBlockEntity.class,
                Class.forName("com.huntersandgates.citylife.MunicipalRegionalIronSupply$Plan")).invoke(null,level,state,demand,donor,clerk,body,donorStock,requested);}
        boolean outputWork(Object demand)throws Exception{return (Boolean)method("MunicipalTimberSupply","constructionOutputWork",ServerLevel.class,CityLifeState.class,outputDemandType(),InfrastructurePlan.Facility.class,Civilian.class,BarrelBlockEntity.class)
                .invoke(null,level,state,demand,donor,clerk,donorStock);}
        Object timber(Object demand)throws Exception{return method("MunicipalTimberSupply","constructionTaskWithStock",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,demandType())
                .invoke(null,level,donor,snapshot(donorStock),demand);}
        Object regionalTimber(Item product)throws Exception{return method("MunicipalTimberSupply","regionalTaskWithStock",ServerLevel.class,InfrastructurePlan.Facility.class,List.class,Item.class)
                .invoke(null,level,donor,snapshot(donorStock),product);}
        boolean timberWork(Object demand)throws Exception{return (Boolean)method("MunicipalTimberSupply","constructionWork",ServerLevel.class,CityLifeState.class,demandType(),InfrastructurePlan.Facility.class,Civilian.class,BarrelBlockEntity.class)
                .invoke(null,level,state,demand,donor,clerk,donorStock);}
        int offer(InfrastructurePlan.Facility destination,ItemStack held,int count)throws Exception{return (Integer)method("MunicipalRegionalStoneSupply","constructionOffer",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class,ItemStack.class,int.class)
                .invoke(null,level,state,donor,destination,held,count);}
        void advance()throws Exception{method("MunicipalRegionalProduction","advance",ServerLevel.class,CityLifeState.class).invoke(null,level,state);}
        Object attendance()throws Exception{var field=Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply").getDeclaredField("WORK");field.setAccessible(true);
            return ((java.util.Map<?,?>)field.get(null)).get(level);}
        void dispatch()throws Exception{method("CityFreightService","dispatchMunicipalSupply",MinecraftServer.class,CityLifeState.class,long.class).invoke(null,level.getServer(),state,CityLifeService.cycle(level.getServer()));}
        @Override public void close(){if(closed)return;closed=true;try{if(body!=null)body.discard();level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing,level.getServer());}finally{original.close();}}
    }
    private static InfrastructurePlan.Facility facility(int city,FacilityKind kind,int x,int z,String policy){var b=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,city),kind,b,80,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,b,80));}
    private static Class<?> outputDemandType()throws Exception{return Class.forName("com.huntersandgates.citylife.MunicipalTimberSupply$ConstructionOutputDemand");}
    private static Class<?> demandType()throws Exception{return Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply$ConstructionDemand");}
    private static Method method(String owner,String name,Class<?>...parameters)throws Exception{var m=Class.forName("com.huntersandgates.citylife."+owner).getDeclaredMethod(name,parameters);m.setAccessible(true);return m;}
    private static void field(Object target,String name,Object value)throws Exception{NativeSocietyMultiCityDevelopmentGameTests.field(target,name,value);}
    private static List<ItemStack> snapshot(BarrelBlockEntity stock){var result=new ArrayList<ItemStack>();for(int i=0;i<stock.getContainerSize();i++)result.add(stock.getItem(i).copy());return result;}
    private static int count(BarrelBlockEntity stock,Item item){return snapshot(stock).stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
}
