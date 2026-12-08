package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.Position;
import org.mtr.core.data.TransportMode;
import org.mtr.core.tool.Vector;

/** Native collision acceptance for the composed building and railway writers. Full generated networks have separate planning/journey tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRailInfrastructureGameTests {
    @GameTest(template="empty",timeoutTicks=200)
    public static void flatTrialGuidanceDetoursAroundRaisedDecorations(GameTestHelper helper){
        var world=new World();var terrain=chunk(helper,new ChunkPos(0,0),60);
        world.chunks.put(terrain.getPos().toLong(),terrain);
        for(int z=4;z<=11;z++)terrain.setBlockState(new BlockPos(7,61,z),Blocks.STONE_SLAB.defaultBlockState(),false);
        var start=new Vec3(3.5,61,8.5);var goal=new Vec3(12.5,61,8.5);
        java.util.function.Predicate<BlockPos> loaded=p->p.getX()>=0&&p.getX()<16&&p.getZ()>=0&&p.getZ()<16;
        var ordinary=BoardingApproachPath.find(world,loaded,start,goal,.6,1.8,state->true).orElseThrow();
        helper.assertTrue(ordinary.stream().anyMatch(p->p.y>61),"The ordinary shortest path exercises a real raised surface");
        var flat=BoardingApproachPath.findFlat(world,loaded,start,goal,.6,1.8,state->true).orElseThrow();
        helper.assertTrue(flat.stream().allMatch(p->p.y==61&&BoardingApproachPath.supported(world,loaded,p,.6,1.8)),
                "The flat caller receives an executable supported detour");
        for(int z=0;z<16;z++)terrain.setBlockState(new BlockPos(7,61,z),Blocks.STONE_SLAB.defaultBlockState(),false);
        helper.assertTrue(BoardingApproachPath.findFlat(world,loaded,start,goal,.6,1.8,state->true).isEmpty(),
                "Flat guidance cannot cross a raised barrier or leave loaded terrain");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=400)
    public static void nativeRailCurvesFollowRoadCrestsBeforeAnyChunkIsPublished(GameTestHelper helper)throws Exception {
        var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(0,0),144),
                new RoadConstructionPlan.Vertex(new Point(128,0),168),new RoadConstructionPlan.Vertex(new Point(256,0),144));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1),new RoadConstructionPlan.Span(1,2)),"d".repeat(64));
        var roadConstructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);roadConstructor.setAccessible(true);
        var roads=(RoadConstructionPlan)roadConstructor.newInstance(snapshot);
        var aBox=new InfrastructurePlan.Footprint(-47,-15,0,16);var bBox=new InfrastructurePlan.Footprint(256,-15,303,16);
        var a=new InfrastructurePlan.Facility("f/0/0/rail_station/0",new SiteKey(0,0),FacilityKind.RAIL_STATION,aBox,71,Direction.EAST,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.RAIL_STATION,aBox,71));
        var b=new InfrastructurePlan.Facility("f/1/0/rail_station/0",new SiteKey(1,0),FacilityKind.RAIL_STATION,bBox,71,Direction.WEST,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.RAIL_STATION,bBox,71));
        var facilityConstructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);facilityConstructor.setAccessible(true);
        var facilities=(InfrastructurePlan)facilityConstructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(a,b),List.of(),List.of());
        var rail=RailInfrastructurePlan.create(roads,facilities);
        helper.assertTrue(rail.omissions().isEmpty()&&rail.links().size()==1&&rail.links().getFirst().rails().size()>1,
                "A real native curve must climb the road crest while keeping both stations connected: "+rail.omissions());
        int checked=0;
        for(int cx=1;cx<16;cx++)for(int cz=-1;cz<=0;cz++){
            var position=new ChunkPos(cx,cz);var first=chunk(helper,position,63);var opposite=chunk(helper,position,63);var baseline=chunk(helper,position,63);
            RoadConstruction.build(baseline,roads);
            RoadConstruction.build(first,roads);RailInfrastructureGeneration.build(first,rail);
            RailInfrastructureGeneration.build(opposite,rail);RoadConstruction.build(opposite,roads);
            for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++)for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++){
                var road=roads.surface(x,z).orElse(null);if(road==null)continue;
                if(!road.shoulder())helper.assertTrue(RoadConstruction.traversableColumn(first,x,z,road)&&RoadConstruction.traversableColumn(opposite,x,z,road),
                        "A native rail curve makes a real driving lane impassable at "+x+","+z);
                for(int y=road.floorY();y<=road.floorY()+RoadConstructionPlan.CLEARANCE+2;y++){
                    var at=new BlockPos(x,y,z);checked++;
                    helper.assertTrue(first.getBlockState(at).equals(baseline.getBlockState(at))&&opposite.getBlockState(at).equals(baseline.getBlockState(at)),
                            "The admitted native curve changes the road surface, bridge guard or headroom in a construction order: "+at);
                }
            }
        }
        helper.assertTrue(checked>10000,"The grade regression must inspect the actual long crest and both road lanes");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=400)
    public static void railwayPiersBridgeCrossingLanesAndTurningApronsInEitherWriterOrder(GameTestHelper helper)throws Exception {
        var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(8,-32),144),new RoadConstructionPlan.Vertex(new Point(8,0),144),
                new RoadConstructionPlan.Vertex(new Point(48,0),144),new RoadConstructionPlan.Vertex(new Point(-16,-32),144),
                new RoadConstructionPlan.Vertex(new Point(-16,32),144));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1),new RoadConstructionPlan.Span(1,2),new RoadConstructionPlan.Span(3,4)),"d".repeat(64));
        var roadConstructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);roadConstructor.setAccessible(true);
        var roads=(RoadConstructionPlan)roadConstructor.newInstance(snapshot);
        var track=MtrNativeAdapter.straight(new Position(-48,84,-2),new Position(64,84,-2),TransportMode.TRAIN,false,false);
        List<Vector> samples=new ArrayList<>();for(double at=0;at<=track.railMath.getLength();at++)samples.add(track.railMath.getPosition(at,false));
        Map<String,RailInfrastructurePlan.Track> tracks=Map.of(track.getHexId(),new RailInfrastructurePlan.Track(track,List.copyOf(samples)));
        var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class,WaterwayPlan.class,AirApproachPlan.class,RoadConstructionPlan.class);constructor.setAccessible(true);
        var rail=(RailInfrastructurePlan)constructor.newInstance("e".repeat(64),List.of(),List.of(),List.of(),tracks,null,AirApproachPlan.empty(),roads);
        var original=(RailInfrastructurePlan)constructor.newInstance("f".repeat(64),List.of(),List.of(),List.of(),tracks,null,AirApproachPlan.empty(),null);
        int crossings=0,aprons=0,retainedPiers=0;
        for(int cz=-1;cz<=0;cz++)for(int cx=-2;cx<=3;cx++){
            var pos=new ChunkPos(cx,cz);var first=chunk(helper,pos,71);var opposite=chunk(helper,pos,71);
            RoadConstruction.build(first,roads);RailInfrastructureGeneration.build(first,rail);
            RailInfrastructureGeneration.build(opposite,rail);RoadConstruction.build(opposite,roads);
            for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++)for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++){
                var road=roads.surface(x,z).orElse(null);var column=rail.column(x,z).orElse(null);var old=original.column(x,z).orElse(null);
                if(road!=null){
                    for(int y=road.floorY()+1;y<=road.floorY()+RoadConstructionPlan.CLEARANCE;y++){
                        var at=new BlockPos(x,y,z);
                        helper.assertTrue(first.getBlockState(at).isAir()&&!rail.reserved(x,y,z),"An elevated rail pier obstructs reserved road headroom at "+at);
                    }
                    if(old!=null&&old.support()){
                        crossings++;if(x>=1&&x<8&&z>0&&z<=7)aprons++;
                        helper.assertTrue(column!=null&&!column.support()&&column.beam()
                                &&first.getBlockState(new BlockPos(x,column.y()-2,z)).is(Blocks.SMOOTH_STONE),
                                "A crossing must retain its overhead beam while spanning the road without a pier leg");
                    }
                }else if(column!=null&&column.support()){
                    retainedPiers++;helper.assertTrue(first.getBlockState(new BlockPos(x,72,z)).is(Blocks.SMOOTH_STONE),"Rail piers outside road reservations must still reach their real foundation");
                }
                for(int y=68;y<=91;y++)helper.assertTrue(first.getBlockState(new BlockPos(x,y,z)).equals(opposite.getBlockState(new BlockPos(x,y,z))),
                        "Road and rail writer order changes actual constructed blocks at "+x+","+y+","+z);
            }
        }
        helper.assertTrue(crossings>0&&aprons>0&&retainedPiers>0,"Fixture must cover a perpendicular road, its paved L-turn apron and remaining real piers: crossing="+crossings+", apron="+aprons+", retained="+retainedPiers);
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=1200)
    public static void realStationMetroAirportAndDockAccessReachesNativeBoardingInEveryFacing(GameTestHelper helper)throws Exception{
        for(var kind:List.of(FacilityKind.RAIL_STATION,FacilityKind.METRO_STATION,FacilityKind.AIRPORT,FacilityKind.PORT))for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST))for(int runway:kind==FacilityKind.AIRPORT?new int[]{1,-1}:new int[]{1}){
            var f=facility(kind,facing,kind==FacilityKind.PORT?63:71);var facilities=facilities(f);var rail=rail(f,runway);var world=new World();
            int extra=kind==FacilityKind.PORT?1:0;
            for(int z=-extra;z<kind.depth()/16+extra;z++)for(int x=-extra;x<kind.width()/16+extra;x++){
                var chunk=chunk(helper,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,facilities);RailInfrastructureGeneration.build(chunk,rail);world.chunks.put(chunk.getPos().toLong(),chunk);
            }
            var boarding=rail.stops().getFirst().boarding();
            helper.assertTrue(canStand(world,f.entrance()),"Combined station writer blocks the ground entrance: "+kind+" "+facing);
            helper.assertTrue(canStand(world,boarding),"Native boarding point has no usable floor or headroom: "+kind+" "+facing+" "+boarding);
            helper.assertTrue(world.getBlockState(boarding.below()).getBlock() instanceof org.mtr.block.PlatformHelper,
                    "The real native door detector requires platform material below boarding: "+kind+" "+facing);
            var reached=walk(world,f);
            helper.assertTrue(reached.contains(boarding),"Actual stairs fail to connect entrance to the native boarding point: "+kind+" "+facing+" reached="+reached.size());
            helper.assertTrue(world.getBlockState(f.terminal()).is(Blocks.LECTERN),"Combined construction lacks its operational terminal: "+kind+" "+facing+" "+f.terminal()+" = "+world.getBlockState(f.terminal()));
        }helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=1200)
    public static void originalLightRailDoorsReachBothPlatformSidesInEveryFacing(GameTestHelper helper)throws Exception{
        // Use the exact pinned operating model and its authored placement
        // definitions. The former positive-world-side platform fails this
        // regression when the original right-hand doorway faces the other side.
        var loader=org.mtr.MTR.class;
        com.google.gson.JsonObject model,properties,definitions;
        try(var stream=loader.getResourceAsStream("/assets/mtr/models/vehicle/light_rail.bbmodel")){
            helper.assertTrue(stream!=null,"Original light-rail model is unavailable");
            model=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        try(var stream=loader.getResourceAsStream("/assets/mtr/properties/vehicle/light_rail_3r.json")){
            helper.assertTrue(stream!=null,"Original three-door light-rail properties are unavailable");
            properties=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        try(var stream=loader.getResourceAsStream("/assets/mtr/properties/definition/light_rail_rht.json")){
            helper.assertTrue(stream!=null,"Original right-hand door placement is unavailable");
            definitions=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        Set<String> doorElements=new HashSet<>();
        for(var entry:model.getAsJsonArray("outliner"))if(entry.isJsonObject()&&entry.getAsJsonObject().get("name").getAsString().equals("doorway"))
            entry.getAsJsonObject().getAsJsonArray("children").forEach(child->doorElements.add(child.getAsString()));
        var offsets=new ArrayList<Double>();
        for(var definition:definitions.getAsJsonArray("positionDefinitions"))if(definition.getAsJsonObject().get("name").getAsString().equals("door"))
            for(var at:definition.getAsJsonObject().getAsJsonArray("positions"))offsets.add(at.getAsJsonObject().get("z").getAsDouble()/16);
        var doors=new ArrayList<AABB>();double yOffset=properties.get("modelYOffset").getAsDouble();
        for(var entry:model.getAsJsonArray("elements")){
            var element=entry.getAsJsonObject();if(!doorElements.contains(element.get("uuid").getAsString()))continue;
            var from=element.getAsJsonArray("from");var to=element.getAsJsonArray("to");
            for(double z:offsets)doors.add(new AABB(from.get(0).getAsDouble()/16,from.get(1).getAsDouble()/16+yOffset,-from.get(2).getAsDouble()/16-z,
                    to.get(0).getAsDouble()/16,to.get(1).getAsDouble()/16+yOffset,-to.get(2).getAsDouble()/16-z));
        }
        helper.assertTrue(doors.size()==3&&MtrNativeAdapter.car(TransportMode.TRAIN).getVehicleId().equals("light_rail_3r_rht"),"Proof must use all three actual original operating doorways");
        int checked=0;
        for(var kind:List.of(FacilityKind.RAIL_STATION,FacilityKind.METRO_STATION))for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            var f=facility(kind,facing,71);var facilities=facilities(f);var plan=rail(f);var world=new World();
            for(int z=0;z<kind.depth()/16;z++)for(int x=0;x<kind.width()/16;x++){
                var chunk=chunk(helper,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,facilities);RailInfrastructureGeneration.build(chunk,plan);world.chunks.put(chunk.getPos().toLong(),chunk);
            }
            var reached=walk(world,f);var stop=plan.stops().getFirst();var tangent=facing;double length=stop.track().railMath.getLength(),half=MtrNativeAdapter.car(TransportMode.TRAIN).getLength()/2;
            for(int travel:new int[]{-1,1}){
                var position=stop.track().railMath.getPosition(travel>0?length-half:half,false);
                var center=new Vec3(position.x(),position.y(),position.z());float yaw=(float)Math.atan2(-tangent.getStepX()*travel,-tangent.getStepZ()*travel);
                var normal=new Vec3(1,0,0).yRot(yaw);
                for(var box:doors){
                    var doorway=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2).yRot(yaw).add(center);
                    var approach=BlockPos.containing(doorway.add(normal.scale(.8)));
                    helper.assertTrue(reached.contains(approach)&&world.getBlockState(approach.below()).getBlock() instanceof org.mtr.block.PlatformHelper,
                            "Actual original train door has no reachable native platform: "+kind+" "+facing+" travel="+travel+" doorway="+doorway+" approach="+approach);
                    for(int sample=0;sample<=20;sample++)helper.assertTrue(supportedWithoutCollision(world,Vec3.atBottomCenterOf(approach).lerp(doorway,sample/20.0)),
                            "Passenger falls or hits construction at an original train door: "+kind+" "+facing+" travel="+travel);
                    helper.assertTrue(plan.reserved(approach.getX(),approach.getY()-1,approach.getZ()),"Opposite platform escapes its frozen reservation");checked++;
                }
                helper.assertTrue(world.getBlockState(BlockPos.containing(center)).isAir(),"Platform construction filled the native running corridor");
            }
        }
        helper.assertTrue(checked==48,"Proof must cover two station types, four facings, two stopping directions and three original doors");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=1200)
    public static void actualFerryDoorwaysHaveDryReachableQuaysAtBothNativeStoppingEnds(GameTestHelper helper)throws Exception{
        // Read the exact pinned original model, not a substitute boarding box.
        var doors=new ArrayList<AABB>();
        var loader=org.mtr.MTR.class;
        com.google.gson.JsonObject model,properties;
        try(var stream=loader.getResourceAsStream("/assets/mtr/models/vehicle/boat_medium.bbmodel")){
            helper.assertTrue(stream!=null,"The pinned original ferry model is unavailable");
            model=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        try(var stream=loader.getResourceAsStream("/assets/mtr/properties/vehicle/boat_medium.json")){
            helper.assertTrue(stream!=null,"The pinned original ferry model properties are unavailable");
            properties=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        double offset=properties.get("modelYOffset").getAsDouble();
        Set<String> doorwayElements=new HashSet<>();
        for(var entry:model.getAsJsonArray("outliner"))if(entry.isJsonObject()&&entry.getAsJsonObject().get("name").getAsString().startsWith("doorway_"))
            entry.getAsJsonObject().getAsJsonArray("children").forEach(child->doorwayElements.add(child.getAsString()));
        for(var entry:model.getAsJsonArray("elements")){
            var element=entry.getAsJsonObject();if(!doorwayElements.contains(element.get("uuid").getAsString()))continue;
            var from=element.getAsJsonArray("from");var to=element.getAsJsonArray("to");
            doors.add(new AABB(from.get(0).getAsDouble()/16,from.get(1).getAsDouble()/16+offset,-from.get(2).getAsDouble()/16,
                    to.get(0).getAsDouble()/16,to.get(1).getAsDouble()/16+offset,-to.get(2).getAsDouble()/16));
        }
        helper.assertTrue(doors.size()==2&&MtrNativeAdapter.car(TransportMode.BOAT).getVehicleId().equals("oak_boat_medium_two_level"),
                "The doorway proof must cover the original operating ferry and both native side doors");
        int checked=0;
        for(var kind:List.of(FacilityKind.PORT,FacilityKind.ISLAND_ESTATE))for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            if(kind==FacilityKind.ISLAND_ESTATE&&facing!=Direction.NORTH)continue; // Surveyed islands have one frozen canonical orientation.
            var f=facility(kind,facing,kind==FacilityKind.ISLAND_ESTATE?64:63);var facilities=facilities(f);var rail=rail(f);var world=new World();
            for(int z=-1;z<=kind.depth()/16;z++)for(int x=-1;x<=kind.width()/16;x++){
                var chunk=chunk(helper,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,facilities);RailInfrastructureGeneration.build(chunk,rail);world.chunks.put(chunk.getPos().toLong(),chunk);
            }
            var reached=walk(world,f);var stop=rail.stops().getFirst();var outward=facing.getOpposite();
            var tangent=outward.getAxis()==Direction.Axis.Z?Direction.EAST:Direction.SOUTH;
            double length=stop.track().railMath.getLength(),halfCar=MtrNativeAdapter.car(TransportMode.BOAT).getLength()/2;
            for(int travel:new int[]{-1,1}){
                // Native MTR stops its leading end at the end of the platform;
                // its real bogies place the car center half a car behind it.
                var nativeCenter=stop.track().railMath.getPosition(travel>0?length-halfCar:halfCar,false);
                var center=new Vec3(nativeCenter.x(),nativeCenter.y(),nativeCenter.z());
                float yaw=(float)Math.atan2(-tangent.getStepX()*travel,-tangent.getStepZ()*travel);
                Vec3 doorway=null;
                for(var box:doors){
                    var candidate=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2).yRot(yaw).add(center);
                    if((candidate.x-center.x)*outward.getStepX()+(candidate.z-center.z)*outward.getStepZ()<0)doorway=candidate;
                }
                helper.assertTrue(doorway!=null,"No original ferry doorway faces the shore");
                var approach=BlockPos.containing(doorway.x-outward.getStepX()*.8,doorway.y,doorway.z-outward.getStepZ()*.8);
                helper.assertTrue(reached.contains(approach)&&world.getBlockState(approach.below()).getBlock() instanceof org.mtr.block.PlatformHelper,
                        "The actual native ferry doorway lacks a reachable dry platform at "+kind+" "+facing+" travel="+travel+" door="+doorway+" approach="+approach);
                var start=Vec3.atBottomCenterOf(approach);
                for(int sample=0;sample<=20;sample++){
                    var at=start.lerp(doorway,sample/20.0);
                    helper.assertTrue(supportedWithoutCollision(world,at),"A passenger falls or hits a block while entering the original ferry door at "+at+" "+kind+" "+facing);
                }
                helper.assertTrue(rail.reserved(approach.getX(),approach.getY()-1,approach.getZ()),"The real quay head escapes its frozen native reservation");
                var hull=BlockPos.containing(center);
                helper.assertTrue(world.getBlockState(hull).isAir()&&world.getBlockState(hull.below()).is(Blocks.WATER),
                        "The physical quay filled the original boat's center water/air corridor");checked++;
            }
        }
        helper.assertTrue(checked==10,"The quay proof must cover four port facings and the surveyed island in both travel directions");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=1200)
    public static void actualA320DoorApproachesUseTheExistingStairsInBothNativeStoppingDirections(GameTestHelper helper)throws Exception{
        com.google.gson.JsonObject model,properties;
        try(var stream=org.mtr.MTR.class.getResourceAsStream("/assets/mtr/models/vehicle/a320.bbmodel")){
            helper.assertTrue(stream!=null,"The exact pinned A320 model is required");
            model=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        try(var stream=org.mtr.MTR.class.getResourceAsStream("/assets/mtr/properties/vehicle/a320.json")){
            helper.assertTrue(stream!=null,"The exact pinned A320 native properties are required");
            properties=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        Set<String> ids=new HashSet<>();
        for(var item:model.getAsJsonArray("outliner"))if(item.isJsonObject()&&item.getAsJsonObject().get("name").getAsString().startsWith("doorway_"))
            for(var child:item.getAsJsonObject().getAsJsonArray("children"))ids.add(child.getAsString());
        var doors=new ArrayList<AABB>();double offset=properties.get("modelYOffset").getAsDouble();
        for(var item:model.getAsJsonArray("elements")){
            var element=item.getAsJsonObject();if(!ids.contains(element.get("uuid").getAsString()))continue;
            var a=element.getAsJsonArray("from");var b=element.getAsJsonArray("to");
            doors.add(new AABB(a.get(0).getAsDouble()/16,a.get(1).getAsDouble()/16+offset,-a.get(2).getAsDouble()/16,
                    b.get(0).getAsDouble()/16,b.get(1).getAsDouble()/16+offset,-b.get(2).getAsDouble()/16));
        }
        helper.assertTrue(doors.size()==2,"Both actual original A320 side-door boxes are required");
        int checked=0,aroundTheStairs=0;
        for(int layout:new int[]{-1,1}){
            var f=facility(FacilityKind.AIRPORT,Direction.NORTH,71);var facilities=facilities(f);var plan=rail(f,layout);var world=new World();
            for(int z=0;z<f.kind().depth()/16;z++)for(int x=0;x<f.kind().width()/16;x++){
                var chunk=chunk(helper,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,facilities);RailInfrastructureGeneration.build(chunk,plan);world.chunks.put(chunk.getPos().toLong(),chunk);
            }
            var stop=plan.stops().getFirst();var start=Vec3.atBottomCenterOf(stop.boarding());double length=stop.track().railMath.getLength();
            // Native rail math supplies the actual platform axis; use its endpoint
            // difference to transform the original resource box in either direction.
            var first=stop.track().railMath.getPosition(0,false);var last=stop.track().railMath.getPosition(length,false);
            for(int travel:new int[]{-1,1}){
                double half=MtrNativeAdapter.car(TransportMode.AIRPLANE).getLength()/2;
                var nativeCenter=stop.track().railMath.getPosition(travel>0?length-half:half,false);
                var center=new Vec3(nativeCenter.x(),nativeCenter.y(),nativeCenter.z());
                float yaw=(float)Math.atan2(-(last.x()-first.x())*travel,-(last.z()-first.z())*travel);
                int usable=0;
                for(var box:doors){
                    var door=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2).yRot(yaw).add(center);
                    var path=BoardingApproachPath.find(world,pos->world.chunks.containsKey(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4)),start,door,.6,1.8,
                            state->state.getBlock() instanceof org.mtr.block.PlatformHelper);
                    if(path.isEmpty())continue;usable++;checked++;
                    var points=path.orElseThrow();helper.assertTrue(!points.isEmpty()&&points.size()<=256,"The loaded native stair route is bounded");
                    for(var point:points)helper.assertTrue(BoardingApproachPath.supported(world,pos->world.chunks.containsKey(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4)),point,.6,1.8),
                            "A waypoint cannot cross unsupported air or obstructed generated terrain");
                    if(start.distanceToSqr(points.getLast())>20*20){
                        helper.assertTrue(points.stream().anyMatch(point->point.y<=start.y-2.9),"Changing jetbridges must use their real ground-level stairs");
                        aroundTheStairs++;
                    }
                    helper.assertTrue(BoardingApproachPath.find(world,pos->false,start,door,.6,1.8,state->true).isEmpty(),"Guidance cannot assume or request unloaded terrain");
                }
                helper.assertTrue(usable==1,"Exactly one actual A320 door side must lead to its existing supported airport platform");
            }
        }
        helper.assertTrue(checked==4&&aroundTheStairs==2,"Cover both airport layouts and native stopping directions, including both non-straight stair approaches");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void elevatedRailHasBoundedDeepOceanSupportsAndExactNativeReservation(GameTestHelper helper)throws Exception{
        var f=facility(FacilityKind.RAIL_STATION,Direction.NORTH,192);var plan=rail(f);var pos=new ChunkPos(1,1);var chunk=chunk(helper,pos,-64);
        RailInfrastructureGeneration.build(chunk,plan);boolean pier=false;
        for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++)for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++){
            var column=plan.column(x,z).orElse(null);if(column==null)continue;
            helper.assertTrue(plan.reservesChunk(x>>4,z>>4),"A generated rail column has no chunk reservation");
            for(int y=-64;y<=column.y()+6;y++)if(!chunk.getBlockState(new BlockPos(x,y,z)).isAir())helper.assertTrue(plan.reserved(x,y,z),"Rail writes escape the frozen three-dimensional reservation at "+x+","+y+","+z);
            if(column.support()){pier=true;helper.assertTrue(chunk.getBlockState(new BlockPos(x,-63,z)).is(Blocks.SMOOTH_STONE),"Legal high bridge did not reach its real deep-ocean foundation");}
        }
        helper.assertTrue(pier,"Fixture must exercise an actual railway pier");
        boolean refused=false;try{RailInfrastructureGeneration.build(chunk,plan);}catch(IllegalStateException expected){refused=true;}
        helper.assertTrue(refused,"A receipt-marked native railway chunk cannot be rebuilt");
        var occupied=chunk(helper,pos,60);occupied.setBlockState(new BlockPos(23,205,17),Blocks.CHEST.defaultBlockState(),false);int before=occupied.getBlockState(new BlockPos(23,204,17)).hashCode();refused=false;
        try{RailInfrastructureGeneration.build(occupied,plan);}catch(IllegalStateException expected){refused=true;}
        helper.assertTrue(refused&&occupied.getBlockState(new BlockPos(23,204,17)).hashCode()==before,"Rail inventory conflict must fail before any physical write");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=400)
    public static void exactNativeFlightApproachesReserveAndClearTerrainBeforeConstruction(GameTestHelper helper)throws Exception{
        var a=facility(FacilityKind.AIRPORT,Direction.EAST,71);var box=new InfrastructurePlan.Footprint(2000,0,2191,95);
        var b=new InfrastructurePlan.Facility("f/1/0/airport/0",new SiteKey(1,0),FacilityKind.AIRPORT,box,71,Direction.WEST,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.AIRPORT,box,71));
        var first=AirportGeometry.layout(a,-1);var last=AirportGeometry.layout(b,1);
        var air=AirApproachPlan.create(List.of(first,last),List.of(new RailInfrastructurePlan.Link("flight",a.id(),b.id(),2000,List.of())));
        helper.assertTrue(air.nativePaths().size()>=2&&air.reservedChunkCount()>0&&air.reservedChunkCount()<AirApproachPlan.MAX_CHUNKS,"The exact native runway flight path has no bounded physical approach proof");
        var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class,WaterwayPlan.class,AirApproachPlan.class);constructor.setAccessible(true);
        var plan=(RailInfrastructurePlan)constructor.newInstance("d".repeat(64),List.of(),List.of(),List.of(),Map.of(),null,air);
        var point=AirApproachPlan.climb(first).railMath.getPosition(360,false);int x=(int)Math.floor(point.x()),z=(int)Math.floor(point.z());var range=plan.airColumn(x,z).orElseThrow();
        int terrainTop=Math.max(250,range.maxY());
        var position=new ChunkPos(x>>4,z>>4);var terrain=chunk(helper,position,terrainTop);RailInfrastructureGeneration.build(terrain,plan);
        for(int y=range.minY();y<=range.maxY();y++)helper.assertTrue(terrain.getBlockState(new BlockPos(x,y,z)).isAir()&&plan.reserved(x,y,z),"The native approach intersects uncleared terrain or escapes its three-dimensional reservation");
        helper.assertTrue(terrain.getBlockState(new BlockPos(x,range.minY()-1,z)).is(Blocks.STONE),"Airport clearance destroyed terrain outside its frozen vertical envelope");
        var occupied=chunk(helper,position,terrainTop);var chest=new BlockPos(x,range.minY()+1,z);occupied.setBlockState(chest,Blocks.CHEST.defaultBlockState(),false);boolean rejected=false;
        try{RailInfrastructureGeneration.build(occupied,plan);}catch(IllegalStateException expected){rejected=true;}
        helper.assertTrue(rejected&&occupied.getBlockState(chest.below()).is(Blocks.STONE)&&!occupied.hasData(RailInfrastructureServer.CHUNK_PROOF),"Approach block-entity conflict must reject the whole untouched chunk transaction");
        helper.assertTrue(AirportGeometry.privateApron(a).getZ()<a.footprint().minZ()+40,"Private apron entered the public aircraft wing corridor");helper.succeed();
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing,int ground){var footprint=new InfrastructurePlan.Footprint(0,0,kind.width()-1,kind.depth()-1);return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,ground,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,ground));}
    private static InfrastructurePlan facilities(InfrastructurePlan.Facility f)throws Exception{
        var c=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);c.setAccessible(true);return (InfrastructurePlan)c.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(f),List.of(),List.of());
    }
    private static RailInfrastructurePlan rail(InfrastructurePlan.Facility f)throws Exception{return rail(f,1);}
    private static RailInfrastructurePlan rail(InfrastructurePlan.Facility f,int runway)throws Exception{
        var e=f.entrance();var inward=f.facing().getOpposite();var entrance=new Position(e.getX(),f.groundY()+RailInfrastructurePlan.HEIGHT,e.getZ());var inside=entrance.offset(inward.getStepX()*28L,0,inward.getStepZ()*28L);TransportMode mode=TransportMode.TRAIN;
        if(f.kind()==FacilityKind.AIRPORT){mode=TransportMode.AIRPLANE;var airport=AirportGeometry.layout(f,runway);inside=airport.gateStart();entrance=airport.gateEnd();}
        if(WaterwayPlan.ferryFacility(f)){mode=TransportMode.BOAT;var dock=WaterwayPlan.dock(f);inside=dock.platformStart();entrance=dock.platformEnd();}
        var track=MtrNativeAdapter.straight(inside,entrance,mode,true,false);var stop=new RailInfrastructurePlan.Stop(f.id(),f,inside,entrance,track,false);var samples=new ArrayList<Vector>();
        for(double at=0;at<=track.railMath.getLength();at++)samples.add(track.railMath.getPosition(at,false));
        var c=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);c.setAccessible(true);
        return (RailInfrastructurePlan)c.newInstance("a".repeat(64),List.of(stop),List.of(),List.of(),Map.of(track.getHexId(),new RailInfrastructurePlan.Track(track,List.copyOf(samples))));
    }
    private static ProtoChunk chunk(GameTestHelper helper,ChunkPos position,int top){
        var level=helper.getLevel();var chunk=new ProtoChunk(position,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);chunk.setPersistedStatus(ChunkStatus.CARVERS);var pos=new BlockPos.MutableBlockPos();
        for(int y=-64;y<=top;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){pos.set(position.getMinBlockX()+x,y,position.getMinBlockZ()+z);chunk.setBlockState(pos,Blocks.STONE.defaultBlockState(),false);}return chunk;
    }
    private static Set<BlockPos> walk(World world,InfrastructurePlan.Facility f){
        Set<BlockPos> visited=new HashSet<>();Queue<BlockPos> pending=new ArrayDeque<>();visited.add(f.entrance());pending.add(f.entrance());
        while(!pending.isEmpty()){
            var here=pending.remove();for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST))for(int rise:new int[]{0,1,-1}){
                int minimum=WaterwayPlan.ferryFacility(f)?WaterwayPlan.waterLevel(f)+1:f.groundY()+1;
                var next=here.relative(direction).offset(0,rise,0);if(!inside(f,next)||next.getY()<minimum||next.getY()>f.maximumY()||visited.contains(next))continue;
                if(rise!=0&&!(world.getBlockState(here.below()).getBlock() instanceof StairBlock)&&!(world.getBlockState(next.below()).getBlock() instanceof StairBlock))continue;
                if(canStand(world,next)){visited.add(next);pending.add(next);if(visited.size()>100000)throw new IllegalStateException("Station collision BFS budget exceeded");}
            }
        }return visited;
    }
    private static boolean inside(InfrastructurePlan.Facility f,BlockPos p){var b=f.footprint();int extra=WaterwayPlan.ferryFacility(f)?10:0;return p.getX()>=b.minX()-extra&&p.getX()<=b.maxX()+extra&&p.getZ()>=b.minZ()-extra&&p.getZ()<=b.maxZ()+extra;}
    private static boolean supportedWithoutCollision(BlockGetter world,Vec3 at){
        var body=new AABB(at.x-.3,at.y+.001,at.z-.3,at.x+.3,at.y+1.8,at.z+.3);
        var foot=new AABB(at.x-.3,at.y-.06,at.z-.3,at.x+.3,at.y+.001,at.z+.3);boolean supported=false;
        for(int x=(int)Math.floor(body.minX);x<=Math.floor(body.maxX);x++)for(int z=(int)Math.floor(body.minZ);z<=Math.floor(body.maxZ);z++)for(int y=(int)Math.floor(at.y)-1;y<=Math.floor(body.maxY);y++){
            var pos=new BlockPos(x,y,z);for(var shape:world.getBlockState(pos).getCollisionShape(world,pos).toAabbs()){
                var block=shape.move(pos);if(block.intersects(body))return false;if(block.intersects(foot))supported=true;
            }
        }return supported;
    }
    private static boolean canStand(BlockGetter world,BlockPos feet){
        var support=world.getBlockState(feet.below()).getCollisionShape(world,feet.below());if(support.toAabbs().stream().noneMatch(b->b.maxY>=.999&&b.minX<.8&&b.maxX>.2&&b.minZ<.8&&b.maxZ>.2))return false;
        var body=new AABB(feet.getX()+.2,feet.getY()+.001,feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        for(int y=feet.getY();y<=feet.getY()+1;y++){var at=new BlockPos(feet.getX(),y,feet.getZ());for(var box:world.getBlockState(at).getCollisionShape(world,at).toAabbs())if(box.move(at).intersects(body))return false;}return true;
    }
    private static final class World implements BlockGetter{
        final Map<Long,ProtoChunk> chunks=new HashMap<>();public BlockState getBlockState(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?Blocks.AIR.defaultBlockState():chunk.getBlockState(pos);}
        public FluidState getFluidState(BlockPos pos){return getBlockState(pos).getFluidState();}public BlockEntity getBlockEntity(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?null:chunk.getBlockEntity(pos);}
        public int getHeight(){return 384;}public int getMinBuildHeight(){return -64;}
    }
}
