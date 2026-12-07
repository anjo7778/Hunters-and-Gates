package com.huntersandgates.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
    /** The paid original prefix and remaining carried slabs are declared component
     * inputs. Only the initial spawn selects a pose inside the original north
     * doorway; all later travel and work use the existing native owners. */
    @GameTest(template="empty",batch="huntersgates_development_north_doorway",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void existingEngineerLeavesOriginalNorthDoorwayAndPerformsOnePaidUpperTrimPlacement(GameTestHelper helper)throws Exception{
        new Work(helper,true).startDoorway();
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final BarrelBlockEntity stock;
        final List<DevelopmentBlueprint.Step> steps;
        final int first,last,initialCargo;
        final long money,escrow,supplierValue;
        final boolean doorway;
        final Method physical,duty,stance;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        long started=-1,lastPlacement=-1;
        double walked,largestStep;
        int observedCursor;
        boolean closed,walkingFailureSnapshotWritten,sawNativePath;
        Work(GameTestHelper helper)throws Exception{
            this(helper,false);
        }
        Work(GameTestHelper helper,boolean doorway)throws Exception{
            this.doorway=doorway;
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
                if(doorway){
                    first=178;last=first+1;
                    helper.assertTrue(first>=begin&&last<=end&&steps.get(first).item()==Items.SMOOTH_QUARTZ_SLAB
                            &&steps.get(first).position().equals(new BlockPos(box.minX()+13,target.groundY()+6,box.minZ()+9)),
                            "The doorway component retains original paid prefix 178 and its exact next upper-trim slab");
                }else{
                    first=begin;last=end;
                    helper.assertTrue(last-first==44&&steps.subList(first,last).stream().allMatch(s->s.item()==Items.SMOOTH_QUARTZ_SLAB),"Exactly the original forty-four upper trim cells are exercised");
                }
                observedCursor=first;initialCargo=doorway?end-first:last-first;
                for(int i=0;i<first;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared initial lower-layer fixture obeys the original native writer");
                // Explicit already-funded prefix, with its existing escrow
                // transferred to the original company rather than minted.
                field(project,"cursor",first);field(project,"escrow",project.escrow()-first);company=state.business(source.id());field(company,"cash",company.cash()+first);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                if(doorway)helper.assertTrue(initialCargo==19&&stock!=null&&stock.isEmpty(),"The original prefix-178 remainder has nineteen declared slabs and no hidden source stock");
                stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,initialCargo));var carried=stock.removeItem(0,initialCargo);stock.setChanged();
                helper.assertTrue(carried.getCount()==initialCargo&&stock.getItem(0).isEmpty(),"Declared initial cargo is removed once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",carried.getCount());
                field(worker,"location",project.anchor());field(worker,"destination","");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                duty=CityDevelopment.class.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);duty.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();supplierValue=companyValue();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){
            if(readiness.contains(chunk.toLong()))return;readiness.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_upper_trim_walk",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),2_400,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        void startStanceRegression(){
            NativeFixtureReadiness.run(helper,"development_reachable_stance",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),200,
                    ()->{try{stanceRegression();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        void startDoorway(){
            // Retain the existing single-placement component's 600 native
            // ticks, with the same readiness fence and work cadence.
            NativeFixtureReadiness.run(helper,"development_north_doorway",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{
                        try{stepDoorway();}
                        catch(ReflectiveOperationException failure){walkingFailureSnapshot();throw new IllegalStateException(failure);}
                        catch(RuntimeException|Error failure){walkingFailureSnapshot();throw failure;}
                    },this::close,this::diagnostics);
        }
        private void stepDoorway()throws ReflectiveOperationException{
            if(closed)return;long tick=level.getGameTime();
            if(body==null){
                fixture.state.density(24);body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original engineer has one actual native body");
                body.setUUID(worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                var box=target.footprint();initial=new Vec3(box.minX()+6.5,target.groundY()+1,box.minZ()+2.5);
                body.setPos(initial);previous=initial;
                for(int x=6;x<=7;x++)for(int y=1;y<=2;y++){
                    var door=level.getBlockState(new BlockPos(box.minX()+x,target.groundY()+y,box.minZ()+2));
                    helper.assertTrue(target.facing()==Direction.NORTH&&door.is(Blocks.IRON_DOOR)&&door.getValue(DoorBlock.OPEN)
                            &&door.getValue(DoorBlock.FACING)==Direction.NORTH&&door.getValue(DoorBlock.HINGE)==DoorHingeSide.LEFT
                            &&door.getValue(DoorBlock.HALF)==(y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER),
                            "Initial stance retains the original adjacent open north-door panels and both native halves");
                }
                helper.assertTrue(level.noCollision(body,body.getBoundingBox())
                        &&level.getBlockState(body.blockPosition().below()).is(Blocks.SMOOTH_QUARTZ)
                        &&body.distanceToSqr(Vec3.atCenterOf(steps.get(first).position()))>36,
                        "The declared north-door stance fits the original supported floor and is outside original work reach");
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the existing engineer at local (6.5, 1, 2.5)");started=tick;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The same original engineer remains independently mobile throughout the doorway approach");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,
                    "Every later position comes from bounded ordinary native movement above the original foundation");
            var before=body.getNavigation().getPath();
            sawNativePath|=before!=null&&!before.isDone()&&before.getNodeCount()>1;
            if((tick-started)%10==0){physical.invoke(null,level,fixture.state,worker,body);duty.invoke(null,level,fixture.state,worker);}
            var after=body.getNavigation().getPath();
            sawNativePath|=after!=null&&!after.isDone()&&after.getNodeCount()>1;
            int placed=project.cursor()-first;
            helper.assertTrue(placed>=0&&placed<=1&&((Number)observedField(project,"cargoCount")).intValue()==initialCargo-placed
                    &&fixture.state.totalGold()==money&&project.escrow()==escrow-placed&&companyValue()==supplierValue+placed,
                    "Actual doorway travel conserves all funds and charges exactly one carried slab and one escrow gold per attended placement");
            if(placed==0)return;
            lastPlacement=tick;observedCursor=project.cursor();
            var point=steps.get(first).position();
            var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(point),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            helper.assertTrue(sawNativePath&&walked>3&&body.position().distanceToSqr(initial)>9&&body.onGround()
                    &&body.distanceToSqr(Vec3.atCenterOf(point))<=36
                    &&(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(point))&&stock.isEmpty(),
                    "Actual native navigation leaves the original doorway and reaches supported original attendance before exactly one paid upper-trim placement");
            for(var cell:steps.get(first).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The single paid original upper-trim cell survives the native writer and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One doorway approach and paid placement cannot commission the incomplete original shop");
            close();helper.succeed();
        }
        private long companyValue(){
            return company.cash()+company.totalWages()+company.stock().entrySet().stream()
                    .mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();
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
        private String diagnostics(){
            // Readiness is logged before step() creates the walking body.
            // Its later diagnostic call precedes the unchanged timeout failure.
            if(started>=0&&!closed)walkingFailureSnapshot();
            var point=project.cursor()<steps.size()?steps.get(project.cursor()).position():null;
            var path=body==null?null:body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)+"/cursor="+project.cursor()+"/target="+point
                    +"/body="+(body==null?"absent":body.position())+"/distanceSquared="+(body==null||point==null?"unknown":body.distanceToSqr(Vec3.atCenterOf(point)))
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())
                    +"/pathCanReach="+(path==null?"none":path.canReach())
                    +"/pathTarget="+(path==null?"none":path.getTarget())+"/pathEnd="+(path==null?"none":path.getEndNode())+"/lastPlacement="+lastPlacement;
        }
        /** One failure-only observation of existing native state. No route
         * query, stance selection, AI update, world write or clock advance. */
        private void walkingFailureSnapshot(){
            if(walkingFailureSnapshotWritten||body==null)return;
            walkingFailureSnapshotWritten=true;
            try{
                var row=new JsonObject();row.addProperty("schema",1);
                row.addProperty("scope",doorway?"Original north-doorway single-placement component failure; read-only current native state"
                        :"Original upper-trim gameplay-budget failure; read-only current native state, not a route or movement intervention");
                row.addProperty("tick",level.getGameTime());row.addProperty("started",started);row.addProperty("last_placement",lastPlacement);
                row.addProperty("paid_prefix",first);row.addProperty("end_cursor",last);row.addProperty("initial_cargo",initialCargo);
                if(doorway){row.addProperty("walked",walked);row.addProperty("largest_native_step",largestStep);row.addProperty("saw_native_path",sawNativePath);}
                row.addProperty("supplier_value",companyValue());row.addProperty("initial_supplier_value",supplierValue);
                row.addProperty("world_seed",level.getSeed());row.addProperty("test_structure_origin",helper.absolutePos(BlockPos.ZERO).toString());
                row.addProperty("cursor",project.cursor());row.addProperty("escrow",project.escrow());row.addProperty("total_gold",fixture.state.totalGold());
                try{row.addProperty("cargo_count",((Number)observedField(project,"cargoCount")).intValue());}
                catch(ReflectiveOperationException|RuntimeException unavailable){row.addProperty("cargo_read_error",unavailable.toString());}
                row.addProperty("worker",worker.id().toString());row.addProperty("facility",target.id());row.addProperty("facing",target.facing().name());
                row.addProperty("footprint",target.footprint().toString());row.addProperty("ground_y",target.groundY());
                row.addProperty("work_target",project.cursor()<steps.size()?steps.get(project.cursor()).position().toString():"none");
                if(initial!=null)row.add("initial_body",vectorSnapshot(initial));
                row.add("position",vectorSnapshot(body.position()));row.add("velocity",vectorSnapshot(body.getDeltaMovement()));
                row.addProperty("yaw",body.getYRot());row.addProperty("pitch",body.getXRot());
                row.add("body_box",boxSnapshot(body.getBoundingBox()));row.addProperty("on_ground",body.onGround());
                row.addProperty("horizontal_collision",body.horizontalCollision);row.addProperty("vertical_collision",body.verticalCollision);
                row.addProperty("alive",body.isAlive());row.addProperty("removed",body.isRemoved());row.addProperty("native_speed",body.getSpeed());
                var navigation=body.getNavigation();var active=navigation.getPath();var movement=body.getMoveControl();
                row.addProperty("navigation_done",navigation.isDone());row.addProperty("native_cache_target",String.valueOf(navigation.getTargetPos()));
                row.add("active_path",pathSnapshot(active));
                var control=new JsonObject();control.addProperty("has_wanted",movement.hasWanted());
                control.add("wanted",vectorSnapshot(new Vec3(movement.getWantedX(),movement.getWantedY(),movement.getWantedZ())));
                control.addProperty("speed_modifier",movement.getSpeedModifier());
                try{control.addProperty("operation",String.valueOf(observedField(movement,"operation")));}
                catch(ReflectiveOperationException|RuntimeException unavailable){control.addProperty("operation_read_error",unavailable.toString());}
                row.add("move_control",control);
                net.minecraft.world.phys.AABB nextSweep=null;
                if(active!=null){
                    int next=active.getNextNodeIndex(),count=active.getNodeCount();var nodes=new JsonArray();
                    int from=Math.max(0,next-4),through=Math.min(count,from+64);
                    for(int i=from;i<through;i++){
                        var node=active.getNode(i);var detail=new JsonObject();detail.addProperty("index",i);
                        detail.addProperty("position",node.asBlockPos().toString());detail.addProperty("type",node.type.toString());
                        detail.addProperty("cost_malus",node.costMalus);nodes.add(detail);
                    }
                    row.add("active_node_window",nodes);row.addProperty("active_node_window_from",from);row.addProperty("active_node_window_through",through);
                    if(next>=0&&next<count){
                        // These getters only read the existing path and native
                        // body width; they do not ask the navigator for a path.
                        var endpoint=active.getNextEntityPos(body);
                        row.add("body_to_next_node",sweepSnapshot(body.position(),endpoint));
                        row.add("previous_to_next_node",sweepSnapshot(active.getEntityPosAtNode(body,Math.max(0,next-1)),endpoint));
                        if(body.position().distanceToSqr(endpoint)<=16)nextSweep=body.getBoundingBox().expandTowards(endpoint.subtract(body.position()));
                    }
                }
                var nearby=new JsonArray();var feet=body.blockPosition();
                for(int dy=-1;dy<=2;dy++)for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++)
                    nearby.add(blockSnapshot(feet.offset(dx,dy,dz),nextSweep));
                row.add("nearby_loaded_blocks",nearby);row.addProperty("nearby_block_limit",100);
                row.add("construction_intent",intentSnapshot());
                var file=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                        .resolve("development-journey-evidence/"+(doorway?"upper-trim-north-doorway-failure.json":"upper-trim-walk-failure.json"));
                var encoded=new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n";
                var bytes=encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>256*1024)throw new java.io.IOException("Bounded upper-trim observation exceeded 256 KiB");
                java.nio.file.Files.createDirectories(file.getParent());
                java.nio.file.Files.write(file,bytes,java.nio.file.StandardOpenOption.CREATE_NEW);
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_UPPER_TRIM_FAILURE_SNAPSHOT {}",file);
            }catch(java.io.IOException|RuntimeException|LinkageError observationFailure){
                // An unavailable observation must not replace, soften or
                // extend the original gameplay-budget failure.
                com.mojang.logging.LogUtils.getLogger().warn("HG_NATIVE_UPPER_TRIM_FAILURE_SNAPSHOT_UNAVAILABLE {}",observationFailure.toString());
            }
        }
        private JsonObject sweepSnapshot(Vec3 from,Vec3 to){
            var row=new JsonObject();row.add("from",vectorSnapshot(from));row.add("to",vectorSnapshot(to));
            boolean bounded=from.distanceToSqr(to)<=16&&body.position().distanceToSqr(from)<=16;
            row.addProperty("within_four_block_bounds",bounded);if(!bounded)return row;
            var origin=body.getBoundingBox().move(from.subtract(body.position()));var destination=origin.move(to.subtract(from));
            var swept=origin.expandTowards(to.subtract(from));row.add("origin_box",boxSnapshot(origin));row.add("destination_box",boxSnapshot(destination));
            row.add("swept_box",boxSnapshot(swept));row.addProperty("sweep_is_axis_aligned_union",true);
            boolean loaded=loadedSnapshotBounds(swept);row.addProperty("full_chunks_loaded",loaded);
            if(loaded){
                row.addProperty("origin_no_collision",level.noCollision(body,origin));row.addProperty("destination_no_collision",level.noCollision(body,destination));
                row.addProperty("swept_no_collision",level.noCollision(body,swept));row.addProperty("swept_contains_liquid",level.containsAnyLiquid(swept));
            }
            return row;
        }
        private JsonObject blockSnapshot(BlockPos position,net.minecraft.world.phys.AABB nextSweep){
            var row=new JsonObject();row.addProperty("position",position.toString());
            var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
            row.addProperty("loaded",chunk!=null);if(chunk==null)return row;
            var block=chunk.getBlockState(position);row.addProperty("state",block.toString());
            boolean shapeLoaded=loadedSnapshotBounds(new net.minecraft.world.phys.AABB(position));
            row.addProperty("shape_neighbour_chunks_loaded",shapeLoaded);if(!shapeLoaded)return row;
            var parts=block.getCollisionShape(level,position,net.minecraft.world.phys.shapes.CollisionContext.of(body)).toAabbs();
            var shapes=new JsonArray();boolean touchesBody=false,touchesSweep=false;
            for(int i=0;i<Math.min(16,parts.size());i++){
                var shape=parts.get(i).move(position);shapes.add(boxSnapshot(shape));
                touchesBody|=shape.intersects(body.getBoundingBox());touchesSweep|=nextSweep!=null&&shape.intersects(nextSweep);
            }
            row.add("world_collision_boxes",shapes);row.addProperty("all_shape_boxes_recorded",parts.size()<=16);
            row.addProperty("recorded_shape_intersects_body",touchesBody);row.addProperty("recorded_shape_intersects_next_sweep",touchesSweep);
            return row;
        }
        private boolean loadedSnapshotBounds(net.minecraft.world.phys.AABB box){
            if(!Double.isFinite(box.minX)||!Double.isFinite(box.maxX)||!Double.isFinite(box.minZ)||!Double.isFinite(box.maxZ)
                    ||box.maxX-box.minX>10||box.maxZ-box.minZ>10)return false;
            int minX=Math.floorDiv((int)Math.floor(box.minX)-1,16),maxX=Math.floorDiv((int)Math.floor(box.maxX)+1,16);
            int minZ=Math.floorDiv((int)Math.floor(box.minZ)-1,16),maxZ=Math.floorDiv((int)Math.floor(box.maxZ)+1,16);
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;
            return true;
        }
        private JsonObject intentSnapshot(){
            var row=new JsonObject();
            try{
                // current() can discard a mismatched intent. Inspect the
                // already existing map directly to avoid that mutation.
                var owner=Class.forName("com.huntersandgates.citylife.DevelopmentFloorApproach",false,CityDevelopment.class.getClassLoader());
                var field=owner.getDeclaredField("INTENTS");field.setAccessible(true);
                var intent=((java.util.Map<?,?>)field.get(null)).get(body);row.addProperty("present",intent!=null);if(intent==null)return row;
                row.addProperty("identity",System.identityHashCode(intent));row.addProperty("same_project",observedField(intent,"project")==project);
                row.addProperty("same_facility",target.equals(observedField(intent,"facility")));row.addProperty("work",String.valueOf(observedField(intent,"work")));
                row.addProperty("final_destination",String.valueOf(observedField(intent,"finalDestination")));
                row.addProperty("selected",((Number)observedField(intent,"selected")).intValue());row.addProperty("retired",((Number)observedField(intent,"retired")).intValue());
                row.addProperty("rebuild",(Boolean)observedField(intent,"rebuild"));
                var route=(List<?>)observedField(intent,"route");var points=new JsonArray();
                for(int i=0;i<Math.min(64,route.size());i++)points.add(String.valueOf(route.get(i)));
                row.add("route",points);row.addProperty("route_size",route.size());row.addProperty("all_route_points_recorded",route.size()<=64);
                row.addProperty("installed_destination",String.valueOf(observedField(intent,"installedDestination")));
                var installed=(net.minecraft.world.level.pathfinder.Path)observedField(intent,"installedPath");
                row.add("installed_path",pathSnapshot(installed));row.addProperty("installed_is_active",installed!=null&&installed==body.getNavigation().getPath());
            }catch(ReflectiveOperationException|RuntimeException unavailable){row.addProperty("read_error",unavailable.toString());}
            return row;
        }
        private static Object observedField(Object owner,String name)throws ReflectiveOperationException{
            for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass())try{
                var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(owner);
            }catch(NoSuchFieldException next){/* Inspect only the original declaring superclass. */}
            throw new NoSuchFieldException(name);
        }
        private static JsonArray vectorSnapshot(Vec3 vector){
            var values=new JsonArray();values.add(vector.x);values.add(vector.y);values.add(vector.z);return values;
        }
        private static JsonArray boxSnapshot(net.minecraft.world.phys.AABB box){
            var values=new JsonArray();values.add(box.minX);values.add(box.minY);values.add(box.minZ);
            values.add(box.maxX);values.add(box.maxY);values.add(box.maxZ);return values;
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
            if(project.cursor()<last)return;
            helper.assertTrue(project.cursor()==last&&body.position().distanceToSqr(initial)>16,"Native navigation actually carries the engineer away from the entrance through every original upper trim placement");
            for(var step:steps.subList(first,last))for(var cell:step.cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"Every original upper trim cell exists after actual attended movement");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,"Local trim completion cannot certify the whole building or an inter-facility commute");
            close();helper.succeed();
        }
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            if(observer!=null)observer.close();fixture.close();
        }
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,Direction.NORTH,template,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
