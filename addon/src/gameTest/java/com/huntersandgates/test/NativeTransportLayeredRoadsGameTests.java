package com.huntersandgates.test;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadSurfacePalette;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import net.minecraft.nbt.NbtOps;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual registered Roads blocks, normal gravity, native wheels/navigation and exact fixture cleanup. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportLayeredRoadsGameTests {
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_layered_roads_materials")
    public static void layeredRoadsAllSixteenNativeShapesAndSaveStatesPreserveTheirHeight(GameTestHelper h) throws Exception {
        var palette=RoadSurfacePalette.roadsLayered();var base=palette.surface(new RoadConstructionPlan.Column(144,2,false,false),0,0);
        var layers=(IntegerProperty)base.getBlock().getStateDefinition().getProperty("layers");
        for(int n=1;n<=16;n++){
            var state=base.setValue(layers,n);var shape=state.getCollisionShape(h.getLevel(),BlockPos.ZERO);
            h.assertTrue(Math.abs(shape.max(net.minecraft.core.Direction.Axis.Y)-n/16.0)<1e-9,"Every original native layer has its real matching collision height");
            var saved=BlockState.CODEC.encodeStart(NbtOps.INSTANCE,state).getOrThrow();
            h.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE,saved).getOrThrow().equals(state),"Actual native block-state NBT retains every distinct layer");
        }
        var plan=plan(940032,960000);var proto=RoadFurnitureGameTests.chunk(h.getLevel(),new ChunkPos(940064>>4,960000>>4));
        RoadConstruction.build(proto,plan,palette);int halves=0,full=0;
        for(int x=proto.getPos().getMinBlockX();x<=proto.getPos().getMaxBlockX();x++)for(int z=proto.getPos().getMinBlockZ();z<=proto.getPos().getMaxBlockZ();z++){
            var column=plan.surface(x,z).orElse(null);if(column==null||column.shoulder())continue;
            var at=new BlockPos(x,column.floorY(),z);var state=proto.getBlockState(at);
            h.assertTrue(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("roads:asphalt")&&RoadConstruction.traversableColumn(proto,x,z,column),"The production kernel places original native asphalt at its exact unchanged grade");
            if(column.slab())halves++;else full++;
        }
        h.assertTrue(halves>0&&full>0,"The actual production course exercises both native eight- and sixteen-layer states");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=8000,batch="huntersgates_layered_roads_taxi")
    public static void layeredRoadsNativeTaxiClimbsDescendsAndBrakesOnProductionGrades(GameTestHelper h)throws Exception{car(h,941056,"huntersgates:city_taxi",false,false);}
    @GameTest(template="empty",timeoutTicks=8000,batch="huntersgates_layered_roads_bus")
    public static void layeredRoadsNativeBusCarriesTheSameNpcAcrossProductionGrades(GameTestHelper h)throws Exception{car(h,942080,"huntersgates:city_bus",false,true);}
    @GameTest(template="empty",timeoutTicks=8000,batch="huntersgates_layered_roads_fine_car")
    public static void layeredRoadsNativeTaxiHandlesAllSixteenLayerHeightsWithoutRelocation(GameTestHelper h)throws Exception{car(h,943104,"huntersgates:city_taxi",true,false);}
    @GameTest(template="empty",timeoutTicks=8000,batch="huntersgates_layered_roads_npc")
    public static void layeredRoadsNativeVillagerWalksUpAndDownAllSixteenLayers(GameTestHelper h)throws Exception{walk(h,944128,false);}
    @GameTest(template="empty",timeoutTicks=8000,batch="huntersgates_layered_roads_blocked_npc")
    public static void layeredRoadsNativeVillagerCannotCrossARealBlockedRoadThenResumes(GameTestHelper h)throws Exception{walk(h,945152,true);}

    /** Physical kernel controls only; provider admission and original generated
     * markings are exercised separately by NativeStreetNavigationProof. */
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_layered_roads_materials")
    public static void selectedStreetMarkingsKeepTheOriginalPhysicalDenials(GameTestHelper h){
        var level=h.getLevel();var floor=h.absolutePos(new BlockPos(1,2,1));
        var chunk=level.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4);
        h.assertTrue(chunk!=null,"Physical controls use the already loaded native test chunk");
        Map<BlockPos,BlockState> original=new LinkedHashMap<>();
        java.util.function.Predicate<BlockState> markings=state->state.is(Blocks.QUARTZ_BLOCK);
        java.util.function.Supplier<NativeStreetStrip.Column> inspect=()->NativeProviderStreetObservation.inspectColumn(
                chunk,floor.getX(),floor.getZ(),floor.getY(),markings);
        try{
            for(int dy=-5;dy<=4+RoadConstructionPlan.CLEARANCE;dy++){
                var at=floor.offset(0,dy,0);original.put(at,level.getBlockState(at));level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            }
            level.setBlock(floor.below(),Blocks.STONE.defaultBlockState(),2);
            level.setBlock(floor,Blocks.QUARTZ_BLOCK.defaultBlockState(),2);
            h.assertTrue(inspect.get().reason()==NativeStreetStrip.Reason.CLEAR
                    &&inspect.get().surface16()==(floor.getY()+1)*16,
                    "An explicitly selected original full-block marking retains its actual collision height");
            h.assertTrue(NativeProviderStreetObservation.inspectColumn(chunk,floor.getX(),floor.getZ(),floor.getY()).reason()
                    !=NativeStreetStrip.Reason.CLEAR,"The legacy material API remains asphalt-only");
            level.setBlock(floor,Blocks.STONE_SLAB.defaultBlockState(),2);
            h.assertTrue(inspect.get().reason()==NativeStreetStrip.Reason.NO_PAVEMENT,
                    "A nonselected native sidewalk slab cannot become pavement through the wider API");
            level.setBlock(floor,Blocks.QUARTZ_BLOCK.defaultBlockState(),2);
            level.setBlock(floor.above(),Blocks.CHEST.defaultBlockState(),2);
            h.assertTrue(inspect.get().reason()==NativeStreetStrip.Reason.OBSTRUCTED
                    &&level.getBlockState(floor.above()).is(Blocks.CHEST),"Selected markings still deny and preserve inventory headroom obstructions");
            level.setBlock(floor.above(),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(floor.below(),Blocks.AIR.defaultBlockState(),2);
            h.assertTrue(inspect.get().reason()==NativeStreetStrip.Reason.UNSUPPORTED,"Selected markings still require actual solid support");
            level.setBlock(floor.below(),Blocks.STONE.defaultBlockState(),2);
            var topSlab=Blocks.STONE_SLAB.defaultBlockState().setValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE,
                    net.minecraft.world.level.block.state.properties.SlabType.TOP);
            for(var state:List.of(topSlab,Blocks.CHEST.defaultBlockState(),Blocks.WATER.defaultBlockState())){
                level.setBlock(floor,state,2);
                h.assertTrue(NativeProviderStreetObservation.inspectColumn(chunk,floor.getX(),floor.getZ(),floor.getY(),
                        candidate->candidate.is(state.getBlock())).reason()==NativeStreetStrip.Reason.UNSUPPORTED,
                        "Even a selected material cannot bypass bottom-supported shape, inventory or fluid checks");
            }
        }finally{original.forEach((at,state)->level.setBlock(at,state,2));}
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_layered_roads_damage")
    public static void layeredRoadsActualPavementDamageAndInventoryObstaclesStillBlockTraffic(GameTestHelper h)throws Exception{
        var scene=new Scene(h,946176,false);try{
            int x=scene.x+40,z=scene.z+2;var column=scene.plan.surface(x,z).orElseThrow();var point=new Vec3(x+.5,column.surfaceY(),z+.5);
            h.assertTrue(AutomobilityAdapter.clearRoad(scene.level,scene.plan,point,2.5,3),"Actual newly paved native asphalt has production drive clearance");
            var floor=new BlockPos(x,column.floorY(),z);var top=floor.above();var beforeTop=scene.level.getBlockState(top);var beforeFloor=scene.level.getBlockState(floor);
            var loaded=scene.level.getChunkSource().getChunkNow(x>>4,z>>4);
            h.assertTrue(loaded!=null,"Native observation uses an already loaded road chunk");
            var measured=NativeProviderStreetObservation.inspectColumn(loaded,x,z,column.floorY());
            h.assertTrue(measured.reason()==NativeStreetStrip.Reason.CLEAR
                    && measured.surface16()==Math.round(column.surfaceY()*16),"Native street observation uses actual asphalt collision elevation");
            var corners=List.of(new NativeStreetStrip.Point(x-4,z),new NativeStreetStrip.Point(x,z),new NativeStreetStrip.Point(x+4,z));
            NativeStreetStrip.Reader reader=(xx,zz)->{
                var c=scene.plan.surface(xx,zz).orElseThrow();
                return NativeProviderStreetObservation.inspectColumn(scene.level.getChunkSource().getChunkNow(xx>>4,zz>>4),xx,zz,c.floorY());
            };
            var connected=NativeStreetCorridor.inspect(corners,1,reader);
            h.assertTrue(connected.clear()&&connected.distance()==8&&connected.centerline().size()==9,
                    "Both connected segments expose a continuous measured native asphalt profile");
            scene.set(top,Blocks.CHEST.defaultBlockState());
            var interrupted=NativeStreetCorridor.inspect(corners,1,reader);
            h.assertTrue(!interrupted.clear()&&interrupted.failure().reason()==NativeStreetStrip.Reason.OBSTRUCTED
                    &&interrupted.centerline().isEmpty()&&interrupted.footprint().isEmpty(),
                    "A real obstruction invalidates the whole corridor, not just a partial route");
            h.assertTrue(NativeProviderStreetObservation.inspectColumn(loaded,x,z,column.floorY()).reason()==NativeStreetStrip.Reason.OBSTRUCTED,
                    "Native provider street inspection does not accept an inventory obstruction");
            for(int n=0;n<3;n++)h.assertTrue(!AutomobilityAdapter.clearRoad(scene.level,scene.plan,point,2.5,3)&&scene.level.getBlockState(top).is(Blocks.CHEST),"Observing an actual inventory obstacle denies traffic without repairing/removing it");
            scene.set(top,beforeTop);scene.set(floor,Blocks.AIR.defaultBlockState());
            h.assertTrue(!AutomobilityAdapter.clearRoad(scene.level,scene.plan,point,2.5,3)&&scene.level.getBlockState(floor).isAir(),"Missing native asphalt denies traffic and remains missing");
            h.assertTrue(NativeProviderStreetObservation.inspectColumn(loaded,x,z,column.floorY()).reason()==NativeStreetStrip.Reason.NO_PAVEMENT,
                    "Native provider street inspection does not repair or accept missing pavement");
            h.assertTrue(NativeStreetCorridor.inspect(corners,1,reader).failure().reason()==NativeStreetStrip.Reason.NO_PAVEMENT,
                    "A missing original asphalt column also invalidates the connected corridor");
            scene.set(floor,beforeFloor);
            h.assertTrue(NativeProviderStreetObservation.inspectColumn(loaded,x,z,column.floorY()).equals(measured),
                    "Only exact physical restoration restores the original observation");
            h.assertTrue(NativeStreetCorridor.inspect(corners,1,reader).equals(connected),
                    "The complete measured corridor returns only after exact physical restoration");
            h.assertTrue(AutomobilityAdapter.clearRoad(scene.level,scene.plan,point,2.5,3),"Only restoring the exact native fixture block restores valid drive clearance");h.succeed();
        }finally{scene.close();}
    }

    private static RoadConstructionPlan plan(int x,int z)throws Exception{
        var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(x,z),144),new RoadConstructionPlan.Vertex(new Point(x+64,z),152),new RoadConstructionPlan.Vertex(new Point(x+128,z),144),new RoadConstructionPlan.Vertex(new Point(x+160,z),144));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),List.of(),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1),new RoadConstructionPlan.Span(1,2),new RoadConstructionPlan.Span(2,3)),"d".repeat(64));
        var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);return constructor.newInstance(snapshot);
    }
    private static void car(GameTestHelper h,int x,String frame,boolean fine,boolean passenger)throws Exception{
        var scene=new Scene(h,x,fine);var level=h.getLevel();var path=new RoadVehicleRoute(scene.plan).route(new Point(x,scene.z),new Point(x+160,scene.z)).orElseThrow();
        AutomobileEntity[] body={null};Villager[] rider={null};int[] ticks={0},preparation={0},parked={0};long preparationStarted=System.nanoTime();double[] progress={2},travel={0},highest={72};Vec3[] previous={null};boolean[] finished={false};
        h.onEachTick(()->{
            if(finished[0])return;
            try{
                if(body[0]==null){
                    if(++preparation[0]>6000||System.nanoTime()-preparationStarted>30_000_000_000L)h.fail("Roads course preparation did not settle: "+scene.readyChunks()+"/"+scene.chunks.size()+" entity-ticking chunks after "+preparation[0]+" native ticks");
                    if(!scene.ticking())return;
                    var start=path.sample(2,2);body[0]=AutomobilityAdapter.create(level,UUID.randomUUID(),frame,new Vec3(start.x(),scene.height(start.x()),start.z()),-90,true);
                    h.assertTrue(level.addFreshEntity(body[0]),"One original native automobile joins the loaded actual Roads course");scene.bodies.add(body[0]);previous[0]=body[0].position();
                    if(passenger){rider[0]=scene.villager(body[0].position());h.assertTrue(rider[0].startRiding(body[0],true),"A real native civilian boards the actual native bus");}return;
                }
                if(++ticks[0]>=1750)h.fail("Layered native vehicle incomplete after ready-course admission: frame="+frame+" fine="+fine+" progress="+progress[0]+" position="+body[0].position());
                var auto=body[0];h.assertTrue(level.getEntity(auto.getUUID())==auto&&!auto.isRemoved(),"The same native automobile owns the continuous trip");
                double moved=auto.position().distanceTo(previous[0]);h.assertTrue(moved<2,"Native wheel motion cannot be replaced by relocation");travel[0]+=moved;previous[0]=auto.position();highest[0]=Math.max(highest[0],auto.getY());
                progress[0]=path.project(auto.getX(),auto.getZ(),progress[0]);boolean stopping=progress[0]>=path.distance()-AutomobilityAdapter.parkingApproach(auto);
                var target=RoadTrafficServer.lookAhead(path,progress[0],auto);var point=new Vec3(target.x(),fine?scene.height(target.x()):target.y(),target.z());
                if(stopping){AutomobilityAdapter.halt(auto);if(Math.abs(auto.getHSpeed())<.02)parked[0]++;}
                else AutomobilityAdapter.steer(auto,point,!fine&&!AutomobilityAdapter.clearRoad(level,scene.plan,point,Math.max(2.5,auto.getBbWidth()),Math.max(3,auto.getBbHeight())));
                if(passenger)h.assertTrue(rider[0].isAlive()&&rider[0].getVehicle()==auto,"The same real NPC remains aboard through native suspension and grades");
                if(parked[0]>=20){
                    h.assertTrue(travel[0]>140&&highest[0]>=75.5&&auto.getY()<73&&Math.abs(auto.getHSpeed())<.02,"Actual native wheel travel climbs the crest, descends and brakes");
                    report(level,frame+(fine?"-sixteenth":"-kernel"),Map.of("preparation_ticks",preparation[0],"ticks",ticks[0],"travelled",travel[0],"highest_y",highest[0],"final_y",auto.getY(),"final_speed",auto.getHSpeed(),"final_position",List.of(auto.getX(),auto.getY(),auto.getZ()),"vehicle_uuid",auto.getUUID().toString(),"passenger",passenger,"policy",fine?"native sixteen-layer physics fixture":RoadSurfacePalette.ROADS_POLICY));
                    finished[0]=true;scene.close();h.succeed();
                }
            }catch(RuntimeException|Error error){finished[0]=true;scene.close();throw error;}
        });
    }
    private static void walk(GameTestHelper h,int x,boolean blocked)throws Exception{
        var scene=new Scene(h,x,true);var level=h.getLevel();Villager[] npc={null};int[] ticks={0},preparation={0},blockedTicks={0};long preparationStarted=System.nanoTime();double[] highest={72},travel={0};Vec3[] previous={null};boolean[] finished={false},opened={!blocked};int wall=x+48;Map<BlockPos,BlockState> wallBefore=new LinkedHashMap<>();
        if(blocked)for(int xx=wall;xx<wall+2;xx++)for(int z=scene.z-6;z<=scene.z+6;z++)for(int y=74;y<=79;y++){var position=new BlockPos(xx,y,z);wallBefore.put(position,level.getBlockState(position));scene.set(position,Blocks.STONE.defaultBlockState());}
        h.onEachTick(()->{
            if(finished[0])return;
            try{
                if(npc[0]==null){if(++preparation[0]>6000||System.nanoTime()-preparationStarted>30_000_000_000L)h.fail("Roads NPC course preparation did not settle: "+scene.readyChunks()+"/"+scene.chunks.size()+" entity-ticking chunks after "+preparation[0]+" native ticks");if(!scene.ticking())return;double start=x+(blocked?44.5:2.5);npc[0]=scene.villager(new Vec3(start,scene.height(start),scene.z+.5));previous[0]=npc[0].position();return;}
                if(++ticks[0]>=1950)h.fail("Layered native NPC incomplete after ready-course admission: blocked="+blocked+" position="+npc[0].position()+" navigationDone="+npc[0].getNavigation().isDone());
                var actor=npc[0];h.assertTrue(!actor.isNoAi()&&!actor.isNoGravity()&&actor.isAlive()&&level.getEntity(actor.getUUID())==actor,"The same initialized native villager keeps ordinary AI and gravity");
                double moved=actor.position().distanceTo(previous[0]);h.assertTrue(moved<1.5,"NPC walking remains actual native movement");travel[0]+=moved;previous[0]=actor.position();highest[0]=Math.max(highest[0],actor.getY());
                if(blocked&&!opened[0]){
                    h.assertTrue(actor.getX()<wall,"Native pathfinding cannot pass through the real full-width wall");
                    if(++blockedTicks[0]>=60){wallBefore.forEach(scene::set);opened[0]=true;}
                }
                if(ticks[0]%10==0){double target=Math.min(x+148.5,actor.getX()+14);
                    actor.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(new Vec3(target,scene.height(target),scene.z+.5),.8F,0));}
                if(actor.getX()>=x+146&&opened[0]){
                    h.assertTrue(travel[0]>(blocked?95:135)&&highest[0]>=75.5&&actor.getY()<73,"Native NPC navigation climbs and descends the actual Roads surface");
                    report(level,blocked?"villager-blocked-resume":"villager-sixteenth",Map.of("preparation_ticks",preparation[0],"ticks",ticks[0],"travelled",travel[0],"highest_y",highest[0],"blocked_observation_ticks",blockedTicks[0],"no_ai",actor.isNoAi(),"no_gravity",actor.isNoGravity(),"final_position",List.of(actor.getX(),actor.getY(),actor.getZ()),"npc_uuid",actor.getUUID().toString()));
                    finished[0]=true;scene.close();h.succeed();
                }
            }catch(RuntimeException|Error error){finished[0]=true;scene.close();throw error;}
        });
    }
    private static void report(ServerLevel level,String kind,Map<String,Object> facts){
        try{var p=level.getServer().getServerDirectory().resolve("road-evidence/layered-"+kind.replace(':','-')+".json");java.nio.file.Files.createDirectories(p.getParent());var record=new LinkedHashMap<String,Object>(facts);record.put("schema",1);record.put("status","passed");record.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));record.put("scope","Native physical handling/navigation on a constructed Roads course; not whole-city autonomous transport acceptance");java.nio.file.Files.writeString(p,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(record));}
        catch(java.io.IOException error){throw new IllegalStateException(error);}
    }
    private static final class Scene {
        final ServerLevel level;final RoadConstructionPlan plan;final int x,z=960000;final boolean fine;
        final List<ChunkPos> owned=new ArrayList<>(),chunks=new ArrayList<>();final List<Entity>bodies=new ArrayList<>();final Map<BlockPos,BlockState> before=new LinkedHashMap<>();final Map<ChunkPos,String> proofs=new LinkedHashMap<>();boolean closed;
        Scene(GameTestHelper h,int x,boolean fine)throws Exception{
            level=h.getLevel();this.x=x;this.fine=fine;plan=plan(x,z);var palette=RoadSurfacePalette.roadsLayered();
            h.testInfo.addListener(new GameTestListener(){public void testStructureLoaded(GameTestInfo i){}public void testPassed(GameTestInfo i,GameTestRunner r){close();}public void testFailed(GameTestInfo i,GameTestRunner r){close();}public void testAddedForRerun(GameTestInfo o,GameTestInfo n,GameTestRunner r){close();}});
            try{
                for(int cx=(x-16)>>4;cx<=(x+176)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+16)>>4;cz++){
                    var pos=new ChunkPos(cx,cz);chunks.add(pos);if(!level.getForcedChunks().contains(pos.toLong())){level.setChunkForced(cx,cz,true);owned.add(pos);}
                    var proto=RoadFurnitureGameTests.chunk(level,pos);RoadConstruction.build(proto,plan,palette);var live=level.getChunk(cx,cz);proofs.put(pos,live.hasData(RoadConstructionServer.CHUNK_PROOF)?live.getData(RoadConstructionServer.CHUNK_PROOF):null);
                    if(!fine)live.setData(RoadConstructionServer.CHUNK_PROOF,plan.fingerprint());
                    for(int xx=pos.getMinBlockX();xx<=pos.getMaxBlockX();xx++)for(int zz=pos.getMinBlockZ();zz<=pos.getMaxBlockZ();zz++)if(plan.surface(xx,zz).isPresent()){
                        for(int y=70;y<=85;y++)set(new BlockPos(xx,y,zz),proto.getBlockState(new BlockPos(xx,y,zz)));
                        if(fine&&Math.abs(zz-z)<=6){double top=height(xx+.5);int floor=(int)Math.floor(top-1e-7);int n=(int)Math.round((top-floor)*16);var base=palette.surface(new RoadConstructionPlan.Column(144,2,false,false),xx,zz);var property=(IntegerProperty)base.getBlock().getStateDefinition().getProperty("layers");
                            for(int y=70;y<=85;y++)set(new BlockPos(xx,y,zz),y<floor?Blocks.STONE.defaultBlockState():y==floor?base.setValue(property,n):Blocks.AIR.defaultBlockState());}
                        if(Math.abs(zz-z)==7)for(int y=72;y<=79;y++)set(new BlockPos(xx,y,zz),Blocks.GLASS.defaultBlockState());
                    }
                }
            }catch(Exception|Error error){close();throw error;}
        }
        double height(double worldX){double d=Math.clamp(Math.floor(worldX)-x,0,160);if(!fine)return plan.surface((int)Math.floor(worldX),z).orElseThrow().surfaceY();return 72+Math.max(0,Math.min(d,128-d))/16.0;}
        long readyChunks(){return chunks.stream().filter(c->level.areEntitiesLoaded(c.toLong())&&level.isPositionEntityTicking(c.getMiddleBlockPosition(74))).count();}
        boolean ticking(){return chunks.stream().allMatch(c->level.areEntitiesLoaded(c.toLong())&&level.isPositionEntityTicking(c.getMiddleBlockPosition(74)));}
        void set(BlockPos position,BlockState state){var p=position.immutable();before.putIfAbsent(p,level.getBlockState(p));level.setBlock(p,state,2);}
        Villager villager(Vec3 position){var v=EntityType.VILLAGER.create(level);if(v==null)throw new IllegalStateException("Native villager unavailable");v.setPos(position);v.finalizeSpawn(level,level.getCurrentDifficultyAt(v.blockPosition()),MobSpawnType.COMMAND,null);v.setPersistenceRequired();if(!level.addFreshEntity(v))throw new IllegalStateException("Native villager admission failed");bodies.add(v);return v;}
        void close(){if(closed)return;closed=true;for(var body:bodies){body.stopRiding();if(body instanceof AutomobileEntity a)a.hitboxes.forEach(Entity::discard);body.discard();}before.forEach((p,s)->level.setBlock(p,s,2));proofs.forEach((p,s)->{var c=level.getChunkSource().getChunkNow(p.x,p.z);if(c!=null){if(s==null)c.removeData(RoadConstructionServer.CHUNK_PROOF);else c.setData(RoadConstructionServer.CHUNK_PROOF,s);}});for(var p:owned)level.setChunkForced(p.x,p.z,false);}
    }
}
