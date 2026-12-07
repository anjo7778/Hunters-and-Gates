package com.huntersandgates.test.city;

import com.huntersandgates.cityprovider.CityMarketFrontagePolicy;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Directed native access proof in the existing rendered world; never places terrain or moves an admitted body. */
public final class CityMarketFrontageWalk {
    private static final Set<String> AWNINGS=Set.of("minecraft:blue_terracotta","minecraft:green_terracotta","minecraft:red_terracotta");
    private static final List<Direction> SIDES=List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST);
    private static final int SETTLE_LIMIT=200,WALK_LIMIT=400;
    private static final String ROUTE_CONTRACT="native_opening_then_shop_v2";
    private CityMarketFrontageWalk(){}

    public record Door(String awning,BlockPos position,Direction facing){
        public Door{
            require(AWNINGS.contains(awning)&&position!=null&&SIDES.contains(facing),"Invalid original market door observation");
            position=position.immutable();
        }
    }

    /** Partial observations from a failed walk, never a successful admission or arrival receipt. */
    public static final class FailedWalk extends IllegalStateException {
        private static final long serialVersionUID=1L;
        private final Map<String,Object> diagnostics;
        private FailedWalk(Throwable cause,Map<String,Object> diagnostics){
            super(cause.toString(),cause);this.diagnostics=Map.copyOf(diagnostics);
        }
        public Map<String,Object> diagnostics(){return diagnostics;}
    }

    /** Must start on the actual integrated server thread. Cancellation schedules native cleanup there. */
    public static CompletableFuture<Map<String,Object>> begin(ServerLevel level,Set<Long> footprint,List<Door> doors){
        require(level.getServer().isSameThread(),"Market walking must begin on the native server thread");
        try{
            var runner=new Walk(level,Set.copyOf(footprint),List.copyOf(doors));
            runner.start();return runner.result;
        }catch(Throwable failure){return CompletableFuture.failedFuture(failure);}
    }

    /** Deterministic completed-plan metadata only: no chunk load, planning request or live actor query. */
    public static Map<String,Object> observeFrontage(ServerLevel level,Set<Long> footprint){
        return observe(level,Set.copyOf(footprint)).receipt();
    }

    private record Contact(ChunkPos footprint,ChunkPos road,Direction side,List<Integer> columns,Map<String,Object> receipt){}
    private record Observation(Map<String,Object> receipt,List<Contact> contacts){}
    private record Start(BlockPos position,Contact contact,BlockPos waypoint,double openingClearance,double distance){}

    private static Observation observe(ServerLevel level,Set<Long> footprint){
        require(level.getServer().isSameThread(),"Market frontage must be observed on the native server thread");
        require(footprint.size()==4,"Market frontage requires its complete original two-by-two footprint");
        var chunks=footprint.stream().map(ChunkPos::new).sorted(Comparator.comparingInt((ChunkPos c)->c.x).thenComparingInt(c->c.z)).toList();
        int minX=chunks.stream().mapToInt(c->c.x).min().orElseThrow(),minZ=chunks.stream().mapToInt(c->c.z).min().orElseThrow();
        for(int x=0;x<2;x++)for(int z=0;z<2;z++)require(footprint.contains(ChunkPos.asLong(minX+x,minZ+z)),"Market footprint is not the exact complete two-by-two square");
        require(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator,"Native market generator is absent");
        var nativeGenerator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();var context=nativeGenerator.getContext(level);
        var contacts=new ArrayList<Contact>();PlatMap commonMap=null;Clipboard commonClip=null;
        for(var chunk:chunks){
            var map=context.peekPlatMap(chunk.x,chunk.z);require(map!=null,"Market plan is not already complete: "+chunk);
            if(commonMap==null)commonMap=map;else require(commonMap==map,"Native market footprint crossed a platmap boundary");
            var lot=map.getLot(chunk.x-map.originX,chunk.z-map.originZ);
            require(lot instanceof ClipboardLot,"Market footprint contains a different native lot: "+chunk);
            var piece=(ClipboardLot)lot;require(CityMarketFrontagePolicy.applies(piece.getClip()),"Market footprint lacks its authenticated production admission policy");
            if(commonClip==null)commonClip=piece.getClip();else require(commonClip==piece.getClip(),"Market footprint contains different native clipboards");
            for(var side:SIDES){
                var road=new ChunkPos(chunk.x+side.getStepX(),chunk.z+side.getStepZ());
                if(footprint.contains(road.toLong()))continue;
                int rx=road.x-map.originX,rz=road.z-map.originZ;
                if(!map.inBounds(rx,rz)||!(map.getLot(rx,rz) instanceof RoadLot nativeRoad))continue;
                require(map.isExistingRoad(rx,rz),"Adjacent native RoadLot lost its road style");
                boolean[] mask=piece.roadOpening(context,BlockFace.valueOf(side.name()));if(mask==null)continue;
                require(mask.length==16,"Unexpected native market opening width");var columns=new ArrayList<Integer>();
                for(int i=0;i<mask.length;i++)if(mask[i])columns.add(i);if(columns.isEmpty())continue;
                var row=new LinkedHashMap<String,Object>();row.put("footprint_chunk",chunkPoint(chunk));row.put("road_chunk",chunkPoint(road));
                row.put("side",side.name().toLowerCase(Locale.ROOT));row.put("opening_columns",List.copyOf(columns));
                row.put("road_lot_class",nativeRoad.getClass().getName());row.put("road_style",nativeRoad.style.name());
                row.put("native_road_lot",true);row.put("same_platmap",true);
                contacts.add(new Contact(chunk,road,side,List.copyOf(columns),Map.copyOf(row)));
            }
        }
        require(!contacts.isEmpty(),"Actual owned market has no same-map RoadLot opening");
        contacts.sort(Comparator.comparingInt((Contact c)->c.footprint().x).thenComparingInt(c->c.footprint().z)
                .thenComparingInt(c->c.road().x).thenComparingInt(c->c.road().z).thenComparing(c->c.side().name()));
        var binding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("Native market world has no admitted saved provider binding"));
        var provider=new LinkedHashMap<String,Object>();provider.put("provider",binding.provider());provider.put("version",binding.version());
        provider.put("seed",binding.seed());provider.put("dimension",binding.dimension());provider.put("configuration",binding.configurationHash());
        var receipt=new LinkedHashMap<String,Object>();receipt.put("schema",1);receipt.put("policy",CityMarketFrontagePolicy.POLICY);
        receipt.put("provider_binding",Map.copyOf(provider));receipt.put("native_vanilla_terrain",nativeGenerator.vanillaTerrain());
        receipt.put("footprint_chunks",chunks.stream().map(CityMarketFrontageWalk::chunkPoint).toList());
        receipt.put("contacts",contacts.stream().map(Contact::receipt).toList());
        return new Observation(Map.copyOf(receipt),List.copyOf(contacts));
    }

    private static final class Walk {
        final ServerLevel level;final MinecraftServer server;final Set<Long> footprint;final List<Door> doors;final Observation frontage;
        final CompletableFuture<Map<String,Object>> result=new CompletableFuture<>();
        final List<Map<String,Object>> rows=new ArrayList<>(),trace=new ArrayList<>(),denials=new ArrayList<>(),legs=new ArrayList<>();
        final Map<String,Object> currentVisitor=new LinkedHashMap<>(),currentLeg=new LinkedHashMap<>();
        final Consumer<ServerTickEvent.Post> ticks=this::tick;
        final Consumer<ServerStoppedEvent> stopped=this::serverStopped;
        Villager actor;Door door;BlockPos goal,initial,waypoint,activeGoal;Contact source,opening;
        Vec3 walkStart;
        Vec3 transitionPrevious,transitionCurrent;
        int nextDoor,settleTicks,walkTicks,walkStartTick,walkActorStart,lastInput,openingIndex=-1,doorIndex=-1;
        int pathQueries,nativeInputs,legStartIndex,legActorStart;
        int transitionTraceIndex=-1;
        boolean registered,closed,walking,openingLeg;
        boolean visitorPrepared,transitionPending;

        Walk(ServerLevel level,Set<Long> footprint,List<Door> doors){
            this.level=level;server=level.getServer();this.footprint=footprint;
            require(doors.size()==3&&doors.stream().map(Door::awning).collect(java.util.stream.Collectors.toSet()).equals(AWNINGS)
                    &&doors.stream().map(Door::position).distinct().count()==3,"Three distinct original awnings and doors are required");
            this.doors=doors.stream().sorted(Comparator.comparing(Door::awning)).toList();frontage=observe(level,footprint);
            for(long key:footprint){var chunk=new ChunkPos(key);require(level.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,false)!=null,"Physical market footprint is not already FULL");}
            for(var entry:this.doors)checkDoor(entry);
            result.whenComplete((value,failure)->{if(result.isCancelled()){
                if(server.isSameThread())cleanup();else server.execute(this::cleanup);
            }});
        }

        void start(){
            try{NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class,ticks);registered=true;NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class,stopped);next();}
            catch(Throwable failure){fail(failure);}
        }

        private void serverStopped(ServerStoppedEvent event){
            if(event.getServer()==server)fail(new IllegalStateException("Native server stopped during market walking"));
        }

        private void next(){
            if(nextDoor==doors.size()){
                require(observeFrontage(level,footprint).equals(frontage.receipt()),"Native frontage changed during actual walking");
                var proof=new LinkedHashMap<String,Object>();proof.put("schema",2);proof.put("status","passed");proof.put("policy",CityMarketFrontagePolicy.POLICY);
                proof.put("route_contract",ROUTE_CONTRACT);
                proof.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));proof.put("terrain_mode",Boolean.getBoolean("huntersgates.cityPreviewTerrain")?"tellus":"vanilla");
                proof.put("dimension",level.dimension().location().toString());proof.put("seed",level.getSeed());proof.put("frontage",frontage.receipt());
                proof.put("settle_limit_ticks",SETTLE_LIMIT);proof.put("walk_limit_ticks",WALK_LIMIT);proof.put("start_distance_min",8);proof.put("start_distance_max",24);
                proof.put("directed_input","vanilla_brain_and_path_navigation");proof.put("rows",List.copyOf(rows));cleanup();result.complete(Map.copyOf(proof));return;
            }
            currentVisitor.clear();currentLeg.clear();legs.clear();visitorPrepared=false;transitionPrevious=null;transitionCurrent=null;transitionTraceIndex=-1;transitionPending=false;
            door=doors.get(nextDoor++);goal=door.position().relative(door.facing().getOpposite());
            currentVisitor.put("visitor_index",nextDoor-1);currentVisitor.put("awning",door.awning());currentVisitor.put("door",block(door.position()));
            currentVisitor.put("facing",door.facing().getName());currentVisitor.put("goal",block(goal));checkDoor(door);
            actor=EntityType.VILLAGER.create(level);require(actor!=null,"Actual native villager factory failed");
            currentVisitor.put("actor_uuid",actor.getUUID().toString());
            var selected=chooseStart();initial=selected.position();source=selected.contact();waypoint=selected.waypoint();
            currentVisitor.put("initial_position",point(Vec3.atBottomCenterOf(initial)));currentVisitor.put("selected_source_contact",source.receipt());
            currentVisitor.put("source_road_chunk",chunkPoint(source.road()));currentVisitor.put("opening_waypoint",block(waypoint));
            currentVisitor.put("opening_clearance",selected.openingClearance());currentVisitor.put("route_contract",ROUTE_CONTRACT);
            // This is the sole placement. No later setPos/teleport, body tick or ground flag is supplied.
            actor.setPos(Vec3.atBottomCenterOf(initial));
            actor.finalizeSpawn(level,level.getCurrentDifficultyAt(initial),MobSpawnType.COMMAND,null);
            actor.setAge(0);actor.setVillagerData(actor.getVillagerData().setProfession(VillagerProfession.NITWIT));actor.refreshBrain(level);actor.setPersistenceRequired();
            require(level.addFreshEntity(actor),"Actual native visitor admission failed");
            settleTicks=0;walkTicks=0;pathQueries=0;nativeInputs=0;walking=false;openingLeg=true;activeGoal=waypoint;
            opening=null;openingIndex=-1;doorIndex=-1;trace.clear();denials.clear();
            visitorPrepared=true;
        }

        private Start chooseStart(){
            var candidates=new ArrayList<Start>();
            for(var contact:frontage.contacts()){
                var chunk=level.getChunk(contact.road().x,contact.road().z,ChunkStatus.FULL,false);if(chunk==null)continue;
                var waypoints=new LinkedHashMap<Integer,BlockPos>();var clearances=new LinkedHashMap<Integer,Double>();
                for(int column:contact.columns()){
                    int first=column,last=column;while(contact.columns().contains(first-1))first--;while(contact.columns().contains(last+1))last++;
                    double clearance=Math.min(column+.5-first,last+.5-column);
                    if(clearance<actor.getBbWidth()/2.0)continue;
                    // The second footprint block leaves a full block behind the boundary before the handoff.
                    var target=switch(contact.side()){
                        case NORTH->new BlockPos(contact.footprint().getMinBlockX()+column,door.position().getY(),contact.footprint().getMinBlockZ()+1);
                        case SOUTH->new BlockPos(contact.footprint().getMinBlockX()+column,door.position().getY(),contact.footprint().getMaxBlockZ()-1);
                        case WEST->new BlockPos(contact.footprint().getMinBlockX()+1,door.position().getY(),contact.footprint().getMinBlockZ()+column);
                        case EAST->new BlockPos(contact.footprint().getMaxBlockX()-1,door.position().getY(),contact.footprint().getMinBlockZ()+column);
                        default->throw new IllegalStateException("Invalid native opening side");
                    };
                    if(clear(target)&&level.noCollision(actor,bodyAt(target))){waypoints.put(column,target);clearances.put(column,clearance);}
                }
                for(int z=contact.road().getMinBlockZ();z<=contact.road().getMaxBlockZ();z++)for(int x=contact.road().getMinBlockX();x<=contact.road().getMaxBlockX();x++){
                    int column=contact.side().getAxis()==Direction.Axis.Z?x-contact.footprint().getMinBlockX():z-contact.footprint().getMinBlockZ();
                    var target=waypoints.get(column);if(target==null)continue;
                    // One perpendicular approach is selected before admission; no alternative follows a failed walk.
                    int separation=contact.side().getAxis()==Direction.Axis.Z?Math.abs(z-target.getZ()):Math.abs(x-target.getX());
                    if(separation<7)continue;
                    int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
                    var at=new BlockPos(x,y,z);double distance=horizontal(Vec3.atBottomCenterOf(at),Vec3.atBottomCenterOf(door.position()));
                    if(distance<8||distance>24||!clear(at)||!asphalt(at)||!level.noCollision(actor,bodyAt(at))
                            ||!level.getEntities(actor,bodyAt(at)).isEmpty())continue;
                    candidates.add(new Start(at,contact,target,clearances.get(column),distance));
                }
            }
            // Prefer the centre of a wide authored run; actual native paths and crossings remain mandatory.
            return candidates.stream().min(Comparator.comparingDouble((Start value)->-value.openingClearance()).thenComparingDouble(Start::distance)
                    .thenComparingInt(value->value.position().getX()).thenComparingInt(value->value.position().getZ()))
                    .orElseThrow(()->new IllegalStateException("No actual clear Roads asphalt start within original 8–24 door distance and seven perpendicular grid steps of a clear authored opening for "+door));
        }

        private void tick(ServerTickEvent.Post event){
            if(event.getServer()!=server)return;
            if(result.isDone()){cleanup();return;}
            try{
                require(server.getLevel(level.dimension())==level,"Native market level changed during walking");ordinary();checkDoor(door);
                if(!walking){
                    require(++settleTicks<=SETTLE_LIMIT,"Native market visitor did not settle within 200 server ticks; actorTicks="+actor.tickCount);
                    if(actor.tickCount>=2&&actor.onGround())beginWalking();return;
                }
                require(++walkTicks<=WALK_LIMIT,"Native market visitor did not enter "+door+" within 400 real server ticks; trace="+trace);
                Vec3 previous=position(trace.getLast());sample();observeCrossings(previous,actor.position());
                if(openingLeg&&atOpeningWaypoint()&&walkTicks-lastInput>=10){
                    ordinary();checkSource();require(openingIndex>0&&openingIndex<trace.size()-1&&source.equals(opening)&&doorIndex<0,"Native waypoint handoff lacks its earlier actual opening before the shop front door");
                    finishLeg();openingLeg=false;activeGoal=goal;beginLeg();return;
                }
                if(!openingLeg&&arrived()){finishLeg();completeDoor();return;}
                drive();
            }catch(Throwable failure){fail(failure);}
        }

        private void beginWalking(){
            ordinary();walkStart=actor.position();currentVisitor.put("start",point(walkStart));checkSource();double distance=horizontal(walkStart,Vec3.atBottomCenterOf(door.position()));
            require(distance>=8&&distance<=24,"Settled native source left the original 8–24-block bound");
            require(clear(goal),"Actual shop inside goal lacks support or headroom");
            require(clear(waypoint)&&level.noCollision(actor,bodyAt(waypoint)),"Actual opening waypoint lacks support or body clearance");
            require(source.side().getAxis()==Direction.Axis.Z?actor.blockPosition().getX()==waypoint.getX():actor.blockPosition().getZ()==waypoint.getZ(),
                    "Ordinary settling left the selected perpendicular opening approach");
            walkStartTick=server.getTickCount();walkActorStart=actor.tickCount;walking=true;
            currentVisitor.put("walk_start_tick",walkStartTick);currentVisitor.put("walk_actor_start_tick",walkActorStart);
            sample();beginLeg();
        }

        private Path exactPath(){
            require(++pathQueries<=41,"Native market input query bound exceeded");
            actor.getNavigation().stop();Path path=actor.getNavigation().createPath(activeGoal,0);
            if(path==null||!path.canReach()||path.getEndNode()==null||!activeGoal.equals(path.getTarget())
                    ||path.getEndNode().x!=activeGoal.getX()||path.getEndNode().y!=activeGoal.getY()||path.getEndNode().z!=activeGoal.getZ())return null;
            return path;
        }

        private boolean issue(Path path){
            require(actor.getLastHurtByMob()==null&&actor.hurtTime==0,"Directed market walk cannot override a native emergency");
            require(++nativeInputs<=41,"Native market issued-input bound exceeded");lastInput=walkTicks;
            actor.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(activeGoal,1.0F,0));
            actor.getBrain().setMemory(MemoryModuleType.PATH,path);
            boolean accepted=actor.getNavigation().moveTo(path,1.0D);
            if(!accepted)denial("native_navigation_declined_its_computed_path");return accepted;
        }

        private void beginLeg(){
            currentLeg.clear();legStartIndex=trace.size()-1;legActorStart=actor.tickCount;
            currentLeg.put("kind",openingLeg?"opening":"shop");currentLeg.put("actor_uuid",actor.getUUID().toString());
            currentLeg.put("target",block(activeGoal));currentLeg.put("start_trace_index",legStartIndex);
            currentLeg.put("start_tick",server.getTickCount());currentLeg.put("start_actor_tick",legActorStart);currentLeg.put("start",point(actor.position()));
            var path=exactPath();require(path!=null&&path.getNodeCount()>=(openingLeg?8:2),"No exact native "+(openingLeg?"opening path of at least eight nodes":"additional shop path"));
            currentLeg.put("computed_path",nodes(path));boolean accepted=issue(path);currentLeg.put("navigation_accepted",accepted);
            currentLeg.put("input_sequence",nativeInputs);require(accepted&&actor.getNavigation().getPath()==path,"Native market leg did not accept its actual computed path");
            require(path.canReach()&&activeGoal.equals(path.getTarget())&&path.getNodeCount()>=(openingLeg?8:2)
                    &&path.getEndNode()!=null&&path.getEndNode().x==activeGoal.getX()&&path.getEndNode().y==activeGoal.getY()&&path.getEndNode().z==activeGoal.getZ(),
                    "Native navigation changed its issued exact leg");
            var issuedPath=nodes(path);currentLeg.remove("computed_path");currentLeg.put("native_path",issuedPath);currentLeg.put("native_path_end",issuedPath.getLast());
        }

        private void finishLeg(){
            ordinary();var box=actor.getBoundingBox();
            currentLeg.put("end_trace_index",trace.size()-1);currentLeg.put("end_tick",server.getTickCount());currentLeg.put("end_actor_tick",actor.tickCount);
            currentLeg.put("walk_ticks",trace.size()-1-legStartIndex);currentLeg.put("actor_ticks",actor.tickCount-legActorStart);currentLeg.put("end",point(actor.position()));
            currentLeg.put("end_body_box",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));
            currentLeg.put("on_ground",actor.onGround());currentLeg.put("no_ai",actor.isNoAi());currentLeg.put("no_gravity",actor.isNoGravity());currentLeg.put("no_physics",actor.noPhysics);
            legs.add(Map.copyOf(currentLeg));
        }

        private void drive(){
            var current=actor.getNavigation().getPath();
            if(actor.onGround()&&(current==null||!current.canReach()||!activeGoal.equals(current.getTarget()))&&walkTicks-lastInput>=10){
                require(actor.getLastHurtByMob()==null&&actor.hurtTime==0,"Directed market walk cannot override a native emergency");
                lastInput=walkTicks;var path=exactPath();
                if(path==null){denial("no_complete_native_path_at_current_grounded_pose");return;}issue(path);
            }
        }

        private void denial(String reason){denials.add(Map.of("tick",walkTicks,"position",point(actor.position()),"goal",block(activeGoal),"reason",reason));}
        private void sample(){trace.add(Map.of("server_tick",server.getTickCount(),"actor_tick",actor.tickCount,"position",point(actor.position())));}

        private void observeCrossings(Vec3 previous,Vec3 current){
            transitionPrevious=previous;transitionCurrent=current;transitionTraceIndex=trace.size()-1;transitionPending=true;
            boolean wasInside=footprint.contains(new ChunkPos(BlockPos.containing(previous)).toLong()),inside=footprint.contains(actor.chunkPosition().toLong());
            if(!wasInside&&inside){
                var crossed=frontage.contacts().stream().filter(contact->contact.road().equals(source.road())&&crosses(contact,previous,current,true)).findFirst()
                        .orElseThrow(()->new IllegalStateException("Actual native visitor crossed an unqualified market edge"));
                require(openingIndex<0,"Native visitor left and reentered the owned market footprint");opening=crossed;openingIndex=trace.size()-1;
            }
            if(openingIndex>=0&&doorIndex<0&&BlockPos.containing(previous).equals(door.position().relative(door.facing()))
                    &&BlockPos.containing(current).equals(door.position())&&crossesDoor(door,previous,current))doorIndex=trace.size()-1;
            transitionPending=false;
        }

        private boolean arrived(){
            if(!actor.onGround()||!actor.blockPosition().equals(goal)||actor.position().distanceToSqr(Vec3.atBottomCenterOf(goal))>=2.25||actor.getY()<goal.getY()-.1)return false;
            var body=actor.getBoundingBox();return switch(door.facing()){
                case NORTH->body.minZ>=door.position().getZ()+1;case SOUTH->body.maxZ<=door.position().getZ();
                case EAST->body.maxX<=door.position().getX();case WEST->body.minX>=door.position().getX()+1;default->false;
            };
        }

        private boolean atOpeningWaypoint(){
            if(!actor.onGround()||!actor.blockPosition().equals(waypoint)||actor.position().distanceToSqr(Vec3.atBottomCenterOf(waypoint))>=2.25||actor.getY()<waypoint.getY()-.1)return false;
            var body=actor.getBoundingBox();return switch(source.side()){
                case NORTH->body.minZ>=source.footprint().getMinBlockZ();case SOUTH->body.maxZ<=source.footprint().getMaxBlockZ()+1;
                case EAST->body.maxX<=source.footprint().getMaxBlockX()+1;case WEST->body.minX>=source.footprint().getMinBlockX();default->false;
            };
        }

        private void completeDoor(){
            ordinary();checkDoor(door);checkSource();require(openingIndex>0&&doorIndex>openingIndex,"Actual visitor did not cross the admitted opening and the named shop front door");
            require(legs.size()==2&&source.equals(opening)&&doorIndex>(int)legs.getFirst().get("end_trace_index"),"Actual shop front-door entry did not follow its completed opening leg");
            require(actor.tickCount-walkActorStart>=10&&server.getTickCount()-walkStartTick==walkTicks,"Native walking must retain actual actor/server tick progress");
            var box=actor.getBoundingBox();var row=new LinkedHashMap<String,Object>();row.put("awning",door.awning());row.put("door",block(door.position()));
            row.put("facing",door.facing().getName());row.put("goal",block(goal));row.put("actor_uuid",actor.getUUID().toString());row.put("profession","minecraft:nitwit");row.put("adult",!actor.isBaby());
            row.put("initial_position",point(Vec3.atBottomCenterOf(initial)));row.put("start",point(walkStart));row.put("source_road_chunk",chunkPoint(source.road()));
            row.put("start_road_block","roads:asphalt");row.put("native_road_lot",true);row.put("start_distance",horizontal(walkStart,Vec3.atBottomCenterOf(door.position())));
            row.put("settle_ticks",settleTicks);row.put("walk_ticks",walkTicks);row.put("actor_ticks",actor.tickCount-walkActorStart);row.put("walk_start_tick",walkStartTick);row.put("end_tick",server.getTickCount());
            row.put("opening_waypoint",block(waypoint));row.put("selected_source_contact",source.receipt());row.put("route_legs",List.copyOf(legs));
            row.put("native_path_queries",pathQueries);row.put("native_input_count",nativeInputs);row.put("end",point(actor.position()));
            row.put("body_box",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));row.put("whole_body_inside",true);
            row.put("no_ai",actor.isNoAi());row.put("no_gravity",actor.isNoGravity());row.put("no_physics",actor.noPhysics);row.put("on_ground",actor.onGround());
            row.put("opening_contact",opening.receipt());row.put("opening_crossing_index",openingIndex);row.put("door_crossing_index",doorIndex);
            row.put("native_walk_trace",List.copyOf(trace));row.put("native_path_denials",denials.size());
            row.put("native_path_denial_events",List.copyOf(denials));rows.add(Map.copyOf(row));
            actor.discard();actor=null;next();
        }

        private void ordinary(){
            require(actor!=null&&actor.isAlive()&&!actor.isNoAi()&&!actor.isNoGravity()&&!actor.noPhysics&&!actor.isPassenger()
                    &&!actor.isBaby()&&actor.getVillagerData().getProfession()==VillagerProfession.NITWIT,"Native market visitor lost ordinary adult body/AI state");
        }

        private void checkDoor(Door entry){
            require(footprint.contains(new ChunkPos(entry.position()).toLong()),"Actual shop door is outside the owned footprint");
            var state=level.getBlockState(entry.position());
            require(state.is(Blocks.BIRCH_DOOR)&&state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&state.getValue(DoorBlock.FACING)==entry.facing(),"Observed native shop door changed");
            var upper=level.getBlockState(entry.position().above());require(upper.is(Blocks.BIRCH_DOOR)&&upper.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER
                    &&upper.getValue(DoorBlock.FACING)==entry.facing(),"Native shop door pair changed");
            require(BuiltInRegistries.BLOCK.getKey(level.getBlockState(entry.position().above(3).relative(entry.facing())).getBlock()).toString().equals(entry.awning())
                    &&level.canSeeSky(entry.position().relative(entry.facing(),3).above()),"Named shop front lacks its actual awning or exterior approach");
        }

        private void checkSource(){
            var at=BlockPos.containing(walkStart);require(new ChunkPos(at).equals(source.road())&&asphalt(at),"Actual source Roads asphalt changed");
            var nativeGenerator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();var map=nativeGenerator.getContext(level).peekPlatMap(source.road().x,source.road().z);
            require(map!=null&&map.getLot(source.road().x-map.originX,source.road().z-map.originZ) instanceof RoadLot,"Actual source RoadLot changed");
        }

        private boolean clear(BlockPos at){
            return at.getY()>level.getMinBuildHeight()&&at.getY()+2<level.getMaxBuildHeight()&&level.getBlockState(at).isAir()
                    &&level.getBlockState(at.above()).isAir()&&!level.getBlockState(at.below()).getCollisionShape(level,at.below()).isEmpty();
        }
        private boolean asphalt(BlockPos at){return BuiltInRegistries.BLOCK.getKey(level.getBlockState(at.below()).getBlock()).toString().equals("roads:asphalt");}
        private AABB bodyAt(BlockPos at){double half=actor.getBbWidth()/2.0;return new AABB(at.getX()+.5-half,at.getY(),at.getZ()+.5-half,at.getX()+.5+half,at.getY()+actor.getBbHeight(),at.getZ()+.5+half);}
        private Map<String,Object> failureObservation(Throwable failure){
            var diagnostic=new LinkedHashMap<String,Object>();diagnostic.put("schema",1);diagnostic.put("status","failed");
            diagnostic.put("route_contract",ROUTE_CONTRACT);
            diagnostic.put("scope","partial observations only; not completed market walking");diagnostic.put("capture","before_native_actor_and_listener_cleanup");
            diagnostic.put("error",failure.toString());diagnostic.put("policy",CityMarketFrontagePolicy.POLICY);
            diagnostic.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));diagnostic.put("seed",level.getSeed());
            diagnostic.put("dimension",level.dimension().location().toString());diagnostic.put("frontage",frontage.receipt());
            diagnostic.put("server_tick",server.getTickCount());diagnostic.put("current_visitor",Map.copyOf(currentVisitor));
            diagnostic.put("visitor_prepared",visitorPrepared);diagnostic.put("completed_visitors",rows.size());diagnostic.put("completed_rows",List.copyOf(rows));
            diagnostic.put("settle_limit_ticks",SETTLE_LIMIT);diagnostic.put("walk_limit_ticks",WALK_LIMIT);
            if(visitorPrepared){
                diagnostic.put("settle_ticks",settleTicks);diagnostic.put("walk_ticks",walkTicks);diagnostic.put("walking",walking);
                diagnostic.put("native_walk_trace",List.copyOf(trace));diagnostic.put("native_path_denial_events",List.copyOf(denials));
                diagnostic.put("route_legs",List.copyOf(legs));diagnostic.put("active_leg",Map.copyOf(currentLeg));diagnostic.put("active_goal",block(activeGoal));
                diagnostic.put("native_path_queries",pathQueries);diagnostic.put("native_input_count",nativeInputs);
                diagnostic.put("opening_crossing_index",openingIndex);diagnostic.put("door_crossing_index",doorIndex);
                if(opening!=null)diagnostic.put("opening_contact",opening.receipt());
            }
            if(transitionPrevious!=null&&transitionCurrent!=null){
                var transition=new LinkedHashMap<String,Object>();transition.put("trace_index",transitionTraceIndex);
                transition.put("previous",point(transitionPrevious));transition.put("current",point(transitionCurrent));
                transition.put("previous_chunk",chunkPoint(new ChunkPos(BlockPos.containing(transitionPrevious))));
                transition.put("current_chunk",chunkPoint(new ChunkPos(BlockPos.containing(transitionCurrent))));
                transition.put("checks_completed",!transitionPending);diagnostic.put("last_observed_transition",Map.copyOf(transition));
                if(transitionPending)diagnostic.put("failed_transition",Map.copyOf(transition));
            }
            if(actor!=null){
                var body=actor.getBoundingBox();var state=new LinkedHashMap<String,Object>();state.put("actor_uuid",actor.getUUID().toString());
                state.put("position",point(actor.position()));state.put("chunk",chunkPoint(actor.chunkPosition()));state.put("actor_tick",actor.tickCount);
                state.put("body_box",List.of(body.minX,body.minY,body.minZ,body.maxX,body.maxY,body.maxZ));
                state.put("alive",actor.isAlive());state.put("no_ai",actor.isNoAi());state.put("no_gravity",actor.isNoGravity());state.put("no_physics",actor.noPhysics);
                state.put("on_ground",actor.onGround());state.put("passenger",actor.isPassenger());state.put("adult",!actor.isBaby());
                state.put("nitwit",actor.getVillagerData().getProfession()==VillagerProfession.NITWIT);
                if(currentVisitor.containsKey("walk_actor_start_tick"))state.put("actor_ticks",actor.tickCount-walkActorStart);
                diagnostic.put("actor_state",Map.copyOf(state));
            }
            return Map.copyOf(diagnostic);
        }

        private void fail(Throwable failure){
            Throwable reported=failure;
            try{reported=new FailedWalk(failure,failureObservation(failure));}
            catch(Throwable diagnosticFailure){if(diagnosticFailure!=failure)failure.addSuppressed(diagnosticFailure);}
            cleanup();result.completeExceptionally(reported);
        }
        private void cleanup(){
            if(closed)return;closed=true;
            if(registered){NeoForge.EVENT_BUS.unregister(ticks);NeoForge.EVENT_BUS.unregister(stopped);registered=false;}
            if(actor!=null){actor.discard();actor=null;}
        }
    }

    private static boolean crosses(Contact contact,Vec3 from,Vec3 to,boolean adjacentSamples){
        if(adjacentSamples&&(!new ChunkPos(BlockPos.containing(from)).equals(contact.road())
                ||!new ChunkPos(BlockPos.containing(to)).equals(contact.footprint())))return false;
        double boundary=switch(contact.side()){
            case NORTH->contact.footprint().getMinBlockZ();case SOUTH->contact.footprint().getMaxBlockZ()+1;
            case WEST->contact.footprint().getMinBlockX();case EAST->contact.footprint().getMaxBlockX()+1;default->Double.NaN;
        };
        double along=crossingAlong(contact.side(),boundary,from,to);if(!Double.isFinite(along))return false;
        int origin=contact.side().getAxis()==Direction.Axis.Z?contact.footprint().getMinBlockX():contact.footprint().getMinBlockZ();
        return contact.columns().contains((int)Math.floor(along)-origin);
    }

    private static boolean crossesDoor(Door door,Vec3 from,Vec3 to){
        double boundary=switch(door.facing()){
            case NORTH->door.position().getZ();case SOUTH->door.position().getZ()+1;case WEST->door.position().getX();case EAST->door.position().getX()+1;default->Double.NaN;
        };
        double along=crossingAlong(door.facing(),boundary,from,to);int origin=door.facing().getAxis()==Direction.Axis.Z?door.position().getX():door.position().getZ();
        return Double.isFinite(along)&&along>=origin&&along<origin+1&&Math.floor(from.y)==door.position().getY()&&Math.floor(to.y)==door.position().getY();
    }

    private static double crossingAlong(Direction side,double boundary,Vec3 from,Vec3 to){
        boolean alongZ=side.getAxis()==Direction.Axis.Z;double before=alongZ?from.z:from.x,after=alongZ?to.z:to.x;
        boolean inward=side==Direction.NORTH||side==Direction.WEST?before<boundary&&after>=boundary:before>=boundary&&after<boundary;
        if(!inward||after==before)return Double.NaN;double fraction=(boundary-before)/(after-before);
        return (alongZ?from.x:from.z)+fraction*((alongZ?to.x:to.z)-(alongZ?from.x:from.z));
    }

    @SuppressWarnings("unchecked") private static Vec3 position(Map<String,Object> sample){var p=(List<Double>)sample.get("position");return new Vec3(p.get(0),p.get(1),p.get(2));}
    private static double horizontal(Vec3 first,Vec3 second){return Math.hypot(first.x-second.x,first.z-second.z);}
    private static List<Double> point(Vec3 at){return List.of(at.x,at.y,at.z);}
    private static List<Integer> block(BlockPos at){return List.of(at.getX(),at.getY(),at.getZ());}
    private static List<Integer> chunkPoint(ChunkPos at){return List.of(at.x,at.z);}
    private static List<List<Integer>> nodes(Path path){var result=new ArrayList<List<Integer>>();for(int i=0;i<path.getNodeCount();i++){var n=path.getNode(i);result.add(List.of(n.x,n.y,n.z));}return List.copyOf(result);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
