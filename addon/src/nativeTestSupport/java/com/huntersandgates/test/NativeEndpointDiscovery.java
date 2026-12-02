package com.huntersandgates.test;

import com.huntersandgates.worldgen.CityGenerationCoordinator;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Native-test-only bounded endpoint discovery through the existing native asynchronous
 * admission owner. No corridor requests, blocking waits, world-clock changes or
 * cancellation of a shared native future. Excluded from the production JAR. */
public final class NativeEndpointDiscovery implements AutoCloseable {
    private static final TicketType<UUID> RETAIN=TicketType.create("huntersgates_endpoint_discovery",Comparator.<UUID>naturalOrder());
    private final ServerLevel level;
    private final Queue<ChunkPos> remaining;
    private final UUID owner=UUID.randomUUID();
    private CompletableFuture<ChunkResult<ChunkAccess>> pending;
    private ChunkPos current;
    private boolean held,closed,finished;
    private int requested,completed,maximumHeld;
    private long firstTick=-1,lastTick=-1;

    public NativeEndpointDiscovery(ServerLevel level,List<ChunkPos> endpoints,int budget){
        if(level==null||endpoints==null||budget<1||budget>1024||endpoints.size()>budget
                ||new HashSet<>(endpoints).size()!=endpoints.size()||endpoints.stream().anyMatch(java.util.Objects::isNull))
            throw new IllegalArgumentException("Endpoint discovery requires a unique bounded footprint");
        this.level=level;requireThread();remaining=new ArrayDeque<>(List.copyOf(endpoints));
        if(!(level.getChunkSource() instanceof CityGenerationCoordinator.ChunkSourceAccess))
            throw new IllegalStateException("Reviewed native asynchronous chunk access is unavailable");
    }
    private void requireThread(){if(!level.getServer().isSameThread())throw new IllegalStateException("Endpoint discovery belongs to its native server thread");}
    public boolean poll(){
        requireThread();
        if(closed){if(finished)return true;throw new IllegalStateException("Endpoint discovery is closed");}
        lastTick=level.getGameTime();
        if(pending==null){
            current=remaining.poll();
            if(current==null){finished=true;close();return true;}
            if(firstTick<0)firstTick=lastTick;
            var source=level.getChunkSource();source.addRegionTicket(RETAIN,current,0,owner);held=true;maximumHeld=Math.max(maximumHeld,1);requested++;
            try{pending=((CityGenerationCoordinator.ChunkSourceAccess)source).huntersgates$requestChunk(current.x,current.z,ChunkStatus.FULL,true);}
            catch(RuntimeException|Error failure){close();throw failure;}
            return false;
        }
        if(!pending.isDone())return false;
        try{
            // join is only a completed-value read. The native server keeps
            // ticking while its ordinary generation workers do the work.
            var result=pending.join();var chunk=result==null?null:result.orElse(null);
            if(chunk==null||!result.isSuccess()||!chunk.getPos().equals(current)||!chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL))
                throw new IllegalStateException("Native endpoint did not complete its exact FULL chunk");
            completed++;
        }catch(RuntimeException|Error failure){close();throw failure;}
        release();pending=null;current=null;
        if(remaining.isEmpty()){finished=true;close();return true;}
        return false;
    }
    private void release(){if(held){level.getChunkSource().removeRegionTicket(RETAIN,current,0,owner);held=false;}}
    @Override public void close(){requireThread();release();pending=null;current=null;remaining.clear();closed=true;}
    public int requested(){return requested;}
    public int completed(){return completed;}
    public int heldTickets(){return held?1:0;}
    public boolean closed(){return closed;}
    public ServerLevel level(){return level;}
    public Map<String,Object> evidence(){
        requireThread();return Map.of("policy","native_async_single_endpoint_v1","requested",requested,"completed",completed,
                "held_tickets",heldTickets(),"maximum_held_tickets",maximumHeld,"closed",closed,"finished",finished,
                "native_elapsed_ticks",firstTick<0?0:Math.max(0,lastTick-firstTick),"explicit_corridor_requests",0);
    }
}
