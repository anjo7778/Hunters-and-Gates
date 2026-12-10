package com.huntersandgates.test;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native chauffeur handling on production-kernel slopes. This bounded
 * constructed physics fixture is separate from generated-world acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRoadClearanceGameTests {
    @GameTest(template="empty", timeoutTicks=1000, batch="huntersgates_native_terminal_clearance")
    public static void nativeBusReachesItsActualParkingApproachWithoutExtendingRoadThroughTheTerminal(GameTestHelper helper) throws Exception {
        var level=helper.getLevel(); int z=-344, firstX=-655, terminalX=-865;
        var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(terminalX,z),144),
                new RoadConstructionPlan.Vertex(new Point(firstX,z),144));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1)),"d".repeat(64));
        var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);
        var plan=(RoadConstructionPlan)constructor.newInstance(snapshot);
        var path=new RoadVehicleRoute(plan).route(new Point(firstX,z),new Point(terminalX,z)).orElseThrow();
        List<ChunkPos> forced=new ArrayList<>(),scene=new ArrayList<>();
        Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();Map<ChunkPos,String> proofs=new LinkedHashMap<>();
        AutomobileEntity[] body={null}; boolean[] done={false},cleaned={false}; int[] ticks={0},settled={0};
        double[] progress={10},travelled={0};Vec3[] previous={null};
        Runnable cleanup=()->{
            if(cleaned[0])return;cleaned[0]=true;
            if(body[0]!=null){body[0].hitboxes.forEach(Entity::discard);body[0].discard();}
            blocks.forEach((position,state)->level.setBlock(position,state,2));
            proofs.forEach((position,proof)->{var chunk=level.getChunkSource().getChunkNow(position.x,position.z);
                if(chunk!=null){if(proof==null)chunk.removeData(RoadConstructionServer.CHUNK_PROOF);else chunk.setData(RoadConstructionServer.CHUNK_PROOF,proof);}});
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
        };
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo info){}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo original,GameTestInfo retry,GameTestRunner runner){cleanup.run();}
        });
        try{
            for(int cx=(terminalX-16)>>4;cx<=(firstX+16)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+16)>>4;cz++){
                var position=new ChunkPos(cx,cz);scene.add(position);
                if(!level.getForcedChunks().contains(position.toLong())){level.setChunkForced(cx,cz,true);forced.add(position);}
                var proto=RoadFurnitureGameTests.chunk(level,position);RoadConstruction.build(proto,plan);var live=level.getChunk(cx,cz);
                proofs.put(position,live.hasData(RoadConstructionServer.CHUNK_PROOF)?live.getData(RoadConstructionServer.CHUNK_PROOF):null);
                for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int zz=position.getMinBlockZ();zz<=position.getMaxBlockZ();zz++)
                    if(plan.surface(x,zz).isPresent())for(int y=63;y<=82;y++){
                        var at=new BlockPos(x,y,zz);blocks.put(at,level.getBlockState(at));level.setBlock(at,proto.getBlockState(at),2);
                    }
                live.setData(RoadConstructionServer.CHUNK_PROOF,plan.fingerprint());
            }
            NativeEntityTickingPrerequisites.complete(level,scene);
            // Reproduce the exact captured final sample, independent of the earlier route corners.
            var sample=path.sample(209.71007907729995,2);Vec3 captured=new Vec3(sample.x(),sample.y(),sample.z());
            helper.assertTrue(captured.distanceToSqr(new Vec3(-864.2100790773,72,-343.572480230675))<1e-12,
                    "The terminal fixture reproduces the real rendered bus's rejected target coordinates");
            helper.assertTrue(plan.surface(-866,-344).isEmpty()&&plan.surface(-865,-344).isPresent(),
                    "The reserved terminal has an exact pavement end, without extending into its building");
            helper.assertTrue(AutomobilityAdapter.clear(level,captured,2.5,3)
                            && !AutomobilityAdapter.clearRoad(level,plan,captured,2.5,3),
                    "The old endpoint target is collision-free but its footprint includes the actual unplanned column x=-866");
            System.out.println("HG_TERMINAL_CLEARANCE oldTarget="+captured+" firstUnplannedColumn=-866,-344 emptyRigidBox=true strictRoadClear=false");
            var safe=path.sample(180,2);var safePoint=new Vec3(safe.x(),safe.y(),safe.z());
            var floor=BlockPos.containing(safePoint).below();var floorBefore=level.getBlockState(floor);var above=level.getBlockState(floor.above());
            helper.assertTrue(AutomobilityAdapter.clearRoad(level,plan,safePoint,2.5,3),"Completed supported approach is clear before obstruction controls");
            level.setBlock(floor.above(),Blocks.CHEST.defaultBlockState(),2);
            helper.assertTrue(!AutomobilityAdapter.clearRoad(level,plan,safePoint,2.5,3),"A real inventory obstacle still blocks the approach");
            level.setBlock(floor.above(),above,2);level.setBlock(floor,Blocks.AIR.defaultBlockState(),2);
            helper.assertTrue(!AutomobilityAdapter.clearRoad(level,plan,safePoint,2.5,3),"A missing pavement support still blocks the approach");
            level.setBlock(floor,floorBefore,2);
        }catch(Exception|Error error){cleanup.run();throw error;}
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(++ticks[0]>=950)helper.fail("Native terminal bus did not physically reach its parking approach: progress="+progress[0]+", body="+(body[0]==null?null:body[0].position())+", travelled="+travelled[0]);
                if(body[0]==null){
                    if(scene.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(72))))return;
                    var start=path.sample(10,2);body[0]=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_bus",new Vec3(start.x(),start.y(),start.z()),90,true);
                    helper.assertTrue(level.addFreshEntity(body[0]),"One real native city bus joins the fully ticking terminal lane");previous[0]=body[0].position();return;
                }
                var auto=body[0];helper.assertTrue(level.getEntity(auto.getUUID())==auto&&!auto.isRemoved(),"The same native bus owns the entire continuous approach");
                double moved=auto.position().distanceTo(previous[0]);helper.assertTrue(moved<2,"Every observed native movement remains continuous without relocation");travelled[0]+=moved;previous[0]=auto.position();
                progress[0]=path.project(auto.getX(),auto.getZ(),progress[0]);double parking=AutomobilityAdapter.parkingApproach(auto);var destination=path.sample(path.distance(),0);
                boolean stopping=path.distance()-progress[0]<=parking&&auto.position().distanceToSqr(new Vec3(destination.x(),destination.y(),destination.z()))<Math.pow(parking+2,2);
                var target=RoadTrafficServer.lookAhead(path,progress[0],auto);var point=new Vec3(target.x(),target.y(),target.z());
                boolean clear=AutomobilityAdapter.clearRoad(level,plan,point,Math.max(2.5,auto.getBbWidth()),Math.max(3,auto.getBbHeight()));
                if(stopping){AutomobilityAdapter.halt(auto);if(Math.abs(auto.getHSpeed())<.02)settled[0]++;}
                else AutomobilityAdapter.steer(auto,point,!clear);
                if(ticks[0]%100==0)System.out.println("HG_TERMINAL_BUS tick="+ticks[0]+" progress="+progress[0]+" position="+auto.position()+" speed="+auto.getHSpeed()+" width="+auto.getBbWidth()+" target="+point+" clear="+clear+" stopping="+stopping);
                if(settled[0]>=20){
                    helper.assertTrue(travelled[0]>185&&progress[0]>200&&Math.abs(auto.getHSpeed())<.02,
                            "The real bus travels the full approach and brakes within its unchanged native parking threshold");
                    helper.assertTrue(plan.surface(-866,-344).isEmpty(),"Successful native parking never extends pavement through the reserved terminal");
                    System.out.println("HG_TERMINAL_ARRIVAL progress="+progress[0]+" travelled="+travelled[0]+" position="+auto.position()+" parking="+parking);
                    done[0]=true;cleanup.run();helper.succeed();
                }
            }catch(RuntimeException|Error error){done[0]=true;cleanup.run();throw error;}
        });
    }

    @GameTest(template="empty", timeoutTicks=1600, batch="huntersgates_native_grade_clearance")
    public static void nativeChauffeurCrossesGradedSlabsWithoutIgnoringRoadDamageOrObstacles(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();int x=807936,z=800512;
        var vertices=List.of(new RoadConstructionPlan.Vertex(new Point(x,z),144),
                new RoadConstructionPlan.Vertex(new Point(x+64,z),152),new RoadConstructionPlan.Vertex(new Point(x+128,z),144),
                new RoadConstructionPlan.Vertex(new Point(x+144,z),144));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(),List.of(),List.of(),List.of(),vertices,List.of(new RoadConstructionPlan.Span(0,1),new RoadConstructionPlan.Span(1,2),new RoadConstructionPlan.Span(2,3)),"d".repeat(64));
        var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);
        var plan=(RoadConstructionPlan)constructor.newInstance(snapshot);
        var path=new RoadVehicleRoute(plan).route(new Point(x,z),new Point(x+128,z)).orElseThrow();
        List<ChunkPos> forced=new ArrayList<>();List<ChunkPos> scene=new ArrayList<>();
        AutomobileEntity[] body={null};boolean[] done={false};int[] ticks={0},settled={0};double[] progress={2},highest={72},travelled={0};Vec3[] previous={null};
        Runnable cleanup=()->{
            if(body[0]!=null){body[0].hitboxes.forEach(Entity::discard);body[0].discard();}
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
        };
        try {
            for(int cx=(x-16)>>4;cx<=(x+144)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+16)>>4;cz++){
                var chunk=new ChunkPos(cx,cz);scene.add(chunk);
                if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(cx,cz,true);forced.add(chunk);}
                var proto=RoadFurnitureGameTests.chunk(level,chunk);RoadConstruction.build(proto,plan);
                var live=level.getChunk(cx,cz);
                for(int xx=chunk.getMinBlockX();xx<=chunk.getMaxBlockX();xx++)for(int zz=chunk.getMinBlockZ();zz<=chunk.getMaxBlockZ();zz++)
                    if(plan.surface(xx,zz).isPresent())for(int y=63;y<=84;y++){
                        var position=new BlockPos(xx,y,zz);level.setBlock(position,proto.getBlockState(position),2);
                    }
                live.setData(RoadConstructionServer.CHUNK_PROOF,plan.fingerprint());
            }
            Vec3 graded=null;
            for(double along=10;along<118;along+=.5){var p=path.sample(along,2);var point=new Vec3(p.x(),p.y(),p.z());
                helper.assertTrue(AutomobilityAdapter.clearRoad(level,plan,point,2.5,3),"Every completed graded road footprint remains clear above its actual support");
                if(!AutomobilityAdapter.clear(level,point,2.5,3))graded=point;
            }
            helper.assertTrue(graded!=null,"The regression must contain the actual half-step blocked by the former horizontal box");
            var column=plan.surface((int)Math.floor(graded.x),(int)Math.floor(graded.z)).orElseThrow();
            var surface=new BlockPos((int)Math.floor(graded.x),column.floorY(),(int)Math.floor(graded.z));
            var original=level.getBlockState(surface);var obstruction=surface.above();var before=level.getBlockState(obstruction);
            level.setBlock(obstruction,Blocks.CHEST.defaultBlockState(),2);
            helper.assertTrue(!AutomobilityAdapter.clearRoad(level,plan,graded,2.5,3),"An actual inventory obstruction is never reclassified as road grade");
            level.setBlock(obstruction,before,2);level.setBlock(surface,Blocks.AIR.defaultBlockState(),2);
            helper.assertTrue(!AutomobilityAdapter.clearRoad(level,plan,graded,2.5,3),"Missing pavement blocks the chauffeur instead of repairing itself");
            level.setBlock(surface,original,2);
            helper.assertTrue(AutomobilityAdapter.clearRoad(level,plan,graded,2.5,3),"Restoring only the fixture's original pavement restores verified clearance");
        } catch(Exception|Error error){cleanup.run();throw error;}
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(++ticks[0]>=1550)helper.fail("Native graded chauffeur did not finish: progress="+progress[0]+", body="+body[0]);
                if(body[0]==null){
                    if(scene.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(72))))return;
                    var initial=path.sample(2,2);body[0]=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",new Vec3(initial.x(),initial.y(),initial.z()),-90,true);
                    helper.assertTrue(level.addFreshEntity(body[0]),"The actual native taxi joins the loaded fixture");previous[0]=body[0].position();return;
                }
                var auto=body[0];helper.assertTrue(!auto.isRemoved()&&level.getEntity(auto.getUUID())==auto,"One native taxi identity handles the whole graded road");
                double moved=auto.position().distanceTo(previous[0]);helper.assertTrue(moved<2,"Observed native motion remains continuous without relocation");
                travelled[0]+=moved;previous[0]=auto.position();highest[0]=Math.max(highest[0],auto.getY());
                progress[0]=path.project(auto.getX(),auto.getZ(),progress[0]);
                boolean stopping=progress[0]>=path.distance()-AutomobilityAdapter.parkingApproach(auto);
                var target=RoadTrafficServer.lookAhead(path,progress[0],auto);var point=new Vec3(target.x(),target.y(),target.z());
                if(stopping){AutomobilityAdapter.halt(auto);if(Math.abs(auto.getHSpeed())<.02)settled[0]++;}
                else AutomobilityAdapter.steer(auto,point,!AutomobilityAdapter.clearRoad(level,plan,point,Math.max(2.5,auto.getBbWidth()),Math.max(3,auto.getBbHeight())));
                if(settled[0]>=20){
                    helper.assertTrue(travelled[0]>=110&&highest[0]>=75.5&&auto.getY()<73,
                            "The actual native taxi climbs the crest, descends and stops after continuous motion");
                    done[0]=true;cleanup.run();helper.succeed();
                }
            }catch(RuntimeException|Error error){done[0]=true;cleanup.run();throw error;}
        });
    }
}
