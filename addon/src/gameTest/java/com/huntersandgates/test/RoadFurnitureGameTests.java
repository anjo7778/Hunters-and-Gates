package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.Map;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RoadFurnitureGameTests {
    private static final TicketType<ChunkPos> COLD_FULL=TicketType.create("huntersgates_signal_test_full",Comparator.comparingLong(ChunkPos::toLong));
    record Fixture(List<Country> countries, CityTerrainSurvey.Result terrain, CitySitePlan cities, RoadNetworkPlan graph,
                   InfrastructurePlan infrastructure, RoadConstructionPlan road, RoadFurniturePlan furniture) {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void nativeSignsAndMarkedCrossingsAreActualRoadBlocksWithClearCarriageways(GameTestHelper helper) {
        var f = fixture(23, 0, 0);
        helper.assertTrue(!f.furniture().signals().isEmpty() && f.furniture().snapshot().signs().stream().filter(s -> s.id().startsWith("address/")).count() == f.infrastructure().facilities().size(),
                "Every generated service has a real reserved street-address sign, and city junctions have controls");
        var keys = new java.util.TreeSet<Long>();
        for (var sign : f.furniture().snapshot().signs()) keys.add(ChunkPos.asLong(sign.point().x() >> 4, sign.point().z() >> 4));
        for (var signal : f.furniture().signals()) for (int x = (signal.junction().x() - 16) >> 4; x <= (signal.junction().x() + 16) >> 4; x++)
            for (int z = (signal.junction().z() - 16) >> 4; z <= (signal.junction().z() + 16) >> 4; z++) keys.add(ChunkPos.asLong(x, z));
        int nativeSigns = 0, crossings = 0;
        for (long key : keys) {
            var chunk = chunk(helper.getLevel(), new ChunkPos(key)); RoadConstruction.build(chunk, f.road());
            int written = RoadFurnitureGeneration.build(chunk, f.road(), f.furniture(), helper.getLevel().registryAccess());
            helper.assertTrue(written <= RoadFurnitureGeneration.MAX_WRITES, "Furniture construction stays inside its fixed chunk budget");
            for (var sign : f.furniture().signs(chunk.getPos().x, chunk.getPos().z)) {
                var entity = chunk.getBlockEntity(new BlockPos(sign.point().x(), sign.y(), sign.point().z()));
                helper.assertTrue(entity instanceof SignBlockEntity, "The address is an actual vanilla sign block entity");
                var nativeSign = (SignBlockEntity) entity;
                helper.assertTrue(!nativeSign.hasLevel() && nativeSign.isWaxed(), "ProtoChunk signs load native text without attaching a Level or sending live updates");
                var saved = nativeSign.saveWithFullMetadata(helper.getLevel().registryAccess());
                var replay = (SignBlockEntity) BlockEntity.loadStatic(nativeSign.getBlockPos(), nativeSign.getBlockState(), saved, helper.getLevel().registryAccess());
                helper.assertTrue(replay != null && !replay.hasLevel() && replay.isWaxed(), "The native sign remains valid through unattached chunk serialization");
                for (boolean front : new boolean[]{true, false}) for (int line = 0; line < 4; line++) helper.assertTrue(
                        nativeSign.getText(front).getMessage(line, false).getString().equals(sign.lines().get(line))
                                && replay.getText(front).getMessage(line, false).getString().equals(sign.lines().get(line)),
                        "Both native visible faces survive saving with the frozen service and street text");
                nativeSigns++;
            }
            for (var head : f.furniture().heads(chunk.getPos().x, chunk.getPos().z)) helper.assertTrue(
                    chunk.getBlockState(new BlockPos(head.point().x(), head.groundY() + 4, head.point().z())).is(Blocks.RED_STAINED_GLASS),
                    "Physical signals begin in the fail-closed red state");
            for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++)
                for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                    var column = f.road().surface(x, z); if (column.isEmpty() || column.get().shoulder()) continue;
                    helper.assertTrue(RoadConstruction.traversableColumn(chunk, x, z, column.get()), "Posts and signboards cannot consume any of the thirteen driveable blocks");
                    if (chunk.getBlockState(new BlockPos(x, column.get().floorY(), z)).is(Blocks.WHITE_CONCRETE)) crossings++;
                }
        }
        helper.assertTrue(nativeSigns == f.furniture().snapshot().signs().size() && crossings > 0,
                "All declared signs exist and actual crosswalk striping was painted");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void frozenSignsSignalGeometryAndLabelsSurviveNativeCheckpointAndCosmeticRenames(GameTestHelper helper) {
        var f = fixture(9, 0, 0); var original = RoadConstructionSavedData.create(f.road(), f.furniture()).save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = RoadConstructionSavedData.load(original, helper.getLevel().registryAccess());
        var restored = loaded.restore(f.graph(), f.cities(), f.terrain(), f.road().snapshot().access(), List.of());
        var renamed = List.of(f.countries().getFirst().edited("Renamed country", "Renamed capital", Policy.defaults()));
        var furniture = RoadFurniturePlan.restore(loaded.furniture().orElseThrow(), restored, f.infrastructure(), f.graph(), renamed);
        helper.assertTrue(furniture.snapshot().equals(f.furniture().snapshot()) && original.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Reload preserves original native sign text and exact signal positions without revising old construction");
        var future = original.copy(); future.getCompound("furniture").putInt("policy", 2);
        var quarantined = RoadConstructionSavedData.load(future, helper.getLevel().registryAccess());
        helper.assertTrue(!quarantined.healthy() && future.equals(quarantined.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Unrecognized signal policy preserves the saved checkpoint and cannot replace physical controls");
        for (int tick = 0; tick < RoadFurnitureServer.CYCLE_TICKS; tick++) helper.assertTrue(
                !(RoadFurnitureServer.signalAllows(tick, true) && RoadFurnitureServer.signalAllows(tick, false))
                        && (!RoadFurnitureServer.walkAllows(tick) || !RoadFurnitureServer.signalAllows(tick, true) && !RoadFurnitureServer.signalAllows(tick, false)),
                "Opposing road axes and pedestrians cannot receive conflicting green phases");
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_road_signals_ticking",timeoutTicks=6000)
    @SuppressWarnings("unchecked")
    public static void coldFullSignalHeadsStayGeneratedUntilNativeEntityTickingThenCycleNormally(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var f=fixture(23,1_501_280,1_500_000);
        var head=f.furniture().signals().getFirst().heads().getFirst();
        var vehicle=new BlockPos(head.point().x(),head.groundY()+4,head.point().z());var pedestrian=vehicle.below();var position=new ChunkPos(vehicle);
        var field=RoadFurnitureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
        var active=(Map<ServerLevel,Object>)field.get(null);var previous=active.get(level);
        boolean[] finished={false},cleaned={false};int[] ticks={0},phase={0},readyWait={0},liveTicks={0};boolean[] green={false},walk={false};
        var fullHalo=new java.util.ArrayList<ChunkPos>(25);long[] forcedAt={0};
        helper.assertTrue(!level.getForcedChunks().contains(position.toLong()),"The remote signal fixture starts outside all forced simulation chunks");
        Runnable cleanup=()->{
            if(cleaned[0])return;cleaned[0]=true;
            RoadFurnitureServer.clear(level);if(previous!=null)active.put(level,previous);
            try{level.setChunkForced(position.x,position.z,false);}
            finally{for(var at:fullHalo)level.getChunkSource().removeRegionTicket(COLD_FULL,at,0,at);}
        };
        try{
            // Native ENTITY_TICKING promotion requires a radius-two FULL halo.
            // Prepare those 25 terrain prerequisites using individual radius-
            // zero tickets: no ticket here permits entity ticking. A radius-two
            // region ticket would incorrectly activate the cold control itself.
            for(int x=position.x-2;x<=position.x+2;x++)for(int z=position.z-2;z<=position.z+2;z++){
                var at=new ChunkPos(x,z);level.getChunkSource().addRegionTicket(COLD_FULL,at,0,at);fullHalo.add(at);
                level.getChunk(x,z);
            }
            var generated=chunk(level,position);RoadConstruction.build(generated,f.road());RoadFurnitureGeneration.build(generated,f.road(),f.furniture(),level.registryAccess());
            for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++){
                var column=f.road().surface(x,z);if(column.isEmpty())continue;
                for(int y=column.get().floorY()-1;y<=column.get().floorY()+RoadConstructionPlan.CLEARANCE+2;y++){
                    var at=new BlockPos(x,y,z);level.setBlock(at,generated.getBlockState(at),2);
                }
            }
            RoadFurnitureServer.initialize(level,f.road(),f.furniture());RoadFurnitureServer.loadedChunk(level,position.x,position.z);
            helper.assertTrue(!level.isPositionEntityTicking(vehicle),"A real distant FULL-only ticket must not simulate road entities");
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                ticks[0]++;
                helper.assertTrue(level.getChunkSource().getChunkNow(position.x,position.z)!=null,"The actual cold FULL chunk remains loaded for the complete comparison");
                if(phase[0]==0){
                    helper.assertTrue(!level.isPositionEntityTicking(vehicle),"Read-only FULL access remains outside native entity simulation");
                    RoadFurnitureServer.tick(level);
                    helper.assertTrue(level.getBlockState(vehicle).is(Blocks.RED_STAINED_GLASS)&&level.getBlockState(pedestrian).is(Blocks.BLACK_STAINED_GLASS),
                            "A generation-only FULL chunk retains its exact constructed red/black heads through a complete real signal cycle");
                    if(ticks[0]>RoadFurnitureServer.CYCLE_TICKS){
                        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_SIGNAL_COLD_PASSED game_tick={} fixture_ticks={} chunk={} entity_ticking=false",level.getGameTime(),ticks[0],position);
                        level.setChunkForced(position.x,position.z,true);forcedAt[0]=System.nanoTime();phase[0]=1;
                    }
                    return;
                }
                if(!level.isPositionEntityTicking(vehicle)||!level.areEntitiesLoaded(position.toLong())){
                    if(++readyWait[0]>=4000)helper.fail("Native signal entity-chunk readiness did not complete after the ordinary forced ticket: "
                            +signalReadiness(level,position,vehicle,fullHalo,forcedAt[0],readyWait[0]));
                    // Unpaced GameTest ticks can outrun native entity IO. Service native
                    // tasks for at most one ordinary tick, then allow the normal entity
                    // manager tick to consume completed work. Keep the original poll limit.
                    long sliceEnd=System.nanoTime()+50_000_000L;
                    level.getServer().managedBlock(()->(level.isPositionEntityTicking(vehicle)
                            &&level.areEntitiesLoaded(position.toLong()))||System.nanoTime()>=sliceEnd);
                    return;
                }
                if(phase[0]==1)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_SIGNAL_READY {}",
                        signalReadiness(level,position,vehicle,fullHalo,forcedAt[0],readyWait[0]));
                phase[0]=2;liveTicks[0]++;RoadFurnitureServer.tick(level);
                boolean allowVehicle=RoadFurnitureServer.signalAllows(level.getGameTime(),head.eastWest()),allowWalk=RoadFurnitureServer.walkAllows(level.getGameTime());
                helper.assertTrue(level.getBlockState(vehicle).is(allowVehicle?Blocks.LIME_STAINED_GLASS:Blocks.RED_STAINED_GLASS)
                                &&level.getBlockState(pedestrian).is(allowWalk?Blocks.WHITE_STAINED_GLASS:Blocks.BLACK_STAINED_GLASS),
                        "The same actual heads follow their native game-time phase after genuine entity ticking becomes available");
                green[0]|=allowVehicle;walk[0]|=allowWalk;
                if(liveTicks[0]>RoadFurnitureServer.CYCLE_TICKS){
                    helper.assertTrue(green[0]&&walk[0],"The actually ticking head completes both vehicle green and pedestrian WALK phases");
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_SIGNAL_LIVE_PASSED game_tick={} live_ticks={} chunk={} entity_ticking={} entities_loaded={}",level.getGameTime(),liveTicks[0],position,level.isPositionEntityTicking(vehicle),level.areEntitiesLoaded(position.toLong()));
                    finished[0]=true;cleanup.run();helper.succeed();
                }
            }catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}
        });
    }

    /** At most 25 already-held positions; observation cannot complete a native future. */
    private static String signalReadiness(ServerLevel level,ChunkPos position,BlockPos vehicle,
                                          List<ChunkPos> fullHalo,long forcedAt,int readyTicks){
        var missing=fullHalo.stream().filter(at->level.getChunkSource().getChunkNow(at.x,at.z)==null).toList();
        return "chunk="+position+"/forced="+level.getForcedChunks().contains(position.toLong())
                +"/full="+(level.getChunkSource().getChunkNow(position.x,position.z)!=null)
                +"/entities_loaded="+level.areEntitiesLoaded(position.toLong())
                +"/entity_ticking="+level.isPositionEntityTicking(vehicle)
                +"/distance="+level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(position.toLong())
                +"/full_halo="+(fullHalo.size()-missing.size())+"/"+fullHalo.size()+"/missing="+missing
                +"/ready_ticks="+readyTicks+"/game_tick="+level.getGameTime()
                +"/forced_wall_ms="+(System.nanoTime()-forcedAt)/1_000_000;
    }

    /** Native FULL-only access with deliberately persisted-style stale lamps.
     * The cold-to-live test independently checks actual native activation. */
    @GameTest(template="empty",batch="huntersgates_road_stale_cold_signal",timeoutTicks=800)
    @SuppressWarnings("unchecked")
    public static void staleColdGreenAndWalkLampsNeverAuthorizeNativeCrossings(GameTestHelper helper)throws Exception{
        var level=helper.getLevel();var f=fixture(23,1_561_280,1_560_000);
        var signal=f.furniture().signals().getFirst();var head=signal.heads().getFirst();
        var vehicle=new BlockPos(head.point().x(),head.groundY()+4,head.point().z());
        var pedestrian=vehicle.below();var position=new ChunkPos(vehicle);
        var approach=head.approach();int dx=approach.getStepX(),dz=approach.getStepZ();
        var center=new Vec3(signal.junction().x()+.5,signal.groundY()+1,signal.junction().z()+.5);
        var driver=center.add(18*dx,0,18*dz);var destination=center.add(-18*dx,0,-18*dz);
        var heading=new Vec3(-dx,0,-dz);
        var walkFrom=center.add(10*dx-8*dz,0,10*dz+8*dx);
        var walkTo=center.add(10*dx+8*dz,0,10*dz-8*dx);
        // Independently establish that the chosen curb and inward movement
        // select exactly this authored crossing; unrelated red heads cannot
        // make the stale-WALK negative control accidentally pass.
        int matching=0;boolean selected=false;
        for(var candidate:f.furniture().near(((int)Math.floor(walkFrom.x))>>4,((int)Math.floor(walkFrom.z))>>4)){
            for(var crossing:candidate.heads()){
                var arm=crossing.approach();
                double x=walkFrom.x-candidate.junction().x()-.5,z=walkFrom.z-candidate.junction().z()-.5;
                double along=x*arm.getStepX()+z*arm.getStepZ(),across=-x*arm.getStepZ()+z*arm.getStepX();
                double inward=-(walkTo.x-walkFrom.x)*arm.getStepZ()+(walkTo.z-walkFrom.z)*arm.getStepX();
                if(along>=8&&along<=13&&Math.abs(across)>=5&&Math.abs(across)<=11&&across*inward<0){
                    matching++;selected|=candidate.equals(signal)&&crossing.equals(head);
                }
            }
        }
        helper.assertTrue(matching==1&&selected,"The test sidewalk selects only its authored crossing");
        var field=RoadFurnitureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
        var active=(Map<ServerLevel,Object>)field.get(null);var previous=active.get(level);
        var original=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        boolean[] finished={false},cleaned={false},greenSeen={false},walkSeen={false};int[] ticks={0};
        helper.assertTrue(!level.getForcedChunks().contains(position.toLong()),"The stale-lamp fixture starts without a forced simulation chunk");
        Runnable cleanup=()->{
            if(cleaned[0])return;cleaned[0]=true;
            try{
                for(var entry:original.entrySet())level.setBlock(entry.getKey(),entry.getValue(),2);
            }finally{
                RoadFurnitureServer.clear(level);if(previous!=null)active.put(level,previous);
                level.getChunkSource().removeRegionTicket(COLD_FULL,position,0,position);
            }
        };
        try{
            level.getChunkSource().addRegionTicket(COLD_FULL,position,0,position);level.getChunk(position.x,position.z);
            helper.assertTrue(!level.isPositionEntityTicking(vehicle),"The real FULL-only ticket does not enable entity ticking");
            for(var at:List.of(vehicle,pedestrian)){
                var state=level.getBlockState(at);
                helper.assertTrue(!state.hasBlockEntity()&&level.getBlockEntity(at)==null,"Disposable lamp cells never replace existing block entities");
                original.put(at,state);
            }
            RoadFurnitureServer.initialize(level,f.road(),f.furniture());RoadFurnitureServer.loadedChunk(level,position.x,position.z);
            // Actual loaded blocks model a previous saved green/WALK, not a
            // clock override or a synthetic readiness result.
            level.setBlock(vehicle,Blocks.LIME_STAINED_GLASS.defaultBlockState(),2);
            level.setBlock(pedestrian,Blocks.WHITE_STAINED_GLASS.defaultBlockState(),2);
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                ticks[0]++;
                helper.assertTrue(level.getChunkSource().getChunkNow(position.x,position.z)!=null
                                &&!level.isPositionEntityTicking(vehicle)&&!level.getForcedChunks().contains(position.toLong()),
                        "The original lamp chunk remains FULL-only without forcing entity simulation");
                RoadFurnitureServer.tick(level);
                helper.assertTrue(level.getBlockState(vehicle).is(Blocks.LIME_STAINED_GLASS)
                                &&level.getBlockState(pedestrian).is(Blocks.WHITE_STAINED_GLASS),
                        "Cold signal decisions leave actual stale lamp blocks untouched");
                if(RoadFurnitureServer.signalAllows(level.getGameTime(),head.eastWest())){
                    var diagnostic=RoadFurnitureServer.diagnostics(level,driver,destination,heading);
                    helper.assertTrue("head_chunk_not_entity_ready".equals(diagnostic.get("signalReason"))
                                    &&head.point().toString().equals(diagnostic.get("signalHead"))
                                    &&"false".equals(diagnostic.get("signalHeadEntityTicking"))
                                    &&RoadFurnitureServer.shouldStop(level,driver,destination,heading),
                            "During the real vehicle-green phase the exact stale physical green cannot authorize passage");
                    greenSeen[0]=true;
                }
                if(RoadFurnitureServer.walkAllows(level.getGameTime())){
                    helper.assertTrue(!RoadFurnitureServer.mayCross(level,walkFrom,walkTo),
                            "During the real WALK phase the selected stale white lamp cannot admit a new pedestrian");
                    walkSeen[0]=true;
                }
                if(ticks[0]>RoadFurnitureServer.CYCLE_TICKS){
                    helper.assertTrue(greenSeen[0]&&walkSeen[0],"Both actual allowed phases were observed within one native cycle");
                    finished[0]=true;cleanup.run();helper.succeed();
                }
            }catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}
        });
    }

    static Fixture fixture(long seed, int originX, int originZ) {
        var countries = List.of(new Country(0, "Signal country", "Council", "Association",
                new Bounds(originX - 1024, originZ - 1024, originX + 1024, originZ + 1024),
                List.of(new City(0, "Signal capital", originX + 8, originZ + 8, 64, true)), Policy.defaults()));
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var cities = CitySitePlan.of(seed, terrain.countries()); var graph = RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain);
        var infrastructure = InfrastructurePlan.create(seed, terrain.countries(), cities, terrain, graph);
        var access = RoadAccessPlanner.create(graph, List.of(), infrastructure, terrain.countries());
        var road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (x, z) -> new CityTerrainSurvey.Heights(70, 70));
        var furniture = RoadFurniturePlan.create(road, infrastructure, graph, terrain.countries());
        return new Fixture(terrain.countries(), terrain, cities, graph, infrastructure, road, furniture);
    }
    static ProtoChunk chunk(ServerLevel level, ChunkPos position) {
        var chunk = new ProtoChunk(position, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null); chunk.setPersistedStatus(ChunkStatus.CARVERS);
        for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
            chunk.setBlockState(new BlockPos(x, 70, z), Blocks.STONE.defaultBlockState(), false);
        return chunk;
    }
}
