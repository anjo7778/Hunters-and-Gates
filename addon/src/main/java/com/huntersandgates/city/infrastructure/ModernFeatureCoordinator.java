package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Lazy, finite dependency ordering for native FEATURES in newly opted-in modern
 * worlds. Each original native operation runs once, with its original random
 * sources and side effects. Nearby lower phases finish first; equally phased
 * origins cannot share their three-by-three mutable terrain neighborhoods.
 *
 * <p>City writers retain their existing atomic, earlier policy. The outer city
 * coordinator admits every operation here only after any city activation gate.
 * Structure metadata may use the native eight-chunk apron. Reads outside the
 * mutable three-by-three neighborhood use an immutable original CARVERS view;
 * this includes native large dripstone and geode queries beyond radius one.</p>
 */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ModernFeatureCoordinator {
    public static final int OUTER_READ_RADIUS=8;
    private static final int TERRAIN_WIDTH=2*OUTER_READ_RADIUS+1, TERRAIN_COUNT=TERRAIN_WIDTH*TERRAIN_WIDTH;
    private static final int MAX_HELD=16_384, MAX_TICKETS=65_536, ADMISSION_BATCH=64, UNLOAD_BUDGET=512, MAIN_BUDGET=64;
    private static final TicketType<String> TICKET=TicketType.create("huntersgates_modern_features",Comparator.<String>naturalOrder());
    private static final Map<ServerLevel,ModernFeatureCoordinator> SESSIONS=new ConcurrentHashMap<>();
    private static final ThreadLocal<ReadScope> NATIVE_SCOPE=new ThreadLocal<>();
    private final ServerLevel level;
    private final BlockableEventLoop<Runnable> main;
    private final ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen;
    private final CityGenerationCoordinator.ChunkSourceAccess source;
    private final List<CityGenerationDomains.Domain> cities;
    private final Map<Long,Call> held=new LinkedHashMap<>();
    private final Map<Long,HeldTicket> tickets=new LinkedHashMap<>();
    private final LongAdder blockReads=new LongAdder(), blockWrites=new LongAdder(), nativeScopes=new LongAdder();
    private final LongAdder terrainLoads=new LongAdder(), outerReads=new LongAdder();
    private long terrainCaptures,terrainSections,terrainBlockEntities,terrainBlockEntityBytes,terrainAttachmentBytes;
    private long largestTerrainAttachmentBytes,terrainCaptureNanos,largestTerrainCaptureNanos;
    private final LongAccumulator maximumReadRadius=new LongAccumulator(Math::max,0);
    private final LongAccumulator maximumOuterRadius=new LongAccumulator(Math::max,0);
    private long admitted,completed,dependencyRequests,terrainRequests;
    private int highHeld,highTickets;
    private volatile boolean stopped;
    private boolean draining;
    private Failure failure;
    private volatile Map<String,Object> snapshot=Map.of();

    private ModernFeatureCoordinator(ServerLevel level,BlockableEventLoop<Runnable> main,
            ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen){
        this.level=level;this.main=main;this.worldgen=worldgen;
        source=(CityGenerationCoordinator.ChunkSourceAccess)level.getChunkSource();
        cities=WorldCityServer.featureDomainsFor(level).orElseThrow();
    }

    /** Runs before the original CARVERS future is published to any native writer,
     * including CityFoundations.prepare. Saved snapshots load without resurvey. */
    public static void captureTerrain(ServerLevel level,BlockableEventLoop<Runnable> main,
            ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen,ChunkAccess chunk){
        if(!ModernWorldServer.usesCanonicalFeatures(level))return;
        var c=SESSIONS.computeIfAbsent(level,ignored->new ModernFeatureCoordinator(level,main,worldgen));
        if(c.stopped)throw new ShutdownCancellation();
        try{
            long began=System.nanoTime();
            if(ModernTerrainBaseline.capture(chunk,level.registryAccess()))
                c.recordTerrain(ModernTerrainBaseline.required(chunk),Math.max(0,System.nanoTime()-began));
            else c.terrainLoads.increment();
        }catch(RuntimeException|Error failure){ModernGenerationQuarantine.failed(level,chunk.getPos(),failure);throw failure;}
    }

    /** Aggregates only newly captured snapshots. Encoding already validated its
     * size before attachment; reading the cached estimate does not encode again. */
    private synchronized void recordTerrain(ModernTerrainBaseline.Baseline baseline,long nanos){
        terrainCaptures++;terrainSections+=baseline.sectionCount();terrainBlockEntities+=baseline.blockEntityCount();
        terrainBlockEntityBytes+=baseline.blockEntityNbtBytes();terrainAttachmentBytes+=baseline.encodedNbtBytes();
        largestTerrainAttachmentBytes=Math.max(largestTerrainAttachmentBytes,baseline.encodedNbtBytes());
        terrainCaptureNanos+=nanos;largestTerrainCaptureNanos=Math.max(largestTerrainCaptureNanos,nanos);
    }

    private synchronized void terrainDiagnostics(Map<String,Object> result){
        result.put("original_terrain_captures",terrainCaptures);result.put("captured_terrain_sections",terrainSections);
        result.put("captured_terrain_block_entities",terrainBlockEntities);result.put("captured_block_entity_nbt_bytes",terrainBlockEntityBytes);
        result.put("captured_attachment_nbt_bytes",terrainAttachmentBytes);result.put("largest_attachment_nbt_bytes",largestTerrainAttachmentBytes);
        result.put("snapshot_capture_nanos",terrainCaptureNanos);result.put("largest_snapshot_capture_nanos",largestTerrainCaptureNanos);
    }

    /** Called inside the existing city gate, never instead of it. */
    public static CompletableFuture<ChunkAccess> features(ServerLevel level,BlockableEventLoop<Runnable> main,
            ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen,
            GenerationChunkHolder holder,Supplier<CompletableFuture<ChunkAccess>> original){
        var prior=SESSIONS.get(level);
        if(prior!=null&&prior.stopped)return CompletableFuture.failedFuture(new ShutdownCancellation());
        if(prior==null&&!ModernWorldServer.usesCanonicalFeatures(level))return original.get();
        var domains=prior==null?WorldCityServer.featureDomainsFor(level).orElseThrow():prior.cities;
        var p=holder.getPos();
        if(domains.stream().anyMatch(d->d.writes(p.x,p.z)))return original.get();
        // Existing FEATURES are native loading work. Rejoining does not execute
        // decoration again, demand a new neighborhood or rewrite its policy.
        var persisted=holder.getPersistedStatus();
        if(persisted!=null&&persisted.isOrAfter(ChunkStatus.FEATURES))return original.get();
        var coordinator=prior==null?SESSIONS.computeIfAbsent(level,ignored->new ModernFeatureCoordinator(level,main,worldgen)):prior;
        var call=new Call(holder,original);
        coordinator.main.execute(()->coordinator.admit(call));
        return call.result;
    }

    private void admit(Call call){
        requireMain();
        if(stopped){call.result.completeExceptionally(new ShutdownCancellation());return;}
        if(failure!=null){call.result.completeExceptionally(failure);return;}
        try{
            ModernGenerationQuarantine.requireUsable(level);
            if(held.size()>=MAX_HELD)throw new IllegalStateException("Modern native FEATURES admission exceeded its bounded live-operation budget");
            if(held.putIfAbsent(call.key(),call)!=null)throw new IllegalStateException("Duplicate modern native FEATURES origin "+call.holder.getPos());
            admitted++;highHeld=Math.max(highHeld,held.size());
            hold(call,call.holder.getPos(),true);
            main.execute(()->requestTerrain(call));
            publish();
        }catch(Throwable error){fail(call,error);}
    }

    private void requestTerrain(Call call){
        requireMain();if(call.finished||stopped||failure!=null)return;
        try{
            int end=Math.min(TERRAIN_COUNT,call.requestedTerrain+ADMISSION_BATCH);
            while(call.requestedTerrain<end){
                int index=call.requestedTerrain++;
                int x=Math.addExact(call.holder.getPos().x,index%TERRAIN_WIDTH-OUTER_READ_RADIUS);
                int z=Math.addExact(call.holder.getPos().z,index/TERRAIN_WIDTH-OUTER_READ_RADIUS);
                hold(call,new ChunkPos(x,z),false);terrainRequests++;
                source.huntersgates$requestChunk(x,z,ChunkStatus.CARVERS,true)
                        .whenComplete((result,error)->main.execute(()->terrainReady(call,x,z,result,error)));
            }
            if(call.requestedTerrain<TERRAIN_COUNT)main.execute(()->requestTerrain(call));
            publish();
        }catch(Throwable error){fail(call,error);}
    }

    private void terrainReady(Call call,int x,int z,ChunkResult<ChunkAccess> result,Throwable error){
        requireMain();if(call.finished)return;
        if(error!=null){fail(call,error);return;}
        try{
            var chunk=result==null?null:result.orElse(null);
            if(chunk==null||chunk.getPos().x!=x||chunk.getPos().z!=z||chunk.getPersistedStatus().isBefore(ChunkStatus.CARVERS))
                throw new IllegalStateException("Native original terrain did not complete at "+x+","+z);
            ModernTerrainBaseline.required(chunk);
            if(++call.preparedTerrain==TERRAIN_COUNT)requestFeatures(call);
        }catch(Throwable failure){fail(call,failure);}
    }

    private void requestFeatures(Call call){
        if(call.finished||stopped||failure!=null)return;
        try{
            var dependencies=ModernFeatureOrder.dependencies(call.holder.getPos().x,call.holder.getPos().z);
            call.remaining=dependencies.size();
            if(dependencies.isEmpty()){execute(call);publish();return;}
            for(var d:dependencies)hold(call,new ChunkPos(d.x(),d.z()),true);
            for(var d:dependencies){
                dependencyRequests++;
                source.huntersgates$requestChunk(d.x(),d.z(),ChunkStatus.FEATURES,true)
                        .whenComplete((result,error)->main.execute(()->dependencyReady(call,d.x(),d.z(),result,error)));
            }
        }catch(Throwable error){fail(call,error);}
    }

    private void dependencyReady(Call call,int x,int z,ChunkResult<ChunkAccess> result,Throwable error){
        requireMain();if(call.finished)return;
        if(error!=null){fail(call,error);return;}
        var chunk=result==null?null:result.orElse(null);
        if(chunk==null||chunk.getPos().x!=x||chunk.getPos().z!=z||chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES)){
            fail(call,new IllegalStateException("Native lower-phase FEATURES prerequisite did not complete at "+x+","+z));return;
        }
        if(--call.remaining==0)execute(call);
    }

    private void execute(Call call){
        if(call.queued||call.finished)return;
        if(stopped){finish(call,null,new ShutdownCancellation());return;}
        if(failure!=null){finish(call,null,failure);return;}
        call.queued=true;
        try{worldgen.tell(ChunkTaskPriorityQueueSorter.message(call.holder,()->{
            synchronized(call){if(call.finished||stopped)return;call.running=true;}
            try{
                ModernGenerationQuarantine.requireUsable(level);
                call.original.get().whenComplete((chunk,error)->main.execute(()->nativeFinished(call,chunk,error)));
            }catch(Throwable error){main.execute(()->nativeFinished(call,null,error));}
        }));}catch(Throwable error){fail(call,error);}
    }

    private void nativeFinished(Call call,ChunkAccess chunk,Throwable error){
        requireMain();call.returned=true;
        if(call.finished)return;
        if(stopped){finish(call,null,new ShutdownCancellation());return;}
        if(error!=null){fail(call,error);return;}
        if(chunk==null||chunk.getPos().toLong()!=call.key()||chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES)){
            fail(call,new IllegalStateException("Original native modern FEATURES operation returned an incomplete chunk"));return;
        }
        if(failure!=null){finish(call,null,failure);return;}
        completed++;finish(call,chunk,null);
    }

    private void fail(Call call,Throwable error){
        requireMain();
        if(failure==null){
            Throwable cause=unwrap(error);
            failure=cause instanceof Failure existing?existing:new Failure("Native modern FEATURES ordering failed at "+call.holder.getPos(),cause);
            try{ModernGenerationQuarantine.failed(level,call.holder.getPos(),failure);}
            catch(Throwable preservation){failure.addSuppressed(preservation);}
        }
        if(held.get(call.key())!=call)call.result.completeExceptionally(failure);
        for(Call pending:List.copyOf(held.values()))finish(pending,null,failure);
        publish();
    }

    private void finish(Call call,ChunkAccess chunk,Throwable error){
        synchronized(call){
            if(call.finished)return;
            // A native operation owns its claims until its actual callback.
            if(call.running&&!call.returned)return;
            call.finished=true;
        }
        if(error==null)call.result.complete(chunk);else call.result.completeExceptionally(error);
        held.remove(call.key(),call);
        for(var requirement:call.requirements)release(requirement);
        call.requirements.clear();publish();
    }

    /** Pool shared prerequisites by coordinate. Neighboring native origins do
     * not create hundreds of distance-manager tickets for one terrain chunk. */
    private void hold(Call call,ChunkPos position,boolean features){
        var ticket=tickets.get(position.toLong());
        if(ticket==null){
            if(tickets.size()>=MAX_TICKETS)throw new IllegalStateException("Modern native terrain retention exceeded its bounded live-chunk budget");
            ticket=new HeldTicket(position);tickets.put(position.toLong(),ticket);
        }
        int previous=ticket.level;
        if(features)ticket.featureReferences++;else ticket.terrainReferences++;
        ticket.level=ChunkLevel.byStatus(ticket.featureReferences>0?ChunkStatus.FEATURES:ChunkStatus.CARVERS);
        call.requirements.add(new Requirement(position.toLong(),features));
        if(previous!=ticket.level){add(ticket);if(previous>=0)remove(ticket.position,previous);}
        highTickets=Math.max(highTickets,tickets.size());
    }
    private void release(Requirement requirement){
        var ticket=tickets.get(requirement.coordinate());
        if(ticket==null)throw new IllegalStateException("Missing owned modern terrain ticket");
        int previous=ticket.level;
        if(requirement.features())ticket.featureReferences--;else ticket.terrainReferences--;
        if(ticket.featureReferences<0||ticket.terrainReferences<0)throw new IllegalStateException("Modern terrain ticket reference underflow");
        if(ticket.featureReferences==0&&ticket.terrainReferences==0){remove(ticket.position,previous);tickets.remove(requirement.coordinate());return;}
        ticket.level=ChunkLevel.byStatus(ticket.featureReferences>0?ChunkStatus.FEATURES:ChunkStatus.CARVERS);
        if(previous!=ticket.level){add(ticket);remove(ticket.position,previous);}
    }
    private void add(HeldTicket t){source.huntersgates$distanceManager().addTicket(TICKET,t.position,t.level,ModernFeatureOrder.POLICY);}
    private void remove(ChunkPos position,int ticketLevel){source.huntersgates$distanceManager().removeTicket(TICKET,position,ticketLevel,ModernFeatureOrder.POLICY);}

    public static void retainDrainingTickets(ServerLevel level){
        var c=SESSIONS.get(level);if(c==null||c.stopped)return;c.requireMain();c.draining=true;
        for(var t:c.tickets.values())c.add(t);c.publish();
    }
    /** Read-only ownership query for the separate native shutdown retry fallback. */
    public static boolean ownsShutdownDrain(ServerLevel level){
        var c=SESSIONS.get(level);return c!=null&&c.draining&&!c.stopped;
    }
    public static BooleanSupplier limitUnloadPass(ServerLevel level,BooleanSupplier nativeBudget){
        var c=SESSIONS.get(level);if(c==null||!c.draining||c.stopped)return nativeBudget;c.requireMain();
        return new BooleanSupplier(){int remaining=UNLOAD_BUDGET;public boolean getAsBoolean(){return remaining-->0&&nativeBudget.getAsBoolean();}};
    }
    public static void pollDrainingTasks(MinecraftServer server){
        for(var level:server.getAllLevels()){
            var c=SESSIONS.get(level);if(c==null||!c.draining||c.stopped)continue;c.requireMain();
            for(int i=0;i<MAIN_BUDGET&&c.main.pollTask();i++){}
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level){var c=SESSIONS.get(level);if(c!=null)c.stop();}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var level:List.copyOf(SESSIONS.keySet()))if(level.getServer()==event.getServer()){
            var c=SESSIONS.get(level);c.stop();SESSIONS.remove(level,c);
        }
    }
    private void stop(){
        requireMain();if(stopped)return;stopped=true;
        for(Call call:List.copyOf(held.values())){
            synchronized(call){if(call.running&&!call.returned){
                try{ModernGenerationQuarantine.failed(level,call.holder.getPos(),new IllegalStateException("A native modern FEATURES operation was interrupted during forced unload"));}
                catch(Throwable error){if(failure!=null)failure.addSuppressed(error);}
            }}
            finish(call,null,new ShutdownCancellation());
        }
        publish();
    }

    /** A native decorator's mutable data scope, checked even for direct chunk reads. */
    public static ReadScope beginNativeFeature(ServerLevel level,ChunkPos origin){
        var c=SESSIONS.get(level);
        if(c==null||c.cities.stream().anyMatch(d->d.writes(origin.x,origin.z)))return null;
        if(NATIVE_SCOPE.get()!=null)throw new IllegalStateException("Nested native modern FEATURES decoration");
        var scope=new ReadScope(c,origin);NATIVE_SCOPE.set(scope);return scope;
    }
    public static void endNativeFeature(ReadScope scope){
        if(scope==null)return;
        if(NATIVE_SCOPE.get()!=scope)throw new IllegalStateException("Native modern FEATURES scope changed thread or origin");
        NATIVE_SCOPE.remove();scope.owner.blockReads.add(scope.reads);scope.owner.blockWrites.add(scope.writes);
        scope.owner.maximumReadRadius.accumulate(scope.maxRead);scope.owner.nativeScopes.increment();
        scope.owner.outerReads.add(scope.outerReads);scope.owner.maximumOuterRadius.accumulate(scope.maxOuterRead);
    }
    /** The live three-by-three neighborhood uses the actual native mutable
     * chunks. Outer terrain is the saved original CARVERS view, independent of
     * whether an unrelated native feature or player reached it previously. */
    public static ModernTerrainBaseline.Baseline frozenRead(ChunkAccess chunk){
        var scope=NATIVE_SCOPE.get();if(scope==null)return null;
        long radius=radius(scope,chunk.getPos().x,chunk.getPos().z);
        if(radius<=1){scope.reads++;scope.maxRead=Math.max(scope.maxRead,radius);return null;}
        outerRead(scope,radius,chunk.getPos().x,chunk.getPos().z);
        return ModernTerrainBaseline.required(chunk);
    }
    /** BulkSectionAccess otherwise caches mutable palettes and bypasses all
     * chunk getters. The outer view is read-only even on subsequent cache hits. */
    public static LevelChunkSection frozenSection(LevelAccessor level,BlockPos position){
        var scope=NATIVE_SCOPE.get();if(scope==null)return null;
        int index=level.getSectionIndex(position.getY());
        if(index<0||index>=level.getSectionsCount())return null; // Preserve native out-of-height null, with no terrain access.
        int x=Math.floorDiv(position.getX(),16),z=Math.floorDiv(position.getZ(),16);
        long radius=radius(scope,x,z);
        if(radius<=1){scope.reads++;scope.maxRead=Math.max(scope.maxRead,radius);return null;}
        outerRead(scope,radius,x,z);
        long key=SectionPos.asLong(position);
        var prior=scope.sections.get(key);if(prior!=null)return prior;
        if(scope.sections.size()>=TERRAIN_COUNT*64)throw new IllegalStateException("Native immutable terrain section-view budget exceeded");
        var chunk=level.getChunk(x,z);var baseline=ModernTerrainBaseline.required(chunk);
        var section=baseline.section(index,chunk.getSection(index).getBiomes());
        scope.sections.put(key,section);return section;
    }
    public static BlockEntity frozenBlockEntity(ModernTerrainBaseline.Baseline baseline,BlockPos position){
        var tag=baseline.blockEntityNbt(position);if(tag==null)return null;
        var scope=NATIVE_SCOPE.get();
        if(scope==null||scope.owner==null)throw new IllegalStateException("A native immutable block entity requires its world registry context");
        long key=position.asLong();var prior=scope.blockEntities.get(key);if(prior!=null)return prior;
        if(scope.blockEntities.size()>=4096)throw new IllegalStateException("Native immutable block-entity view budget exceeded");
        var state=baseline.blockState(position);BlockEntity entity;
        if(tag.getString("id").equals("DUMMY"))entity=state.getBlock() instanceof EntityBlock factory?factory.newBlockEntity(position.immutable(),state):null;
        else entity=BlockEntity.loadStatic(position.immutable(),state,tag,scope.owner.level.registryAccess());
        if(entity==null)throw new IllegalStateException("Original CARVERS block entity could not be represented in an immutable feature view");
        scope.blockEntities.put(key,entity);return entity;
    }
    private static long radius(ReadScope scope,int x,int z){return Math.max(Math.abs((long)x-scope.origin.x),Math.abs((long)z-scope.origin.z));}
    private static void outerRead(ReadScope scope,long radius,int x,int z){
        if(radius>OUTER_READ_RADIUS)throw new IllegalStateException("Native modern FEATURES read exceeded its native metadata apron: origin="+scope.origin+", target="+x+","+z+", radius="+radius);
        scope.outerReads++;scope.maxOuterRead=Math.max(scope.maxOuterRead,radius);
    }
    public static void checkBlockRead(BlockPos position){checkChunk(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16),false);}
    public static void checkBlockReadCoordinates(int x,int z){checkChunk(Math.floorDiv(x,16),Math.floorDiv(z,16),false);}
    public static void checkChunkRead(ChunkPos position){checkChunk(position.x,position.z,false);}
    public static void checkChunkWrite(ChunkPos position){checkChunk(position.x,position.z,true);}
    public static void checkBlockWrite(BlockPos position){checkChunk(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16),true);}
    private static void checkChunk(int x,int z,boolean write){
        var scope=NATIVE_SCOPE.get();if(scope==null)return;
        long radius=radius(scope,x,z);
        if(write)scope.writes++;else{scope.reads++;scope.maxRead=Math.max(scope.maxRead,radius);}
        if(radius>1)throw new IllegalStateException("Native modern FEATURES "+(write?"write":"mutable block read")
                +" exceeded its CARVERS radius1: origin="+scope.origin+", target="+x+","+z+", radius="+radius);
    }
    public static final class ReadScope {
        private final ModernFeatureCoordinator owner;private final ChunkPos origin;
        private final Map<Long,LevelChunkSection> sections=new java.util.HashMap<>();
        private final Map<Long,BlockEntity> blockEntities=new java.util.HashMap<>();
        private long reads,writes,maxRead,outerReads,maxOuterRead;
        private ReadScope(ModernFeatureCoordinator owner,ChunkPos origin){this.owner=owner;this.origin=origin;}
    }

    public static Map<String,Object> diagnostics(ServerLevel level){
        var c=SESSIONS.get(level);
        if(c==null)return Map.of("policy",ModernFeatureOrder.POLICY,"active_sessions",0,"held_features",0,"held_tickets",0,
                "lighting",ModernFeatureLighting.diagnostics(level));
        var result=new LinkedHashMap<>(c.snapshot);
        result.put("native_decorators",c.nativeScopes.sum());result.put("observed_block_reads",c.blockReads.sum());
        result.put("observed_block_writes",c.blockWrites.sum());result.put("maximum_mutable_read_radius",c.maximumReadRadius.get());
        c.terrainDiagnostics(result);result.put("loaded_terrain_views",c.terrainLoads.sum());
        result.put("immutable_outer_reads",c.outerReads.sum());result.put("maximum_outer_read_radius",c.maximumOuterRadius.get());
        result.put("lighting",ModernFeatureLighting.diagnostics(level));
        return Map.copyOf(result);
    }
    private void publish(){
        var s=new LinkedHashMap<String,Object>();s.put("policy",ModernFeatureOrder.POLICY);s.put("active_sessions",1);
        s.put("admitted_features",admitted);s.put("completed_features",completed);s.put("dependency_requests",dependencyRequests);s.put("terrain_requests",terrainRequests);
        s.put("held_features",held.size());s.put("held_tickets",tickets.size());s.put("high_held_features",highHeld);s.put("high_held_tickets",highTickets);
        s.put("draining",draining);s.put("stopped",stopped);s.put("failed",failure!=null);
        snapshot=Map.copyOf(s);
    }
    public static boolean isShutdownCancellation(Throwable error){return unwrap(error) instanceof ShutdownCancellation;}
    public static boolean isCoordinatorFailure(Throwable error){return unwrap(error) instanceof Failure;}
    private static Throwable unwrap(Throwable error){while(error instanceof CompletionException&&error.getCause()!=null)error=error.getCause();return error;}
    private void requireMain(){if(!level.getServer().isSameThread())throw new IllegalStateException("Modern FEATURES coordination requires the server thread");}
    private record Requirement(long coordinate,boolean features){}
    private static final class HeldTicket {final ChunkPos position;int featureReferences,terrainReferences,level=-1;HeldTicket(ChunkPos position){this.position=position;}}
    private static final class Call {
        final GenerationChunkHolder holder;final Supplier<CompletableFuture<ChunkAccess>> original;
        final CompletableFuture<ChunkAccess> result=new CompletableFuture<>();final List<Requirement> requirements=new ArrayList<>();
        int remaining,requestedTerrain,preparedTerrain;boolean queued,returned;volatile boolean running,finished;
        Call(GenerationChunkHolder holder,Supplier<CompletableFuture<ChunkAccess>> original){this.holder=holder;this.original=original;}
        long key(){return holder.getPos().toLong();}
    }
    private static final class Failure extends RuntimeException {Failure(String message,Throwable cause){super(message,cause);}}
    private static final class ShutdownCancellation extends RuntimeException {ShutdownCancellation(){super("Modern native FEATURES cancelled because its level was unloaded",null,false,false);}}
}
