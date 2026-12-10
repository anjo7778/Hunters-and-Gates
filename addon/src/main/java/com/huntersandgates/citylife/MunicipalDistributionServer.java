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
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original v12 global continuity and explicit v13 bounded country views.
 * Both read native loaded blocks and retain facts inside the original Society
 * owner. Derived geometry never owns stock, money, clocks or chunk loading. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MunicipalDistributionServer {
    private static final Map<ServerLevel,Active> ACTIVE=new ConcurrentHashMap<>();
    private record Resolved(int country,MunicipalConduitNetworkLayout layout){
        int id(MunicipalConduitNetworkLayout.Fragment fragment){
            if(fragment.index()>=layout.fragments().size()||layout.fragments().get(fragment.index())!=fragment)
                throw new IllegalArgumentException("Foreign original physical fragment");
            return country<0?fragment.index():country*MunicipalConduitNetworkLayout.MAX_FRAGMENTS+fragment.index();
        }
    }
    private static final class Active {
        final String infrastructure;final MunicipalConduitNetworkLayout legacy;final MunicipalConduitCountryNetwork countries;
        final InfrastructurePlan plan;final RoadConstructionPlan roads;
        final Map<Integer,Integer> cursors=new HashMap<>();final Map<Integer,Boolean> validated=new HashMap<>();
        int partitionCursor;MunicipalConduitState boundOwner;
        Active(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){
            this.plan=infrastructure;this.roads=roads;
            this.infrastructure=infrastructure.fingerprint();
            boolean partitioned=infrastructure.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalCountryDistribution);
            if(partitioned&&infrastructure.powerFacilities().stream().anyMatch(f->f.municipalDistribution()&&!f.municipalCountryDistribution()))
                throw new IllegalArgumentException("Mixed saved global/country conduit policies");
            legacy=partitioned?null:new MunicipalConduitNetworkLayout(infrastructure,roads,graph,cities);
            countries=partitioned?new MunicipalConduitCountryNetwork(infrastructure,roads,graph,cities):null;
        }
        String fingerprint(){return legacy!=null?legacy.fingerprint():countries.fingerprint();}
        int slots(){return legacy!=null?legacy.fragments().size():MunicipalConduitCountryNetwork.ID_SLOTS;}
        Resolved facility(String id){return legacy!=null?new Resolved(-1,legacy):countries.facility(id).map(e->new Resolved(e.country(),e.layout())).orElse(null);}
        List<Resolved> chunk(int x,int z){return legacy!=null?List.of(new Resolved(-1,legacy)):countries.chunk(x,z).stream().map(e->new Resolved(e.country(),e.layout())).toList();}
        List<Resolved> cached(){return legacy!=null?List.of(new Resolved(-1,legacy)):countries.cachedEntries().stream().map(e->new Resolved(e.country(),e.layout())).toList();}
        boolean validCountry(ServerLevel level,CityLifeState state,Resolved resolved){
            if(resolved.country()<0)return true;
            var known=validated.get(resolved.country());if(known!=null)return known;
            var fragments=resolved.layout().fragments();boolean valid=state.conduitNetwork.countryObservations(resolved.country()).entrySet().stream().allMatch(e->{
                int local=MunicipalConduitCountryNetwork.localOf(e.getKey());return local<fragments.size()&&(e.getValue()&~fragments.get(local).mask())==0;
            });
            boolean fresh=!state.conduitNetwork.countryClaims().containsKey(resolved.country());
            valid=valid&&state.conduitNetwork.bindCountry(resolved.country(),resolved.layout().fingerprint(),fragments.size());
            validated.put(resolved.country(),valid);if(valid&&fresh)SocietyServices.changed(level.getServer());return valid;
        }
    }
    private MunicipalDistributionServer(){}
    public static void initialize(ServerLevel level,InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Municipal network initialization requires the original server thread");
        ACTIVE.remove(level);
        if(infrastructure.powerFacilities().stream().anyMatch(InfrastructurePlan.Facility::municipalDistribution))ACTIVE.put(level,new Active(infrastructure,roads,graph,cities));
    }
    /** The original first-generation road writer is the sole construction caller. */
    public static void generate(ServerLevel level,ChunkAccess chunk){
        var active=ACTIVE.get(level);if(active==null)return;
        for(var resolved:active.chunk(chunk.getPos().x,chunk.getPos().z))MunicipalConduitConstruction.build(chunk,resolved.layout().geometry());
    }
    /** Small legacy component inspection; country callers should name their original facility. */
    public static Optional<MunicipalConduitNetworkLayout> layoutFor(ServerLevel level){
        var active=ACTIVE.get(level);if(active==null)return Optional.empty();
        return Optional.of(active.legacy!=null?active.legacy:active.countries.country(active.countries.countries().iterator().next()).layout());
    }
    public static Optional<MunicipalConduitNetworkLayout> layoutFor(ServerLevel level,String facility){
        var active=ACTIVE.get(level);return active==null?Optional.empty():Optional.ofNullable(active.facility(facility)).map(Resolved::layout);
    }
    /** Pre-damage authority for a genuine already loaded original road cell.
     * A caller must still retain the exact original block and all reconstruction
     * obligations. This does not authorize a facility-bounds exception. */
    static Optional<MunicipalRoadWorkAuthority.Permit> roadWorkPermit(ServerLevel level,CityLifeState state,BlockPos position){
        var active=bound(level,state);if(active==null||active.countries==null)return Optional.empty();
        var chunk=level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4);
        if(chunk==null||!chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                ||!active.roads.fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)))return Optional.empty();
        long key=MunicipalConduitNetworkLayout.chunkKey(position.getX()>>4,position.getZ()>>4);
        for(var resolved:active.chunk(position.getX()>>4,position.getZ()>>4)){
            if(!active.validCountry(level,state,resolved))continue;
            var country=active.countries.country(resolved.country());
            for(var fragment:resolved.layout().chunks().getOrDefault(key,List.of()))for(var cell:fragment.cells()){
                if(!cell.position().equals(position))continue;
                var source=state.property(resolved.layout().source(fragment.facility()).orElse(fragment.facility()));
                if(source==null||source.country()!=resolved.country()||!source.owner().equals(CityLifeState.Owner.publicOwner(source.country()))
                        ||source.locked()||source.renter()!=null)continue;
                var expected=cell.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY
                        ?net.minecraft.world.level.block.Blocks.COPPER_BLOCK:net.minecraft.world.level.block.Blocks.IRON_BLOCK;
                if(!MunicipalPowerFixtures.intact(chunk.getBlockState(position),expected))continue;
                var permit=MunicipalRoadWorkAuthority.admit(active.plan,active.roads,country,fragment,cell);
                if(permit.isPresent())return permit;
            }
        }
        return Optional.empty();
    }
    static Optional<RoadConstructionPlan> roadPlanFor(ServerLevel level,CityLifeState state){
        var active=bound(level,state);return active==null?Optional.empty():Optional.of(active.roads);
    }
    static boolean matchesRoadWorksite(ServerLevel level,CityLifeState state,CityLifeState.ConduitRepairSite site){
        var active=bound(level,state);
        if(active==null||active.countries==null||site==null||!active.countries.countries().contains(site.country()))return false;
        var country=active.countries.country(site.country());
        if(!active.validCountry(level,state,new Resolved(country.country(),country.layout())))return false;
        var position=site.position();
        var permit=new MunicipalRoadWorkAuthority.Permit(site.infrastructure(),site.roads(),site.geometry(),site.country(),site.fragment(),site.source(),
                new BlockPos(position.x(),position.y(),position.z()),MunicipalConduitGeometry.Channel.valueOf(site.channel()));
        return MunicipalRoadWorkAuthority.matches(permit,active.plan,active.roads,country);
    }
    private static Active bound(ServerLevel level,CityLifeState state){
        var active=ACTIVE.get(level);
        if(active==null||state==null||state.conduitNetwork==null||!level.getServer().isSameThread()||!active.infrastructure.equals(state.infrastructureFingerprint()))return null;
        var owner=state.conduitNetwork;if(active.boundOwner==owner)return active;
        if(owner.countryIndexed()!=(active.countries!=null))return null;
        boolean fresh=owner.fingerprint().isEmpty();
        if(active.legacy!=null){
            if(owner.observations().entrySet().stream().anyMatch(e->e.getKey()>=active.legacy.fragments().size()
                    ||(e.getValue()&~active.legacy.fragments().get(e.getKey()).mask())!=0))return null;
        }else if(owner.observations().keySet().stream().anyMatch(i->!active.countries.countries().contains(MunicipalConduitCountryNetwork.countryOf(i))))return null;
        if(!owner.bind(active.fingerprint(),active.slots()))return null;
        active.boundOwner=owner;active.validated.clear();if(fresh)SocietyServices.changed(level.getServer());return active;
    }
    static void refresh(ServerLevel level,CityLifeState state){
        var active=bound(level,state);if(active==null)return;var cached=active.cached();if(cached.isEmpty())return;
        var resolved=cached.get(Math.floorMod(active.partitionCursor++,cached.size()));var fragments=resolved.layout().fragments();if(fragments.isEmpty())return;
        var context=new Observation(level,state,active,4096);int cursor=active.cursors.getOrDefault(resolved.country(),0);
        for(int visited=0;visited<32&&context.remaining>0;visited++){
            if(cursor>=fragments.size())cursor=0;context.sample(resolved,fragments.get(cursor++));
        }
        active.cursors.put(resolved.country(),cursor);context.finish();
    }
    static Observation observation(ServerLevel level,CityLifeState state){var active=bound(level,state);return active==null?null:new Observation(level,state,active,131072);}
    static final class Observation {
        private final ServerLevel level;private final CityLifeState state;private final Active active;
        private final Map<Integer,Integer> sampled=new HashMap<>();private int remaining;private boolean changed;
        Observation(ServerLevel level,CityLifeState state,Active active,int budget){this.level=level;this.state=state;this.active=active;remaining=budget;}
        private int sample(Resolved resolved,MunicipalConduitNetworkLayout.Fragment fragment){
            int id=resolved.id(fragment);var known=sampled.get(id);if(known!=null)return known;
            if(!active.validCountry(level,state,resolved)){sampled.put(id,-1);return -1;}
            var chunk=level.getChunkSource().getChunkNow((int)(fragment.chunk()>>32),(int)fragment.chunk());int value;
            if(chunk==null)value=state.conduitNetwork.reading(id);
            else if(remaining<fragment.cells().size())value=-1;
            else{
                remaining-=fragment.cells().size();value=MunicipalConduitInspection.read(chunk,resolved.layout(),fragment);
                if(value>=0)changed|=state.conduitNetwork.record(id,value);else changed|=state.conduitNetwork.forget(id);
            }
            sampled.put(id,value);return value;
        }
        private int continuity(Resolved resolved,List<Integer> fragments,MunicipalConduitGeometry.Channel channel){
            if(resolved==null||fragments.isEmpty())return -1;boolean unknown=false;int bit=MunicipalConduitNetworkLayout.bit(channel);
            for(int index:fragments){int value=sample(resolved,resolved.layout().fragments().get(index));if(value<0)unknown=true;else if((value&bit)==0)return 0;}
            return unknown?-1:1;
        }
        int connection(String id,MunicipalConduitGeometry.Channel channel){var resolved=active.facility(id);return resolved==null?-1:continuity(resolved,resolved.layout().connection(id,channel),channel);}
        int powerCapacity(InfrastructurePlan.Facility source,int hardware){
            if(hardware<0)return -1;var resolved=active.facility(source.id());if(resolved==null)return -1;int capacity=0;boolean unknown=false;
            for(int module=0;module<MunicipalPowerFixtures.feeds(source);module++)if((hardware&(1<<module))!=0){
                int connected=continuity(resolved,resolved.layout().sourceModule(source.id(),MunicipalConduitGeometry.Channel.ELECTRICITY,module),MunicipalConduitGeometry.Channel.ELECTRICITY);
                if(connected<0)unknown=true;else if(connected==1)capacity+=MunicipalPowerFixtures.UNITS_PER_FEED;
            }
            return unknown?-1:capacity;
        }
        int waterCapacity(InfrastructurePlan.Facility source){
            long levels=state.conduitNetwork.tankLevels(source.id());if(levels<0)return -1;var resolved=active.facility(source.id());if(resolved==null)return -1;int capacity=0;boolean unknown=false;
            for(int module=0;module<MunicipalWaterFixtures.cisterns(source);module++){
                int contents=(int)((levels>>>(module*2))&3);if(contents==0)continue;
                int connected=continuity(resolved,resolved.layout().sourceModule(source.id(),MunicipalConduitGeometry.Channel.WATER,module),MunicipalConduitGeometry.Channel.WATER);
                if(connected<0)unknown=true;else if(connected==1)capacity+=contents;
            }
            return unknown?-1:capacity;
        }
        void finish(){if(changed){SocietyServices.changed(level.getServer());changed=false;}}
    }
    static void invalidateThreatened(ServerLevel level,CityLifeState state,List<BlockPos> threatened){
        var active=bound(level,state);if(active==null||threatened.isEmpty())return;boolean changed=false;
        if(threatened.size()>512)changed=state.conduitNetwork.forgetAll();
        else{
            var positions=new HashSet<>(threatened);var chunks=new HashSet<Long>();for(var pos:positions)chunks.add(MunicipalConduitNetworkLayout.chunkKey(pos.getX()>>4,pos.getZ()>>4));
            for(long key:chunks)for(var resolved:active.chunk((int)(key>>32),(int)key))for(var fragment:resolved.layout().chunks().getOrDefault(key,List.of()))
                if(fragment.cells().stream().anyMatch(c->positions.contains(c.position())))changed|=state.conduitNetwork.forget(resolved.id(fragment));
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    /** Actual published chunks only; callers cannot supply a synthetic chunk. */
    public static void observeLoadedChunk(ServerLevel level,ChunkAccess chunk){
        if(chunk==null||!level.getServer().isSameThread()||level.getChunkSource().getChunkNow(chunk.getPos().x,chunk.getPos().z)!=chunk)return;
        observeChunk(level,chunk);
    }
    private static void observeChunk(ServerLevel level,ChunkAccess chunk){
        var state=CityLifeService.state(level.getServer());var active=bound(level,state);if(active==null)return;
        long key=MunicipalConduitNetworkLayout.chunkKey(chunk.getPos().x,chunk.getPos().z);int remaining=32768;boolean changed=false;
        for(var resolved:active.chunk(chunk.getPos().x,chunk.getPos().z)){
            if(!active.validCountry(level,state,resolved))continue;
            for(var fragment:resolved.layout().chunks().getOrDefault(key,List.of())){
                int id=resolved.id(fragment);if(fragment.cells().size()>remaining){changed|=state.conduitNetwork.forget(id);continue;}
                remaining-=fragment.cells().size();int value=MunicipalConduitInspection.read(chunk,resolved.layout(),fragment);
                if(value<0)changed|=state.conduitNetwork.forget(id);else changed|=state.conduitNetwork.record(id,value);
            }
        }
        if(changed)SocietyServices.changed(level.getServer());
    }
    @SubscribeEvent public static void chunkLoaded(net.neoforged.neoforge.event.level.ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level))return;var active=ACTIVE.get(level);if(active==null)return;var chunk=event.getChunk();
        level.getServer().execute(()->{if(ACTIVE.get(level)==active)observeLoadedChunk(level,chunk);});
    }
    @SubscribeEvent public static void chunkUnloaded(net.neoforged.neoforge.event.level.ChunkEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel level&&level.getServer().isSameThread()&&event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk)observeChunk(level,event.getChunk());
    }
    public static void clear(ServerLevel level){ACTIVE.remove(level);}
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(level->level.getServer()==event.getServer());}
}
