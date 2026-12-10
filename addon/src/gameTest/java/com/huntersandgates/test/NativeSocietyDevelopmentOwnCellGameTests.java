package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite endpoint components for the observed original SHOP53 own-body hold.
 * The existing60-prefix fixture is converted to53 paid cells plus its seven
 * removed white-concrete inputs in cargo before any body is published. Its333
 * remaining native source items and393 total inputs are unchanged. Subsequent
 * movement and work belong only to normal native hooks; this is not a complete
 * zero-prefix shop, source trip or restart qualification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentOwnCellGameTests {
    private NativeSocietyDevelopmentOwnCellGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_own_cell53",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void originalWorkerWalksClearOfItsNextCellBeforeOnePaidPlacement(GameTestHelper helper)throws Exception{
        new Work(helper,false).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_foreign_cell53",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void otherOccupantAndUnsafeStanceKeepOriginalMaterialAndWriterGuards(GameTestHelper helper)throws Exception{
        new Work(helper,true).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_direct_stance53",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void firstDirectWorkStanceRetainsOriginalNativeIntent(GameTestHelper helper)throws Exception{
        new Work(helper,false,true).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=53;
        final GameTestHelper helper;
        final boolean foreign,retainDirect;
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
        final Method present,stance,candidates,clear,safe,supported,admitted;
        final Map<String,Integer> initialMaterials;
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final Map<String,Object> admission=new LinkedHashMap<>();
        final long setupStarted=System.nanoTime();
        Villager body,occupant;
        Vec3 initial,previous,occupantInitial;
        boolean joined,closed,receiptWritten,passed,sawNativeMovementIntent;
        long started=-1,joinedTick=-1,money,inflow,outflow,supplierValue;
        double walked,largestStep;

        Work(GameTestHelper helper,boolean foreign)throws Exception{
            this(helper,foreign,false);
        }
        @SuppressWarnings("unchecked") Work(GameTestHelper helper,boolean foreign,boolean retainDirect)throws Exception{
            this.helper=helper;this.foreign=foreign;this.retainDirect=retainDirect;
            var type=Class.forName(NativeSocietyDevelopmentRaisedReturnDiagnosticGameTests.class.getName()+"$Work");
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
                helper.assertTrue(project.cursor()==60&&project.escrow()==5333&&cargo()==0&&remaining()==333&&value(original,"body")==null,
                        "Declared setup begins with the unchanged finite60-prefix fixture before native worker publication");
                long conserved=state.totalGold();
                for(int i=59;i>=PREFIX;i--){
                    var step=steps.get(i);
                    helper.assertTrue(step.item()==Items.WHITE_CONCRETE&&step.cells().size()==1
                                    &&DevelopmentBlueprint.matches(level.getBlockState(step.position()),step.cells().getFirst().state()),
                            "Exactly seven previously declared white-concrete inputs move from setup cells into initial original cargo");
                    helper.assertTrue(level.setBlock(step.position(),Blocks.AIR.defaultBlockState(),18)&&level.getBlockState(step.position()).isAir(),
                            "Only initial fixture preparation removes these exact seven declared cells");
                }
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()+7);field(company,"cash",company.cash()-7);
                field(project,"cargoItem","minecraft:white_concrete");field(project,"cargoCount",7);
                helper.assertTrue(state.totalGold()==conserved&&project.escrow()==5340&&remaining()+cargo()+project.cursor()==393
                                &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX)
                                &&steps.get(PREFIX).position().equals(new BlockPos(target.footprint().minX()+7,target.groundY()+1,target.footprint().minZ()+13)),
                        "The declared53 paid cells, seven real carried inputs and333 native source items preserve all original materials and labor money");
                initialMaterials=materials();
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,DevelopmentBlueprint.Step.class);stance.setAccessible(true);
                candidates=CityDevelopment.class.getDeclaredMethod("workCandidates",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,boolean.class,DevelopmentBlueprint.Step.class);candidates.setAccessible(true);
                clear=CityDevelopment.class.getDeclaredMethod("clearsWork",AABB.class,DevelopmentBlueprint.Step.class);clear.setAccessible(true);
                safe=(Method)value(original,"safe");supported=(Method)value(original,"supported");
                admitted=InfrastructureGeneration.DevelopmentWriteAttempt.class.getDeclaredMethod("admitted");admitted.setAccessible(true);
            }catch(Exception|Error failure){original.close();throw failure;}
        }
        void start(){
            NativeFixtureReadiness.run(helper,retainDirect?"development_direct_stance53":foreign?"development_foreign_cell53":"development_own_cell53",
                    ()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1),200,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The existing original worker receives one ordinary native view");
                body.setUUID(worker.id());body.setPersistenceRequired();body.setVillagerData(body.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
                initial=new Vec3(target.footprint().minX()+(foreign?7.5:7.8212545167),target.groundY()+1,target.footprint().minZ()+(foreign?12.5:12.733548924));
                body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial publication assigns the captured native worker pose");
                if(foreign){
                    occupant=EntityType.VILLAGER.create(level);helper.assertTrue(occupant!=null,"The foreign occupancy control uses an actual second native living body");
                    occupant.setNoAi(true);occupant.setPersistenceRequired();occupantInitial=Vec3.atBottomCenterOf(steps.get(PREFIX).position());occupant.setPos(occupantInitial);
                    helper.assertTrue(level.addFreshEntity(occupant),"The other occupant is registered before original work begins");
                }
                started=level.getGameTime();observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()&&level.getEntity(worker.id())==body,
                    "Original worker identity, native AI and gravity remain unchanged throughout ordinary work");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,"All later worker movement remains native on the original supported floor");
            if(!joined){
                if(!body.onGround())return;
                // The stationary foreign body only supplies a real native
                // living AABB. NoAI does not promise a travel/onGround update.
                helper.assertTrue(!foreign||occupant.isAlive()&&!occupant.isRemoved()&&level.getEntity(occupant.getUUID())==occupant
                                &&occupant.position().equals(occupantInitial)&&(Boolean)safe.invoke(null,level,occupant.blockPosition(),occupant),
                        "The registered stationary foreign occupant has actual native floor support without an artificial ground flag");
                helper.assertTrue(body.position().equals(initial)&&project.cursor()==PREFIX&&cargo()==7&&materials().equals(initialMaterials),
                        "Native grounding preserves the exact declared custody and pose before original hooks are enabled");
                var step=steps.get(PREFIX);
                helper.assertTrue((Boolean)present.invoke(null,level,body,step.position())&&!(Boolean)admitted.invoke(InfrastructureGeneration.developmentAttempt(level,target,step)),
                        "Original reach and sight are already satisfied while the unchanged native writer rejects the actual living-cell collision");
                boolean ownClear=(Boolean)clear.invoke(null,body.getBoundingBox(),step);
                helper.assertTrue(ownClear==foreign,"The positive hold is the original worker's own overlap; the negative hold belongs only to the other body");
                admission.put("initial_own_clear",ownClear);admission.put("initial_native_writer_admitted",false);
                if(foreign)checkStanceGuards();else checkOwnClearanceRoute();
                if(retainDirect){
                    checkDirectIntent();
                    passed=true;observe("direct_intent_retained");writeReport();close();helper.succeed();return;
                }
                money=state.totalGold();inflow=state.externalInflow();outflow=state.externalOutflow();supplierValue=company.cash()+company.totalWages()+stockValue();
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                joined=true;joinedTick=level.getGameTime();observe("joined_original_owner");return;
            }
            var active=body.getNavigation().getPath();sawNativeMovementIntent|=active!=null&&!active.isDone()||body.getMoveControl().hasWanted();
            int paid=project.cursor()-PREFIX;
            helper.assertTrue(paid>=0&&paid<=1&&cargo()==7-paid&&remaining()==333&&remaining()+cargo()+project.cursor()==393&&materials().equals(initialMaterials),
                    "Only one original carried input can become one paid cell; every native source item remains intact");
            helper.assertTrue("minecraft:white_concrete".equals(value(project,"cargoItem"))&&worker.id().equals(project.worker())
                            &&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id())&&project.anchor().equals(source.id()),
                    "The same original carrier and source anchor retain custody without an invented trip or arrival");
            helper.assertTrue(state.totalGold()==money&&state.externalInflow()==inflow&&state.externalOutflow()==outflow
                            &&project.escrow()==5340-paid&&company.cash()+company.totalWages()+stockValue()==supplierValue+paid,
                    "Only native placement transfers its one labor gold; original wage and restock owners conserve all other money");
            helper.assertTrue(retainedTool.getItem(0).getCount()==1&&ItemStack.isSameItemSameComponents(retainedTool.getItem(0),tool),
                    "The original finite commissioning tool remains unchanged in its separate native barrel");
            if(foreign){
                helper.assertTrue(paid==0&&occupant.isAlive()&&!occupant.isRemoved()&&level.getEntity(occupant.getUUID())==occupant
                                &&occupant.position().equals(occupantInitial)
                                &&level.getBlockState(steps.get(PREFIX).position()).isAir()
                                &&!(Boolean)admitted.invoke(InfrastructureGeneration.developmentAttempt(level,target,steps.get(PREFIX))),
                        "Another native living occupant continues to hold the unchanged writer without removal, displacement, consumption or payment");
                if(level.getGameTime()-joinedTick<40)return;
            }else{
                if(paid==0)return;
                helper.assertTrue(level.getGameTime()>joinedTick&&walked>.01&&body.onGround()
                                &&(Boolean)present.invoke(null,level,body,steps.get(PREFIX).position())
                                &&(Boolean)clear.invoke(null,body.getBoundingBox(),steps.get(PREFIX)),
                        "Ordinary native movement clears the exact own-body overlap before one attended paid placement");
                for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                        "The one paid original white-concrete cell survives the unchanged native writer");
            }
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,
                    "This bounded component cannot commission the unfinished original shop");
            passed=true;observe(foreign?"foreign_occupancy_held":"one_paid_cell");writeReport();close();helper.succeed();
        }
        private void checkOwnClearanceRoute()throws Exception{
            var step=steps.get(PREFIX);var selected=(BlockPos)stance.invoke(null,level,body,target,step.position(),step);
            helper.assertTrue(selected!=null&&(Boolean)safe.invoke(null,level,selected,body)
                            &&body.distanceToSqr(Vec3.atBottomCenterOf(selected))>.25*.25
                            &&(Boolean)clear.invoke(null,body.getBoundingBox().move(Vec3.atBottomCenterOf(selected).subtract(body.position())),step),
                    "The original overlapping body has a genuinely different supported and clear native stance beyond arrival tolerance");
            var route=body.getNavigation().createPath(selected,0);
            helper.assertTrue(route!=null&&route.canReach()&&route.getTarget().equals(selected)&&route.getEndNode()!=null
                            &&route.getEndNode().asBlockPos().equals(selected)&&(Boolean)supported.invoke(null,level,body,route),
                    "An exact native supported route exists before normal hooks undertake the small clearing movement");
            helper.assertTrue(body.getNavigation().getPath()==null&&body.position().equals(initial),
                    "Read-only stance and native path queries do not install a route or move the original body");
            admission.put("clear_stance",selected.toShortString());admission.put("native_clear_route",path(route));
        }
        /** Direct invocation is a bounded route-owner component only:
         * no fixture hook, tick, position, payment or work step is advanced. */
        private void checkDirectIntent()throws Exception{
            var step=steps.get(PREFIX);
            var owner=Class.forName("com.huntersandgates.citylife.DevelopmentFloorApproach");
            var current=owner.getDeclaredMethod("current",Villager.class,Object.class,InfrastructurePlan.Facility.class,BlockPos.class);current.setAccessible(true);
            var navigate=CityDevelopment.class.getDeclaredMethod("navigate",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,Object.class,DevelopmentBlueprint.Step.class);navigate.setAccessible(true);
            var clearIntent=owner.getDeclaredMethod("clear",Villager.class);clearIntent.setAccessible(true);
            long total=state.totalGold();
            helper.assertTrue(current.invoke(null,body,project,target,step.position())==null,"Initial direct work has no previously retained route intent");
            try{
                navigate.invoke(null,level,body,target,step.position(),project,step);
                var intent=current.invoke(null,body,project,target,step.position());
                helper.assertTrue(intent!=null,"The first admitted direct native work stance must retain its original project intent");
                var destination=intent.getClass().getDeclaredMethod("destination");destination.setAccessible(true);
                var selected=(BlockPos)destination.invoke(intent);
                var route=body.getNavigation().getPath();
                helper.assertTrue(selected!=null&&route!=null&&route.canReach()&&route.getTarget().equals(selected)
                                &&route.getEndNode()!=null&&route.getEndNode().asBlockPos().equals(selected)
                                &&(Boolean)supported.invoke(null,level,body,route),
                        "Retained endpoint is backed by the actual exact supported native path");
                navigate.invoke(null,level,body,target,step.position(),project,step);
                helper.assertTrue(current.invoke(null,body,project,target,step.position())==intent&&selected.equals(destination.invoke(intent)),
                        "A second update retains the same valid direct endpoint instead of replacing its route owner");
                helper.assertTrue(body.position().equals(initial)&&project.cursor()==PREFIX&&cargo()==7&&remaining()==333
                                &&project.escrow()==5340&&state.totalGold()==total&&materials().equals(initialMaterials),
                        "Route ownership alone does not move the body or spend its original custody or labor");
                admission.put("retained_direct_stance",selected.toShortString());
            }finally{clearIntent.invoke(null,body);}
        }
        @SuppressWarnings("unchecked") private void checkStanceGuards()throws Exception{
            var step=steps.get(PREFIX);var selected=(BlockPos)stance.invoke(null,level,body,target,step.position(),step);
            helper.assertTrue(selected!=null&&(Boolean)safe.invoke(null,level,selected,body)
                            &&(Boolean)clear.invoke(null,body.getBoundingBox().move(Vec3.atBottomCenterOf(selected).subtract(body.position())),step),
                    "The selected original stance has real support and a prospective body clear of the entire work step");
            var originalOptions=(List<BlockPos>)candidates.invoke(null,level,body,target,step.position(),true,step);
            helper.assertTrue(originalOptions.contains(selected),
                    "The supported native stance is actually admitted before its support is removed");
            var support=selected.below();var originalSupport=level.getBlockState(support);
            helper.assertTrue(!originalSupport.isAir()&&!originalSupport.hasBlockEntity(),"The negative stance control uses an existing ordinary native floor block");
            try{
                level.setBlock(support,Blocks.AIR.defaultBlockState(),2);
                var options=(List<BlockPos>)candidates.invoke(null,level,body,target,step.position(),true,step);
                helper.assertTrue(!(Boolean)safe.invoke(null,level,selected,body)&&!options.contains(selected),
                        "A removed actual support cannot be admitted as a clear work stance by a stale ground flag");
                admission.put("unsafe_original_stance_rejected",true);
            }finally{level.setBlock(support,originalSupport,2);}
            var pair=steps.stream().filter(s->s.cells().size()==2).findFirst().orElseThrow();
            var second=pair.cells().get(1).position();var upperOnly=body.getBoundingBox().move(Vec3.atBottomCenterOf(second).subtract(body.position()));
            helper.assertTrue(!upperOnly.intersects(new AABB(pair.position()))&&upperOnly.intersects(new AABB(second))
                            &&!(Boolean)clear.invoke(null,upperOnly,pair),
                    "All-cell clearance retains the second original door half even when its first cell is clear");
            helper.assertTrue((Boolean)safe.invoke(null,level,selected,body)&&project.cursor()==PREFIX&&cargo()==7&&project.escrow()==5340
                            &&materials().equals(initialMaterials)&&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                    "The exact original floor is restored before hooks begin; the guard probes consume no materials or labor");
            admission.put("second_original_cell_rejected",true);
        }
        private int cargo()throws ReflectiveOperationException{return(int)value(project,"cargoCount");}
        private int remaining(){int n=0;for(int i=0;i<stock.getContainerSize();i++)n+=stock.getItem(i).getCount();return n;}
        private Map<String,Integer> materials(){var result=new TreeMap<String,Integer>();for(int i=0;i<stock.getContainerSize();i++){var item=stock.getItem(i);if(!item.isEmpty())result.merge(BuiltInRegistries.ITEM.getKey(item.getItem()).toString(),item.getCount(),Integer::sum);}return result;}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private String diagnostics(){return NativeFixtureReadiness.describe(level,chunks,target.groundY()+1,setupStarted)+"/cursor="+project.cursor()+"/body="+(body==null?"absent":body.position())+"/source_count="+remaining();}
        private void observe(String phase)throws Exception{
            if(body==null)return;var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",vector(body.position()));row.put("delta",vector(body.getDeltaMovement()));row.put("grounded",body.onGround());row.put("own_clear",clear.invoke(null,body.getBoundingBox(),steps.get(PREFIX)));
            row.put("path",path(body.getNavigation().getPath()));var move=body.getMoveControl();row.put("move",Map.of("wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"active",move.hasWanted()));
            row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("cargo",cargo());row.put("source",materials());
            row.put("accounts",Map.of("city",state.totalGold(),"inflow",state.externalInflow(),"outflow",state.externalOutflow(),"supplier_cash",company.cash(),"supplier_wages",company.totalWages(),"supplier_stock",stockValue(),"supplier_sales",company.totalSales(),"worker_gold",worker.gold()));
            if(occupant!=null)row.put("other_body",Map.of("id",occupant.getUUID().toString(),"position",vector(occupant.position()),"registered",level.getEntity(occupant.getUUID())==occupant));
            if(early.size()<128)early.add(row);tail.addLast(row);while(tail.size()>32)tail.removeFirst();
        }
        private void writeReport()throws Exception{
            if(receiptWritten)return;var report=new LinkedHashMap<String,Object>();report.put("scope",retainDirect?"Finite declared53-prefix direct route-owner component; no movement or placement claimed":"Finite declared53-prefix endpoint; original normal movement/work hooks; not a zero-prefix or source journey");
            report.put("passed",passed);report.put("started",started);report.put("joined",joinedTick);report.put("initial",initial==null?List.of():vector(initial));report.put("worker",worker.id().toString());
            report.put("admission",admission);report.put("walked",walked);report.put("largest_step",largestStep);report.put("saw_native_movement_intent",sawNativeMovementIntent);report.put("early",early);report.put("tail",List.copyOf(tail));report.put("diagnostics",diagnostics());
            var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/"+(retainDirect?"direct-stance53-intent.json":foreign?"foreign-cell53-guards.json":"own-cell53-movement.json"));
            Files.createDirectories(file.getParent());var encoded=new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n";
            helper.assertTrue(encoded.length()<=8*1024*1024,"The bounded original collision evidence fits its explicit receipt limit");Files.writeString(file,encoded,java.nio.file.StandardOpenOption.CREATE_NEW);receiptWritten=true;
        }
        @Override public void close(){
            if(closed)return;closed=true;Throwable observationFailure=null;
            try{observe("before_cleanup");writeReport();}catch(Exception|Error failure){observationFailure=failure;com.mojang.logging.LogUtils.getLogger().error("Could not preserve original own-cell evidence",failure);}
            finally{try{if(occupant!=null)occupant.discard();}finally{try{if(body!=null)body.discard();}finally{try{original.close();}catch(Exception failure){throw new IllegalStateException("Could not restore original own-cell fixture",failure);}}}}
            if(passed&&observationFailure!=null)throw new IllegalStateException("A passing native component requires its original receipt",observationFailure);
        }
    }
    private static Map<String,Object> path(Path path){return path==null?Map.of("present",false):Map.of("present",true,"target",path.getTarget().toShortString(),"end",path.getEndNode()==null?"absent":path.getEndNode().asBlockPos().toShortString(),"reached",path.canReach(),"done",path.isDone(),"index",path.getNextNodeIndex(),"count",path.getNodeCount());}
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void field(Object owner,String name,Object value)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
