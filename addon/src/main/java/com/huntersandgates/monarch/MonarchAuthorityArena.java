package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** A bounded private native chamber, independent of the Judgment Job arena.
 * Native spawn scaling, real mob AI and actual original instance death own combat. */
final class MonarchAuthorityArena implements AutoCloseable {
    static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("huntersgates:monarch_trials"));
    static final ResourceLocation DUNGEON=ResourceLocation.parse("huntersgates:monarch_authority_trial");
    static final Vec3 ENTRY=new Vec3(16.5,81,4.5);
    private static final TicketType<UUID> TICKET=TicketType.create("huntersgates_monarch_chamber",UUID::compareTo);
    private static final IdentityHashMap<MinecraftServer,MonarchAuthorityArena> ACTIVE=new IdentityHashMap<>();
    final ServerPlayer owner;final ServerLevel level;final UUID attempt;
    private final Set<ChunkPos> chunks=new LinkedHashSet<>();
    private final List<Mob> bodies=new ArrayList<>();
    private boolean closed;private int built;
    private int preparationTick=-1;
    private Boolean preparationCurrent,preparationChunks,preparationConstructed,preparationSafe,preparationEntityTicking;
    private ChunkPos preparationMissingChunk;
    private BlockPos preparationInactive;
    private MonarchAuthorityArena(ServerPlayer owner,ServerLevel level,UUID attempt){this.owner=owner;this.level=level;this.attempt=attempt;}
    static Optional<MonarchAuthorityArena> acquire(ServerPlayer owner,UUID attempt){
        if(owner==null||attempt==null||!owner.server.isSameThread()||ACTIVE.containsKey(owner.server))return Optional.empty();
        if(!PowerPolicyServer.authorityHealthy(owner.server)||PowerPolicyServer.authorityLedger(owner.server).monarchJourneys().values().stream()
                .anyMatch(h->h.returnPending()&&MonarchAuthorityRules.combat(h.kind())&&!h.attempt().equals(attempt)))return Optional.empty();
        var level=owner.server.getLevel(DIMENSION);if(level==null||level.players().stream().anyMatch(p->p!=owner))return Optional.empty();
        var arena=new MonarchAuthorityArena(owner,level,attempt);ACTIVE.put(owner.server,arena);
        for(int x=0;x<2;x++)for(int z=0;z<2;z++){
            var at=new ChunkPos(x,z);
            level.getChunkSource().addRegionTicket(TICKET,at,2,attempt);
            arena.chunks.add(at);
            level.getChunkSource().removeRegionTicket(MonarchChamberLayout.BETWEEN_STAGES,at,2,0);
        }
        return Optional.of(arena);
    }
    static void cleanupRecovered(ServerPlayer owner,com.huntersandgates.policy.MonarchAuthorityJourney original){
        if(owner==null||original==null||!MonarchAuthorityRules.combat(original.kind())||!original.owner().equals(owner.getUUID())
                ||!PowerPolicyServer.authorityHealthy(owner.server)
                ||PowerPolicyServer.authorityLedger(owner.server).monarchJourneys().get(original.attempt())!=original)return;
        var level=owner.server.getLevel(DIMENSION);if(level==null)return;
        var instance=DungeonInstanceSavedData.get(level).getInstance(original.instance()).orElse(null);
        if(instance==null||!instance.dungeonId().equals(DUNGEON)||!instance.participants().equals(Set.of(owner.getUUID())))return;
        for(var encounter:instance.encounters())for(var id:List.copyOf(encounter.trackedMobs())){
            var body=level.getEntity(id);if(body instanceof Mob&&original.instance().toString().equals(body.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                    &&encounter.key().equals(body.getPersistentData().getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)))body.discard();
        }
    }
    // The previous owner and all of its entities still close immediately.
    // Keep only the already loaded terrain during a rapid next-stage request.
    void retainAfterReturn(Kind stage,boolean returnedVictory){
        if(!current()||!MonarchChamberLayout.keepLoaded(stage,returnedVictory))return;
        for(var at:chunks)level.getChunkSource().addRegionTicket(MonarchChamberLayout.BETWEEN_STAGES,at,2,0);
    }
    boolean current(){return !closed&&owner.server.isSameThread()&&ACTIVE.get(owner.server)==this;}
    boolean prepare(Kind kind){
        // Retain only results of the original short-circuited checks. A missing
        // observation is distinct from a native check that actually returned false.
        preparationTick=owner.server.getTickCount();
        preparationCurrent=preparationChunks=preparationConstructed=preparationSafe=preparationEntityTicking=null;
        preparationMissingChunk=null;preparationInactive=null;
        boolean nativeCurrent=current();preparationCurrent=nativeCurrent;
        if(!nativeCurrent)return false;
        for(var c:chunks)if(level.getChunkSource().getChunkNow(c.x,c.z)==null){
            preparationChunks=false;preparationMissingChunk=c;return false;
        }
        preparationChunks=true;
        // Construction is restricted to this registered private realm and bounded per native tick.
        int limit=Math.min(32*32*13,built+512);
        for(;built<limit;built++){int x=built%32,z=(built/32)%32,y=80+built/(32*32);
            boolean shell=x==0||x==31||z==0||z==31||y==80||y==92;
            var block=shell?Blocks.BEDROCK:Blocks.AIR;
            if(y==91&&(x==4||x==27)&&(z==4||z==27))block=Blocks.SEA_LANTERN;
            level.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),2);
        }
        boolean constructed=built==32*32*13;preparationConstructed=constructed;
        if(!constructed)return false;
        boolean safeEntry=safe(level,owner,ENTRY);preparationSafe=safeEntry;
        if(!safeEntry)return false;
        preparationInactive=MonarchChamberLayout.firstInactive(kind,level::isPositionEntityTicking).orElse(null);
        preparationEntityTicking=preparationInactive==null;
        return preparationEntityTicking;
    }
    /** Terminal diagnostic only: no readiness call, chunk request or future wait. */
    Map<String,Object> preparationObservation(){
        var row=new LinkedHashMap<String,Object>();row.put("last_prepare_tick",preparationTick);
        row.put("built",built);row.put("required_blocks",32*32*13);
        row.put("current",observed(preparationCurrent));row.put("core_chunks_present",observed(preparationChunks));
        row.put("construction_complete",observed(preparationConstructed));row.put("entry_safe",observed(preparationSafe));
        row.put("required_position_entity_ticking",observed(preparationEntityTicking));
        var probe=preparationInactive==null?MonarchChamberLayout.READINESS:preparationInactive;
        row.put("required_entity_ticking_position",List.of(probe.getX(),probe.getY(),probe.getZ()));
        row.put("first_missing_core_chunk",preparationMissingChunk==null?List.of():List.of(preparationMissingChunk.x,preparationMissingChunk.z));
        row.put("holder_observation_tick",owner.server.getTickCount());
        row.put("pending_main_thread_tasks",level.getChunkSource().getPendingTasksCount());
        // Worker-owned values are samples, not one atomic native state. All
        // reads below are passive and bounded; none request or complete work.
        row.put("snapshot_reads_are_not_atomic",true);
        row.put("native_async_work",observeAsyncWork());
        var holders=new ArrayList<Map<String,Object>>();
        for(var at:chunks){
            if(holders.size()>=4)break;
            var detail=new LinkedHashMap<String,Object>();detail.put("chunk",List.of(at.x,at.z));
            var holder=level.getChunkSource().chunkMap.getVisibleChunkIfPresent(at.toLong());
            detail.put("present",holder!=null);
            if(holder!=null){
                detail.put("ticket_level",holder.getTicketLevel());
                detail.put("full_future",observeFuture(holder.getFullChunkFuture()));
                detail.put("block_ticking_future",observeFuture(holder.getTickingChunkFuture()));
                detail.put("entity_ticking_future",observeFuture(holder.getEntityTickingChunkFuture()));
            }
            holders.add(detail);
        }
        row.put("core_chunk_count",chunks.size());row.put("holders",holders);row.put("holders_truncated",chunks.size()>4);
        // Native prepareEntityTickingChunk requires FULL at radius two around
        // this exact readiness position. Observe its fixed 25 dependencies;
        // getAllFutures reads existing future references without scheduling.
        var required=new ChunkPos(probe);
        var neighbors=new ArrayList<Map<String,Object>>();
        for(int x=required.x-2;x<=required.x+2;x++)for(int z=required.z-2;z<=required.z+2;z++){
            var detail=new LinkedHashMap<String,Object>();detail.put("chunk",List.of(x,z));
            var holder=level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(x,z));
            detail.put("present",holder!=null);
            if(holder!=null){
                detail.put("ticket_level",holder.getTicketLevel());
                detail.put("full_generation_future",observeFullGeneration(holder));
                detail.put("generation",observeGeneration(holder));
            }
            neighbors.add(detail);
        }
        row.put("required_entity_full_neighbor_radius",2);row.put("required_entity_full_neighbors",neighbors);
        return row;
    }
    private Map<String,Object> observeAsyncWork(){
        var source=level.getChunkSource();var light=source.getLightEngine();var map=source.chunkMap;
        var row=new LinkedHashMap<String,Object>();
        row.put("pending_generation_dispatch_count",readObservation(()->((Collection<?>)readField(ChunkMap.class,map,"pendingGenerationTasks")).size()));
        row.put("generation_sorter_has_work",readObservation(()->((ChunkTaskPriorityQueueSorter)readField(ChunkMap.class,map,"queueSorter")).hasWork()));
        row.put("light_engine_has_work",readObservation(light::hasLightWork));
        row.put("light_update_scheduled",readObservation(()->((java.util.concurrent.atomic.AtomicBoolean)readField(ThreadedLevelLightEngine.class,light,"scheduled")).get()));
        row.put("light_task_count",readObservation(()->((Collection<?>)readField(ThreadedLevelLightEngine.class,light,"lightTasks")).size()));
        row.put("light_mailbox_pending_count",readObservation(()->((net.minecraft.util.thread.ProcessorMailbox<?>)readField(ThreadedLevelLightEngine.class,light,"taskMailbox")).size()));
        row.put("light_mailbox_has_work",readObservation(()->((net.minecraft.util.thread.ProcessorMailbox<?>)readField(ThreadedLevelLightEngine.class,light,"taskMailbox")).hasWork()));
        return row;
    }
    private static Map<String,Object> observeGeneration(ChunkHolder holder){
        var row=new LinkedHashMap<String,Object>();
        row.put("queue_level",holder.getQueueLevel());row.put("reference_count",holder.getGenerationRefCount());
        row.put("highest_allowed_status",readObservation(()->statusName(readField(GenerationChunkHolder.class,holder,"highestAllowedStatus"))));
        row.put("started_work_status",readObservation(()->statusName(((java.util.concurrent.atomic.AtomicReference<?>)readField(GenerationChunkHolder.class,holder,"startedWork")).get())));
        row.put("latest_completed_status",readObservation(()->statusName(holder.getLatestStatus())));
        row.put("persisted_status",readObservation(()->statusName(holder.getPersistedStatus())));
        var statuses=new LinkedHashMap<String,Object>();var futures=holder.getAllFutures();
        // The pinned native status list is finite. A changed runtime cannot
        // produce an unbounded failure record through an unexpected list.
        for(int i=0;i<Math.min(16,futures.size());i++){var entry=futures.get(i);statuses.put(statusName(entry.getFirst()),observeFuture(entry.getSecond()));}
        row.put("existing_status_futures",statuses);row.put("status_futures_truncated",futures.size()>16);
        row.put("task",readObservation(()->{
            var task=((java.util.concurrent.atomic.AtomicReference<?>)readField(GenerationChunkHolder.class,holder,"task")).get();
            if(task==null)return "absent";
            if(!(task instanceof ChunkGenerationTask currentTask))return "unexpected_type";
            var state=new LinkedHashMap<String,Object>();state.put("target_status",statusName(currentTask.targetStatus));
            state.put("scheduled_layer",readObservation(()->statusName(readField(ChunkGenerationTask.class,currentTask,"scheduledStatus"))));
            state.put("marked_for_cancellation",readObservation(()->readField(ChunkGenerationTask.class,currentTask,"markedForCancellation")));
            state.put("scheduled_layer_future_count",readObservation(()->((Collection<?>)readField(ChunkGenerationTask.class,currentTask,"scheduledLayer")).size()));
            return state;
        }));
        return row;
    }
    @FunctionalInterface private interface ObservationRead{Object read() throws ReflectiveOperationException;}
    private static Object readObservation(ObservationRead read){
        try{return read.read();}catch(Exception failure){return "read_error:"+failure.getClass().getSimpleName();}
    }
    private static Object readField(Class<?> owner,Object value,String name) throws ReflectiveOperationException{
        var field=owner.getDeclaredField(name);field.setAccessible(true);return field.get(value);
    }
    private static String statusName(Object status){
        if(status==null)return "absent";String value=status.toString();return value.length()>96?value.substring(0,96):value;
    }
    private static String observeFullGeneration(ChunkHolder holder){
        for(var entry:holder.getAllFutures())if(entry.getFirst()==ChunkStatus.FULL)
            return entry.getSecond()==null?"not_requested":observeFuture(entry.getSecond());
        return "status_unavailable";
    }
    private static Object observed(Boolean value){return value==null?"not_evaluated":value;}
    private static String observeFuture(java.util.concurrent.CompletableFuture<? extends net.minecraft.server.level.ChunkResult<?>> future){
        if(future==null)return "not_requested";
        if(!future.isDone())return "pending";
        if(future.isCancelled())return "cancelled";
        if(future.isCompletedExceptionally())return "exceptional";
        try{var result=future.getNow(null);return result==null?"no_result":result.isSuccess()?"success":"unloaded";}
        catch(java.util.concurrent.CompletionException|java.util.concurrent.CancellationException changed){return "exceptional_during_read";}
    }
    boolean inside(ServerPlayer p){return p.serverLevel()==level&&p.getX()>1&&p.getX()<31&&p.getZ()>1&&p.getZ()<31&&p.getY()>=80.8&&p.getY()<91;}
    List<Mob> spawn(Kind kind){
        if(!current()||!bodies.isEmpty()||!inside(owner)||!MonarchAuthorityRules.combat(kind))return List.of();
        // Revalidate after travel and checkpointing, before allocating the instance.
        if(MonarchChamberLayout.firstInactive(kind,level::isPositionEntityTicking).isPresent())return List.of();
        int nativeLevel=MonarchAuthorityRules.nativeLevel(kind),count=MonarchAuthorityRules.opponents(kind);
        var result=DungeonInstanceSavedData.get(level).create(attempt,DUNGEON,DIMENSION,level.getSeed(),nativeLevel,level.getGameTime());
        if(!result.success())return List.of();var instance=result.value();instance.setReturnPortalSuppressed(true);instance.setReturnPortalDeferred(true);
        instance.addParticipant(owner.getUUID());instance.setPlayerStart(BlockPos.containing(ENTRY));
        instance.addRoom("authority",DUNGEON,net.minecraft.world.level.block.Rotation.NONE,new DungeonInstanceSavedData.Bounds(new BlockPos(0,80,0),new BlockPos(31,92,31)));
        var encounter=instance.createEncounter("original_guardians",DUNGEON,true,true,nativeLevel,nativeLevel);
        if(!encounter.success()||!encounter.value().activate())return List.of();
        for(int i=0;i<count;i++){
            var at=MonarchChamberLayout.guardian(i);
            if(!level.isPositionEntityTicking(at))return List.of();
            String marker="original_"+i;boolean boss=i==count-1;encounter.value().addMarker(marker,boss?"boss":"elite",at);
            var spec=new DungeonMobLevelAdapter.SpawnSpec(attempt.toString(),"original_guardians",marker,
                    boss?DungeonMobLevelAdapter.MobRole.BOSS:DungeonMobLevelAdapter.MobRole.ELITE,nativeLevel,attempt.toString(),0);
            var spawned=DungeonMobLevelAdapter.spawnExact(level,boss?EntityType.RAVAGER:EntityType.VINDICATOR,at,180,spec);
            if(!spawned.succeeded())return List.of();var mob=spawned.mob();
            mob.setPersistenceRequired();mob.setTarget(owner);bodies.add(mob);encounter.value().trackMob(mob.getUUID());
        }
        return List.copyOf(bodies);
    }
    boolean completedOriginal(){var instance=DungeonInstanceSavedData.get(level).getInstance(attempt).orElse(null);
        return current()&&instance!=null&&instance.completed()&&instance.participants().equals(Set.of(owner.getUUID()));}
    List<Mob> bodies(){return List.copyOf(bodies);}
    static boolean safe(ServerLevel level,ServerPlayer owner,Vec3 destination){
        if(level==null||owner==null||destination==null||!Double.isFinite(destination.lengthSqr()))return false;
        var feet=BlockPos.containing(destination);var box=owner.getBoundingBox().move(destination.subtract(owner.position()));
        return feet.getY()>level.getMinBuildHeight()&&feet.getY()<level.getMaxBuildHeight()-3
                &&PowerCombat.isLoadedAndUnobstructed(level,owner,box)&&!level.containsAnyLiquid(box)
                &&level.hasChunkAt(feet.below())&&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP);
    }
    static boolean insideRealm(Entity e){return e!=null&&e.level().dimension().equals(DIMENSION);}
    static boolean owns(Entity e){var a=e==null||e.getServer()==null?null:ACTIVE.get(e.getServer());return a!=null&&a.current()&&(a.owner==e||a.bodies.stream().anyMatch(b->b==e));}
    @Override public void close(){
        if(!owner.server.isSameThread())throw new IllegalStateException("Native chamber closes on original server thread");
        if(closed)return;closed=true;ACTIVE.remove(owner.server,this);
        for(var body:bodies)if(!body.isRemoved())body.discard();bodies.clear();
        for(var c:List.copyOf(chunks)){level.getChunkSource().removeRegionTicket(TICKET,c,2,attempt);chunks.remove(c);}
    }
}
