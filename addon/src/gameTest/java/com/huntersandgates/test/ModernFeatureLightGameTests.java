package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureLighting;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Isolated native input-policy proof. The reflected scope changes neither
 * world activation nor native chunk scheduling. It is not independent-world
 * generation-order acceptance; that still requires the full-height gate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ModernFeatureLightGameTests {
    @GameTest(template="empty",timeoutTicks=400)
    public static void nativeFeatureLightingUsesPreLightInputsAndRestoresSharedEngine(GameTestHelper helper){
        ServerLevel level=helper.getLevel();
        helper.assertTrue(level.dimensionType().hasSkyLight(),"This real native lighting fixture requires the ordinary skylit test dimension");
        BlockPos dark=helper.absolutePos(new BlockPos(2,2,2)),snow=helper.absolutePos(new BlockPos(5,2,5));
        // All changes remain inside the existing 8 x 5 x 8 template. The first
        // air cell has six opaque neighbours; the second has a real adjacent
        // light source. Native asynchronous lighting supplies the contrast.
        level.setBlockAndUpdate(dark,Blocks.AIR.defaultBlockState());
        for(Direction direction:Direction.values())level.setBlockAndUpdate(dark.relative(direction),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(snow.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(snow,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(snow.east(),Blocks.SEA_LANTERN.defaultBlockState());
        ChunkPos origin=new ChunkPos(dark);
        ChunkAccess center=level.getChunkSource().getChunkNow(origin.x,origin.z);
        helper.assertTrue(center!=null,"The native structure fixture already owns its loaded chunk");
        WorldGenRegion region=new WorldGenRegion(level,StaticCache2D.create(origin.x,origin.z,1,(x,z)->null),
                ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES),center){
            @Override public ChunkAccess getChunk(int x,int z,ChunkStatus status,boolean required){
                // Block survival predicates use actual placed native blocks,
                // but this fixture cannot request a new generation dependency.
                ChunkAccess present=level.getChunkSource().getChunkNow(x,z);
                if(present==null)throw new IllegalStateException("Light input regression tried to request a world chunk");
                return present;
            }
        };
        var cold=level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.SNOWY_PLAINS).value();
        LevelLightEngine shared=level.getLightEngine();
        helper.succeedWhen(()->{
            helper.assertTrue(region.getLightEngine()==shared,"Outside a canonical FEATURES scope the exact native shared engine remains in use");
            int raw=region.getRawBrightness(dark,0),block=region.getBrightness(LightLayer.BLOCK,snow);
            helper.assertTrue(raw<8&&block>=10,"Wait for real native dark-chamber and sea-lantern light propagation");
            helper.assertTrue(Blocks.BROWN_MUSHROOM.defaultBlockState().canSurvive(region,dark)
                            &&!CropBlock.hasSufficientLight(region,dark)&&!cold.shouldSnow(region,snow),
                    "The actual shared-light inputs admit the native mushroom, darken crops and prevent native snow by the lantern");
            int loaded=level.getChunkSource().getLoadedChunksCount();
            try(var scope=isolated(level,origin,true)){
                LevelLightEngine frozen=region.getLightEngine();
                helper.assertTrue(frozen!=shared&&frozen==ModernFeatureLighting.current(level),
                        "The real WorldGenRegion hook receives only this world's isolated native light view");
                helper.assertTrue(region.getRawBrightness(dark,0)==15&&region.getBrightness(LightLayer.BLOCK,snow)==0
                                &&region.canSeeSky(dark),
                        "Native uninitialized sky/block listeners supply the pre-LIGHT inputs, including canSeeSky used by LostCities");
                helper.assertTrue(!Blocks.BROWN_MUSHROOM.defaultBlockState().canSurvive(region,dark)
                                &&CropBlock.hasSufficientLight(region,dark)&&cold.shouldSnow(region,snow),
                        "Unchanged native Mushroom, Crop and Biome algorithms consume the frozen inputs rather than a neighbour's later LIGHT state");
                helper.assertTrue(shared.getRawBrightness(dark,0)==raw&&shared.getLayerListener(LightLayer.BLOCK).getLightValue(snow)==block,
                        "The actual propagated native engine is neither cleared nor replaced by the feature view");
                ServerLevel other=level.getServer().getLevel(Level.NETHER);
                if(other!=null&&other!=level)helper.assertTrue(ModernFeatureLighting.current(other)==null,
                        "A canonical feature's thread scope cannot change another world's native light input");
                helper.assertTrue(!frozen.hasLightWork(),"The immutable input view never schedules native light propagation");
            }
            helper.assertTrue(region.getLightEngine()==shared&&ModernFeatureLighting.current(level)==null
                            &&region.getRawBrightness(dark,0)==raw&&region.getBrightness(LightLayer.BLOCK,snow)==block,
                    "Scope cleanup immediately restores the same native lighting and actual propagated values");
            helper.assertTrue(level.getChunkSource().getLoadedChunksCount()==loaded,
                    "Scoped native light reads and survival predicates load no additional world chunk");
            com.mojang.logging.LogUtils.getLogger().info("[phase4-native-feature-light] actual_shared_raw={} actual_shared_block={} frozen_native_raw=15 frozen_native_block=0 shared_engine_restored=true",raw,block);
        });
    }

    @GameTest(template="empty",timeoutTicks=200)
    public static void nativeFeatureLightingRejectsMutationAndReadsBeyondItsApron(GameTestHelper helper){
        ServerLevel level=helper.getLevel();int loaded=level.getChunkSource().getLoadedChunksCount();
        ChunkPos origin=new ChunkPos(28_456,-39_567);BlockPos at=origin.getBlockAt(3,80,5);
        ProtoChunk center=new ProtoChunk(origin,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);
        WorldGenRegion region=new WorldGenRegion(level,StaticCache2D.create(origin.x,origin.z,1,(x,z)->null),
                ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES),center);
        LevelLightEngine shared=level.getLightEngine();
        for(boolean skylight:new boolean[]{true,false}){
            LevelLightEngine reference=new LevelLightEngine(new LightChunkGetter(){
                @Override public BlockGetter getLevel(){return level;}
                @Override public LightChunk getChunkForLighting(int x,int z){throw new AssertionError("An uninitialized native light read requested terrain");}
            },true,skylight);
            try(var scope=isolated(level,origin,skylight)){
                LevelLightEngine frozen=region.getLightEngine();
                for(BlockPos position:new BlockPos[]{at,origin.getBlockAt(2,level.getMinBuildHeight()-16,7),
                        new ChunkPos(origin.x+8,origin.z-8).getBlockAt(15,level.getMaxBuildHeight()+16,15)}){
                    for(int darken:new int[]{0,4,15})helper.assertTrue(frozen.getRawBrightness(position,darken)==reference.getRawBrightness(position,darken),
                            "The frozen view preserves native empty-engine brightness in skylit and skyless dimensions, including height edges");
                    for(LightLayer layer:LightLayer.values())helper.assertTrue(frozen.getLayerListener(layer).getLightValue(position)==reference.getLayerListener(layer).getLightValue(position),
                            "Direct native layer listeners preserve the same exact original native defaults");
                }
                SectionPos section=SectionPos.of(at);
                immutable(helper,()->frozen.checkBlock(at),"Engine checkBlock cannot enqueue writes");
                immutable(helper,frozen::runLightUpdates,"Engine propagation cannot mutate the immutable view");
                immutable(helper,()->frozen.updateSectionStatus(section,false),"Section activation cannot create light data");
                immutable(helper,()->frozen.updateSectionStatus(at,false),"The native BlockPos section-status overload remains immutable");
                immutable(helper,()->frozen.setLightEnabled(origin,true),"Chunk light activation is prohibited");
                immutable(helper,()->frozen.propagateLightSources(origin),"Native source propagation is prohibited");
                immutable(helper,()->frozen.queueSectionData(LightLayer.SKY,section,new DataLayer(0)),"Supplying actual native sky data cannot alter the view");
                immutable(helper,()->frozen.queueSectionData(LightLayer.BLOCK,section,new DataLayer(15)),"Supplying actual native block data cannot alter the view");
                immutable(helper,()->frozen.retainData(origin,true),"The immutable view cannot retain a chunk's light data");
                for(LightLayer layer:LightLayer.values()){
                    var listener=frozen.getLayerListener(layer);
                    immutable(helper,()->listener.checkBlock(at),"A returned layer cannot enqueue updates");
                    immutable(helper,listener::runLightUpdates,"A returned layer cannot run propagation");
                    immutable(helper,()->listener.updateSectionStatus(section,false),"A returned layer cannot activate sections");
                    immutable(helper,()->listener.setLightEnabled(origin,true),"A returned layer cannot enable a chunk");
                    immutable(helper,()->listener.propagateLightSources(origin),"A returned layer cannot enqueue native sources");
                    helper.assertTrue(listener.getDataLayerData(section)==null&&!listener.hasLightWork(),
                            "Rejected mutations leave no mutable DataLayer or pending native work exposed through either listener");
                }
                BlockPos beyond=new ChunkPos(origin.x+9,origin.z).getBlockAt(0,80,0);
                bounded(helper,()->frozen.getRawBrightness(beyond,0),"Raw native light reads cannot escape the original radius-eight apron");
                bounded(helper,()->frozen.getLayerListener(LightLayer.SKY).getLightValue(beyond),"Direct native sky reads retain the same coordinate bound");
                bounded(helper,()->frozen.getLayerListener(LightLayer.BLOCK).getLightValue(beyond),"Direct native block-light reads retain the same coordinate bound");
                bounded(helper,()->frozen.getLayerListener(LightLayer.SKY).getDataLayerData(SectionPos.of(beyond)),"Native section-data reads cannot bypass the spatial bound");
                helper.assertTrue(frozen.getRawBrightness(at,0)==reference.getRawBrightness(at,0)&&!frozen.hasLightWork(),
                        "All rejected writes and far reads leave the exact native defaults unchanged");
            }
            helper.assertTrue(region.getLightEngine()==shared&&ModernFeatureLighting.current(level)==null,
                    "Each isolated light scope restores the original native WorldGenRegion engine");
        }
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount()==loaded,
                "Detached native lighting checks never request, load or retain any world chunk");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=200)
    @SuppressWarnings("unchecked")
    public static void nativeFeatureLightingRetainsUnloadTombstonesUntilActualScopesFinish(GameTestHelper helper)throws Exception{
        ServerLevel level=helper.getLevel(),other=level.getServer().getLevel(Level.NETHER),never=level.getServer().getLevel(Level.END);
        helper.assertTrue(other!=null&&never!=null&&level!=other&&level!=never&&other!=never,
                "The isolated lifecycle regression requires three existing native dimensions");
        Field flagField=ModernWorldServer.class.getDeclaredField("CANONICAL_FEATURE_LIGHT");flagField.setAccessible(true);
        Map<ServerLevel,Boolean> flags=(Map<ServerLevel,Boolean>)flagField.get(null);
        Field sessionField=ModernFeatureLighting.class.getDeclaredField("SESSIONS");sessionField.setAccessible(true);
        Map<ServerLevel,Object> sessions=(Map<ServerLevel,Object>)sessionField.get(null);
        Field currentField=ModernFeatureLighting.class.getDeclaredField("CURRENT");currentField.setAccessible(true);
        ThreadLocal<ModernFeatureLighting.Scope> current=(ThreadLocal<ModernFeatureLighting.Scope>)currentField.get(null);
        helper.assertTrue(current.get()==null&&sessions.keySet().stream().noneMatch(l->l.getServer()==level.getServer()),
                "The isolated lifecycle proof must never replace a real active native lighting session");
        List<ServerLevel> worlds=List.of(level,other,never);Map<ServerLevel,Boolean> prior=new HashMap<>();
        for(ServerLevel world:worlds){
            helper.assertTrue(!Boolean.TRUE.equals(flags.get(world)),"The lifecycle fixture cannot change a genuinely active modern world's policy");
            prior.put(world,flags.get(world));
        }
        int loaded=level.getChunkSource().getLoadedChunksCount();ChunkPos origin=new ChunkPos(31_456,-42_567);
        try{
            for(ServerLevel world:worlds)flags.put(world,true);
            var otherInitial=ModernFeatureLighting.begin(other,origin);Object otherSession=sessions.get(other);
            ModernFeatureLighting.end(otherInitial);
            var admitted=ModernFeatureLighting.begin(level,origin);Object admittedSession=sessions.get(level);
            var admittedLight=ModernFeatureLighting.current(level);
            helper.assertTrue(admitted!=null&&admittedSession!=null&&admittedLight!=null,
                    "The real admission API owns a native light session and current scope");
            // Invoke only this subsystem's handler. No actual native world is
            // unloaded, and all temporary policy/session state is restored.
            ModernFeatureLighting.unloaded(new LevelEvent.Unload(level));
            helper.assertTrue(sessions.get(level)==admittedSession&&Boolean.TRUE.equals(ModernFeatureLighting.diagnostics(level).get("stopped"))
                            &&((Number)ModernFeatureLighting.diagnostics(level).get("active_scopes")).intValue()==1
                            &&ModernFeatureLighting.current(level)==admittedLight,
                    "Forced unload marks ownership stopped but retains the actual already-admitted scope");
            helper.assertTrue(sessions.get(other)==otherSession&&!Boolean.TRUE.equals(ModernFeatureLighting.diagnostics(other).get("stopped")),
                    "Unloading one dimension changes neither another world's session nor its admission state");
            ModernFeatureLighting.end(admitted);
            helper.assertTrue(current.get()==null&&sessions.get(level)==admittedSession
                            &&((Number)ModernFeatureLighting.diagnostics(level).get("active_scopes")).intValue()==0,
                    "An idle stopped tombstone survives the last ordinary scope return until the actual final boundary");
            rejectedAdmission(helper,level,origin,"A late worker cannot recreate an idle session between unload subscribers");
            var stillUsable=ModernFeatureLighting.begin(other,origin);ModernFeatureLighting.end(stillUsable);
            helper.assertTrue(sessions.get(other)==otherSession,
                    "An unaffected world's subsequent native scope still uses its original session");
            ModernFeatureLighting.unloaded(new LevelEvent.Unload(never));
            helper.assertTrue(sessions.containsKey(never)&&Boolean.TRUE.equals(ModernFeatureLighting.diagnostics(never).get("stopped")),
                    "Unload installs a stopped tombstone even before that world's first native light admission");
            rejectedAdmission(helper,never,origin,"A late first decorator cannot create a light session for an already-unloaded world");
            var finalActive=ModernFeatureLighting.begin(other,origin);
            ModernFeatureLighting.stopped(new ServerStoppedEvent(level.getServer()));
            helper.assertTrue(!sessions.containsKey(level)&&!sessions.containsKey(never)&&sessions.get(other)==otherSession
                            &&Boolean.TRUE.equals(ModernFeatureLighting.diagnostics(other).get("stopped"))
                            &&ModernFeatureLighting.current(other)!=null,
                    "Final shutdown removes idle tombstones but retains the last actual active scope until it returns");
            ModernFeatureLighting.end(finalActive);
            helper.assertTrue(!sessions.containsKey(other)&&current.get()==null,
                    "The last actual scope return after final shutdown releases all remaining session ownership");
        }finally{
            // This test owns the only thread-local scope and these three
            // sessions; no application event or other subscriber was invoked.
            try{if(current.get()!=null)ModernFeatureLighting.end(current.get());}
            finally{
                current.remove();
                for(ServerLevel world:worlds){sessions.remove(world);if(prior.get(world)==null)flags.remove(world);else flags.put(world,prior.get(world));}
            }
        }
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount()==loaded
                        &&worlds.stream().allMatch(w->ModernWorldServer.usesCanonicalFeatureLight(w)==Boolean.TRUE.equals(prior.get(w))),
                "Lifecycle checks request no world chunk and restore every original native activation flag");
        helper.succeed();
    }

    private static void rejectedAdmission(GameTestHelper helper,ServerLevel level,ChunkPos origin,String message){
        boolean rejected=false;
        try{var unexpected=ModernFeatureLighting.begin(level,origin);if(unexpected!=null)ModernFeatureLighting.end(unexpected);}
        catch(IllegalStateException expected){rejected=true;}
        helper.assertTrue(rejected,message);
    }

    /** A test-only scope enables the actual mixin without altering active world
     * settings or using the exterior block-read coordinator. City phase minus
     * one and exterior decorators must share this independent input policy. */
    @SuppressWarnings("unchecked")
    private static InstalledScope isolated(ServerLevel level,ChunkPos origin,boolean skylight){
        try{
            Class<?> sessionType=Class.forName(ModernFeatureLighting.class.getName()+"$Session");
            Constructor<?> sessionConstructor=sessionType.getDeclaredConstructor(int.class,int.class,boolean.class);sessionConstructor.setAccessible(true);
            Object session=sessionConstructor.newInstance(level.getMinBuildHeight(),level.getHeight(),skylight);
            Field active=sessionType.getDeclaredField("active");active.setAccessible(true);active.setInt(session,1);
            Constructor<ModernFeatureLighting.Scope> constructor=ModernFeatureLighting.Scope.class.getDeclaredConstructor(ServerLevel.class,ChunkPos.class,sessionType);constructor.setAccessible(true);
            ModernFeatureLighting.Scope scope=constructor.newInstance(level,origin,session);
            Field current=ModernFeatureLighting.class.getDeclaredField("CURRENT");current.setAccessible(true);
            ThreadLocal<ModernFeatureLighting.Scope> scopes=(ThreadLocal<ModernFeatureLighting.Scope>)current.get(null);
            if(scopes.get()!=null)throw new IllegalStateException("The isolated native regression must not replace an actual active decorator");
            scopes.set(scope);return new InstalledScope(scope);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native light regression scope contract changed",error);}
    }
    private record InstalledScope(ModernFeatureLighting.Scope scope)implements AutoCloseable{
        @Override public void close(){ModernFeatureLighting.end(scope);}
    }
    private static void immutable(GameTestHelper helper,Runnable mutation,String message){
        boolean rejected=false;try{mutation.run();}catch(UnsupportedOperationException expected){rejected=true;}helper.assertTrue(rejected,message);
    }
    private static void bounded(GameTestHelper helper,Runnable read,String message){
        boolean rejected=false;try{read.run();}catch(IllegalStateException expected){rejected=true;}helper.assertTrue(rejected,message);
    }
}
