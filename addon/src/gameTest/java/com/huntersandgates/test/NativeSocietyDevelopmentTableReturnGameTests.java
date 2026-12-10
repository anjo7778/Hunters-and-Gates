package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact SHOP378 prefix and captured table-top departure, with its original
 * finite stock and paid-prefix accounts. Synchronous native queries preserve
 * rejected path operands before normal hooks must descend and collect stock.
 * Setup establishes the prefix; this is not a zero-prefix or restart proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentTableReturnGameTests {
    private NativeSocietyDevelopmentTableReturnGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_table_return",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void craftingTableWorkerReturnsForOriginalStockAfterPrefix378(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=378;
        final GameTestHelper helper;
        final AutoCloseable original;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;
        final CityLifeState.Business company;
        final BarrelBlockEntity stock,retainedTool;
        final ItemStack tool;
        final List<DevelopmentBlueprint.Step> steps;
        final Set<Long> chunks;
        final Method crewPresent,safe,supported,occupiedStart,contact;
        final long money,inflow,outflow,escrow,supplierValue,setupStarted=System.nanoTime();
        final Map<String,Integer> initialMaterials;
        final Map<String,Object> queries=new LinkedHashMap<>();
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        Villager body;
        Vec3 initial,previous;
        boolean joined,closed,receiptWritten,passed,groundLanding,sawExitPath,exitArrived,sawSourcePath,sourceArrived;
        long started=-1,pickupTick=-1;
        double walked,largestStep;
        @SuppressWarnings("unchecked") Work(GameTestHelper helper)throws Exception{
            this.helper=helper;
            var type=Class.forName(NativeSocietyDevelopmentSupplierReturnDiagnosticGameTests.class.getName()+"$Work");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
            original=(AutoCloseable)constructor.newInstance(helper);
            try{
                field(original,"recorded",true);
                level=(ServerLevel)value(original,"level");state=(CityLifeState)value(original,"state");
                target=(InfrastructurePlan.Facility)value(original,"target");source=(InfrastructurePlan.Facility)value(original,"source");
                project=(CityLifeState.DevelopmentProject)value(original,"project");worker=(CityLifeState.Civilian)value(original,"worker");
                company=(CityLifeState.Business)value(original,"company");stock=(BarrelBlockEntity)value(original,"stock");
                retainedTool=(BarrelBlockEntity)value(original,"commissioningCustody");tool=((ItemStack)value(original,"commissionedTool")).copy();
                steps=(List<DevelopmentBlueprint.Step>)value(original,"steps");chunks=(Set<Long>)value(original,"chunks");
                crewPresent=(Method)value(original,"crewPresent");safe=(Method)value(original,"safe");supported=(Method)value(original,"supported");
                occupiedStart=CityDevelopment.class.getDeclaredMethod("occupiedPathStart",ServerLevel.class,Villager.class,Path.class);occupiedStart.setAccessible(true);
                contact=CityDevelopment.class.getDeclaredMethod("actualFootContact",ServerLevel.class,Villager.class);contact.setAccessible(true);
                helper.assertTrue(project.cursor()==294&&project.escrow()==5099&&remaining()==99&&cargo()==0,
                        "The reused original setup has its declared conserved294-step prefix");
                long before=state.totalGold();
                for(int i=project.cursor();i<PREFIX;i++){
                    helper.assertTrue(removeOne(steps.get(i).item()).getCount()==1
                                    &&InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),
                            "Each additional declared prefix cell consumes one actual original input through the native writer");
                }
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-(PREFIX-294));field(company,"cash",company.cash()+(PREFIX-294));
                helper.assertTrue(state.totalGold()==before,"The declared prefix transfers only original escrow into the original supplier");
                money=state.totalGold();inflow=state.externalInflow();outflow=state.externalOutflow();escrow=project.escrow();
                supplierValue=company.cash()+company.totalWages()+stockValue();initialMaterials=materials();
                helper.assertTrue(project.cursor()==PREFIX&&cargo()==0&&escrow==5015&&remaining()==15
                                &&initialMaterials.equals(Map.of("minecraft:white_concrete",13,"minecraft:sea_lantern",2))
                                &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                        "The actual378-step prefix leaves exactly13 concrete and two lanterns, with original empty cargo and5015 escrow");
                int next=0;while(PREFIX+next<steps.size()&&steps.get(PREFIX+next).item()==Items.WHITE_CONCRETE)next++;
                helper.assertTrue(steps.size()==393&&next==13&&steps.get(PREFIX).position().equals(
                                new BlockPos(target.footprint().minX()+13,target.groundY()+4,target.footprint().minZ()+12)),
                        "The actual next contiguous batch and target remain the archived original SHOP378 sequence");
            }catch(Exception|Error failure){original.close();throw failure;}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_table_return",
                    ()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1),600,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The existing worker receives one normal native view");
                body.setUUID(worker.id());body.setPersistenceRequired();body.setVillagerData(body.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
                initial=new Vec3(target.footprint().minX()+8.4034455114,target.groundY()+2,target.footprint().minZ()+11.4230975106);
                body.setPos(initial);body.setYRot(107.83702F);body.setYHeadRot(72.83702F);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial publication places the original worker at the archived table-top pose");
                started=level.getGameTime();observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                            &&level.getEntity(worker.id())==body,
                    "The same existing engineer retains native AI, gravity and identity throughout the return");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,
                    "Every later position follows ordinary native motion above the unchanged original floor and road");
            if(!joined){
                if(!body.onGround())return;
                helper.assertTrue(body.position().equals(initial)&&body.getNavigation().getPath()==null&&cargo()==0&&materials().equals(initialMaterials),
                        "Actual native grounding preserves the exact table-top boundary without a pose or stock override");
                probe();
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                joined=true;observe("joined_original_owner");return;
            }
            var active=body.getNavigation().getPath();
            if(exact(active,target.entrance()))sawExitPath=true;
            if(exact(active,source.entrance()))sawSourcePath=true;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(target.entrance()))<=.25*.25)exitArrived=true;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(source.entrance()))<=.25*.25)sourceArrived=true;
            if(body.onGround()&&Math.abs(body.getY()-(target.groundY()+1))<.01
                    &&(Boolean)contact.invoke(null,level,body))groundLanding=true;
            int carried=cargo();
            helper.assertTrue(project.cursor()==PREFIX&&worker.id().equals(project.worker())&&remaining()+carried==15,
                    "This bounded return preserves every paid-prefix cell and conserves all15 original remaining inputs");
            var expected=new TreeMap<>(initialMaterials);expected.put("minecraft:white_concrete",13-carried);
            if(expected.get("minecraft:white_concrete")==0)expected.remove("minecraft:white_concrete");
            helper.assertTrue(materials().equals(expected)&&(carried==0||"minecraft:white_concrete".equals(value(project,"cargoItem"))),
                    "Only the actual next concrete batch can leave its original barrel for its original carried owner");
            helper.assertTrue(state.totalGold()==money&&state.externalInflow()==inflow&&state.externalOutflow()==outflow
                            &&project.escrow()==escrow&&company.cash()+company.totalWages()+stockValue()==supplierValue,
                    "Native return and original pickup do not settle a new fee, placement, sale or external transfer");
            helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id())&&project.anchor().equals(source.id()),
                    "The original source anchor continues to require real local walking without a synthetic trip or arrival");
            helper.assertTrue(retainedTool.getItem(0).getCount()==1&&ItemStack.isSameItemSameComponents(retainedTool.getItem(0),tool),
                    "The original commissioned pickaxe remains intact in its declared separate native custody");
            if(carried==0)return;
            helper.assertTrue(carried==13&&remaining()==2&&walked>25&&groundLanding&&body.onGround()
                            &&(Boolean)crewPresent.invoke(null,level,body,source,MunicipalRepairSupply.locker(source))
                            &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                    "Normal original hooks descend, walk to actual supplier attendance and collect exactly13 original concrete inputs");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,
                    "This local return proof cannot commission the incomplete shop");
            pickupTick=level.getGameTime();passed=true;observe("actual_supplier_pickup");writeReport();close();helper.succeed();
        }
        @SuppressWarnings("unchecked") private void probe()throws Exception{
            var below=body.blockPosition().below();
            helper.assertTrue(level.getBlockState(below).is(Blocks.CRAFTING_TABLE)&&(Boolean)contact.invoke(null,level,body)
                            &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                    "Original table collision and intact-prefix inspection admit the actual zero-cargo return boundary");
            long tick=level.getGameTime();var installed=body.getNavigation().getPath();var position=body.position();
            queries.put("synchronous_before",queryFrame());
            queries.put("query_tick",tick);queries.put("body",vector(position));queries.put("foot_contact",true);
            queries.put("prefix_clear",true);queries.put("support",Map.of("position",below.toShortString(),"state",level.getBlockState(below).toString()));
            queries.put("shop_entrance",target.entrance().toShortString());queries.put("source_entrance",source.entrance().toShortString());
            queries.put("source_locker",MunicipalRepairSupply.locker(source).toShortString());
            // Reuse the existing exact Crew candidate enumeration. Its query
            // helper reads this body only during the same synchronous frame.
            var crewQueries=original.getClass().getDeclaredMethod("crewQueries",BlockPos.class);crewQueries.setAccessible(true);
            field(original,"body",body);
            try{queries.put("original_crew_candidates",crewQueries.invoke(original,MunicipalRepairSupply.locker(source)));}
            finally{field(original,"body",null);}
            var floorClass=Class.forName("com.huntersandgates.citylife.DevelopmentFloorApproach$Floor");
            var capture=floorClass.getDeclaredMethod("capture",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class);capture.setAccessible(true);
            var route=floorClass.getDeclaredMethod("route",Villager.class,List.class);route.setAccessible(true);
            var floor=capture.invoke(null,level,body,target);
            var originalRoute=floor==null?List.<BlockPos>of():(List<BlockPos>)route.invoke(floor,body,List.of(target.entrance()));
            helper.assertTrue(originalRoute.size()<=256,"The unchanged original floor route retains its declared site bound");
            queries.put("original_floor_route",originalRoute.stream().map(BlockPos::toShortString).toList());
            var paths=new ArrayList<Map<String,Object>>();
            for(var endpoint:List.of(target.entrance(),source.entrance(),MunicipalRepairSupply.locker(source)))paths.add(query("original_supply_endpoint",endpoint));
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(dx!=0||dz!=0)
                paths.add(query("adjacent_original_floor_landing",new BlockPos(body.getBlockX()+dx,target.groundY()+1,body.getBlockZ()+dz)));
            queries.put("native_endpoint_queries",paths);queries.put("native_cached_target_after",String.valueOf(body.getNavigation().getTargetPos()));
            queries.put("synchronous_after",queryFrame());
            var invariants=new LinkedHashMap<String,Boolean>();
            invariants.put("position_unchanged",body.position().equals(position));
            invariants.put("clock_unchanged",level.getGameTime()==tick);
            invariants.put("installed_path_unchanged",body.getNavigation().getPath()==installed);
            invariants.put("prefix",project.cursor()==PREFIX);invariants.put("empty_cargo",cargo()==0);
            invariants.put("escrow",project.escrow()==escrow);invariants.put("materials",materials().equals(initialMaterials));
            invariants.put("city_gold",state.totalGold()==money);invariants.put("inflow",state.externalInflow()==inflow);
            invariants.put("outflow",state.externalOutflow()==outflow);
            invariants.put("supplier_value",company.cash()+company.totalWages()+stockValue()==supplierValue);
            invariants.put("no_trip",worker.trip()==null);invariants.put("no_destination",worker.destination().isEmpty());
            invariants.put("source_location",worker.location().equals(source.id()));
            queries.put("synchronous_invariants",invariants);
            helper.assertTrue(body.position().equals(position)&&level.getGameTime()==tick&&body.getNavigation().getPath()==installed
                            &&project.cursor()==PREFIX&&cargo()==0&&project.escrow()==escrow&&materials().equals(initialMaterials)
                            &&state.totalGold()==money&&state.externalInflow()==inflow&&state.externalOutflow()==outflow
                            &&company.cash()+company.totalWages()+stockValue()==supplierValue
                            &&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),
                    "Synchronous native queries may update target caching but never install a path, move a body, mutate custody or advance a clock; operands="+invariants);
        }
        private Map<String,Object> queryFrame()throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();
            row.put("game_tick",level.getGameTime());row.put("body_position",vector(body.position()));
            row.put("installed_path",path(body.getNavigation().getPath()));
            row.put("cursor",project.cursor());row.put("cargo",cargo());row.put("escrow",project.escrow());
            row.put("materials",materials());row.put("city_gold",state.totalGold());
            row.put("inflow",state.externalInflow());row.put("outflow",state.externalOutflow());
            row.put("supplier_cash",company.cash());row.put("supplier_wages",company.totalWages());
            row.put("supplier_stock_value",stockValue());row.put("supplier_total_value",company.cash()+company.totalWages()+stockValue());
            row.put("worker_trip",String.valueOf(worker.trip()));row.put("worker_destination",worker.destination());
            row.put("worker_location",worker.location());row.put("source",source.id());
            row.put("expected",Map.of("cursor",PREFIX,"cargo",0,"escrow",escrow,"materials",initialMaterials,
                    "city_gold",money,"inflow",inflow,"outflow",outflow,"supplier_total_value",supplierValue));
            return row;
        }
        private Map<String,Object> query(String purpose,BlockPos endpoint)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("purpose",purpose);row.put("endpoint",endpoint.toShortString());
            row.put("endpoint_safe",safe.invoke(null,level,endpoint,body));row.put("native_cache_before",String.valueOf(body.getNavigation().getTargetPos()));
            var observed=body.getNavigation().createPath(endpoint,0);
            helper.assertTrue(observed==null||observed.getNodeCount()<=512,"Each native probe retains its complete bounded path operands");
            row.put("path",path(observed));if(observed==null)return row;
            row.put("exact",exact(observed,endpoint));row.put("development_supported",supported.invoke(null,level,body,observed));
            row.put("occupied_start_admitted",occupiedStart.invoke(null,level,body,observed));
            var nodes=new ArrayList<Map<String,Object>>();
            for(int i=0;i<observed.getNodeCount();i++){
                var at=observed.getNode(i).asBlockPos();var node=new LinkedHashMap<String,Object>();
                node.put("index",i);node.put("position",at.toShortString());node.put("safe",safe.invoke(null,level,at,body));
                boolean loaded=level.hasChunkAt(at)&&level.hasChunkAt(at.above())&&level.hasChunkAt(at.below());node.put("loaded",loaded);
                if(loaded){node.put("feet",level.getBlockState(at).toString());node.put("support",level.getBlockState(at.below()).toString());
                    node.put("sturdy_up",level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP));}
                nodes.add(node);
            }
            row.put("node_admission",nodes);return row;
        }
        private void observe(String phase)throws ReflectiveOperationException{
            if(body==null)return;
            var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",vector(body.position()));row.put("delta",vector(body.getDeltaMovement()));row.put("on_ground",body.onGround());
            row.put("actual_foot_contact",contact.invoke(null,level,body));row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("cargo",cargo());row.put("source",materials());
            row.put("path",path(body.getNavigation().getPath()));row.put("native_cached_target",String.valueOf(body.getNavigation().getTargetPos()));
            var move=body.getMoveControl();row.put("move",Map.of("wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"speed",move.getSpeedModifier(),"has_wanted",move.hasWanted()));
            var walk=body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk",walk==null?Map.of():Map.of("position",vector(walk.getTarget().currentPosition()),"close",walk.getCloseEnoughDist(),"speed",walk.getSpeedModifier()));
            row.put("brain_path",path(body.getBrain().getMemory(MemoryModuleType.PATH).orElse(null)));
            row.put("accounts",Map.of("city",state.totalGold(),"inflow",state.externalInflow(),"outflow",state.externalOutflow(),
                    "supplier_cash",company.cash(),"supplier_wages",company.totalWages(),"supplier_stock_value",stockValue(),"worker_gold",worker.gold()));
            if(early.size()<64)early.add(row);tail.addLast(row);while(tail.size()>256)tail.removeFirst();
        }
        private ItemStack removeOne(Item item){
            for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(item)){var taken=stock.removeItem(slot,1);stock.setChanged();return taken;}
            return ItemStack.EMPTY;
        }
        private int cargo()throws ReflectiveOperationException{return ((Number)value(project,"cargoCount")).intValue();}
        private int remaining(){return materials().values().stream().mapToInt(Integer::intValue).sum();}
        private Map<String,Integer> materials(){
            var result=new TreeMap<String,Integer>();for(int slot=0;slot<stock.getContainerSize();slot++){
                var item=stock.getItem(slot);if(!item.isEmpty())result.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem()).toString(),item.getCount(),Integer::sum);
            }return result;
        }
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private String diagnostics(){return NativeFixtureReadiness.describe(level,chunks,target.groundY()+1,setupStarted)
                +"/cursor="+project.cursor()+"/body="+(body==null?"absent":body.position())+"/stock="+remaining()+"/pickup="+pickupTick+"/walked="+walked+"/path="+(body==null?"absent":path(body.getNavigation().getPath()));}
        private void writeReport()throws Exception{
            if(receiptWritten)return;
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"table_descent_and_original_pickup_observed":"stopped_before_original_pickup");
            report.put("scope","Exact original six-template street, declared378-step paid prefix,15 native remaining inputs and captured table-top pose. Initial native queries install no path; subsequent normal hooks must descend and collect the original13 concrete batch within600 ticks. Full construction and process restart remain separate gates.");
            report.put("archived_full_shop_receipt_sha256","48c9bc7c2a6859e94213a29b5a26b18e0c5112e1a523de4ec18e60ebc3324e06");
            report.put("budget",600);report.put("prefix",PREFIX);report.put("started",started);report.put("finished",level.getGameTime());report.put("pickup_tick",pickupTick);
            report.put("ground_landing",groundLanding);report.put("saw_exact_shop_exit_path",sawExitPath);report.put("shop_exit_arrival",exitArrived);
            report.put("saw_exact_supplier_entrance_path",sawSourcePath);report.put("supplier_entrance_arrival",sourceArrived);
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("initial_queries",queries);report.put("diagnostic",diagnostics());report.put("early",early);report.put("last",List.copyOf(tail));
            var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/table-return-movement.json");
            Files.createDirectories(file.getParent());var encoded=new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n";
            helper.assertTrue(encoded.length()<=8*1024*1024,"The complete bounded native path and movement receipt fits its declared size");
            Files.writeString(file,encoded,java.nio.file.StandardOpenOption.CREATE_NEW);receiptWritten=true;
        }
        @Override public void close(){
            if(closed)return;closed=true;Throwable observationFailure=null;
            try{observe("before_cleanup");writeReport();}catch(Exception|Error failure){observationFailure=failure;com.mojang.logging.LogUtils.getLogger().error("Could not preserve table-return evidence",failure);}
            finally{try{if(body!=null)body.discard();}finally{try{original.close();}catch(Exception failure){throw new IllegalStateException("Could not restore original table-return fixture",failure);}}}
            if(passed&&observationFailure!=null)throw new IllegalStateException("A successful return requires its actual native receipt",observationFailure);
        }
    }
    private static boolean exact(Path path,BlockPos point){return path!=null&&path.canReach()&&path.getTarget().equals(point)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(point);}
    private static Map<String,Object> path(Path path){
        if(path==null)return Map.of("present",false);var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("identity",System.identityHashCode(path));
        row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?"absent":path.getEndNode().asBlockPos().toShortString());
        row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
        var nodes=new ArrayList<String>();for(int i=0;i<Math.min(512,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toShortString());row.put("nodes",nodes);return row;
    }
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void field(Object owner,String name,Object value)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
