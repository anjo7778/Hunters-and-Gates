package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.CityDevelopment;
import com.huntersandgates.citylife.CityLifeService;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native path component for the recorded HOUSE bed-edge contact. The floor,
 * bed and one initial body pose are explicit setup. Every subsequent body
 * position comes from ordinary native navigation and gravity. This proves no
 * construction, money, supplier travel, household occupancy or restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentBedDepartureGameTests {
    private NativeSocietyDevelopmentBedDepartureGameTests(){}

    @GameTest(template="empty",batch="huntersgates_development_bed_departure",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void groundedBedEdgeFollowsAnActualNativePathToFullFloor(GameTestHelper helper)throws Exception{
        new Departure(helper,false).start();
    }

    @GameTest(template="empty",batch="huntersgates_development_bed_airborne",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void airborneBodyCannotBorrowTheGroundedBedContactException(GameTestHelper helper)throws Exception{
        new Departure(helper,true).start();
    }

    @GameTest(template="empty",batch="huntersgates_development_bed_neighbor_finish",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void retiredExactFloorNodeAcrossBedEdgeFinishesThroughNativePhysics(GameTestHelper helper)throws Exception{
        new Departure(helper,false,true).start();
    }

    private static final class Departure implements AutoCloseable {
        final GameTestHelper h;final ServerLevel level;final boolean airborne,preciseNeighbor;
        final BlockPos head,floor,laterBed;
        final Method supported,occupied,safe,preciseFinish,travel;
        final List<ChunkPos> forced=new ArrayList<>();final Set<Long> chunks=new LinkedHashSet<>();
        final Map<BlockPos,BlockState> before=new LinkedHashMap<>(),authored=new LinkedHashMap<>();
        final Map<String,Object> proof=new LinkedHashMap<>();final List<Map<String,Object>> trace=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        TestHunters observer;Villager body,blocker;Vec3 initial,previous;
        Path airborneRoute;boolean supportRemoved;
        boolean admitted,closed,passed;double walked,largestStep;long started=-1;

        Departure(GameTestHelper helper,boolean airborne)throws Exception{this(helper,airborne,false);}
        Departure(GameTestHelper helper,boolean airborne,boolean preciseNeighbor)throws Exception{
            h=helper;level=h.getLevel();this.airborne=airborne;this.preciseNeighbor=preciseNeighbor;
            int x=1_800_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*32;
            int z=1_800_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*32;
            head=new BlockPos(x,72,z);floor=preciseNeighbor?head.offset(1,0,-1):head.offset(3,0,1);laterBed=head.offset(5,0,1);
            supported=method("supportedPath",ServerLevel.class,Villager.class,Path.class);
            occupied=method("occupiedPathStart",ServerLevel.class,Villager.class,Path.class);
            safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            preciseFinish=Class.forName("com.huntersandgates.citylife.HunterCityTravel")
                    .getDeclaredMethod("preciseFinishingClear",ServerLevel.class,net.minecraft.world.entity.Mob.class,BlockPos.class,Vec3.class);
            preciseFinish.setAccessible(true);
            travel=method("travelToWork",ServerLevel.class,Villager.class,BlockPos.class);
            try{
                for(int cx=(x>>4)-1;cx<=(x>>4)+1;cx++)for(int cz=(z>>4)-1;cz<=(z>>4)+1;cz++){
                    var chunk=new ChunkPos(cx,cz);chunks.add(chunk.toLong());level.getChunk(cx,cz);
                    if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(cx,cz,true);forced.add(chunk);}
                }
                for(int dx=-7;dx<=8;dx++)for(int dz=-7;dz<=8;dz++)for(int dy=-1;dy<=4;dy++)
                    put(head.offset(dx,dy,dz),dy==-1?Blocks.SMOOTH_QUARTZ.defaultBlockState():Blocks.AIR.defaultBlockState());
                bed(head);bed(laterBed);
                observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(head.offset(-4,0,4)));
                level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        void put(BlockPos pos,BlockState state){before.putIfAbsent(pos,level.getBlockState(pos));authored.put(pos,state);level.setBlock(pos,state,18);}
        void bed(BlockPos at){
            var bed=Blocks.LIGHT_BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH);
            put(at.north(),bed.setValue(BedBlock.PART,BedPart.FOOT));put(at,bed.setValue(BedBlock.PART,BedPart.HEAD));
        }
        void start(){
            NativeFixtureReadiness.run(h,preciseNeighbor?"development_bed_neighbor_finish":airborne?"development_bed_airborne":"development_bed_departure",
                    ()->NativeFixtureReadiness.ready(level,chunks,head.getY()),200,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    this::close,this::diagnostic);
        }
        void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The native body exists once");body.setPersistenceRequired();
                // This component starts with an awake native body leaving a
                // bed. Use the real initial sleep/wake lifecycle before its
                // sole declared placement; keep ordinary Brain and gravity.
                body.startSleeping(head);
                h.assertTrue(body.isSleeping(),"The declared initial body uses the actual native bed lifecycle");
                body.stopSleeping();
                h.assertTrue(!body.isSleeping()&&body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.LAST_WOKEN).orElse(-1L)==level.getGameTime(),
                        "The initial native waking receipt establishes an awake departure without assigning world time or disabling AI");
                proof.put("initial_native_wake_tick",level.getGameTime());
                initial=preciseNeighbor
                        ?new Vec3(head.getX()+1.1676949388,head.getY()+.5625,head.getZ()-1.090244173)
                        :new Vec3(head.getX()+.428492879,head.getY()+.5625,head.getZ()+1.1572221753);
                body.setPos(initial);previous=initial;started=level.getGameTime();
                h.assertTrue(level.addFreshEntity(body),"Only initial declared setup places the actual native body");
                observe("published");
                return;
            }
            observe("native_tick");
            h.assertTrue(level.getEntity(body.getUUID())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()
                    &&!body.isNoAi()&&!body.isNoGravity(),"The same body keeps ordinary native AI, gravity and identity");
            double delta=body.position().distanceTo(previous);previous=body.position();walked+=delta;largestStep=Math.max(largestStep,delta);
            h.assertTrue(delta<=1.5&&body.getY()>=head.getY()-.001&&body.getY()<=initial.y+.001,
                    "The actual body descends without jumping upward and keeps ordinary movement above the full floor");
            if(preciseNeighbor){finishNeighbor();return;}
            if(airborne){
                if(airborneRoute==null){
                    if(!body.onGround())return;
                    airborneRoute=body.getNavigation().createPath(floor,0);proof.put("airborne_native_path",path(airborneRoute));
                    h.assertTrue(exact(airborneRoute,floor)&&body.position().equals(initial),
                            "The original grounded body supplies a real native path before support is removed");
                    supportRemoved=true;level.setBlock(head,Blocks.AIR.defaultBlockState(),18);
                    level.setBlock(head.north(),Blocks.AIR.defaultBlockState(),18);return;
                }
                if(body.onGround())return;
                h.assertTrue(body.getY()<initial.y&&level.noCollision(body,body.getBoundingBox())
                                &&!(Boolean)occupied.invoke(null,level,body,airborneRoute),
                        "Actual native falling cannot borrow the original grounded path contact");
                passed=true;close();h.succeed();return;
            }
            if(!admitted){
                if(!body.onGround())return;
                h.assertTrue(body.position().equals(initial)&&Math.abs(body.getBoundingBox().getYsize()-1.95)<.001
                        &&level.getBlockState(body.blockPosition()).isAir(),
                        "Native grounding reproduces the recorded standing bed-edge pose with nominal feet in adjacent air");
                var path=body.getNavigation().createPath(floor,0);proof.put("grounded_native_path",path(path));
                h.assertTrue(exact(path,floor)&&path.getNodeCount()>=2&&!safe(path.getNode(0).asBlockPos()),
                        "The actual exact native route exercises its unsupported nominal first node");
                for(int i=1;i<path.getNodeCount();i++)h.assertTrue(safe(path.getNode(i).asBlockPos()),
                        "Every later actual native node has full support and a clear standing body");
                h.assertTrue((Boolean)occupied.invoke(null,level,body,path)&&(Boolean)supported.invoke(null,level,body,path),
                        "Only the actually occupied fractional bed contact admits its real native departure");
                guards(path);
                h.assertTrue(body.position().equals(initial)&&body.getNavigation().getPath()==null,
                        "Queries and negative controls do not install movement or relocate the worker");
                path=body.getNavigation().createPath(floor,0);
                h.assertTrue(exact(path,floor)&&(Boolean)supported.invoke(null,level,body,path)&&body.getNavigation().moveTo(path,1),
                        "The admitted actual route is installed through ordinary native navigation");
                admitted=true;return;
            }
            if(body.onGround()&&Math.abs(body.getY()-head.getY())<.01&&body.distanceToSqr(Vec3.atBottomCenterOf(floor))<=1){
                h.assertTrue(walked>2&&level.getGameTime()>started&&safe(body.blockPosition()),
                        "The original body actually descends from bed contact and walks to the full supported floor");
                passed=true;observe("arrived_on_floor");close();h.succeed();return;
            }
            // Native grounding can lag the loss of real bed contact. Keep the
            // production retry hold until an exact supported route is available.
            if(!body.onGround())return;
            var active=body.getNavigation().getPath();
            if(active==null||body.getNavigation().isDone()||!active.getTarget().equals(floor)){
                body.getNavigation().stop();
                var next=body.getNavigation().createPath(floor,0);
                boolean ready=exact(next,floor)&&(Boolean)supported.invoke(null,level,body,next);
                proof.putIfAbsent("first_native_retry",Map.of("path",path(next),"admitted",ready,
                        "position",List.of(body.getX(),body.getY(),body.getZ()),"grounded",body.onGround()));
                if(ready)body.getNavigation().moveTo(next,1);
            }
        }
        void finishNeighbor()throws ReflectiveOperationException{
            if(!body.onGround())return;
            if(!admitted){
                h.assertTrue(body.position().equals(initial)&&!body.blockPosition().equals(floor)
                                &&body.distanceToSqr(Vec3.atBottomCenterOf(floor))<=1&&safe(floor),
                        "The actual retained bed contact is within the original finish bound across the nominal block boundary");
                boolean clear=(Boolean)preciseFinish.invoke(null,level,body,floor,Vec3.atBottomCenterOf(floor));
                proof.put("neighbor_finish_initial_clear",clear);
                h.assertTrue(clear,"The original clear horizontal/descent sweep admits the nearby exact floor node across this boundary");
                var saved=level.getBlockState(floor);
                try{
                    level.setBlock(floor,Blocks.STONE.defaultBlockState(),18);
                    h.assertTrue(!(Boolean)preciseFinish.invoke(null,level,body,floor,Vec3.atBottomCenterOf(floor)),
                            "An actual blocked descent remains denied");
                }finally{level.setBlock(floor,saved,18);}
                blocker=EntityType.VILLAGER.create(level);h.assertTrue(blocker!=null,"The foreign final-floor occupant exists");
                blocker.setPos(Vec3.atBottomCenterOf(floor));
                try{
                    h.assertTrue(level.addFreshEntity(blocker)
                                    &&!(Boolean)preciseFinish.invoke(null,level,body,floor,Vec3.atBottomCenterOf(floor)),
                            "A living foreign body keeps the exact final descent denied");
                }finally{blocker.discard();blocker=null;}
                var far=floor.east(3);
                h.assertTrue(!(Boolean)preciseFinish.invoke(null,level,body,far,Vec3.atBottomCenterOf(far)),
                        "The original one-block finishing bound still denies a distant floor");
                h.assertTrue(body.position().equals(initial)&&body.getNavigation().getPath()==null,
                        "Read-only finishing queries and negative controls never install a route or move the body");
                admitted=true;
            }
            if(Math.abs(body.getY()-head.getY())<.01&&body.distanceToSqr(Vec3.atBottomCenterOf(floor))<=.25*.25){
                h.assertTrue(walked>.2&&level.getGameTime()>started&&safe(body.blockPosition()),
                        "The same ordinary native body actually descends and reaches the unchanged precise floor tolerance");
                passed=true;observe("neighbor_arrived_on_floor");close();h.succeed();return;
            }
            h.assertTrue((Boolean)travel.invoke(null,level,body,floor),
                    "The original travel owner admits only its exact supported native route");
        }
        void guards(Path positive)throws ReflectiveOperationException{
            var later=body.getNavigation().createPath(laterBed.above(),0);proof.put("later_partial_native_path",path(later));
            boolean laterPartial=false;if(later!=null)for(int i=1;i<later.getNodeCount();i++)if(!safe(later.getNode(i).asBlockPos()))laterPartial=true;
            h.assertTrue(exact(later,laterBed.above())&&laterPartial&&!(Boolean)supported.invoke(null,level,body,later),
                    "A real native route onto a later bed top remains denied after the occupied-contact exception");
            var headState=level.getBlockState(head);var footState=level.getBlockState(head.north());
            try{
                level.setBlock(head,Blocks.AIR.defaultBlockState(),18);level.setBlock(head.north(),Blocks.AIR.defaultBlockState(),18);
                h.assertTrue(body.onGround()&&!(Boolean)occupied.invoke(null,level,body,positive),
                        "A stale native onGround flag cannot replace the actual removed support surface");
            }finally{level.setBlock(head.north(),footState,18);level.setBlock(head,headState,18);}
            blocker=EntityType.VILLAGER.create(level);h.assertTrue(blocker!=null,"A real foreign descent occupant is available");
            blocker.setPos(Vec3.atBottomCenterOf(positive.getNode(1).asBlockPos()));
            try{
                h.assertTrue(level.addFreshEntity(blocker)&&!safe(positive.getNode(1).asBlockPos())
                        &&!(Boolean)occupied.invoke(null,level,body,positive)&&!(Boolean)supported.invoke(null,level,body,positive),
                        "An actual living body blocking the next supported descent keeps the original route denied");
            }finally{blocker.discard();blocker=null;}
        }
        boolean safe(BlockPos pos)throws ReflectiveOperationException{return (Boolean)safe.invoke(null,level,pos,body);}
        void observe(String stage){if(body!=null&&trace.size()<202){
            var frame=new LinkedHashMap<String,Object>();frame.put("stage",stage);frame.put("tick",level.getGameTime());frame.put("day_time",level.getDayTime());
            frame.put("position",List.of(body.getX(),body.getY(),body.getZ()));frame.put("grounded",body.onGround());frame.put("path",path(body.getNavigation().getPath()));
            frame.put("move_wanted",body.getMoveControl().hasWanted());frame.put("wanted",List.of(body.getMoveControl().getWantedX(),body.getMoveControl().getWantedY(),body.getMoveControl().getWantedZ()));
            frame.put("sleeping",body.isSleeping());frame.put("pose",body.getPose().name());
            frame.put("home",body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME).map(Object::toString).orElse("none"));
            frame.put("walk_target",body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).map(w->w.getTarget().currentBlockPosition().toShortString()).orElse("none"));
            trace.add(frame);
        }}
        String diagnostic(){return NativeFixtureReadiness.describe(level,chunks,head.getY(),setupStarted)+"/body="+(body==null?"none":body.position())
                +"/admitted="+admitted+"/walked="+walked+"/largest_step="+largestStep;}
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);receipt.put("scope","Declared original bed-edge geometry; native path admission and physical floor departure only");
                receipt.put("proof",proof);receipt.put("trace",trace);receipt.put("walked",walked);receipt.put("largest_step",largestStep);receipt.put("diagnostic",diagnostic());
                var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/"+(airborne?"bed-edge-airborne.json":"bed-edge-native-movement.json"));
                Files.createDirectories(file.getParent());Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){if(passed)throw new IllegalStateException("Native bed departure requires its actual receipt",failure);}
            finally{
                if(blocker!=null)blocker.discard();if(body!=null)body.discard();
                if(supportRemoved)for(var pos:List.of(head.north(),head))
                    if(level.getBlockState(pos).isAir())level.setBlock(pos,authored.get(pos),18);
                for(var entry:before.entrySet())if(level.getBlockState(entry.getKey()).equals(authored.get(entry.getKey())))level.setBlock(entry.getKey(),entry.getValue(),18);
                if(observer!=null)observer.close();for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            }
        }
    }
    private static Method method(String name,Class<?>...types)throws ReflectiveOperationException{var m=CityDevelopment.class.getDeclaredMethod(name,types);m.setAccessible(true);return m;}
    private static boolean exact(Path path,BlockPos target){return path!=null&&path.canReach()&&path.getTarget().equals(target)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(target);}
    private static Map<String,Object> path(Path path){
        if(path==null)return Map.of("present",false);var nodes=new ArrayList<String>();for(int i=0;i<path.getNodeCount();i++)nodes.add(path.getNode(i).asBlockPos().toShortString());
        return Map.of("present",true,"target",path.getTarget().toShortString(),"reachable",path.canReach(),"index",path.getNextNodeIndex(),"nodes",nodes);
    }
}
