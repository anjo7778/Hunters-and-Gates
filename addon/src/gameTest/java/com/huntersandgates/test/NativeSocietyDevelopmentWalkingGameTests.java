package com.huntersandgates.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid lower layers and an actual already-carried material stack are explicit
 * initial fixture inputs. After one entrance spawn, the existing engineer must
 * walk using the production native navigator. No inter-facility trip,
 * native pickup, full build, restart or generated-district pass is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentWalkingGameTests {
    private NativeSocietyDevelopmentWalkingGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_walking",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void existingEngineerWalksAllOriginalUpperTrimAtNormalWorkCadence(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    /** Native path selection component: the paid original prefix supplies
     * both the unreachable wall top and the reachable forecourt floor. */
    @GameTest(template="empty",batch="huntersgates_development_reachable_stance",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void constructionStanceRejectsPartialWallTopPathAndKeepsReachableFloor(GameTestHelper helper)throws Exception{
        new Work(helper).startStanceRegression();
    }
    static final class Work implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final List<DevelopmentBlueprint.Step> steps;
        final int first,last;
        final long money,escrow;
        final Method physical,duty,stance;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        TestHunters observer;
        Villager body;
        Vec3 initial;
        long started=-1,lastPlacement=-1;
        int observedCursor;
        boolean closed;
        MovementReceipt movementReceipt;
        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var list=new ArrayList<InfrastructurePlan.Facility>();
                list.add(facility(FacilityKind.GOVERNMENT,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.WORKSHOP,x+48,z,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.SHOP,x+96,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.SUPERMARKET,x+128,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.RESTAURANT,x+176,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.APARTMENT,x+208,z,InfrastructurePlan.TEMPLATE_POLICY));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),list,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);fixture.active.put(level,saved);state.bind(plan.fingerprint());
                target=plan.facility("f/0/0/shop/0").orElseThrow();source=plan.repairSupplier().orElseThrow();
                for(var f:plan.facilities()){
                    var box=f.footprint();
                    for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=box.minX();px<=box.maxX();px++)for(int pz=box.minZ();pz<=box.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),0,0,f.address());
                    if(f.municipalPowerPilot()&&!f.municipalDevelopmentLot()){
                        for(var cell:MunicipalPowerFixtures.cells(f))retain(new ChunkPos(cell.position()));
                        for(var cell:MunicipalWaterFixtures.cells(f))retain(new ChunkPos(cell.position()));
                    }
                }
                var box=target.footprint();
                for(int cx=Math.floorDiv(box.minX(),16)-1;cx<=Math.floorDiv(box.maxX(),16)+1;cx++)for(int cz=Math.floorDiv(box.minZ(),16)-1;cz<=Math.floorDiv(box.maxZ(),16)+1;cz++)retain(new ChunkPos(cx,cz));
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                helper.assertTrue(purchases==16,"Project begins from actual funded civilian purchases");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"One existing resident fills the public workshop job");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,3);project=state.development();
                helper.assertTrue(project!=null&&worker.id().equals(project.worker()),"Existing demand, treasury, utility capacity and engineer admit one project");
                steps=DevelopmentBlueprint.steps(target);
                int begin=0;while(begin<steps.size()&&steps.get(begin).position().getY()!=target.groundY()+6)begin++;
                int end=begin;while(end<steps.size()&&steps.get(end).position().getY()==target.groundY()+6)end++;
                first=begin;last=end;observedCursor=first;
                helper.assertTrue(last-first==44&&steps.subList(first,last).stream().allMatch(s->s.item()==Items.SMOOTH_QUARTZ_SLAB),"Exactly the original forty-four upper trim cells are exercised");
                for(int i=0;i<first;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared initial lower-layer fixture obeys the original native writer");
                // Explicit already-funded prefix, with its existing escrow
                // transferred to the original company rather than minted.
                field(project,"cursor",first);field(project,"escrow",project.escrow()-first);var company=state.business(source.id());field(company,"cash",company.cash()+first);
                var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,last-first));var carried=stock.removeItem(0,last-first);stock.setChanged();
                helper.assertTrue(carried.getCount()==last-first&&stock.getItem(0).isEmpty(),"Declared initial cargo is removed once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",carried.getCount());
                field(worker,"location",project.anchor());field(worker,"destination","");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                duty=CityDevelopment.class.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);duty.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){
            if(readiness.contains(chunk.toLong()))return;readiness.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        void start(){
            movementReceipt=new MovementReceipt(this,"upper-trim-native-walking.json",
                    "Original 2400-tick forty-four-placement walk; paid prefix 153 and finite carried cargo 44 are fixture inputs");
            NativeFixtureReadiness.run(helper,"development_upper_trim_walk",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),2_400,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        void startStanceRegression(){
            NativeFixtureReadiness.run(helper,"development_reachable_stance",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),200,
                    ()->{try{stanceRegression();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        private void stanceRegression()throws ReflectiveOperationException{
            if(closed)return;
            var point=steps.get(first).position();
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Native path probe body is available");
                // One declared component spawn at the failed doorway cell;
                // ordinary native gravity establishes support on a later tick.
                initial=Vec3.atBottomCenterOf(point.offset(4,-5,0));body.setPos(initial);
                helper.assertTrue(level.addFreshEntity(body),"The native path probe starts once beside the original three-block wall");
                return;
            }
            if(!body.onGround())return;
            Vec3 queryPosition=body.position();
            var wall=point.offset(3,-2,0);var floor=point.offset(0,-5,-1);
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
            helper.assertTrue(level.getBlockState(wall.below()).is(Blocks.WHITE_CONCRETE)
                    &&(Boolean)safe.invoke(null,level,wall,body)&&(Boolean)safe.invoke(null,level,floor,body)
                    &&body.distanceToSqr(Vec3.atBottomCenterOf(wall))<body.distanceToSqr(Vec3.atBottomCenterOf(floor)),
                    "The original wall top is supported, collision-free and closer than the original forecourt floor");
            for(var candidate:List.of(wall,floor)){
                var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(candidate).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(point),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                helper.assertTrue(Vec3.atBottomCenterOf(candidate).distanceToSqr(Vec3.atCenterOf(point))<=36
                        &&(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(point)),
                        "Both candidate stances retain original native reach and line of sight");
            }
            long funds=fixture.state.totalGold(),reserved=project.escrow();
            stanceSnapshot("before_wall_query",safe,point,wall,floor,null,null);
            var wallPath=body.getNavigation().createPath(wall,0);
            stanceSnapshot("after_wall_query",safe,point,wall,floor,null,wallPath);
            helper.assertTrue(wallPath!=null&&!exactPath(wallPath,wall),"The original native solver can only approach the unreachable wall-top stance");
            helper.assertTrue(exactPath(body.getNavigation().createPath(floor,0),floor),"The existing native navigator reaches the original floor without adding stairs or scaffolding");
            stanceSnapshot("before_work_stance",safe,point,wall,floor,null,wallPath);
            var selected=(BlockPos)stance.invoke(null,level,body,target,point);
            stanceSnapshot("after_work_stance",safe,point,wall,floor,selected,wallPath);
            helper.assertTrue(selected!=null&&selected.getY()==target.groundY()+1&&!selected.equals(wall)
                    &&exactPath(body.getNavigation().createPath(selected,0),selected),
                    "Production work selection rejects the partial wall-top route and selects a reachable original floor stance");
            // Retain the actual failed native route to exercise replacement
            // of an old active path after reachability queries change its cache.
            stanceSnapshot("after_selected_path_query",safe,point,wall,floor,selected,wallPath);
            body.getNavigation().moveTo(wallPath,1.05);
            stanceSnapshot("after_wall_path_install",safe,point,wall,floor,selected,wallPath);
            var navigate=CityDevelopment.class.getDeclaredMethod("navigate",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);navigate.setAccessible(true);
            stanceSnapshot("before_navigate",safe,point,wall,floor,selected,wallPath);
            navigate.invoke(null,level,body,target,point);
            stanceSnapshot("after_navigate",safe,point,wall,floor,selected,wallPath);
            // Native queries update the cached target without installing a
            // path. Installing wallPath leaves that cache at the earlier floor,
            // so the next selection may choose the equally near opposite floor.
            // Validate the actual replacement's complete work-stance contract.
            var actualPath=body.getNavigation().getPath();var actualTarget=actualPath==null?null:actualPath.getTarget();
            boolean actualCandidate=actualTarget!=null&&actualTarget.getY()==target.groundY()+1&&!actualTarget.equals(wall)
                    &&target.footprint().contains(actualTarget.getX(),actualTarget.getZ())
                    &&actualTarget.getY()<=point.getY()&&actualTarget.getY()>=point.getY()-5
                    &&Math.abs(actualTarget.getX()-point.getX())<=4&&Math.abs(actualTarget.getZ()-point.getZ())<=4
                    &&(actualTarget.getX()!=point.getX()||actualTarget.getZ()!=point.getZ())
                    &&Vec3.atBottomCenterOf(actualTarget).distanceToSqr(Vec3.atCenterOf(point))<=36;
            if(actualCandidate){
                for(int x=Math.floorDiv(Math.min(actualTarget.getX(),point.getX()),16);actualCandidate&&x<=Math.floorDiv(Math.max(actualTarget.getX(),point.getX()),16);x++)
                    for(int z=Math.floorDiv(Math.min(actualTarget.getZ(),point.getZ()),16);z<=Math.floorDiv(Math.max(actualTarget.getZ(),point.getZ()),16);z++)
                        if(!level.hasChunk(x,z)){actualCandidate=false;break;}
            }
            var actualHit=actualCandidate?level.clip(new ClipContext(Vec3.atBottomCenterOf(actualTarget).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(point),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body)):null;
            helper.assertTrue(actualPath!=wallPath&&actualCandidate&&exactPath(actualPath,actualTarget)
                    &&actualTarget.equals(body.getNavigation().getTargetPos())&&(Boolean)safe.invoke(null,level,actualTarget,body)
                    &&actualHit!=null&&(actualHit.getType()==HitResult.Type.MISS||actualHit.getBlockPos().equals(point)),
                    "The original movement owner replaces the stale partial route with an exact reachable native path to a valid original floor stance");
            helper.assertTrue(body.position().equals(queryPosition)&&project.cursor()==first&&project.escrow()==reserved
                    &&fixture.state.totalGold()==funds&&level.getBlockState(point).isAir(),
                    "Path selection neither relocates the native body nor places, consumes or pays for a construction step");
            close();helper.succeed();
        }
        /** Read-only snapshots around the original queries. Never asks for a
         * path, selects another stance, changes movement or extends a budget. */
        private void stanceSnapshot(String phase,Method safe,BlockPos point,BlockPos wall,BlockPos floor,
                                    BlockPos selected,net.minecraft.world.level.pathfinder.Path wallPath)throws ReflectiveOperationException{
            var navigation=body.getNavigation();var active=navigation.getPath();
            var row=new JsonObject();row.addProperty("phase",phase);row.addProperty("tick",level.getGameTime());
            var position=new JsonArray();position.add(body.getX());position.add(body.getY());position.add(body.getZ());row.add("body",position);
            row.addProperty("on_ground",body.onGround());row.addProperty("native_navigation_done",navigation.isDone());
            row.addProperty("native_cache_target",String.valueOf(navigation.getTargetPos()));
            row.addProperty("preselected_floor",String.valueOf(selected));
            row.addProperty("actual_path_same_object_as_wall_query",active==wallPath&&active!=null);
            row.add("active_path",pathSnapshot(active));row.add("original_wall_query_path",pathSnapshot(wallPath));
            var movement=body.getMoveControl();row.addProperty("move_control_has_wanted",movement.hasWanted());
            var wanted=new JsonArray();wanted.add(movement.getWantedX());wanted.add(movement.getWantedY());wanted.add(movement.getWantedZ());row.add("move_control_wanted",wanted);
            row.add("wall",stancePointSnapshot(safe,wall,point));row.add("known_floor",stancePointSnapshot(safe,floor,point));
            row.add("preselected",stancePointSnapshot(safe,selected,point));
            row.add("current_path_target",stancePointSnapshot(safe,active==null?null:active.getTarget(),point));
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_STANCE_PROBE {}",row);
        }
        private static JsonObject pathSnapshot(net.minecraft.world.level.pathfinder.Path path){
            var row=new JsonObject();row.addProperty("present",path!=null);if(path==null)return row;
            row.addProperty("identity",System.identityHashCode(path));row.addProperty("target",String.valueOf(path.getTarget()));
            row.addProperty("can_reach",path.canReach());row.addProperty("done",path.isDone());
            row.addProperty("node_count",path.getNodeCount());row.addProperty("next_node_index",path.getNextNodeIndex());
            row.addProperty("end",path.getEndNode()==null?"none":path.getEndNode().asBlockPos().toString());
            var nodes=new JsonArray();for(int i=0;i<Math.min(64,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toString());
            row.add("nodes",nodes);row.addProperty("all_nodes_recorded",path.getNodeCount()<=64);return row;
        }
        private JsonObject stancePointSnapshot(Method safe,BlockPos position,BlockPos point)throws ReflectiveOperationException{
            var row=new JsonObject();row.addProperty("position",String.valueOf(position));if(position==null)return row;
            row.addProperty("inside_original_footprint",target.footprint().contains(position.getX(),position.getZ()));
            row.addProperty("body_distance_squared",body.distanceToSqr(Vec3.atBottomCenterOf(position)));
            row.addProperty("work_distance_squared",Vec3.atBottomCenterOf(position).distanceToSqr(Vec3.atCenterOf(point)));
            boolean loaded=level.hasChunkAt(position)&&level.hasChunkAt(position.above())&&level.hasChunkAt(position.below());
            row.addProperty("loaded",loaded);if(!loaded)return row;
            row.addProperty("safe_spawn",(Boolean)safe.invoke(null,level,position,body));
            row.addProperty("support",level.getBlockState(position.below()).toString());
            row.addProperty("feet",level.getBlockState(position).toString());row.addProperty("head",level.getBlockState(position.above()).toString());
            boolean rayLoaded=Math.abs(position.getX()-point.getX())<=16&&Math.abs(position.getZ()-point.getZ())<=16;
            for(int x=Math.floorDiv(Math.min(position.getX(),point.getX()),16);rayLoaded&&x<=Math.floorDiv(Math.max(position.getX(),point.getX()),16);x++)
                for(int z=Math.floorDiv(Math.min(position.getZ(),point.getZ()),16);z<=Math.floorDiv(Math.max(position.getZ(),point.getZ()),16);z++)if(!level.hasChunk(x,z)){rayLoaded=false;break;}
            row.addProperty("bounded_ray_chunks_loaded",rayLoaded);
            if(rayLoaded){
                var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(position).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(point),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                row.addProperty("work_clip_type",hit.getType().name());row.addProperty("work_clip_block",hit.getBlockPos().toString());
                row.addProperty("work_line_of_sight",hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(point));
            }
            return row;
        }
        private static boolean exactPath(net.minecraft.world.level.pathfinder.Path path,BlockPos destination){
            return path!=null&&path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null
                    &&path.getEndNode().asBlockPos().equals(destination);
        }
        String diagnostics(){
            if(movementReceipt!=null)movementReceipt.capture();
            var point=project.cursor()<steps.size()?steps.get(project.cursor()).position():null;
            var path=body==null?null:body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)+"/cursor="+project.cursor()+"/target="+point
                    +"/body="+(body==null?"absent":body.position())+"/distanceSquared="+(body==null||point==null?"unknown":body.distanceToSqr(Vec3.atCenterOf(point)))
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())
                    +"/pathCanReach="+(path==null?"none":path.canReach())
                    +"/pathTarget="+(path==null?"none":path.getTarget())+"/pathEnd="+(path==null?"none":path.getEndNode())+"/lastPlacement="+lastPlacement;
        }
        void step()throws ReflectiveOperationException{
            if(closed)return;long tick=level.getGameTime();
            if(body==null){
                fixture.state.density(24);body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Actual engineer body is available");
                body.setUUID(worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                initial=Vec3.atBottomCenterOf(target.entrance());body.setPos(initial);helper.assertTrue(level.addFreshEntity(body),"The existing engineer starts once at the original shop entrance");started=tick;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger(),"Actual original engineer stays alive and independently mobile");
            if((tick-started)%10==0){physical.invoke(null,level,fixture.state,worker,body);duty.invoke(null,level,fixture.state,worker);}
            if(project.cursor()!=observedCursor){
                helper.assertTrue(project.cursor()==observedCursor+1,"One observed step consumes one material; no batch completion");
                helper.assertTrue(lastPlacement<0||tick-lastPlacement>=20,"Actual successive placements retain twenty elapsed native ticks");
                lastPlacement=tick;observedCursor=project.cursor();
            }
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-first),"Every real movement/placement conserves original funds and exact work escrow");
            if(movementReceipt!=null)movementReceipt.capture();
            if(project.cursor()<last)return;
            helper.assertTrue(project.cursor()==last&&body.position().distanceToSqr(initial)>16,"Native navigation actually carries the engineer away from the entrance through every original upper trim placement");
            for(var step:steps.subList(first,last))for(var cell:step.cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"Every original upper trim cell exists after actual attended movement");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,"Local trim completion cannot certify the whole building or an inter-facility commute");
            close();helper.succeed();
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{if(movementReceipt!=null)movementReceipt.write();}
            finally{if(body!=null)body.discard();for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
                if(observer!=null)observer.close();fixture.close();}
        }
    }
    /** Bounded observation only. It never asks for or installs a path, moves
     * a body, changes an owner, or alters the original fixture's assertions. */
    static final class MovementReceipt {
        final Work work;
        final String file;
        final JsonObject report=new JsonObject();
        final JsonArray first=new JsonArray(),placements=new JsonArray();
        final ArrayDeque<JsonObject> tail=new ArrayDeque<>();
        Vec3 previous;
        long lastTick=-1,frames,blockedDoorCollisionTicks;
        int lastCursor=-1;
        double walked,largestStep;
        MovementReceipt(Work work,String file,String scope){
            this.work=work;this.file=file;report.addProperty("schema",1);report.addProperty("scope",scope);
            report.addProperty("initial_cursor",work.project.cursor());report.addProperty("initial_escrow",work.project.escrow());
        }
        void capture(){
            var body=work.body;long tick=work.level.getGameTime();if(body==null||tick==lastTick)return;lastTick=tick;frames++;
            double step=previous==null?0:body.position().distanceTo(previous);previous=body.position();walked+=step;largestStep=Math.max(largestStep,step);
            var row=new JsonObject();row.addProperty("tick",tick);row.addProperty("body_tick",body.tickCount);row.addProperty("cursor",work.project.cursor());
            row.add("position",vector(body.position()));row.add("delta",vector(body.getDeltaMovement()));row.addProperty("observed_step",step);
            row.add("body_box",box(body.getBoundingBox()));row.addProperty("on_ground",body.onGround());row.addProperty("horizontal_collision",body.horizontalCollision);
            var navigation=body.getNavigation();var path=navigation.getPath();row.addProperty("navigation_done",navigation.isDone());
            row.addProperty("native_cache_target",String.valueOf(navigation.getTargetPos()));row.add("path",pathSnapshot(path));
            var move=body.getMoveControl();row.addProperty("move_has_wanted",move.hasWanted());row.addProperty("move_speed",move.getSpeedModifier());
            row.add("move_wanted",vector(new Vec3(move.getWantedX(),move.getWantedY(),move.getWantedZ())));
            row.addProperty("brain_walk_target",body.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                    .map(w->w.getTarget().currentBlockPosition()+"/radius="+w.getCloseEnoughDist()+"/speed="+w.getSpeedModifier()).orElse("none"));
            row.add("brain_path",pathSnapshot(body.getBrain().getMemory(MemoryModuleType.PATH).orElse(null)));
            if(path!=null&&!path.isDone()){
                var edge=sweep(work.level,body,body.position(),path.getNextEntityPos(body));row.add("actual_to_next_node_sweep",edge);
                if(body.horizontalCollision&&edge.get("door_contacts").getAsInt()>0){
                    blockedDoorCollisionTicks++;if(!report.has("first_blocked_door_collision"))report.add("first_blocked_door_collision",row.deepCopy());
                }
            }
            if(first.size()<4)first.add(row);if(tail.size()==32)tail.removeFirst();tail.addLast(row);
            if(lastCursor!=work.project.cursor()&&placements.size()<64)placements.add(row);lastCursor=work.project.cursor();
        }
        void write(){
            capture();report.addProperty("observed_frames",frames);report.addProperty("final_cursor",work.project.cursor());
            report.addProperty("final_escrow",work.project.escrow());report.addProperty("walked",walked);report.addProperty("largest_observed_step",largestStep);
            report.addProperty("blocked_door_collision_ticks",blockedDoorCollisionTicks);report.add("first_frames",first);report.add("cursor_observations",placements);
            var rows=new JsonArray();tail.forEach(rows::add);report.add("last_frames",rows);
            var destination=work.level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence").resolve(file);
            try{java.nio.file.Files.createDirectories(destination.getParent());java.nio.file.Files.writeString(destination,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(report));}
            catch(java.io.IOException failure){throw new IllegalStateException("Could not retain native trim movement evidence",failure);}
        }
        static JsonObject pathSnapshot(Path path){
            var row=new JsonObject();row.addProperty("present",path!=null);if(path==null)return row;
            row.addProperty("identity",System.identityHashCode(path));row.addProperty("target",String.valueOf(path.getTarget()));
            row.addProperty("can_reach",path.canReach());row.addProperty("done",path.isDone());row.addProperty("next_node_index",path.getNextNodeIndex());
            row.addProperty("node_count",path.getNodeCount());row.addProperty("all_nodes_recorded",path.getNodeCount()<=64);
            var nodes=new JsonArray();for(int i=0;i<Math.min(64,path.getNodeCount());i++){
                var node=new JsonObject();node.addProperty("position",path.getNode(i).asBlockPos().toString());node.addProperty("native_type",path.getNode(i).type.name());nodes.add(node);
            }
            row.add("nodes",nodes);return row;
        }
        /** The AABB is an exact translation sweep for cardinal same-height
         * edges; for diagonal edges it is only a conservative diagnostic. */
        static JsonObject sweep(ServerLevel level,Villager body,Vec3 from,Vec3 to){
            var row=new JsonObject();row.add("from",vector(from));row.add("to",vector(to));row.addProperty("door_contacts",0);
            var delta=to.subtract(from);boolean bounded=Math.abs(delta.y)<.01&&Math.abs(delta.x)<=4&&Math.abs(delta.z)<=4;
            row.addProperty("bounded_same_height",bounded);if(!bounded)return row;
            var swept=body.getBoundingBox().move(from.subtract(body.position())).expandTowards(delta);row.add("swept_box",box(swept));
            row.addProperty("cardinal_translation",delta.x==0||delta.z==0);
            var min=BlockPos.containing(swept.minX,swept.minY,swept.minZ);var max=BlockPos.containing(swept.maxX,swept.maxY,swept.maxZ);
            boolean loaded=true;for(var at:BlockPos.betweenClosed(min,max))if(!level.hasChunkAt(at)){loaded=false;break;}
            row.addProperty("loaded",loaded);if(!loaded)return row;
            row.addProperty("collision_clear",level.noCollision(body,swept));var contacts=new JsonArray();int doors=0,total=0;
            for(var at:BlockPos.betweenClosed(min,max)){
                var state=level.getBlockState(at);
                for(var local:state.getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(body)).toAabbs()){
                    var collision=local.move(at);if(!collision.intersects(swept))continue;total++;if(state.getBlock() instanceof DoorBlock)doors++;
                    if(contacts.size()<8){var contact=new JsonObject();contact.addProperty("block",at.toString());contact.addProperty("state",state.toString());contact.add("collision_box",box(collision));contacts.add(contact);}
                }
            }
            row.addProperty("door_contacts",doors);row.addProperty("block_collision_contacts",total);row.add("first_block_contacts",contacts);
            row.addProperty("all_block_contacts_recorded",total<=8);return row;
        }
        static JsonArray vector(Vec3 value){var row=new JsonArray();row.add(value.x);row.add(value.y);row.add(value.z);return row;}
        private static JsonArray box(AABB value){var row=new JsonArray();for(double n:new double[]{value.minX,value.minY,value.minZ,value.maxX,value.maxY,value.maxZ})row.add(n);return row;}
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,Direction.NORTH,template,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
