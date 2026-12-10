package com.huntersandgates.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityDevelopment;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The original north-facing shop's paid 178-cell prefix, finite 19-slab cargo,
 * and one retained doorway pose are explicit component inputs. Actual native
 * queries and ordinary work movement must establish whether door-edge routes
 * obstruct the worker; no earlier journey or full construction is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentDoorwayGameTests {
    private NativeSocietyDevelopmentDoorwayGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_doorway",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+401)
    public static void original178PrefixEngineerLeavesTheNativeDoorwayAndPlacesOneCarriedSlab(GameTestHelper helper)throws Exception{
        var work=new NativeSocietyDevelopmentWalkingGameTests.Work(helper);
        try{new Doorway(work).start();}catch(Exception|Error failure){work.close();throw failure;}
    }
    private static final class Doorway {
        static final int PREFIX=178,CARGO=19;
        final NativeSocietyDevelopmentWalkingGameTests.Work work;
        final GameTestHelper helper;
        final ServerLevel level;
        final CityLifeState.Business company;
        final BarrelBlockEntity stock;
        final BlockPos point,originalEndpoint;
        final long money,escrow,supplierValue,sales,initialStockValue;
        long walkingStarted=-1;
        boolean queried;
        Doorway(NativeSocietyDevelopmentWalkingGameTests.Work work)throws ReflectiveOperationException{
            this.work=work;helper=work.helper;level=work.level;company=work.fixture.state.business(work.source.id());
            var footprint=work.target.footprint();point=work.steps.get(PREFIX).position();
            originalEndpoint=new BlockPos(footprint.minX()+14,work.target.groundY()+1,footprint.minZ()+8);
            helper.assertTrue(work.first==153&&work.last==197&&point.equals(new BlockPos(footprint.minX()+13,work.target.groundY()+6,footprint.minZ()+9))
                    &&work.steps.get(PREFIX).item()==Items.SMOOTH_QUARTZ_SLAB,"The component retains the original north-facing 178-prefix doorway checkpoint");
            long originalGold=work.fixture.state.totalGold();
            for(int i=work.first;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,work.target,work.steps.get(i)),
                    "Only the original native writer authors the additional declared paid trim prefix");
            int additional=PREFIX-work.first;field(work.project,"cursor",PREFIX);field(work.project,"escrow",work.project.escrow()-additional);
            field(company,"cash",company.cash()+additional);field(work.project,"cargoCount",CARGO);
            stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(work.source));
            helper.assertTrue(work.last-PREFIX==CARGO&&cargo()==CARGO&&stock!=null&&stock.isEmpty()&&work.fixture.state.totalGold()==originalGold,
                    "Twenty-five original carried slabs and their funded labor form the paid prefix, leaving exactly nineteen carried slabs and no source duplicate");
            for(int x=6;x<=8;x++){
                var door=level.getBlockState(new BlockPos(footprint.minX()+x,work.target.groundY()+1,footprint.minZ()+2));
                helper.assertTrue(door.is(Blocks.IRON_DOOR)&&door.getValue(DoorBlock.OPEN)&&door.getValue(DoorBlock.FACING)==Direction.NORTH
                        &&door.getValue(DoorBlock.HINGE)==DoorHingeSide.LEFT,"The original three native open door panels are unchanged");
            }
            initialStockValue=stockValue();money=work.fixture.state.totalGold();escrow=work.project.escrow();
            supplierValue=company.cash()+company.totalWages()+initialStockValue;sales=company.totalSales();
            work.movementReceipt=new NativeSocietyDevelopmentWalkingGameTests.MovementReceipt(work,"upper-trim-doorway-prefix178.json",
                    "400-tick native doorway component; original paid prefix 178 and finite carried cargo 19; no preceding journey or full-build claim");
            work.movementReceipt.report.addProperty("initial_cargo",CARGO);work.movementReceipt.report.addProperty("original_endpoint",originalEndpoint.toString());
            work.movementReceipt.report.add("finance_declared_inputs",finance("declared_inputs"));
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_doorway_paid178_cargo19",()->NativeFixtureReadiness.ready(level,work.readiness,work.target.groundY()+1),400,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},work::close,work::diagnostics);
        }
        void step()throws ReflectiveOperationException{
            if(work.closed)return;
            if(work.body==null){
                work.body=EntityType.VILLAGER.create(level);helper.assertTrue(work.body!=null,"The existing engineer has an actual native body");
                work.body.setUUID(work.worker.id());work.body.setPersistenceRequired();var footprint=work.target.footprint();
                work.initial=new Vec3(footprint.minX()+6.699999988,work.target.groundY()+1,footprint.minZ()+2.4992618011);
                work.body.setPos(work.initial);helper.assertTrue(level.addFreshEntity(work.body),"Only initial setup places the original body at the saved doorway pose");
                work.movementReceipt.capture();return;
            }
            var body=work.body;helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(work.worker.id())==body,
                    "The original engineer remains the same live independently moving native body");
            if(!queried){
                if(!body.onGround()){work.movementReceipt.capture();return;}
                work.movementReceipt.report.add("finance_before_native_query",finance("after_readiness_before_native_query"));
                inspectOriginalRoute();queried=true;walkingStarted=level.getGameTime();
                work.fixture.state.density(24);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
            }
            if((level.getGameTime()-walkingStarted)%10==0){
                if(level.getGameTime()==walkingStarted)work.movementReceipt.report.add("finance_before_first_duty",finance("before_first_original_duty"));
                work.physical.invoke(null,level,work.fixture.state,work.worker,body);work.duty.invoke(null,level,work.fixture.state,work.worker);
            }
            work.movementReceipt.capture();int completed=work.project.cursor()-PREFIX;
            work.movementReceipt.report.add("finance_latest_assertion",finance("before_original_combined_assertion"));
            helper.assertTrue(completed>=0&&completed<=1&&cargo()==CARGO-completed&&work.project.escrow()==escrow-completed
                    &&work.fixture.state.totalGold()==money&&company.cash()+company.totalWages()+stockValue()==supplierValue+completed
                    &&company.totalSales()==sales&&stock.isEmpty(),"Native walking preserves sole cargo custody and original money; only one actual attended placement may settle one slab and one funded labor unit");
            helper.assertTrue(work.movementReceipt.largestStep<=1.5,"Every observed ordinary native doorway movement retains the original 1.5-block bound");
            if(completed==0)return;
            var present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
            helper.assertTrue(body.onGround()&&(Boolean)present.invoke(null,level,body,point)&&work.movementReceipt.walked>2&&body.position().distanceToSqr(work.initial)>4,
                    "The same engineer actually leaves the doorway and attends the original paid work cell through native movement");
            for(var cell:work.steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The one originally carried slab becomes the original surviving upper-trim cell");
            helper.assertTrue(!InfrastructureServer.isReady(level,work.target.id())&&work.fixture.state.business(work.target.id())==null,
                    "One local work step cannot commission the incomplete shop");
            work.close();helper.succeed();
        }
        void inspectOriginalRoute()throws ReflectiveOperationException{
            var body=work.body;Vec3 actual=body.position();var path=body.getNavigation().createPath(originalEndpoint,0);
            var receipt=work.movementReceipt.report;receipt.add("original_native_query",NativeSocietyDevelopmentWalkingGameTests.MovementReceipt.pathSnapshot(path));
            helper.assertTrue(path!=null&&path.canReach()&&path.getTarget().equals(originalEndpoint)&&path.getEndNode()!=null
                    &&path.getEndNode().asBlockPos().equals(originalEndpoint)&&path.getNodeCount()<=64,
                    "The actual native solver must produce the exact original doorway-to-floor route before any admission change can be justified");
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            var supported=CityDevelopment.class.getDeclaredMethod("supportedPath",ServerLevel.class,Villager.class,Path.class);supported.setAccessible(true);
            boolean clearNodes=true;int blockedDoorEdges=0;var edges=new JsonArray();
            for(int i=0;i<path.getNodeCount();i++){
                clearNodes&=(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body);
                if(i+1<path.getNodeCount()){
                    var edge=NativeSocietyDevelopmentWalkingGameTests.MovementReceipt.sweep(level,body,
                            path.getEntityPosAtNode(body,i),path.getEntityPosAtNode(body,i+1));
                    if(edge.get("door_contacts").getAsInt()>0&&edge.get("cardinal_translation").getAsBoolean())blockedDoorEdges++;
                    edges.add(edge);
                }
            }
            receipt.add("original_native_edges",edges);receipt.addProperty("query_all_nodes_individually_clear",clearNodes);
            receipt.addProperty("query_blocked_cardinal_door_edges",blockedDoorEdges);receipt.addProperty("query_production_supported",(Boolean)supported.invoke(null,level,body,path));
            helper.assertTrue(body.position().equals(actual)&&clearNodes&&blockedDoorEdges>0,
                    "A genuine native route must expose individually clear supported nodes separated by an actual cardinal open-door collision; no path or movement is fabricated");
        }
        /** Ordinary funded restocking exchanges cash for saved retail stock;
         * the original supplier-price valuation preserves that exact boundary. */
        JsonObject finance(String phase)throws ReflectiveOperationException{
            int completed=work.project.cursor()-PREFIX,carried=cargo();long cash=company.cash(),wages=company.totalWages(),retailValue=stockValue();
            var row=new JsonObject();row.addProperty("phase",phase);row.addProperty("tick",level.getGameTime());row.addProperty("completed",completed);
            row.addProperty("cargo",carried);row.addProperty("cargo_expected",CARGO-completed);row.addProperty("escrow",work.project.escrow());row.addProperty("escrow_expected",escrow-completed);
            row.addProperty("total_gold",work.fixture.state.totalGold());row.addProperty("total_gold_expected",money);
            row.addProperty("supplier_cash",cash);row.addProperty("supplier_wages",wages);row.addProperty("supplier_value_without_stock",cash+wages);
            row.addProperty("supplier_value_without_stock_expected",supplierValue+completed-retailValue);row.addProperty("supplier_stock_value",retailValue);
            row.addProperty("initial_supplier_stock_value",initialStockValue);row.addProperty("supplier_value_with_stock",cash+wages+retailValue);
            row.addProperty("supplier_value_with_stock_expected",supplierValue+completed);
            row.addProperty("supplier_sales",company.totalSales());row.addProperty("supplier_sales_expected",sales);row.addProperty("native_barrel_empty",stock.isEmpty());
            var originalChecks=new JsonObject();originalChecks.addProperty("one_or_zero_completed",completed>=0&&completed<=1);
            originalChecks.addProperty("sole_cargo",carried==CARGO-completed);originalChecks.addProperty("exact_escrow",work.project.escrow()==escrow-completed);
            originalChecks.addProperty("total_gold",work.fixture.state.totalGold()==money);originalChecks.addProperty("supplier_with_stock",cash+wages+retailValue==supplierValue+completed);
            originalChecks.addProperty("no_sale",company.totalSales()==sales);originalChecks.addProperty("empty_native_source",stock.isEmpty());row.add("original_assertion_operands",originalChecks);
            var retail=new JsonObject();company.stock().forEach((good,count)->retail.addProperty(good.item()+"/supplier_price="+good.supplierPrice(),count));row.add("saved_supplier_retail_stock",retail);
            var nativeItems=new JsonArray();for(int slot=0;slot<stock.getContainerSize();slot++)if(!stock.getItem(slot).isEmpty()){
                var item=new JsonObject();item.addProperty("slot",slot);item.addProperty("item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stock.getItem(slot).getItem()).toString());
                item.addProperty("count",stock.getItem(slot).getCount());nativeItems.add(item);
            }
            row.add("native_source_items",nativeItems);return row;
        }
        long stockValue(){return company.stock().entrySet().stream().mapToLong(entry->entry.getKey().supplierPrice()*entry.getValue()).sum();}
        int cargo()throws ReflectiveOperationException{var field=work.project.getClass().getDeclaredField("cargoCount");field.setAccessible(true);return field.getInt(work.project);}
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
