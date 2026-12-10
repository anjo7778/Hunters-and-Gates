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
 * Native path following must retire that endpoint itself. If Brain replaces
 * its selection before the callback, this component selects that same retired
 * Path again; ordinary movement and gravity must still finish its descent
 * before the original work owner resumes.
 * The replacement component explicitly selects a different genuine unfinished
 * native path after observing retirement, then reselects the retired endpoint
 * in that same callback. It does not claim to reproduce Brain scheduling.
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
    @GameTest(template="empty",batch="huntersgates_development_lectern_replaced",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void replacedNaturallyCompletedLecternEndpointStillDescendsAndPerformsPaidWork(GameTestHelper helper)throws Exception{
        new Work(helper,Mode.REPLACED).start();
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

    private enum Mode { WORK,REPLACED,OBSTRUCTED,AIRBORNE }
    private enum Phase { GROUND,PATH,FINISH,WORK,AIRBORNE }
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
        final List<Map<String,Object>> originalObservations=new java.util.ArrayList<>();
        boolean closed,completedNativeEndpoint,descended,declaredReplacementSelected;
        long admittedTick=-1,workStarted=-1;
        double walked,largestStep,minimumY=Double.POSITIVE_INFINITY;
        BlockPos temporaryPosition;
        BlockState temporaryBefore,temporaryAfter;
        String admittedPath="none";
        Path admittedNativePath;
        int observedTicks;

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
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"One ordinary native body represents the original worker");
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
            if(phase==Phase.PATH){
                var path=admittedNativePath;
                if(path==null||!path.isDone())return;
                helper.assertTrue(exact(path,endpoint)&&body.onGround()&&level.getGameTime()>admittedTick
                        &&Math.abs(body.getY()-endpoint.getY()-.125)<1e-8&&body.position().distanceToSqr(initial)<1e-8,
                        "Native path following itself retires the floor endpoint while the body remains on the adjacent low base");
                completedNativeEndpoint=true;
                helper.assertTrue(!body.getMoveControl().hasWanted()&&body.distanceToSqr(Vec3.atBottomCenterOf(endpoint))>.25*.25,
                        "The retired native node has not yet satisfied precise work arrival or issued a further movement command");
                if(mode==Mode.REPLACED)selectDeclaredReplacement(path);
                if(body.getNavigation().getPath()!=path)reselectRetiredEndpoint(path);
                helper.assertTrue(body.getNavigation().getPath()==path&&path.isDone()&&exact(path,endpoint),
                        "The physical control receives the exact original naturally retired endpoint, never a different path's completion");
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
                    unchanged();finish();return;
                }
                if(mode==Mode.AIRBORNE){
                    replaceForControl(lectern,Blocks.AIR.defaultBlockState());phase=Phase.AIRBORNE;return;
                }
                Vec3 before=body.position();travel.invoke(null,level,body,endpoint,.25);
                helper.assertTrue(body.position().equals(before)&&body.getMoveControl().hasWanted(),
                        "The clear grounded descent only requests ordinary MoveControl and performs no synchronous relocation");
                unchanged();phase=Phase.FINISH;return;
            }
            if(phase==Phase.AIRBORNE){
                if(body.onGround())return;
                helper.assertTrue(completedNativeEndpoint&&exact(admittedNativePath,endpoint)&&admittedNativePath.isDone()
                        &&!body.getMoveControl().hasWanted(),
                        "The airborne control retains the original witnessed native completion without a movement command");
                // Native gravity supplies the airborne input. Retain only the
                // same explicit completed-endpoint input if ordinary AI changed
                // its selection during that tick; the helper proves no movement,
                // node, velocity, ground or MoveControl field changed.
                if(body.getNavigation().getPath()!=admittedNativePath){
                    observe("airborne_component_endpoint_handoff");
                    reselectRetiredEndpoint(admittedNativePath);
                }
                helper.assertTrue(completedNativeEndpoint&&body.blockPosition().equals(endpoint)&&body.getY()>endpoint.getY()
                        &&body.getY()-endpoint.getY()<=body.maxUpStep()&&exact(body.getNavigation().getPath(),endpoint)
                        &&body.getNavigation().isDone(),
                        "Native gravity makes the body airborne above the same admitted endpoint after only the declared support is removed/"
                            +diagnostics()+"/originalPath="+pathSummary(admittedNativePath));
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
            helper.assertTrue(mode!=Mode.REPLACED||declaredReplacementSelected,
                    "The explicit replacement component must exercise its distinct native active-path input before actual descent and paid work");
            finish();
        }
        /** A distinct native selection is a declared component input after,
         * never instead of, witnessed natural retirement of the original path.
         * No native tick follows this path before the original is reselected. */
        private void selectDeclaredReplacement(Path original){
            helper.assertTrue(!declaredReplacementSelected,"The replacement input is selected only once");
            var navigation=body.getNavigation();var before=body.position();var velocity=body.getDeltaMovement();
            int index=original.getNextNodeIndex(),count=original.getNodeCount();var target=original.getTarget();var end=original.getEndNode();
            var endPosition=end.asBlockPos();boolean canReach=original.canReach(),grounded=body.onGround();
            var move=body.getMoveControl();var wanted=new Vec3(move.getWantedX(),move.getWantedY(),move.getWantedZ());
            double speed=move.getSpeedModifier();var operation=diagnosticField(move,"operation");
            var replacementTarget=endpoint.east(10).south();
            var replacement=navigation.createPath(replacementTarget,0);
            helper.assertTrue(replacement!=original&&exact(replacement,replacementTarget)&&!replacement.isDone()&&!replacement.sameAs(original),
                    "The declared replacement is a distinct genuine unfinished native path to a different reachable endpoint");
            helper.assertTrue(navigation.moveTo(replacement,1.05)&&navigation.getPath()==replacement&&!replacement.isDone()
                    &&original.isDone()&&original.getNextNodeIndex()==index&&original.getNodeCount()==count
                    &&original.getTarget().equals(target)&&original.getEndNode()==end&&original.getEndNode().asBlockPos().equals(endPosition)&&original.canReach()==canReach
                    &&body.position().equals(before)&&body.getDeltaMovement().equals(velocity)&&body.onGround()==grounded
                    &&body.getMoveControl()==move&&!move.hasWanted()&&move.getWantedX()==wanted.x&&move.getWantedY()==wanted.y&&move.getWantedZ()==wanted.z
                    &&move.getSpeedModifier()==speed&&diagnosticField(move,"operation").equals(operation),
                    "Selecting the distinct unfinished path preserves the original native completion and unchanged body without issuing or following a movement command");
            declaredReplacementSelected=true;observe("declared_foreign_endpoint_selection");
        }
        /** Endpoint selection is an explicit component input. Native completion
         * of this same Path has already been witnessed at the unchanged pose;
         * selecting it again neither searches nor advances or resets a node. */
        private void reselectRetiredEndpoint(Path path){
            var navigation=body.getNavigation();var replaced=navigation.getPath();var move=body.getMoveControl();
            int index=path.getNextNodeIndex(),count=path.getNodeCount();var target=path.getTarget();var end=path.getEndNode();var endPosition=end.asBlockPos();boolean canReach=path.canReach();
            var before=body.position();var velocity=body.getDeltaMovement();boolean grounded=body.onGround();
            var wanted=new Vec3(move.getWantedX(),move.getWantedY(),move.getWantedZ());double speed=move.getSpeedModifier();var operation=diagnosticField(move,"operation");
            observe("before_component_endpoint_reselection");
            boolean moving=navigation.moveTo(path,1.05);
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_LECTERN_ENDPOINT_RESELECT tick={} original={} replaced={} installed={} nativeReturn={} indexBefore={} indexAfter={}",
                    level.getGameTime(),System.identityHashCode(path),replaced==null?0:System.identityHashCode(replaced),
                    navigation.getPath()==null?0:System.identityHashCode(navigation.getPath()),moving,index,path.getNextNodeIndex());
            observe("after_component_endpoint_reselection");
            // Native moveTo selects a different node sequence, then returns
            // false for a completed Path before trimming, speed or stuck-state
            // updates. Coordinate-equivalent objects do not prove selection.
            helper.assertTrue(!moving&&navigation.getPath()==path&&path.isDone()&&path.getNextNodeIndex()==index&&path.getNodeCount()==count
                    &&path.getTarget().equals(target)&&path.getEndNode()==end&&path.getEndNode().asBlockPos().equals(endPosition)&&path.canReach()==canReach
                    &&body.position().equals(before)&&body.getDeltaMovement().equals(velocity)&&body.onGround()==grounded
                    &&body.getMoveControl()==move&&!move.hasWanted()&&move.getWantedX()==wanted.x&&move.getWantedY()==wanted.y&&move.getWantedZ()==wanted.z
                    &&move.getSpeedModifier()==speed&&diagnosticField(move,"operation").equals(operation),
                    "Re-selecting the same completed native endpoint changes only its selection, preserving its completion, endpoint, body state and movement command");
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
            // Keep the first eight and latest fifty-six original observations.
            // One bounded write at cleanup survives a large omitted native log.
            if(originalObservations.size()==64)originalObservations.remove(8);
            originalObservations.add(Map.copyOf(row));
            if(stage.equals("before_cleanup"))try{
                var folder=java.nio.file.Path.of("development-lectern-evidence");
                java.nio.file.Files.createDirectories(folder);
                java.nio.file.Files.writeString(folder.resolve(mode.name().toLowerCase(java.util.Locale.ROOT)+".json"),
                        new Gson().toJson(Map.of("schema",1,"scope","Original read-only native observations; not acceptance",
                                "mode",mode.name(),"retained_limit",64,"observations",List.copyOf(originalObservations)))+"\n");
            }catch(java.io.IOException failure){com.mojang.logging.LogUtils.getLogger().error("Could not retain original lectern observations",failure);}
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
