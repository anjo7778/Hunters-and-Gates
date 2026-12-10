package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.CitySitePlan;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Physical v12 continuity. Reads only loaded chunks; retained unloaded facts
 * remain attached to the exact original layout. No independent save or clock. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MunicipalDistributionServer {
    private static final Map<ServerLevel,Active> ACTIVE=new ConcurrentHashMap<>();
    private static final class Active {
        final MunicipalConduitNetworkLayout layout;int cursor;MunicipalConduitState boundOwner;
        Active(MunicipalConduitNetworkLayout layout){this.layout=layout;}
    }
    private MunicipalDistributionServer(){}
    public static void initialize(ServerLevel level,InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Municipal network initialization requires the original server thread");
        ACTIVE.remove(level);
        if(infrastructure.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalDistribution))
            ACTIVE.put(level,new Active(new MunicipalConduitNetworkLayout(infrastructure,roads,graph,cities)));
    }
    /** Worker-readable immutable geometry; only the native first-generation road hook calls this. */
    public static void generate(ServerLevel level,ChunkAccess chunk){
        var active=ACTIVE.get(level);if(active!=null)MunicipalConduitConstruction.build(chunk,active.layout.geometry());
    }
    public static Optional<MunicipalConduitNetworkLayout> layoutFor(ServerLevel level){return Optional.ofNullable(ACTIVE.get(level)).map(a->a.layout);}
    private static Active bound(ServerLevel level,CityLifeState state){
        var active=ACTIVE.get(level);
        if(active==null||state==null||state.conduitNetwork==null||!level.getServer().isSameThread()
                ||!active.layout.infrastructure().equals(state.infrastructureFingerprint()))return null;
        var owner=state.conduitNetwork;if(active.boundOwner==owner)return active;boolean fresh=owner.fingerprint().isEmpty();
        // A mask for a different channel must never certify this layout.
        if(owner.observations().entrySet().stream().anyMatch(e->e.getKey()>=active.layout.fragments().size()
                ||(e.getValue()&~active.layout.fragments().get(e.getKey()).mask())!=0)
                ||!owner.bind(active.layout.fingerprint(),active.layout.fragments().size()))return null;
        active.boundOwner=owner;if(fresh)SocietyServices.changed(level.getServer());return active;
    }
    static void refresh(ServerLevel level,CityLifeState state){
        var active=bound(level,state);if(active==null||active.layout.fragments().isEmpty())return;
        var context=new Observation(level,state,active.layout,4096);
        for(int visited=0;visited<32&&context.remaining>0;visited++){
            if(active.cursor>=active.layout.fragments().size())active.cursor=0;
            context.sample(active.layout.fragments().get(active.cursor++));
        }
        context.finish();
    }
    /** One bounded decision observes each required loaded fragment at most once.
     * If a decision cannot observe its complete finite dependency, it holds. */
    static Observation observation(ServerLevel level,CityLifeState state){
        var active=bound(level,state);return active==null?null:new Observation(level,state,active.layout,131072);
    }
    static final class Observation {
        private final ServerLevel level;private final CityLifeState state;
        private final MunicipalConduitNetworkLayout layout;private final Map<Integer,Integer> sampled=new HashMap<>();
        private int remaining;private boolean changed;
        Observation(ServerLevel level,CityLifeState state,MunicipalConduitNetworkLayout layout,int budget){this.level=level;this.state=state;this.layout=layout;remaining=budget;}
        private int sample(MunicipalConduitNetworkLayout.Fragment fragment){
            var known=sampled.get(fragment.index());if(known!=null)return known;
            int x=(int)(fragment.chunk()>>32),z=(int)fragment.chunk();
            var chunk=level.getChunkSource().getChunkNow(x,z);int value;
            if(chunk==null)value=state.conduitNetwork.reading(fragment.index());
            else if(remaining<fragment.cells().size())value=-1;
            else {
                remaining-=fragment.cells().size();value=MunicipalConduitInspection.read(chunk,layout,fragment);
                if(value>=0)changed|=state.conduitNetwork.record(fragment.index(),value);
                else changed|=state.conduitNetwork.forget(fragment.index());
            }
            sampled.put(fragment.index(),value);return value;
        }
        private int continuity(List<Integer> fragments,MunicipalConduitGeometry.Channel channel){
            if(fragments.isEmpty())return -1;boolean unknown=false;int bit=MunicipalConduitNetworkLayout.bit(channel);
            for(int index:fragments){int value=sample(layout.fragments().get(index));if(value<0)unknown=true;else if((value&bit)==0)return 0;}
            return unknown?-1:1;
        }
        int connection(String id,MunicipalConduitGeometry.Channel channel){return continuity(layout.connection(id,channel),channel);}
        int powerCapacity(InfrastructurePlan.Facility source,int hardware){
            if(hardware<0)return -1;int capacity=0;boolean unknown=false;
            for(int module=0;module<MunicipalPowerFixtures.feeds(source);module++)if((hardware&(1<<module))!=0){
                int connected=continuity(layout.sourceModule(source.id(),MunicipalConduitGeometry.Channel.ELECTRICITY,module),MunicipalConduitGeometry.Channel.ELECTRICITY);
                if(connected<0)unknown=true;else if(connected==1)capacity+=MunicipalPowerFixtures.UNITS_PER_FEED;
            }
            return unknown?-1:capacity;
        }
        int waterCapacity(InfrastructurePlan.Facility source){
            long levels=state.conduitNetwork.tankLevels(source.id());if(levels<0)return -1;int capacity=0;boolean unknown=false;
            for(int module=0;module<MunicipalWaterFixtures.cisterns(source);module++){
                int contents=(int)((levels>>>(module*2))&3);if(contents==0)continue;
                int connected=continuity(layout.sourceModule(source.id(),MunicipalConduitGeometry.Channel.WATER,module),MunicipalConduitGeometry.Channel.WATER);
                if(connected<0)unknown=true;else if(connected==1)capacity+=contents;
            }
            return unknown?-1:capacity;
        }
        void finish(){if(changed){SocietyServices.changed(level.getServer());changed=false;}}
    }
    static void invalidateThreatened(ServerLevel level,CityLifeState state,List<BlockPos> threatened){
        var active=bound(level,state);if(active==null||threatened.isEmpty())return;boolean changed=false;
        if(threatened.size()>512){for(var fragment:active.layout.fragments())changed|=state.conduitNetwork.forget(fragment.index());}
        else {
            var positions=new HashSet<>(threatened);var chunks=new HashSet<Long>();
            for(var pos:positions)chunks.add(MunicipalConduitNetworkLayout.chunkKey(pos.getX()>>4,pos.getZ()>>4));
            for(long chunk:chunks)for(var fragment:active.layout.chunks().getOrDefault(chunk,List.of()))
                if(fragment.cells().stream().anyMatch(c->positions.contains(c.position())))changed|=state.conduitNetwork.forget(fragment.index());
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    /** Observe only a currently published FULL native chunk. Chunk load and
     * unload callbacks keep short visits from waiting for a world-size sweep.
     * No missing neighbor is requested and no continuity value is assigned. */
    public static void observeLoadedChunk(ServerLevel level,ChunkAccess chunk){
        if(chunk==null||!level.getServer().isSameThread()
                ||level.getChunkSource().getChunkNow(chunk.getPos().x,chunk.getPos().z)!=chunk)return;
        observeChunk(level,chunk);
    }
    private static void observeChunk(ServerLevel level,ChunkAccess chunk){
        var state=CityLifeService.state(level.getServer());var active=bound(level,state);if(active==null)return;
        long key=MunicipalConduitNetworkLayout.chunkKey(chunk.getPos().x,chunk.getPos().z);
        int remaining=32768;boolean changed=false;
        for(var fragment:active.layout.chunks().getOrDefault(key,List.of())){
            if(fragment.cells().size()>remaining){changed|=state.conduitNetwork.forget(fragment.index());continue;}
            remaining-=fragment.cells().size();int value=MunicipalConduitInspection.read(chunk,active.layout,fragment);
            if(value<0)changed|=state.conduitNetwork.forget(fragment.index());
            else changed|=state.conduitNetwork.record(fragment.index(),value);
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    @SubscribeEvent public static void chunkLoaded(net.neoforged.neoforge.event.level.ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!ACTIVE.containsKey(level))return;
        var active=ACTIVE.get(level);var chunk=event.getChunk();
        level.getServer().execute(()->{if(ACTIVE.get(level)==active)observeLoadedChunk(level,chunk);});
    }
    @SubscribeEvent public static void chunkUnloaded(net.neoforged.neoforge.event.level.ChunkEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel level&&level.getServer().isSameThread()
                &&event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk)observeChunk(level,event.getChunk());
    }
    public static void clear(ServerLevel level){ACTIVE.remove(level);}
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(level->level.getServer()==event.getServer());}
}
