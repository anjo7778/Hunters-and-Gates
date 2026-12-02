package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

/** Actual native drivers consume the same corner samples as passenger road trips. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCornerTrafficGameTests {
    @GameTest(template="empty",timeoutTicks=4600,batch="huntersgates_native_corner_traffic")
    public static void opposingNativeTaxisTraverseTheSameSurveyedRightAngle(GameTestHelper helper) throws Exception { trial(helper,0); }

    @GameTest(template="empty",timeoutTicks=4600,batch="huntersgates_native_corner_traffic")
    public static void opposingNativeTaxisTraverseTheSavedShortCornerAndTerminal(GameTestHelper helper) throws Exception { trial(helper,1); }

    @GameTest(template="empty",timeoutTicks=4600,batch="huntersgates_native_corner_traffic")
    public static void opposingNativeTaxisTraverseTheSavedOneMetreUTurn(GameTestHelper helper) throws Exception { trial(helper,2); }

    @GameTest(template="empty",timeoutTicks=4600,batch="huntersgates_native_corner_traffic")
    public static void opposingNativeTaxisTraverseTheExactSavedGradedUNeighborhood(GameTestHelper helper) throws Exception { trial(helper,3); }

    private static void trial(GameTestHelper helper,int shape) throws Exception {
        boolean shortCorners=shape!=0;
        var level=helper.getLevel();int x=804096+shape*1024,z=800000,y=161;
        // Exact compacted tail of the native saved academy-to-association
        // route, translated to this disposable handling scene:32,8,12,1,12m.
        var points=switch(shape){
            case 1 -> List.of(new Point(x,z),new Point(x,z+32),new Point(x+8,z+32),new Point(x+8,z+44),new Point(x+7,z+44),new Point(x+7,z+56));
            // Exact bank-to-arena U context with its real56m approach and49m
            // departure. Starting inside the isolated4m link would invent a
            // different initial heading before the1m hairpin.
            case 2, 3 -> List.of(new Point(x+4,z+57),new Point(x+4,z+1),new Point(x,z+1),new Point(x,z),new Point(x+80,z),new Point(x+80,z+49));
            default -> List.of(new Point(x,z),new Point(x+64,z),new Point(x+64,z+64));
        };
        var spans=new ArrayList<RoadConstructionPlan.Span>();for(int i=1;i<points.size();i++)spans.add(new RoadConstructionPlan.Span(i-1,i));
        var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(),List.of(),List.of(),List.of(),points.stream().map(p->new RoadConstructionPlan.Vertex(p,y*2)).toList(),
                spans,"d".repeat(64));
        var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);
        var plan=shape==3?savedGradedNeighborhood(x,z,y):(RoadConstructionPlan)constructor.newInstance(snapshot);var router=new RoadVehicleRoute(plan);
        var paths=List.of(router.route(points.getFirst(),points.getLast()).orElseThrow(),router.route(points.getLast(),points.getFirst()).orElseThrow());
        helper.assertTrue(paths.getFirst().points().equals(points),"The saved neighborhood retains the actual full U approach and departure route");
        List<ChunkPos> scene=new ArrayList<>(),forced=new ArrayList<>();Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        AutomobileEntity[] cars=new AutomobileEntity[2];Vec3[] previous=new Vec3[2];double[] progress={shape==1?2:16,shape==1?2:16},travelled={0,0};boolean[] parked={false,false};
        double[] lowest={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY},highest={Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        int[] setup={0},ticks={0};boolean[] done={false},cleaned={false};long started=System.nanoTime();var trace=new ArrayList<String>();
        Runnable cleanup=()->{
            if(cleaned[0])return;cleaned[0]=true;
            for(var car:cars)if(car!=null){car.hitboxes.forEach(Entity::discard);car.discard();}
            blocks.forEach((position,state)->level.setBlock(position,state,2));
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
        };
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo info){}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo original,GameTestInfo retry,GameTestRunner runner){cleanup.run();}
        });
        try{
            for(int cx=(x-16)>>4;cx<=(x+96)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+80)>>4;cz++){
                var chunk=new ChunkPos(cx,cz);scene.add(chunk);
                if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(cx,cz,true);forced.add(chunk);}
            }
            if(shape==3){
                // The exact retained 18 vertices/17 spans include neighboring
                // junction aprons and half-block grade breaks. Only translation
                // changes: (324,-4001,69) becomes (x,z,y). Native construction
                // supplies the real slab collision geometry on a dry foundation.
                int gradedColumns=0;
                for(var chunk:scene){
                    var proto=RoadFurnitureGameTests.chunk(level,chunk);
                    for(int xx=chunk.getMinBlockX();xx<=chunk.getMaxBlockX();xx++)for(int zz=chunk.getMinBlockZ();zz<=chunk.getMaxBlockZ();zz++)
                        proto.setBlockState(new BlockPos(xx,y-2,zz),Blocks.STONE.defaultBlockState(),false);
                    RoadConstruction.build(proto,plan);
                    for(int xx=Math.max(x-8,chunk.getMinBlockX());xx<=Math.min(x+88,chunk.getMaxBlockX());xx++)
                        for(int zz=Math.max(z-8,chunk.getMinBlockZ());zz<=Math.min(z+65,chunk.getMaxBlockZ());zz++){
                            var column=plan.surface(xx,zz);if(column.isEmpty())continue;
                            if(column.get().slab()&&!column.get().shoulder())gradedColumns++;
                            for(int yy=y-2;yy<=y+10;yy++){
                                var at=new BlockPos(xx,yy,zz);blocks.put(at,level.getBlockState(at));
                                level.setBlock(at,proto.getBlockState(at),2);
                            }
                            helper.assertTrue(RoadConstruction.traversableColumn(level.getChunk(xx>>4,zz>>4),xx,zz,column.get()),
                                    "Every exact saved column has its native physical slab/full-block surface and clear space");
                        }
                }
                helper.assertTrue(gradedColumns>0,"The stronger saved U control actually contains physical half-block grades");
            }else for(int xx=x-8;xx<=x+88;xx++)for(int zz=z-8;zz<=z+72;zz++)if(plan.surface(xx,zz).isPresent()){
                for(int up=-1;up<5;up++){
                    var at=new BlockPos(xx,y+up,zz);blocks.put(at,level.getBlockState(at));
                    level.setBlock(at,up<0?Blocks.GRAY_CONCRETE.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
                }
            }
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(cars[0]==null){
                    if(scene.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(y)))){
                        if(++setup[0]>=4000||System.nanoTime()-started>=java.util.concurrent.TimeUnit.SECONDS.toNanos(30))helper.fail("Corner native entity IO did not become ready");
                        return;
                    }
                    for(int i=0;i<2;i++){
                        var start=paths.get(i).sample(progress[i],2);var ahead=paths.get(i).sample(progress[i]+4,2);
                        float yaw=(float)Math.toDegrees(Math.atan2(-(ahead.x()-start.x()),ahead.z()-start.z()));
                        cars[i]=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",new Vec3(start.x(),start.y(),start.z()),yaw,true);
                        helper.assertTrue(level.addFreshEntity(cars[i]),"The original native corner taxi joins the ticking level");previous[i]=cars[i].position();
                    }
                    return;
                }
                ticks[0]++;
                for(int i=0;i<2;i++){
                    var car=cars[i];var path=paths.get(i);
                    helper.assertTrue(!car.isRemoved()&&level.getEntity(car.getUUID())==car,"The original native corner body stays authoritative");
                    helper.assertTrue(collision(car)==0,"The original native taxi never collides with the opposite vehicle");
                    double moved=car.position().distanceTo(previous[i]);helper.assertTrue(moved<2,"Native corner travel remains continuous without relocation");
                    travelled[i]+=moved;previous[i]=car.position();progress[i]=path.project(car.getX(),car.getZ(),progress[i]);
                    lowest[i]=Math.min(lowest[i],car.getY());highest[i]=Math.max(highest[i],car.getY());
                    helper.assertTrue(plan.surface(car.getBlockX(),car.getBlockZ()).filter(c->!c.shoulder()).isPresent(),
                            "Native corner steering remains on surveyed pavement: shape="+shape+" vehicle="+i+" state="+state(car,progress[i])+" trace="+trace);
                    var target=RoadTrafficServer.lookAhead(path,progress[i],car);
                    var destination=path.sample(path.distance(),0);double parking=AutomobilityAdapter.parkingApproach(car);
                    boolean stopping=path.distance()-progress[i]<=parking&&car.position().distanceToSqr(new Vec3(destination.x(),destination.y(),destination.z()))<Math.pow(parking+2,2);
                    if(stopping){AutomobilityAdapter.halt(car);parked[i]=Math.abs(car.getHSpeed())<.02;}
                    else AutomobilityAdapter.steer(car,new Vec3(target.x(),target.y()+.5,target.z()),false);
                }
                if(ticks[0]==1||ticks[0]%20==0)trace.add("tick="+ticks[0]+" a="+state(cars[0],progress[0])+" b="+state(cars[1],progress[1]));
                if(parked[0]&&parked[1]){
                    double minimumTravel=shape>=2?120:shortCorners?40:85;
                    helper.assertTrue(travelled[0]>minimumTravel&&travelled[1]>minimumTravel,"Both native taxis physically traverse their corner before completion");
                    if(shape==3)helper.assertTrue(highest[0]-lowest[0]>2&&highest[1]-lowest[1]>2,
                            "Both original native bodies physically follow the saved grade changes");
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_CORNER_TRAFFIC_PASSED shape={} ticks={} travelled={},{} heights={}..{},{}..{} trace={}",shape,ticks[0],travelled[0],travelled[1],lowest[0],highest[0],lowest[1],highest[1],trace);
                    done[0]=true;cleanup.run();helper.succeed();return;
                }
                if(ticks[0]>=580)helper.fail("Native opposite corner traffic did not complete: trace="+trace);
            }catch(RuntimeException|Error failure){done[0]=true;cleanup.run();throw failure;}
        });
    }
    private static RoadConstructionPlan savedGradedNeighborhood(int x,int z,int y) throws Exception {
        // Exact original artifact SHA-256:
        // 11633710430cbd70eb42431d9a0f73b4c177908937b86398665ac44d1f941438
        try(var stream=NativeTransportCornerTrafficGameTests.class.getResourceAsStream("/fixtures/phase4/bank-arena-original-neighborhood.json")){
            if(stream==null)throw new IllegalStateException("Missing exact saved U neighborhood");
            var saved=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            var vertices=new ArrayList<RoadConstructionPlan.Vertex>();var spans=new ArrayList<RoadConstructionPlan.Span>();
            for(var entry:saved.getAsJsonArray("vertices")){
                var v=entry.getAsJsonObject();vertices.add(new RoadConstructionPlan.Vertex(
                        new Point(x+v.get("x").getAsInt()-324,z+v.get("z").getAsInt()+4001),v.get("halfY").getAsInt()+2*(y-69)));
            }
            for(var entry:saved.getAsJsonArray("spans")){
                var s=entry.getAsJsonObject();spans.add(new RoadConstructionPlan.Span(s.get("from").getAsInt(),s.get("to").getAsInt()));
            }
            if(vertices.size()!=18||spans.size()!=17)throw new IllegalStateException("Saved U neighborhood topology changed");
            var snapshot=new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY,"a".repeat(64),"b".repeat(64),"c".repeat(64),
                    new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY,RoadConstructionPlan.MIN_SURVEY_CELL),
                    List.of(),List.of(),List.of(),List.of(),vertices,spans,"d".repeat(64));
            var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);
            return (RoadConstructionPlan)constructor.newInstance(snapshot);
        }
    }
    private static int collision(AutomobileEntity car){
        try{var field=AutomobileEntity.class.getDeclaredField("hadVehicleCollision");field.setAccessible(true);return field.getInt(car);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static String state(AutomobileEntity car,double progress){
        return "{position="+car.position()+",progress="+progress+",yaw="+car.getYRot()+",speed="+car.getHSpeed()+",native_ticks="+car.tickCount
                +",collision="+collision(car)+",driver="+((CityAutopilotAttachment)car.getFrontAttachment()).stopReason()+"}";
    }
}
