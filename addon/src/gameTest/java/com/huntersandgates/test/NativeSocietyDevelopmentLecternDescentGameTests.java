package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import com.google.gson.Gson;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite prefix-178 component. The captured initial lectern-edge pose and
 * selection of one real native floor endpoint are declared fixture inputs.
 * Native path following must retire that endpoint itself; ordinary movement
 * and gravity must finish its descent before the original work owner resumes.
 * No supplier journey, natural construction prefix or full-build claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentLecternDescentGameTests {
    private NativeSocietyDevelopmentLecternDescentGameTests(){}

    @GameTest(template="empty",batch="huntersgates_development_lectern_descent",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void nativeCompletedEndpointDescendsLecternEdgeAndResumesPaidWork(GameTestHelper helper)throws Exception{
        new Work(helper,Mode.WORK).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_lectern_obstruction",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void obstructedEndpointCannotAuthorizeLecternDescent(GameTestHelper helper)throws Exception{
        new Work(helper,Mode.OBSTRUCTED).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_lectern_airborne",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void airborneBodyCannotAuthorizeLecternDescent(GameTestHelper helper)throws Exception{
        new Work(helper,Mode.AIRBORNE).start();
    }

    private enum Mode { WORK,OBSTRUCTED,AIRBORNE }
    @GameTest(template="empty",batch="huntersgates_development_precise_intent",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void preciseWorkAdmissionSupersedesOnlyEarlierWalkIntent(GameTestHelper helper)throws Exception{
        intentAdmission(helper,0);
    }
    @GameTest(template="empty",batch="huntersgates_development_matching_intent",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void preciseWorkAdmissionPreservesMatchingBrainIntent(GameTestHelper helper)throws Exception{
        intentAdmission(helper,1);
    }
    @GameTest(template="empty",batch="huntersgates_development_ordinary_intent",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void ordinaryTransitPreservesEarlierBrainIntent(GameTestHelper helper)throws Exception{
        intentAdmission(helper,2);
    }
    @GameTest(template="empty",batch="huntersgates_development_refused_intent",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+101)
    public static void refusedPreciseWorkPreservesEarlierBrainIntent(GameTestHelper helper)throws Exception{
        intentAdmission(helper,3);
    }
    private static void intentAdmission(GameTestHelper helper,int mode)throws Exception{
        var work=new Work(helper,Mode.WORK);
        NativeFixtureReadiness.run(helper,"precise_intent_"+mode,
                ()->NativeFixtureReadiness.ready(work.level,work.readiness,work.target.groundY()+1),100,()->{
            if(work.body==null){
                var initial=new Villager(EntityType.VILLAGER,work.level);work.body=initial;
                initial.setPos(work.endpoint.getX()+.9275028568,work.endpoint.getY()+.125,work.endpoint.getZ()+.121599719);
                initial.setPersistenceRequired();helper.assertTrue(work.level.addFreshEntity(initial),"The declared ordinary villager is published once");return;
            }
            var body=work.body;if(!body.onGround())return;
            // These are declared intent inputs at the admission boundary.
            // Native gravity first establishes support without an override.
            var home=net.minecraft.core.GlobalPos.of(work.level.dimension(),work.lectern);
            var walk=new net.minecraft.world.entity.ai.memory.WalkTarget(mode==1?work.endpoint:work.endpoint.north(3),.5F,0);
            var brain=body.getBrain();brain.setMemory(MemoryModuleType.HOME,home);brain.setMemory(MemoryModuleType.WALK_TARGET,walk);
            var schedule=brain.getSchedule();var activities=java.util.Set.copyOf(brain.getActiveActivities());
            var before=body.position();
            try{work.travel.invoke(null,work.level,body,mode==3?work.endpoint.offset(512,0,0):work.endpoint,mode==2?1.5:.25);}
            catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            if(mode==0){
                helper.assertTrue(exact(body.getNavigation().getPath(),work.endpoint)
                        &&!body.getNavigation().getPath().isDone(),"The original native navigation admits an unfinished exact work path");
                helper.assertTrue(brain.getMemory(MemoryModuleType.WALK_TARGET).isEmpty(),"Successful precise work supersedes only the earlier conflicting walk intent");
            }else helper.assertTrue(brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==walk,
                    "Matching intent, ordinary transit and refused precise work preserve the original walk memory");
            helper.assertTrue(brain.getMemory(MemoryModuleType.HOME).orElse(null)==home&&brain.getSchedule()==schedule
                    &&brain.getActiveActivities().equals(activities)&&!body.isNoAi()&&body.position().equals(before),
                    "Admission preserves native home, schedule, active activities, Brain and exact body pose");
            work.close();helper.succeed();
        },work::close,work::diagnostics);
    }
    private enum Phase { GROUND,PATH,FINISH,WORK,AIRBORNE }
    /** Mob ticks native navigation before this hook and native Brain inside
     * super. Observe the original path while its actual retirement is still
     * current, without suppressing the Brain that may replace it afterward. */
    private static final class EndpointVillager extends Villager {
        private final Work owner;
        EndpointVillager(Work owner){super(EntityType.VILLAGER,owner.level);this.owner=owner;}
        @Override protected void customServerAiStep(){
            owner.afterNativeNavigation();
            super.customServerAiStep();
        }
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=178;
        final GameTestHelper helper;
        final Mode mode;
        final Object original;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final BarrelBlockEntity stock;
        final List<DevelopmentBlueprint.Step> steps;
        final List<Long> readiness;
        final Method travel,physical,present;
        final BlockPos endpoint,lectern,point;
        final long money,escrow,supplierValue,setupStarted=System.nanoTime();
        Villager body;
        Vec3 initial,previous;
        Phase phase=Phase.GROUND;
        boolean closed,completedNativeEndpoint,descended;
        long admittedTick=-1,workStarted=-1;
        double walked,largestStep,minimumY=Double.POSITIVE_INFINITY;
        BlockPos temporaryPosition;
        BlockState temporaryBefore,temporaryAfter;
        String admittedPath="none";
        Path admittedNativePath;
        int observedTicks;
        boolean boundarySucceeded;
        RuntimeException boundaryFailure;

        @SuppressWarnings("unchecked")
        Work(GameTestHelper helper,Mode mode)throws Exception{
            this.helper=helper;this.mode=mode;
            // Reuse the original finite fixture and its owner/ticket cleanup,
            // without invoking its movement loop or changing its assertions.
            var type=Class.forName("com.huntersandgates.test.NativeSocietyDevelopmentFloorDetourGameTests$Work");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
            original=constructor.newInstance(helper);
            try{
                fixture=(NativeSocietyCityLifeGameTests.Fixture)read(original,"fixture");level=fixture.level;
                target=(InfrastructurePlan.Facility)read(original,"target");worker=(CityLifeState.Civilian)read(original,"worker");
                project=(CityLifeState.DevelopmentProject)read(original,"project");company=(CityLifeState.Business)read(original,"company");
                stock=(BarrelBlockEntity)read(original,"stock");steps=(List<DevelopmentBlueprint.Step>)read(original,"steps");
                readiness=(List<Long>)read(original,"readiness");physical=(Method)read(original,"physical");present=(Method)read(original,"present");
                money=(Long)read(original,"money");escrow=(Long)read(original,"escrow");supplierValue=(Long)read(original,"supplierValue");
                var box=target.footprint();endpoint=new BlockPos(box.minX()+5,target.groundY()+1,box.minZ()+10);
                lectern=endpoint.north();point=steps.get(PREFIX).position();
                travel=HunterCityTravel.class.getDeclaredMethod("navigateTransit",ServerLevel.class,Mob.class,BlockPos.class,double.class);travel.setAccessible(true);
                helper.assertTrue(level.getBlockState(lectern).is(Blocks.LECTERN)&&level.getBlockState(endpoint).isAir()
                        &&level.getBlockState(endpoint.below()).is(Blocks.SMOOTH_QUARTZ),
                        "The declared endpoint is the original clear quartz floor beside the original lectern base");
                helper.assertTrue(project.cursor()==PREFIX&&cargoCount()==19&&stock.isEmpty(),
                        "The existing fixture supplies exactly the declared paid prefix and nineteen finite unpaid carried slabs");
            }catch(Exception|Error failure){
                ((AutoCloseable)original).close();throw failure;
            }
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_lectern_descent_"+mode.name().toLowerCase(java.util.Locale.ROOT),
                    ()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{
                        try{step();}
                        catch(ReflectiveOperationException failure){
                            com.mojang.logging.LogUtils.getLogger().error("HG_DEVELOPMENT_LECTERN_DESCENT_FAILURE {}",diagnostics());
                            throw new IllegalStateException(failure);
                        }catch(RuntimeException|Error failure){
                            com.mojang.logging.LogUtils.getLogger().error("HG_DEVELOPMENT_LECTERN_DESCENT_FAILURE {}",diagnostics());throw failure;
                        }
                    },this::close,this::diagnostics);
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(boundaryFailure!=null)throw boundaryFailure;
            if(body==null){
                body=new EndpointVillager(this);helper.assertTrue(body!=null,"One ordinary native body represents the original worker");
                // This finite endpoint component has a declared initial pose
                // and intent. Give its native AI one reproducible initial
                // random stream as well; never reseed, stop Brain or change
                // a path/body after publication to manufacture the boundary.
                body.getRandom().setSeed(0L);
                body.setUUID(worker.id());body.setPersistenceRequired();
                initial=new Vec3(endpoint.getX()+.9275028568,endpoint.getY()+.125,endpoint.getZ()+.121599719);
                body.setPos(initial);body.setYRot(181.66803F);previous=initial;
                write(original,"body",body);
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the worker at the preserved lectern-base edge pose");
                return;
            }
            if(observedTicks++<64)observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The original engineer keeps the same actual native body throughout this component");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            minimumY=Math.min(minimumY,body.getY());
            helper.assertTrue(delta<=1.5,"Every subsequent observed position is bounded ordinary native movement");
            helper.assertTrue(body.getY()>=target.groundY()+1-.001,"Native movement does not fall below the original full floor");
            if(boundarySucceeded){unchanged();finish();return;}
            if(phase==Phase.GROUND){
                if(!body.onGround())return;
                helper.assertTrue(body.position().distanceToSqr(initial)<1e-8&&Math.abs(body.getY()-endpoint.getY()-.125)<1e-8,
                        "Native gravity establishes the captured low lectern-base support without a ground-state override");
                Vec3 before=body.position();travel.invoke(null,level,body,endpoint,.25);
                var path=body.getNavigation().getPath();admittedPath=pathSummary(path);
                admittedNativePath=path;observe("native_admission");
                helper.assertTrue(exact(path,endpoint)&&!path.isDone()&&body.position().equals(before),
                        "The original movement owner installs a genuine unfinished exact endpoint path without moving the body synchronously");
                admittedTick=level.getGameTime();phase=Phase.PATH;return;
            }
            // All three controls observe the genuine retired route at the
            // same native navigation boundary, before Brain can replace it.
            // AIRBORNE still needs subsequent ordinary gravity before the
            // unchanged negative movement assertion can run.
            if(phase==Phase.PATH)return;
            if(phase==Phase.AIRBORNE){
                if(body.onGround())return;
                helper.assertTrue(completedNativeEndpoint&&body.blockPosition().equals(endpoint)&&body.getY()>endpoint.getY()
                        &&body.getY()-endpoint.getY()<=body.maxUpStep()&&exact(body.getNavigation().getPath(),endpoint)
                        &&body.getNavigation().isDone(),
                        "Native gravity makes the body airborne above the same admitted endpoint after only the declared support is removed");
                Vec3 before=body.position();travel.invoke(null,level,body,endpoint,.25);
                helper.assertTrue(body.position().equals(before)&&!body.getMoveControl().hasWanted(),
                        "An airborne body receives no precise grounded descent command");
                unchanged();finish();return;
            }
            if(phase==Phase.FINISH){
                unchanged();
                if(body.onGround()&&Math.abs(body.getY()-endpoint.getY())<.001
                        &&body.distanceToSqr(Vec3.atBottomCenterOf(endpoint))<=.25*.25){
                    descended=true;workStarted=level.getGameTime();
                    fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                    physical.invoke(null,level,fixture.state,worker,body);phase=Phase.WORK;return;
                }
                if((level.getGameTime()-admittedTick)%10==0)travel.invoke(null,level,body,endpoint,.25);
                return;
            }
            if((level.getGameTime()-workStarted)%10==0)physical.invoke(null,level,fixture.state,worker,body);
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-PREFIX)
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-PREFIX),
                    "The original accounts conserve every gold and charge only actual attended work, including ordinary wage and restocking transfers");
            if(project.cursor()==PREFIX)return;
            helper.assertTrue(completedNativeEndpoint&&descended&&project.cursor()==PREFIX+1&&cargoCount()==18&&stock.isEmpty()
                    &&walked>3&&body.position().distanceToSqr(initial)>9&&body.onGround()&&(Boolean)present.invoke(null,level,body,point),
                    "Native descent and subsequent actual walking reach stable attendance before exactly one carried slab and one labor gold are consumed");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The original paid slab remains after its native placement and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One successful local descent and work step do not commission the incomplete shop");
            finish();
        }
        private void afterNativeNavigation(){
            if(closed||boundaryFailure!=null||boundarySucceeded||phase!=Phase.PATH||admittedNativePath==null
                    ||body.getNavigation().getPath()!=admittedNativePath||!admittedNativePath.isDone())return;
            observe("native_endpoint_retired_before_brain");
            try{finishNativeEndpoint();}
            catch(ReflectiveOperationException failure){boundaryFailure=new IllegalStateException(failure);}
            catch(RuntimeException failure){boundaryFailure=failure;}
            // GameTest owns reporting/cleanup after this real entity tick.
            // Always return to the original native Brain and movement inputs.
        }
        private void finishNativeEndpoint()throws ReflectiveOperationException{
            var path=body.getNavigation().getPath();
            helper.assertTrue(path==admittedNativePath&&exact(path,endpoint)&&body.onGround()&&level.getGameTime()>admittedTick
                    &&Math.abs(body.getY()-endpoint.getY()-.125)<1e-8&&body.position().distanceToSqr(initial)<1e-8,
                    "Native path following itself retires the floor endpoint while the body remains on the adjacent low base");
            completedNativeEndpoint=true;
            helper.assertTrue(!body.getMoveControl().hasWanted()&&body.distanceToSqr(Vec3.atBottomCenterOf(endpoint))>.25*.25,
                    "The retired native node has not yet satisfied precise work arrival or issued a further movement command");
            var to=Vec3.atBottomCenterOf(endpoint).subtract(body.position());
            helper.assertTrue(!level.noCollision(body,body.getBoundingBox().expandTowards(to))
                    &&level.noCollision(body,body.getBoundingBox().expandTowards(to.x,0,to.z))
                    &&level.noCollision(body,body.getBoundingBox().move(to.x,0,to.z).expandTowards(0,to.y,0)),
                    "Actual native collision queries distinguish starting support from the clear horizontal and endpoint-descent spaces");
            if(mode==Mode.OBSTRUCTED){
                replaceForControl(endpoint,Blocks.IRON_BARS.defaultBlockState());
                helper.assertTrue(level.noCollision(body,body.getBoundingBox())
                        &&!level.noCollision(body,body.getBoundingBox().move(to.x,0,to.z).expandTowards(0,to.y,0)),
                        "The finite obstruction blocks the destination column without embedding the current body");
                Vec3 before=body.position();travel.invoke(null,level,body,endpoint,.25);
                helper.assertTrue(body.position().equals(before)&&!body.getMoveControl().hasWanted(),
                        "An obstructed completed endpoint cannot authorize the precise descent command");
                unchanged();boundarySucceeded=true;return;
            }
            if(mode==Mode.AIRBORNE){
                replaceForControl(lectern,Blocks.AIR.defaultBlockState());phase=Phase.AIRBORNE;return;
            }
            Vec3 before=body.position();travel.invoke(null,level,body,endpoint,.25);
            helper.assertTrue(body.position().equals(before)&&body.getMoveControl().hasWanted(),
                    "The clear grounded descent only requests ordinary MoveControl and performs no synchronous relocation");
            unchanged();phase=Phase.FINISH;return;
        }
        /** Observe the retained original Path even if native Brain replaces
         * the active path between navigation.tick and the GameTest callback.
         * These reads neither install nor query a path or alter Brain memory. */
        private void observe(String stage){
            try{observeNow(stage);}
            catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().error("Could not record native lectern observation {}",stage,failure);}
        }
        private void observeNow(String stage){
            if(body==null)return;
            var row=new LinkedHashMap<String,Object>();
            row.put("stage",stage);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("mode",mode.name());row.put("phase",phase.name());
            row.put("native_activities",body.getBrain().getActiveActivities().stream().map(Object::toString).sorted().toList());
            row.put("position",List.of(body.getX(),body.getY(),body.getZ()));row.put("on_ground",body.onGround());
            row.put("delta",List.of(body.getDeltaMovement().x,body.getDeltaMovement().y,body.getDeltaMovement().z));
            var active=body.getNavigation().getPath();
            row.put("admitted_path",pathObservation(admittedNativePath));row.put("active_path",pathObservation(active));
            row.put("active_is_admitted",active!=null&&active==admittedNativePath);
            row.put("native_cache_target",String.valueOf(body.getNavigation().getTargetPos()));
            var brain=body.getBrain();var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk",walk==null?Map.of("present",false):Map.of("present",true,
                    "position",List.of(walk.getTarget().currentPosition().x,walk.getTarget().currentPosition().y,walk.getTarget().currentPosition().z),
                    "close_enough",walk.getCloseEnoughDist(),"speed",walk.getSpeedModifier()));
            var brainPath=brain.getMemory(MemoryModuleType.PATH).orElse(null);
            row.put("brain_path",pathObservation(brainPath));row.put("brain_is_admitted",brainPath!=null&&brainPath==admittedNativePath);
            row.put("brain_is_active",brainPath!=null&&brainPath==active);
            row.put("brain_cannot_reach_since",brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
            var move=body.getMoveControl();
            row.put("move_control",Map.of("has_wanted",move.hasWanted(),"operation",diagnosticField(move,"operation"),
                    "wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"speed",move.getSpeedModifier()));
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_LECTERN_PATH_OBSERVATION {}",new Gson().toJson(row));
        }
        private static Map<String,Object> pathObservation(Path path){
            if(path==null)return Map.of("present",false);
            var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("identity",System.identityHashCode(path));
            row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?"none":path.getEndNode().asBlockPos().toShortString());
            row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
            return row;
        }
        private static Object diagnosticField(Object owner,String name){
            for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass())try{
                var field=type.getDeclaredField(name);field.setAccessible(true);return String.valueOf(field.get(owner));
            }catch(NoSuchFieldException next){/* Read only the declaring native superclass. */}
            catch(ReflectiveOperationException|RuntimeException unreadable){return "unreadable: "+unreadable;}
            return "unavailable: "+name;
        }
        private void unchanged()throws ReflectiveOperationException{
            helper.assertTrue(project.cursor()==PREFIX&&project.escrow()==escrow&&cargoCount()==19&&stock.isEmpty()
                    &&fixture.state.totalGold()==money&&company.cash()+company.totalWages()+stockValue()==supplierValue,
                    "Endpoint admission and movement preserve all finite materials, existing commitment and supplier value before any paid work");
        }
        private void replaceForControl(BlockPos point,BlockState state){
            temporaryPosition=point;temporaryBefore=level.getBlockState(point);temporaryAfter=state;
            helper.assertTrue(level.setBlock(point,state,18)&&level.getBlockState(point).equals(state),
                    "The negative control changes only its explicitly declared native fixture block");
        }
        private void finish(){
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_LECTERN_DESCENT_COMPLETED {}",diagnostics());
            close();helper.succeed();
        }
        private int cargoCount()throws ReflectiveOperationException{return (Integer)read(project,"cargoCount");}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private String diagnostics(){
            var path=body==null?null:body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)
                    +"/mode="+mode+"/phase="+phase+"/body="+(body==null?"absent":body.position())+"/onGround="+(body==null?"unknown":body.onGround())
                    +"/path="+pathSummary(path)+"/moveWanted="+(body==null?"unknown":body.getMoveControl().hasWanted())
                    +"/endpoint="+endpoint+"/admitted="+admittedPath+"/nativeEndpointCompleted="+completedNativeEndpoint+"/descended="+descended
                    +"/cursor="+project.cursor()+"/escrow="+project.escrow()+"/work="+point+"/walked="+walked+"/largestStep="+largestStep+"/minimumY="+minimumY;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            observe("before_cleanup");
            if(body!=null)body.discard();
            try{
                if(temporaryPosition!=null&&level.hasChunkAt(temporaryPosition)&&level.getBlockState(temporaryPosition).equals(temporaryAfter))
                    level.setBlock(temporaryPosition,temporaryBefore,18);
            }finally{
                try{((AutoCloseable)original).close();}
                catch(Exception failure){throw new IllegalStateException("Failed to restore the finite development fixture owners",failure);}
            }
        }
    }
    private static boolean exact(Path path,BlockPos endpoint){
        return path!=null&&path.canReach()&&path.getTarget().equals(endpoint)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(endpoint);
    }
    private static String pathSummary(Path path){
        if(path==null)return "none";
        var nodes=new ArrayList<BlockPos>();for(int i=0;i<Math.min(path.getNodeCount(),32);i++)nodes.add(path.getNode(i).asBlockPos());
        return "target="+path.getTarget()+"/end="+path.getEndNode()+"/canReach="+path.canReach()+"/done="+path.isDone()
                +"/index="+path.getNextNodeIndex()+"/count="+path.getNodeCount()+"/nodes="+nodes;
    }
    private static Object read(Object owner,String name)throws ReflectiveOperationException{
        Field field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);
    }
    private static void write(Object owner,String name,Object value)throws ReflectiveOperationException{
        Field field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);
    }
}
