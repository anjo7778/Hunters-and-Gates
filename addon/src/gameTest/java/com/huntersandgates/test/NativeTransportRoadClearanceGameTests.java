package com.huntersandgates.test;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native chauffeur handling on production-kernel slopes. This bounded
 * constructed physics fixture is separate from generated-world acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRoadClearanceGameTests {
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
                var target=path.sample(Math.min(path.distance(),progress[0]+10),2);var point=new Vec3(target.x(),target.y(),target.z());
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
