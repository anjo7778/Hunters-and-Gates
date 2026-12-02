package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native, uninitialized lighting for the FEATURES stage of newly opted-in
 * worlds. Decoration must not observe another exploration branch's later LIGHT
 * work. The ordinary server light engine still performs all real initialization,
 * propagation and gameplay lighting after FEATURES. This view never receives
 * sections, sources or chunk requests, and preserves the native empty-engine
 * defaults rather than pretending to calculate terrain-derived illumination. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ModernFeatureLighting {
    public static final String POLICY="native_uninitialized_features_light_v1";
    private static final Map<ServerLevel,Session> SESSIONS=new ConcurrentHashMap<>();
    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private ModernFeatureLighting(){}

    public static Scope begin(ServerLevel level,ChunkPos origin){
        if(!ModernWorldServer.usesCanonicalFeatureLight(level))return null;
        if(CURRENT.get()!=null)throw new IllegalStateException("Nested native modern FEATURES lighting scope");
        // A worker can have passed the first policy check before unload. Recheck
        // inside admission; the unload tombstone also prevents recreation until
        // the actual ServerStopped boundary clears the session.
        var session=SESSIONS.computeIfAbsent(level,l->ModernWorldServer.usesCanonicalFeatureLight(l)
                ?new Session(l.getMinBuildHeight(),l.getHeight(),l.dimensionType().hasSkyLight()):null);
        if(session==null)throw new IllegalStateException("Native modern feature light activation ended before admission");
        synchronized(session){
            if(session.stopped)throw new IllegalStateException("Native modern feature light was requested after world unload");
            session.active++;
        }
        var scope=new Scope(level,origin,session);CURRENT.set(scope);return scope;
    }

    public static void end(Scope scope){
        if(scope==null)return;
        if(CURRENT.get()!=scope)throw new IllegalStateException("Native modern FEATURES lighting changed thread or scope");
        CURRENT.remove();
        var session=scope.session;session.scopes.increment();session.reads.add(scope.reads);session.maximumRadius.accumulate(scope.maximumRadius);
        synchronized(session){
            if(--session.active<0)throw new IllegalStateException("Unbalanced native feature lighting lifecycle");
            if(session.serverStopped&&session.active==0)SESSIONS.remove(scope.level,session);
        }
    }

    /** Only this native WorldGenRegion's active decorator receives the view. */
    public static LevelLightEngine current(ServerLevel level){
        var scope=CURRENT.get();return scope!=null&&scope.level==level?scope.session.light:null;
    }

    private static void observe(LevelLightEngine engine,BlockPos position){
        var scope=CURRENT.get();if(scope==null||scope.session.light!=engine)return;
        long radius=Math.max(Math.abs((long)Math.floorDiv(position.getX(),16)-scope.origin.x),
                Math.abs((long)Math.floorDiv(position.getZ(),16)-scope.origin.z));
        if(radius>ModernFeatureCoordinator.OUTER_READ_RADIUS)throw new IllegalStateException("Native feature light read exceeded its native region apron");
        scope.reads++;scope.maximumRadius=Math.max(scope.maximumRadius,radius);
    }

    public static Map<String,Object> diagnostics(ServerLevel level){
        var session=SESSIONS.get(level);
        if(session==null)return Map.of("policy",POLICY,"active_sessions",0,"active_scopes",0);
        var result=new LinkedHashMap<String,Object>();result.put("policy",POLICY);result.put("active_sessions",1);
        synchronized(session){result.put("active_scopes",session.active);result.put("stopped",session.stopped);}
        result.put("completed_native_scopes",session.scopes.sum());result.put("observed_native_light_reads",session.reads.sum());
        result.put("maximum_light_read_radius",session.maximumRadius.get());result.put("allocated_light_sections",0);
        result.put("native_empty_sky_value",session.light.emptySky);result.put("native_empty_block_value",session.light.emptyBlock);
        return Map.copyOf(result);
    }

    private static void stop(ServerLevel level,boolean serverStopped){
        var session=SESSIONS.get(level);
        if(session==null&&!serverStopped&&ModernWorldServer.usesCanonicalFeatureLight(level))
            session=SESSIONS.computeIfAbsent(level,l->new Session(l.getMinBuildHeight(),l.getHeight(),l.dimensionType().hasSkyLight()));
        if(session==null)return;
        synchronized(session){
            session.stopped=true;session.serverStopped|=serverStopped;
            if(session.serverStopped&&session.active==0)SESSIONS.remove(level,session);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)stop(level,false);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){for(var level:java.util.List.copyOf(SESSIONS.keySet()))if(level.getServer()==event.getServer())stop(level,true);}

    private static final class Session {
        final ReadOnlyNativeLight light;final LongAdder scopes=new LongAdder(),reads=new LongAdder();
        final LongAccumulator maximumRadius=new LongAccumulator(Math::max,0);
        int active;boolean stopped,serverStopped;
        private Session(int minY,int height,boolean skylight){light=new ReadOnlyNativeLight(minY,height,skylight);}
    }
    public static final class Scope {
        private final ServerLevel level;private final ChunkPos origin;private final Session session;
        private long reads,maximumRadius;
        private Scope(ServerLevel level,ChunkPos origin,Session session){this.level=level;this.origin=origin;this.session=session;}
    }

    /** Actual native storage/listener implementations supply every read. Only
     * mutations are prohibited; no hand-coded light level replaces a query. */
    private static final class ReadOnlyNativeLight extends LevelLightEngine {
        private final LayerLightEventListener block,sky;
        private final int emptySky,emptyBlock;
        private ReadOnlyNativeLight(int minY,int height,boolean skylight){
            super(new NoTerrain(minY,height),true,skylight);
            emptySky=super.getLayerListener(LightLayer.SKY).getLightValue(BlockPos.ZERO);
            emptyBlock=super.getLayerListener(LightLayer.BLOCK).getLightValue(BlockPos.ZERO);
            block=new ReadOnlyLayer(super.getLayerListener(LightLayer.BLOCK));sky=new ReadOnlyLayer(super.getLayerListener(LightLayer.SKY));
        }
        @Override public int getRawBrightness(BlockPos position,int skyDarken){observe(this,position);return super.getRawBrightness(position,skyDarken);}
        @Override public LayerLightEventListener getLayerListener(LightLayer layer){return layer==LightLayer.BLOCK?block:sky;}
        @Override public void checkBlock(BlockPos position){throw immutable();}
        @Override public int runLightUpdates(){throw immutable();}
        @Override public void updateSectionStatus(SectionPos position,boolean empty){throw immutable();}
        @Override public void setLightEnabled(ChunkPos position,boolean enabled){throw immutable();}
        @Override public void propagateLightSources(ChunkPos position){throw immutable();}
        @Override public void queueSectionData(LightLayer layer,SectionPos position,DataLayer data){throw immutable();}
        @Override public void retainData(ChunkPos position,boolean retain){throw immutable();}
        private final class ReadOnlyLayer implements LayerLightEventListener {
            private final LayerLightEventListener nativeLayer;
            private ReadOnlyLayer(LayerLightEventListener nativeLayer){this.nativeLayer=nativeLayer;}
            @Override public int getLightValue(BlockPos position){observe(ReadOnlyNativeLight.this,position);return nativeLayer.getLightValue(position);}
            @Override public DataLayer getDataLayerData(SectionPos position){
                observe(ReadOnlyNativeLight.this,position.origin());
                if(nativeLayer.getDataLayerData(position)!=null)throw new IllegalStateException("Uninitialized native light unexpectedly owns section data");
                return null;
            }
            @Override public boolean hasLightWork(){return nativeLayer.hasLightWork();}
            @Override public void checkBlock(BlockPos position){throw immutable();}
            @Override public int runLightUpdates(){throw immutable();}
            @Override public void updateSectionStatus(SectionPos position,boolean empty){throw immutable();}
            @Override public void setLightEnabled(ChunkPos position,boolean enabled){throw immutable();}
            @Override public void propagateLightSources(ChunkPos position){throw immutable();}
        }
    }
    /** Supplies only the immutable native height envelope. Any attempted terrain
     * lookup is a defect rather than permission to request or fabricate chunks. */
    private record NoTerrain(int minY,int height) implements LightChunkGetter,BlockGetter {
        private NoTerrain{if(height<=0||height%16!=0||minY%16!=0||height/16>ModernTerrainBaseline.MAX_SECTIONS)throw new IllegalArgumentException("Invalid native light envelope");}
        @Override public BlockGetter getLevel(){return this;}
        @Override public int getMinBuildHeight(){return minY;}
        @Override public int getHeight(){return height;}
        @Override public LightChunk getChunkForLighting(int x,int z){throw immutable();}
        @Override public BlockState getBlockState(BlockPos position){throw immutable();}
        @Override public FluidState getFluidState(BlockPos position){throw immutable();}
        @Override public BlockEntity getBlockEntity(BlockPos position){throw immutable();}
        @Override public void onLightUpdate(LightLayer layer,SectionPos position){throw immutable();}
    }
    private static UnsupportedOperationException immutable(){return new UnsupportedOperationException("Native FEATURES lighting is an immutable uninitialized view");}
}
