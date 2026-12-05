package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/** Directed handling component on untouched, normally generated construction roads.
 * No transport registration, ticket, payment, NPC job or production route is created. */
final class NativeConstructionTrafficTrial implements AutoCloseable {
    static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityConstructionTrafficProof");
    static final boolean CORNERS=Boolean.getBoolean("huntersgates.cityConstructionTrafficCorners");
    private final ServerLevel level;
    private final RoadConstructionPlan plan;
    private final RoadVehicleRoute.Path path;
    private final double end;
    private final List<ChunkPos> chunks=new ArrayList<>(),owned=new ArrayList<>();
    private final long generationBegan=System.nanoTime();
    private final long preparationBegan,generationMillis;
    private final List<UUID> previousSourceBodies=new ArrayList<>();
    private long settlementMillis;
    private final String pavementBefore;
    private AutomobileEntity bus;
    private Villager passenger;
    private TestHunters observer;
    private Vec3 lastPosition,startPosition;
    private int preparationTicks,ticks,parked,firstActorTick;
    private long firstGameTick,lastGameTick;
    private double progress=2,travel,maximumStep;
    private boolean closed;
    private final List<Map<String,Object>> actualCornerMotion=new ArrayList<>();
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}

    private NativeConstructionTrafficTrial(ServerLevel level,com.google.gson.JsonObject previous)throws Exception {
        this.level=level;plan=RoadConstructionServer.planFor(level).orElseThrow();
        if(previous!=null){
            var old=java.util.stream.StreamSupport.stream(previous.getAsJsonArray("checks").spliterator(),false)
                    .map(com.google.gson.JsonElement::getAsJsonObject).filter(v->v.get("name").getAsString().equals("actual_native_bus_and_same_npc_traverse_generated_road")).findFirst().orElseThrow();
            previousSourceBodies.add(UUID.fromString(old.get("vehicle_uuid").getAsString()));previousSourceBodies.add(UUID.fromString(old.get("passenger_uuid").getAsString()));
            for(var id:old.getAsJsonArray("hitbox_uuids"))previousSourceBodies.add(UUID.fromString(id.getAsString()));
        }
        var facilities=InfrastructureServer.planFor(level).orElseThrow();
        var rail=RailInfrastructureServer.planFor(level).orElseThrow();
        var router=new RoadVehicleRoute(plan);RoadVehicleRoute.Path selected=null;
        // Course selection only queries the authoritative frozen road router.
        // The corner profile adds no production route/graph and retains all
        // original elapsed preparation, active handling and cleanup bounds.
        java.util.function.Predicate<RoadVehicleRoute.Path> available=candidate->{
            double limit=CORNERS?candidate.distance()-8:Math.min(128,candidate.distance()-8);
            for(int d=0;d<=limit+8;d++){
                var sample=candidate.sample(d,2);int x=(int)Math.floor(sample.x()),z=(int)Math.floor(sample.z());
                if(facilities.reservesChunk(x>>4,z>>4)||rail.reservesChunk(x>>4,z>>4)
                        ||plan.surface(x,z).filter(column->!column.shoulder()).isEmpty())return false;
            }
            return true;
        };
        if(CORNERS){
            var neighbours=new TreeMap<Integer,SortedSet<Integer>>();
            for(var span:plan.spans()){
                neighbours.computeIfAbsent(span.from(),ignored->new TreeSet<>()).add(span.to());
                neighbours.computeIfAbsent(span.to(),ignored->new TreeSet<>()).add(span.from());
            }
            int queries=0;
            search:for(var junction:neighbours.entrySet())for(int first:junction.getValue())for(int last:junction.getValue()){
                if(first==last)continue;
                var a=plan.vertices().get(first).point();var corner=plan.vertices().get(junction.getKey()).point();var c=plan.vertices().get(last).point();
                long firstLength=Math.abs((long)a.x()-corner.x())+Math.abs((long)a.z()-corner.z());
                long lastLength=Math.abs((long)c.x()-corner.x())+Math.abs((long)c.z()-corner.z());
                if(firstLength<32||lastLength<40||firstLength+lastLength<128||firstLength+lastLength>256
                        ||(long)(corner.x()-a.x())*(c.x()-corner.x())+(long)(corner.z()-a.z())*(c.z()-corner.z())!=0)continue;
                if(++queries>128)break search;
                var candidate=router.route(a,c).orElse(null);
                if(candidate!=null&&candidate.points().size()==3&&candidate.points().get(1).equals(corner)&&available.test(candidate)){selected=candidate;break search;}
            }
        }else for(var span:plan.spans()){
            var a=plan.vertices().get(span.from()).point();var b=plan.vertices().get(span.to()).point();
            long length=Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());if(length<96||length>512)continue;
            var candidate=router.route(a,b).orElse(null);if(candidate==null||candidate.distance()<96||candidate.distance()>512)continue;
            if(available.test(candidate)){selected=candidate;break;}
        }
        require(selected!=null,"No original finite "+(CORNERS?"corner":"straight")+" construction-road course is available");
        path=selected;end=CORNERS?path.distance()-8:Math.min(128,path.distance()-8);
        var positions=new LinkedHashSet<ChunkPos>();
        for(int d=0;d<=end+8;d++){
            var sample=path.sample(d,2);
            for(int z=((int)Math.floor(sample.z())-12)>>4;z<=((int)Math.floor(sample.z())+12)>>4;z++)
                for(int x=((int)Math.floor(sample.x())-12)>>4;x<=((int)Math.floor(sample.x())+12)>>4;x++)positions.add(new ChunkPos(x,z));
        }
        require(positions.size()<=64,"The original generated-road course exceeds its 64-chunk fixture bound");chunks.addAll(positions);
        try{
            for(var chunk:chunks){
                if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);owned.add(chunk);}
                var actual=level.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);
                require((!plan.reservesChunk(chunk.x,chunk.z)||(actual.hasData(RoadConstructionServer.CHUNK_PROOF)&&plan.fingerprint().equals(actual.getData(RoadConstructionServer.CHUNK_PROOF))))
                        &&actual.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(actual.getData(InfrastructureServer.GENERATION_PROOF)),
                        "The original native FEATURES transaction must construct the actual course");
            }
            for(int d=2;d<=end;d++){
                var sample=path.sample(d,2);require(AutomobilityAdapter.clearRoad(level,plan,new Vec3(sample.x(),sample.y(),sample.z()),3,3),
                        "The actual generated course must have native supporting pavement and body clearance at "+d);
            }
            pavementBefore=pavementHash();
            // Match the existing handling fixture: synchronous native generation
            // precedes its separate entity-settlement timer. The original outer
            // construction limit still includes all of this actual elapsed time.
            preparationBegan=System.nanoTime();generationMillis=(preparationBegan-generationBegan)/1_000_000;
        }catch(Exception|Error failure){close();throw failure;}
    }
    static NativeConstructionTrafficTrial begin(ServerLevel level,com.google.gson.JsonObject previous)throws Exception{return new NativeConstructionTrafficTrial(level,previous);}

    Map<String,Object> tick()throws Exception {
        require(!closed,"A retired native road trial cannot run");
        if(bus==null){
            require(++preparationTicks<=6000&&System.nanoTime()-preparationBegan<=30_000_000_000L,
                    "Native generated-road entity chunks did not settle: ticks="+preparationTicks+" ready="+chunks.stream().filter(c->level.areEntitiesLoaded(c.toLong())&&level.isPositionEntityTicking(c.getMiddleBlockPosition(64))).count()+"/"+chunks.size()+" generation_ms="+generationMillis+" settlement_ms="+(System.nanoTime()-preparationBegan)/1_000_000);
            if(chunks.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(64))))return null;
            require(previousSourceBodies.stream().allMatch(id->level.getEntity(id)==null),"A retired source body reappeared after actual save/new-server reopen");
            settlementMillis=(System.nanoTime()-preparationBegan)/1_000_000;
            var initial=path.sample(2,2);var next=path.sample(3,2);var start=new Vec3(initial.x(),initial.y(),initial.z());
            // The existing genuine login owner supplies observation only, behind the native driver.
            var observerAt=BlockPos.containing(start.add(-Math.signum(next.x()-initial.x())*10,0,-Math.signum(next.z()-initial.z())*10));
            observer=TestHunters.observerInLevel(level,observerAt);
            float yaw=(float)-Math.toDegrees(Math.atan2(next.x()-initial.x(),next.z()-initial.z()));
            bus=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_bus",start,yaw,true);
            require(level.addFreshEntity(bus),"The real native bus must enter the generated construction world");
            passenger=EntityType.VILLAGER.create(level);require(passenger!=null,"Native passenger factory unavailable");
            passenger.setPos(start);passenger.finalizeSpawn(level,level.getCurrentDifficultyAt(passenger.blockPosition()),MobSpawnType.COMMAND,null);passenger.setPersistenceRequired();
            require(level.addFreshEntity(passenger)&&passenger.startRiding(bus,true),"The same actual native NPC must board the bus");
            firstActorTick=bus.tickCount;firstGameTick=lastGameTick=level.getGameTime();startPosition=lastPosition=bus.position();recordActualCornerMotion();return null;
        }
        require(++ticks<=1750,"Native generated-road bus did not finish: progress="+progress+" position="+bus.position());
        require(level.getGameTime()>lastGameTick,"Only one handling observation per actual native game tick is allowed");lastGameTick=level.getGameTime();
        require(level.getEntity(bus.getUUID())==bus&&!bus.isRemoved()&&!bus.isNoGravity(),"The same ordinary native bus must own the uninterrupted journey");
        require(passenger.isAlive()&&!passenger.isNoAi()&&!passenger.isNoGravity()&&passenger.getVehicle()==bus,"The same ordinary native NPC must remain aboard");
        double moved=bus.position().distanceTo(lastPosition);require(moved<2,"Native bus motion cannot be replaced by fixture relocation");
        travel+=moved;maximumStep=Math.max(maximumStep,moved);lastPosition=bus.position();
        progress=path.project(bus.getX(),bus.getZ(),progress);
        recordActualCornerMotion();
        if(progress>=end-AutomobilityAdapter.parkingApproach(bus)){
            AutomobilityAdapter.halt(bus);if(Math.abs(bus.getHSpeed())<.02&&bus.onGround())parked++;
        }else{
            var target=path.sample(Math.min(end,progress+10),2);var point=new Vec3(target.x(),target.y(),target.z());
            AutomobilityAdapter.steer(bus,point,!AutomobilityAdapter.clearRoad(level,plan,point,Math.max(3,bus.getBbWidth()),Math.max(3,bus.getBbHeight())));
        }
        if(parked<20)return null;
        require(progress>=64&&travel>=60&&bus.position().distanceTo(startPosition)>=60&&bus.tickCount-firstActorTick>=ticks,
                "The native bus and its real passenger must actually traverse at least sixty blocks");
        require(pavementBefore.equals(pavementHash()),"Driving must preserve the actual native generated pavement");
        var result=new LinkedHashMap<String,Object>();result.put("name","actual_native_bus_and_same_npc_traverse_generated_road");
        result.put("road_plan",plan.fingerprint());result.put("route",path.fingerprint());result.put("references",path.references());
        result.put("course_end",end);
        if(CORNERS){
            result.put("corner_points",path.points().stream().map(point->List.of(point.x(),point.z())).toList());
            result.put("actual_corner_motion",List.copyOf(actualCornerMotion));
        }result.put("native_chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());result.put("pavement_sha256",pavementBefore);
        result.put("vehicle_uuid",bus.getUUID().toString());result.put("passenger_uuid",passenger.getUUID().toString());
        result.put("generation_wall_ms",generationMillis);result.put("settlement_wall_ms",settlementMillis);
        result.put("previous_source_body_uuids",previousSourceBodies.stream().map(UUID::toString).toList());result.put("previous_source_bodies_absent",true);
        result.put("preparation_ticks",preparationTicks);result.put("ticks",ticks);result.put("actor_ticks",bus.tickCount-firstActorTick);
        result.put("native_game_ticks",lastGameTick-firstGameTick);result.put("travelled",travel);result.put("displacement",bus.position().distanceTo(startPosition));
        result.put("projected_progress",progress);result.put("maximum_step",maximumStep);result.put("final_speed",bus.getHSpeed());result.put("parked_ticks",parked);
        result.put("same_passenger_aboard",true);result.put("ordinary_ai_and_gravity",true);
        var hitboxes=bus.hitboxes.stream().map(Entity::getUUID).toList();require(!hitboxes.isEmpty(),"Actual native bus collision bodies must exist");
        result.put("hitbox_uuids",hitboxes.stream().map(UUID::toString).toList());
        close();result.put("source_hitboxes_removed",hitboxes.stream().allMatch(id->level.getEntity(id)==null));
        result.put("source_bodies_removed",level.getEntity(UUID.fromString((String)result.get("vehicle_uuid")))==null&&level.getEntity(UUID.fromString((String)result.get("passenger_uuid")))==null);
        result.put("owned_chunk_tickets_released",owned.stream().noneMatch(c->level.getForcedChunks().contains(c.toLong())));
        require(Boolean.TRUE.equals(result.get("source_bodies_removed"))&&Boolean.TRUE.equals(result.get("source_hitboxes_removed"))&&Boolean.TRUE.equals(result.get("owned_chunk_tickets_released")),"Exact native fixture cleanup must complete before accepting the journey");
        return result;
    }
    private void recordActualCornerMotion(){
        if(!CORNERS)return;
        require(actualCornerMotion.size()<=1750,"Native corner observations must stay inside the original active tick bound");
        var at=bus.position();
        actualCornerMotion.add(Map.of("tick",ticks,"game_tick",level.getGameTime(),"actor_tick",bus.tickCount,
                "position",List.of(at.x,at.y,at.z),"yaw",bus.getYRot(),"progress",progress));
    }
    private String pavementHash()throws Exception{
        var hash=MessageDigest.getInstance("SHA-256");
        for(int d=2;d<=end;d++)for(int lane=-1;lane<=1;lane++){
            var point=path.sample(d,2+lane);int x=(int)Math.floor(point.x()),z=(int)Math.floor(point.z());
            var column=plan.surface(x,z).orElseThrow();var at=new BlockPos(x,column.floorY(),z);
            require(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString().equals("roads:asphalt"),"Every actual sampled course column must be native Roads asphalt: "+at);
            hash.update((at+":"+level.getBlockState(at)+"\n").getBytes(StandardCharsets.UTF_8));
        }
        return HexFormat.of().formatHex(hash.digest());
    }
    @Override public void close(){
        if(closed)return;closed=true;
        if(passenger!=null){passenger.stopRiding();passenger.discard();}
        if(bus!=null){AutomobilityAdapter.halt(bus);bus.hitboxes.forEach(Entity::discard);bus.discard();}
        if(observer!=null)observer.close();
        for(var chunk:owned)level.setChunkForced(chunk.x,chunk.z,false);
    }
}
