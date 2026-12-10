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

    /** Explicit native forestry admission, not proof of natural tree growth
     * or a completed regional freight journey. Existing owner and stock
     * checks must still reject blocked and foreign construction. */
    @GameTest(template="empty",batch="huntersgates_construction_timber_controls",timeoutTicks=300)
    public static void constructionTimberRetainsHardwareReserveAndRejectsStaleDemand(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var stock=f.donorStock;var root=MunicipalTimberYard.root(f.donor);
            stock.setItem(0,new ItemStack(Items.IRON_AXE));
            stock.setItem(1,new ItemStack(Items.OAK_LOG,4));
            stock.setItem(2,new ItemStack(Items.OAK_SAPLING));
            f.level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),18);
            var demand=method("MunicipalTimberSupply","constructionDemand",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.class,InfrastructurePlan.Facility.class);
            var task=method("MunicipalTimberSupply","constructionTask",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,BarrelBlockEntity.class,demandType());
            var offer=method("MunicipalTimberSupply","constructionOffer",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class,ItemStack.class,int.class);
            var original=demand.invoke(null,f.level,f.state,f.plan,f.donor);
            h.assertTrue(original!=null&&task.invoke(null,f.level,f.state,f.donor,stock,original)!=null
                            &&f.state.repairs().isEmpty(),
                    "A genuine funded current wood recipe admits the original regional forestry plot");
            long money=f.state.totalGold(),escrow=f.project(0).escrow();
            int cursor=f.project(0).cursor();
            h.assertTrue((Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),4)==0,
                    "Construction cannot freight the original four-log hardware reserve");
            stock.setItem(1,new ItemStack(Items.OAK_LOG,20));
            h.assertTrue(task.invoke(null,f.level,f.state,f.donor,stock,original)==null
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),16)==16
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(1,FacilityKind.WORKSHOP),stock.getItem(1),16)==0,
                    "Existing real surplus stops harvest and cannot inherit a foreign workshop's freight authority");
            // Declared depletion models an already consumed reserve surplus,
            // not a physical shipment; it cannot grant a parcel or money.
            stock.setItem(1,new ItemStack(Items.OAK_LOG,4));
            h.assertTrue(task.invoke(null,f.level,f.state,f.donor,stock,original)!=null,
                    "A continuing real shortage can request another native harvest after surplus depletion");
            var next=DevelopmentBlueprint.steps(f.site(0,FacilityKind.SHOP)).get(cursor).position();
            f.level.setBlock(next,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            h.assertTrue(demand.invoke(null,f.level,f.state,f.plan,f.donor)==null
                            &&f.level.getBlockState(root).is(Blocks.OAK_LOG)&&count(stock,Items.OAK_LOG)==4
                            &&stock.getItem(0).getDamageValue()==0&&f.project(0).cursor()==cursor
                            &&f.project(0).escrow()==escrow&&f.state.totalGold()==money&&f.state.parcels().isEmpty(),
                    "Foreign obstruction invalidates the current forestry demand without harvest, money or material grants");
            f.level.setBlock(next,Blocks.AIR.defaultBlockState(),18);
        }
        h.succeed();
    }

    /** Explicit grown-stalk fixture. Native harvesting and seed custody
     * are exercised without claiming naturally elapsed growth or delivery. */
    @GameTest(template="empty",batch="huntersgates_construction_cane_controls",timeoutTicks=300)
    public static void constructionCaneHarvestUsesRealStockAndRetainsSeedReserve(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.REGIONAL_CANE_TEMPLATE_POLICY,Items.LECTERN)){
            var stock=f.donorStock;
            f.stock(0).setItem(1,new ItemStack(Items.OAK_PLANKS,32));
            f.stock(0).setItem(2,new ItemStack(Items.LEATHER,3));
            var roots=MunicipalRegionalCaneYard.roots(f.donor);var root=roots.getFirst();var top=root.above();
            stock.setItem(0,new ItemStack(Items.SUGAR_CANE,10));
            f.level.setBlock(top,Blocks.SUGAR_CANE.defaultBlockState(),18);
            var demand=method("MunicipalRegionalCaneSupply","constructionDemand",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.class,InfrastructurePlan.Facility.class);
            var task=method("MunicipalRegionalCaneSupply","constructionTask",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,BarrelBlockEntity.class,demandType());
            var taskType=Class.forName("com.huntersandgates.citylife.MunicipalRegionalCaneSupply$Task");
            var work=method("MunicipalRegionalCaneSupply","constructionWork",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,Civilian.class,Villager.class,BarrelBlockEntity.class,demandType(),taskType);
            var offer=method("MunicipalRegionalCaneSupply","constructionOffer",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class,ItemStack.class,int.class);
            var original=demand.invoke(null,f.level,f.state,f.plan,f.donor);
            var planned=task.invoke(null,f.level,f.state,f.donor,stock,original);
            h.assertTrue(original!=null&&planned!=null&&f.state.repairs().isEmpty(),
                    "The funded native lectern recipe admits the original regional cane farm");
            long money=f.state.totalGold(),escrow=f.project(0).escrow();int cursor=f.project(0).cursor();
            h.assertTrue((Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(0),16)==0,
                    "Construction cannot export the nine hardware inputs and one seed");
            var stance=root.north(2);
            f.level.setBlock(stance.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            f.level.setBlock(stance,Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(stance.above(),Blocks.AIR.defaultBlockState(),18);
            f.publishBody(stance);
            h.assertTrue((Boolean)work.invoke(null,f.level,f.state,f.donor,f.clerk,f.body,stock,original,planned)
                            &&f.level.getBlockState(top).isAir()&&f.level.getBlockState(root).is(Blocks.SUGAR_CANE)
                            &&count(stock,Items.SUGAR_CANE)==11,
                    "The existing attending clerk removes exactly one actual upper stalk and retains its native base");
            h.assertTrue(task.invoke(null,f.level,f.state,f.donor,stock,original)==null
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(0),16)==1
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(1,FacilityKind.WORKSHOP),stock.getItem(0),16)==0,
                    "Living bases without upper growth produce nothing; only actual surplus can be offered to the original workshop");
            // Explicit fixture damage removes the surviving stems; the
            // original paid worker must use an actual held seed to replant.
            for(var p:roots)f.level.setBlock(p,Blocks.AIR.defaultBlockState(),18);
            var seed=task.invoke(null,f.level,f.state,f.donor,stock,original);
            h.assertTrue(seed!=null&&(Boolean)work.invoke(null,f.level,f.state,f.donor,f.clerk,f.body,stock,original,seed)
                            &&f.level.getBlockState(root).is(Blocks.SUGAR_CANE)
                            &&count(stock,Items.SUGAR_CANE)==10&&task.invoke(null,f.level,f.state,f.donor,stock,original)==null,
                    "Replanting consumes one held item and does not create mature growth");
            f.level.setBlock(top,Blocks.SUGAR_CANE.defaultBlockState(),18);
            var stale=task.invoke(null,f.level,f.state,f.donor,stock,original);
            var next=DevelopmentBlueprint.steps(f.site(0,FacilityKind.SHOP)).get(cursor).position();
            f.level.setBlock(next,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            h.assertTrue(stale!=null&&demand.invoke(null,f.level,f.state,f.plan,f.donor)==null
                            &&!(Boolean)work.invoke(null,f.level,f.state,f.donor,f.clerk,f.body,stock,original,stale)
                            &&f.level.getBlockState(top).is(Blocks.SUGAR_CANE)&&count(stock,Items.SUGAR_CANE)==10
                            &&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow
                            &&f.state.totalGold()==money&&f.state.parcels().isEmpty(),
                    "Obstructed original construction invalidates stale harvesting without minting stock, money or freight");
            f.level.setBlock(next,Blocks.AIR.defaultBlockState(),18);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_ore_controls",timeoutTicks=300)
    public static void constructionOreKeepsFiniteCellsToolsAndHardwareReserves(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.REGIONAL_ORE_TEMPLATE_POLICY,Items.IRON_BARS)){
            var stock=f.donorStock;
            f.stock(0).setItem(1,new ItemStack(Items.IRON_INGOT,5));
            var rawCells=MunicipalRegionalOreYard.cells(f.donor,MunicipalRegionalOreYard.Resource.IRON);
            var coalCells=MunicipalRegionalOreYard.cells(f.donor,MunicipalRegionalOreYard.Resource.COAL);
            var planner=method("MunicipalRegionalStoneSupply","constructionOreTask",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.class,InfrastructurePlan.Facility.class,List.class);
            var offer=method("MunicipalRegionalStoneSupply","constructionOreOffer",ServerLevel.class,CityLifeState.class,
                    InfrastructurePlan.Facility.class,InfrastructurePlan.Facility.class,ItemStack.class,int.class);
            var pickaxe=new ItemStack(Items.IRON_PICKAXE);
            pickaxe.setDamageValue(pickaxe.getMaxDamage()-8);stock.setItem(0,pickaxe);
            stock.setItem(1,new ItemStack(Items.RAW_IRON,3));stock.setItem(2,new ItemStack(Items.COAL));
            h.assertTrue(planner.invoke(null,f.level,f.state,f.plan,f.donor,snapshot(stock))==null,
                    "Eight remaining tool uses are held for original stone and furnace recovery");
            pickaxe.setDamageValue(pickaxe.getMaxDamage()-9);stock.setItem(0,pickaxe);
            var work=planner.invoke(null,f.level,f.state,f.plan,f.donor,snapshot(stock));
            h.assertTrue(work!=null&&rawCells.stream().allMatch(p->f.level.getBlockState(p).is(Blocks.IRON_ORE))
                            &&coalCells.stream().allMatch(p->f.level.getBlockState(p).is(Blocks.COAL_ORE)),
                    "The actual one-ingot shortage admits finite regional iron with one surplus tool use");
            var taskType=work.getClass();
            var position=taskType.getDeclaredMethod("position");position.setAccessible(true);
            var material=taskType.getDeclaredMethod("material");material.setAccessible(true);
            h.assertTrue(rawCells.contains((BlockPos)position.invoke(work))&&material.invoke(work)==Items.RAW_IRON,
                    "A local workshop with real held fuel requests iron rather than unnecessary coal");
            h.assertTrue((Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),16)==0
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(2),16)==0,
                    "The original raw iron and coal recovery reserves cannot be exported");
            stock.setItem(1,new ItemStack(Items.RAW_IRON,4));
            h.assertTrue(planner.invoke(null,f.level,f.state,f.plan,f.donor,snapshot(stock))==null
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(0,FacilityKind.WORKSHOP),stock.getItem(1),16)==1
                            &&(Integer)offer.invoke(null,f.level,f.state,f.donor,f.site(1,FacilityKind.WORKSHOP),stock.getItem(1),16)==0,
                    "Actual surplus satisfies the current shortage without borrowing another city's freight authority");
            stock.setItem(1,new ItemStack(Items.RAW_IRON,3));
            long money=f.state.totalGold(),escrow=f.project(0).escrow();int cursor=f.project(0).cursor();
            for(var cell:rawCells)f.level.setBlock(cell,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(planner.invoke(null,f.level,f.state,f.plan,f.donor,snapshot(stock))==null
                            &&count(stock,Items.RAW_IRON)==3&&f.state.parcels().isEmpty()
                            &&f.project(0).cursor()==cursor&&f.project(0).escrow()==escrow&&f.state.totalGold()==money,
                    "Exhaustion holds demand without regenerating any cell, granting cargo or claiming paid construction");
        }
        h.succeed();
    }

    /** The regional reserve previously ignored the real raw-input shortage
     * once a paid original building was commissioned. Authored completion and
     * damage are component prerequisites; no freight arrival is asserted. */
    @GameTest(template="empty",batch="huntersgates_construction_repair_supply",timeoutTicks=300)
    public static void commissionedDamageAdmitsRegionalSupplyAndInvalidatesStaleWork(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var project=f.project(0);var shop=f.site(0,FacilityKind.SHOP);
            var steps=DevelopmentBlueprint.steps(shop);
            var damaged=steps.stream().filter(step->step.item()==Items.SMOOTH_STONE_SLAB).findFirst().orElseThrow().position();
            long money=f.state.totalGold();
            while(project.cursor()<project.steps())f.declareOne(0);
            CityDevelopment.advance(f.level,f.state,3);
            h.assertTrue(project.commissioned()&&f.state.property(shop.id())!=null
                    &&InfrastructureServer.isReady(f.level,shop.id())&&f.state.totalGold()==money,
                    "The declared paid native prefix commissions the original existing shop without changing money");
            h.assertTrue(f.demand()==null,"A completed shop and another city's continuing work cannot consume this original regional reserve");
            var original=f.level.getBlockState(damaged);
            CityReconstruction.observe(f.level,List.of(damaged));
            f.level.setBlock(damaged,Blocks.AIR.defaultBlockState(),18);
            var job=f.state.repairs().stream().filter(r->r.facility().equals(shop.id())).findFirst().orElseThrow();
            var demand=f.demand();
            var repair=demandType().getDeclaredMethod("managedRepair");repair.setAccessible(true);
            h.assertTrue(demand!=null&&repair.invoke(demand)==job,
                    "The original paid damaged slab, rather than a synthetic building project, owns the regional raw shortage");
            var tool=new ItemStack(Items.IRON_PICKAXE);f.donorStock.setItem(0,tool);
            var point=f.task(demand);
            h.assertTrue(point!=null,"The actual repair admits one finite regional stone extraction task");
            f.publishBody(point.north(2));
            h.assertTrue(!f.work(demand,point)&&f.attendance()!=null,
                    "The existing worker observes the first native work tick under the real repair demand");
            // Actual finished workshop stock supersedes the raw request.
            f.stock(0).setItem(1,new ItemStack(Items.SMOOTH_STONE_SLAB));
            h.assertTrue(f.demand()==null&&!f.work(demand,point)&&f.attendance()==null
                            &&f.level.getBlockState(point).is(Blocks.STONE)&&f.donorStock.getItem(0).getDamageValue()==0,
                    "An already held finished item invalidates the stale extraction without consuming the cell or tool");
            f.stock(0).setItem(1,ItemStack.EMPTY);
            var resumed=f.demand();
            h.assertTrue(resumed!=null,"Removing declared finished stock exposes the same original current repair shortage");
            f.level.setBlock(damaged,original,18);
            h.assertTrue(f.demand()==null&&!f.work(resumed,point)&&f.attendance()==null
                            &&f.level.getBlockState(point).is(Blocks.STONE)&&f.state.totalGold()==money
                            &&f.state.parcels().isEmpty()&&job.restored()==0,
                    "Externally restored original work immediately invalidates raw mining without inventing payment or freight");
        }
        h.succeed();
    }

    private static final class Extraction implements AutoCloseable {
        private static final int GAMEPLAY_TICKS=90;
        final GameTestHelper h;final Fixture f;final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final BlockPos cell;final long money,escrow,setupStarted=System.nanoTime();final int cursor,toolDamage;
        TestHunters observer;long started=-1;boolean closed;
        Extraction(GameTestHelper h)throws Exception{
            this.h=h;f=new Fixture(h);
            try{
                // Readiness may cross routine slots before native attendance begins.
                // Hold only this fixture's declared employee during that setup.
                field(f.clerk,"routine",Routine.SHELTERED);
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
                ()->NativeFixtureReadiness.ready(f.level,chunks,81)
                        &&6_000-Math.floorMod(f.level.getGameTime(),6_000)>GAMEPLAY_TICKS,GAMEPLAY_TICKS,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        void step()throws Exception{
            if(closed)return;
            if(started<0){
                long now=f.level.getGameTime();
                field(f.clerk,"location",f.donor.id());field(f.clerk,"routine",Routine.WORKING);
                field(f.clerk,"lastRoutineSlot",now/6_000);
                f.publishBody(cell.north(2));f.body.setPersistenceRequired();f.state.density(1);started=now;
            }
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
        Fixture(GameTestHelper h,boolean forestry)throws Exception{
            this(h,forestry?InfrastructurePlan.REGIONAL_FORESTRY_TEMPLATE_POLICY:InfrastructurePlan.REGIONAL_EXTRACTION_TEMPLATE_POLICY,
                    forestry?Items.BARREL:Items.SMOOTH_STONE_SLAB);
        }
        Fixture(GameTestHelper h,String donorPolicy,Item currentMaterial)throws Exception{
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
                donor=facility(2,FacilityKind.GOVERNMENT,x,z+192,donorPolicy);facilities.add(donor);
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
                for(int city=0;city<2;city++){declareBefore(city,currentMaterial);stock(city).setItem(0,new ItemStack(Items.COAL));}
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
    private static Class<?> demandType()throws Exception{return Class.forName("com.huntersandgates.citylife.MunicipalRegionalStoneSupply$ConstructionDemand");}
    private static Method method(String owner,String name,Class<?>...parameters)throws Exception{var m=Class.forName("com.huntersandgates.citylife."+owner).getDeclaredMethod(name,parameters);m.setAccessible(true);return m;}
    private static void field(Object target,String name,Object value)throws Exception{NativeSocietyMultiCityDevelopmentGameTests.field(target,name,value);}
    private static List<ItemStack> snapshot(BarrelBlockEntity stock){var result=new ArrayList<ItemStack>();for(int i=0;i<stock.getContainerSize();i++)result.add(stock.getItem(i).copy());return result;}
    private static int count(BarrelBlockEntity stock,Item item){return snapshot(stock).stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
}
