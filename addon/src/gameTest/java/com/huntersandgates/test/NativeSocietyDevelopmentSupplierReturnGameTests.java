package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reuses the exact frozen294 diagnostic setup: original six-building street,
 * finite paid prefix,99 native source items and empty carried custody. Only
 * initial setup places the normal body. Original worker hooks must return,
 * collect actual stock and settle one cell within the declared600 ticks.
 * This is a local return component, not a zero-prefix build or restart proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentSupplierReturnGameTests {
    private NativeSocietyDevelopmentSupplierReturnGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_supplier_return_movement",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void emptyConstructionWorkerReturnsForRealStockAndPaysOneCell(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=294;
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
        final Method present,crewPresent;
        final long money,inflow,outflow,escrow,supplierValue,setupStarted=System.nanoTime();
        final int batch;
        final Map<String,Integer> initialMaterials;
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        Villager body;
        Vec3 initial,previous;
        boolean joined,closed,receiptWritten,passed,sawExitPath,exitArrived,sawSourcePath,sourceArrived;
        long started=-1,pickupTick=-1;
        int pickupAmount;
        double walked,largestStep;
        @SuppressWarnings("unchecked") Work(GameTestHelper helper)throws Exception{
            this.helper=helper;
            var type=Class.forName(NativeSocietyDevelopmentSupplierReturnDiagnosticGameTests.class.getName()+"$Work");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
            original=(AutoCloseable)constructor.newInstance(helper);
            try{
                // This new movement case owns its own required receipt. The
                // reused setup/cleanup must not emit an observation-only file.
                field(original,"recorded",true);
                level=(ServerLevel)value(original,"level");state=(CityLifeState)value(original,"state");
                target=(InfrastructurePlan.Facility)value(original,"target");source=(InfrastructurePlan.Facility)value(original,"source");
                project=(CityLifeState.DevelopmentProject)value(original,"project");worker=(CityLifeState.Civilian)value(original,"worker");
                company=(CityLifeState.Business)value(original,"company");stock=(BarrelBlockEntity)value(original,"stock");
                retainedTool=(BarrelBlockEntity)value(original,"commissioningCustody");tool=((ItemStack)value(original,"commissionedTool")).copy();
                steps=(List<DevelopmentBlueprint.Step>)value(original,"steps");chunks=(Set<Long>)value(original,"chunks");
                crewPresent=(Method)value(original,"crewPresent");
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                money=state.totalGold();inflow=state.externalInflow();outflow=state.externalOutflow();escrow=project.escrow();
                supplierValue=company.cash()+company.totalWages()+stockValue();initialMaterials=materials();
                int expected=0;while(PREFIX+expected<steps.size()&&steps.get(PREFIX+expected).item()==Items.SMOOTH_QUARTZ)expected++;
                helper.assertTrue(expected>0&&expected<=64,"The current original contiguous material batch fits existing carried custody");batch=expected;
                helper.assertTrue(project.cursor()==PREFIX&&cargo()==0&&escrow==5099&&remaining()==99
                                &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                        "The exact diagnosed paid prefix and finite original remaining inventory are declared component inputs");
            }catch(Exception|Error failure){original.close();throw failure;}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_supplier_return_movement",
                    ()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1),600,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The existing worker receives one normal native view");
                body.setUUID(worker.id());body.setPersistenceRequired();body.setVillagerData(body.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
                initial=new Vec3(target.footprint().minX()+4.286514899,target.groundY()+1,target.footprint().minZ()+11.3752508438);
                body.setPos(initial);body.setYRot(234.28134F);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial publication places the worker at the exact diagnosed original pose");
                started=level.getGameTime();observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                            &&level.getEntity(worker.id())==body,
                    "The same original engineer retains normal native AI, gravity and identity throughout the return");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,
                    "Every later motion is ordinary native movement above the unchanged authored floor and road");
            if(!joined){
                if(!body.onGround())return;
                helper.assertTrue(body.position().equals(initial)&&cargo()==0&&materials().equals(initialMaterials),
                        "Native grounding preserves the diagnosed empty-cargo boundary without a movement or material override");
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                joined=true;observe("joined_original_owner");return;
            }
            var active=body.getNavigation().getPath();
            if(exact(active,target.entrance()))sawExitPath=true;
            if(exact(active,source.entrance()))sawSourcePath=true;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(target.entrance()))<=.25*.25)exitArrived=true;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(source.entrance()))<=.25*.25)sourceArrived=true;
            int paid=project.cursor()-PREFIX,carried=cargo();
            helper.assertTrue(paid>=0&&paid<=1&&worker.id().equals(project.worker())&&remaining()+carried+paid==99,
                    "Exact original inventory, carried custody and paid placement conserve every remaining native input");
            var expected=new TreeMap<>(initialMaterials);expected.put("minecraft:smooth_quartz",30-carried-paid);
            if(expected.get("minecraft:smooth_quartz")==0)expected.remove("minecraft:smooth_quartz");
            helper.assertTrue(materials().equals(expected)&&(carried==0||"minecraft:smooth_quartz".equals(value(project,"cargoItem"))),
                    "Only the actual next quartz item moves from the original barrel into original cargo and native placement");
            helper.assertTrue(state.totalGold()==money&&state.externalInflow()==inflow&&state.externalOutflow()==outflow
                            &&project.escrow()==escrow-paid&&company.cash()+company.totalWages()+stockValue()==supplierValue+paid,
                    "Only real placement settles a labor gold; original wage and restock transfers conserve the existing accounts");
            helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id())&&project.anchor().equals(source.id()),
                    "The original supplier anchor requires local native walking without a synthetic transport ticket or arrival");
            helper.assertTrue(retainedTool.getItem(0).getCount()==1&&ItemStack.isSameItemSameComponents(retainedTool.getItem(0),tool),
                    "The original commissioning pickaxe remains intact in its separate native custody");
            if(carried>0&&pickupTick<0){
                helper.assertTrue(carried==batch&&remaining()==99-batch&&paid==0
                                &&(Boolean)crewPresent.invoke(null,level,body,source,MunicipalRepairSupply.locker(source)),
                        "The actual return reaches original supplier attendance before one exact batch is collected without a fee");
                pickupTick=level.getGameTime();pickupAmount=carried;observe("actual_supplier_pickup");
            }
            if(paid==0)return;
            helper.assertTrue(pickupTick>=started&&level.getGameTime()>pickupTick&&pickupAmount==batch&&carried==batch-1
                            &&remaining()==99-batch&&walked>25&&body.onGround()
                            &&(Boolean)present.invoke(null,level,body,steps.get(PREFIX).position()),
                    "Normal original hooks return for real stock and walk back to stable work attendance before one funded native placement");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matchesInstalled(level.getBlockState(cell.position()),cell.state()),
                    "The one paid original quartz cell survives native placement and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,
                    "This resumed-cell component cannot commission the incomplete shop");
            passed=true;observe("one_paid_cell");writeReport();close();helper.succeed();
        }
        private void observe(String phase)throws ReflectiveOperationException{
            if(body==null)return;
            var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",vector(body.position()));row.put("delta",vector(body.getDeltaMovement()));row.put("on_ground",body.onGround());
            row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("cargo",cargo());row.put("source",materials());
            row.put("path",path(body.getNavigation().getPath()));row.put("native_cached_target",String.valueOf(body.getNavigation().getTargetPos()));
            var move=body.getMoveControl();row.put("move",Map.of("wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"speed",move.getSpeedModifier(),"has_wanted",move.hasWanted()));
            var walk=body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk",walk==null?Map.of():Map.of("position",vector(walk.getTarget().currentPosition()),"close",walk.getCloseEnoughDist(),"speed",walk.getSpeedModifier()));
            row.put("brain_path",path(body.getBrain().getMemory(MemoryModuleType.PATH).orElse(null)));
            row.put("accounts",Map.of("city",state.totalGold(),"inflow",state.externalInflow(),"outflow",state.externalOutflow(),
                    "supplier_cash",company.cash(),"supplier_wages",company.totalWages(),"supplier_stock_value",stockValue(),"worker_gold",worker.gold()));
            if(early.size()<64)early.add(row);tail.addLast(row);while(tail.size()>256)tail.removeFirst();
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
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"return_pickup_and_paid_cell_observed":"stopped_before_paid_cell");
            report.put("scope","Exact authored294-step prefix,99 actual source items and captured initial pose; normal native return, one actual pickup and one paid cell. Full construction and process restart remain separate gates.");
            report.put("diagnostic_source_sha256","613c60dd6140eed81db89479a3a35aa25f71601c1611e393042a84c2f88e01dc");
            report.put("budget",600);report.put("started",started);report.put("finished",level.getGameTime());report.put("pickup_tick",pickupTick);report.put("pickup_amount",pickupAmount);
            report.put("saw_exact_shop_exit_path",sawExitPath);report.put("shop_exit_arrival",exitArrived);report.put("saw_exact_supplier_entrance_path",sawSourcePath);report.put("supplier_entrance_arrival",sourceArrived);
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("diagnostic",diagnostics());report.put("early",early);report.put("last",List.copyOf(tail));
            var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/supplier-return-movement.json");
            Files.createDirectories(file.getParent());var encoded=new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n";
            helper.assertTrue(encoded.length()<=8*1024*1024,"The bounded movement proof remains within its declared receipt size");
            Files.writeString(file,encoded,java.nio.file.StandardOpenOption.CREATE_NEW);receiptWritten=true;
        }
        @Override public void close(){
            if(closed)return;closed=true;Throwable observationFailure=null;
            try{observe("before_cleanup");writeReport();}catch(Exception|Error failure){observationFailure=failure;com.mojang.logging.LogUtils.getLogger().error("Could not preserve supplier-return movement evidence",failure);}
            finally{
                try{if(body!=null)body.discard();}finally{try{original.close();}catch(Exception failure){throw new IllegalStateException("Could not restore original supplier-return fixture",failure);}}
            }
            if(passed&&observationFailure!=null)throw new IllegalStateException("A successful movement case requires its actual receipt",observationFailure);
        }
    }
    private static boolean exact(Path path,BlockPos point){return path!=null&&path.canReach()&&path.getTarget().equals(point)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(point);}
    private static Map<String,Object> path(Path path){
        if(path==null)return Map.of("present",false);var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("identity",System.identityHashCode(path));
        row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?"absent":path.getEndNode().asBlockPos().toShortString());
        row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
        var nodes=new ArrayList<String>();for(int i=0;i<Math.min(128,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toShortString());row.put("nodes",nodes);return row;
    }
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void field(Object owner,String name,Object value)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
