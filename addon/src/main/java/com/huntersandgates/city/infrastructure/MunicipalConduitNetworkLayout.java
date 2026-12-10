package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;

/** Immutable physical cells split into bounded own-chunk observations. Every
 * saved observation index is bound by a digest of the exact native layout.
 * Neither routing nor a complete chunk ledger alone certifies continuity. */
public final class MunicipalConduitNetworkLayout {
    public static final int MAX_FRAGMENTS=65536,ROAD=1,FACILITY=2;
    public record Sample(BlockPos position,MunicipalConduitGeometry.Channel channel,int authority){
        public Sample{position=position.immutable();Objects.requireNonNull(channel);if(authority<1||authority>3)throw new IllegalArgumentException("Unknown conduit cell authority");}
    }
    public record Fragment(int index,String key,String facility,long chunk,int mask,List<Sample> cells){
        public Fragment{cells=List.copyOf(cells);if(index<0||index>=MAX_FRAGMENTS||mask<1||mask>3||cells.isEmpty()||cells.size()>2048)throw new IllegalArgumentException("Invalid finite conduit observation fragment");}
    }
    private record Link(String facility,MunicipalConduitGeometry.Channel channel,int module){}
    private record CellKey(BlockPos position,MunicipalConduitGeometry.Channel channel){}
    private static final class Draft{
        final String facility;final long chunk;final Map<CellKey,Integer> cells=new HashMap<>();int mask;
        Draft(String facility,long chunk){this.facility=facility;this.chunk=chunk;}
    }
    private final String infrastructure,roads,fingerprint;
    private final List<Fragment> fragments;
    private final Map<Link,List<Integer>> needs;
    private final Map<Long,List<Fragment>> chunks;
    private final Map<String,String> sources;
    private final MunicipalConduitGeometry geometry;
    public MunicipalConduitNetworkLayout(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){this(infrastructure,roads,graph,cities,-1);}
    /** A partition retains the exact global infrastructure and road proof;
     * filtering reservations never invents a replacement infrastructure owner. */
    public static MunicipalConduitNetworkLayout forCountry(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities,int country){
        if(country<0||country>31)throw new IllegalArgumentException("Invalid original municipal country");
        return new MunicipalConduitNetworkLayout(infrastructure,roads,graph,cities,country);
    }
    private MunicipalConduitNetworkLayout(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities,int country){
        if(infrastructure.powerFacilities().stream().noneMatch(InfrastructurePlan.Facility::municipalDistribution))
            throw new IllegalArgumentException("Physical continuity requires the explicit saved physical capability");
        this.infrastructure=infrastructure.fingerprint();this.roads=roads.fingerprint();
        var routes=country<0?MunicipalDistributionRoutes.create(infrastructure,roads,graph,cities):MunicipalDistributionRoutes.forCountry(infrastructure,roads,graph,cities,country);geometry=new MunicipalConduitGeometry(routes,roads,infrastructure,country);
        var draft=new TreeMap<String,Draft>();var requested=new HashMap<Link,Set<String>>();var sourceMap=new TreeMap<String,String>();
        for(var facility:infrastructure.facilities())if(facility.municipalDistribution()&&facility.kind()==FacilityKind.GOVERNMENT&&(country<0||facility.countryId()==country)){
            for(var branch:MunicipalFacilityConduits.create(infrastructure,roads,facility.id()).branches()){
                var link=new Link(facility.id(),branch.channel(),branch.module());
                for(var cell:branch.cells())add(draft,requested,"source/"+facility.id()+"/"+branch.channel().ordinal()+"/"+branch.module(),facility,link,cell,branch.channel(),
                        facility.footprint().contains(cell.getX(),cell.getZ())?FACILITY:ROAD);
            }
        }
        for(var route:routes.routes()){
            var facility=infrastructure.facility(route.destination()).orElseThrow();sourceMap.put(facility.id(),route.source());
            var source=infrastructure.facility(route.source()).orElseThrow();
            for(var channel:MunicipalConduitGeometry.Channel.values())for(var section:geometry.roadSections(facility.id(),channel))for(var cell:section.cells())
                add(draft,requested,"road/"+source.id()+"/"+section.key(),source,new Link(facility.id(),channel,-1),cell,channel,ROAD);
            for(var branch:MunicipalFacilityConduits.create(infrastructure,roads,facility.id()).branches())for(var cell:branch.cells())
                add(draft,requested,"connection/"+facility.id(),facility,new Link(facility.id(),branch.channel(),-1),cell,branch.channel(),
                        facility.footprint().contains(cell.getX(),cell.getZ())?FACILITY:ROAD);
        }
        var built=new ArrayList<Fragment>();var indices=new HashMap<String,Integer>();var byChunk=new TreeMap<Long,List<Fragment>>();
        var order=Comparator.comparingInt((CellKey k)->k.position().getX()).thenComparingInt(k->k.position().getY()).thenComparingInt(k->k.position().getZ()).thenComparingInt(k->k.channel().ordinal());
        for(var entry:draft.entrySet()){
            var value=entry.getValue();var cells=value.cells.entrySet().stream().sorted(Map.Entry.comparingByKey(order))
                    .map(e->new Sample(e.getKey().position(),e.getKey().channel(),e.getValue())).toList();
            var fragment=new Fragment(built.size(),entry.getKey(),value.facility,value.chunk,value.mask,cells);
            built.add(fragment);indices.put(entry.getKey(),fragment.index());byChunk.computeIfAbsent(fragment.chunk(),ignored->new ArrayList<>()).add(fragment);
        }
        var links=new HashMap<Link,List<Integer>>();requested.forEach((key,value)->links.put(key,value.stream().map(indices::get).sorted().toList()));
        byChunk.replaceAll((key,value)->List.copyOf(value));
        fragments=List.copyOf(built);needs=Map.copyOf(links);chunks=Collections.unmodifiableMap(byChunk);sources=Collections.unmodifiableMap(sourceMap);
        fingerprint=digest();
    }
    private static void add(Map<String,Draft> draft,Map<Link,Set<String>> requested,String prefix,InfrastructurePlan.Facility facility,
                            Link link,BlockPos position,MunicipalConduitGeometry.Channel channel,int authority){
        long chunk=chunkKey(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
        String key=prefix+"/"+Math.floorDiv(position.getX(),16)+"/"+Math.floorDiv(position.getZ(),16);
        var fragment=draft.computeIfAbsent(key,ignored->new Draft(facility.id(),chunk));
        if(draft.size()>MAX_FRAGMENTS)throw new IllegalArgumentException("Physical municipal layout exceeds its original-owner observation budget");
        if(!fragment.facility.equals(facility.id())||fragment.chunk!=chunk)throw new IllegalArgumentException("Conflicting conduit fragment authority");
        fragment.mask|=bit(channel);fragment.cells.merge(new CellKey(position.immutable(),channel),authority,(a,b)->a|b);
        requested.computeIfAbsent(link,ignored->new TreeSet<>()).add(key);
    }
    private String digest(){
        try{
            var digest=MessageDigest.getInstance("SHA-256");update(digest,"municipal-road-conduits/v1\n"+infrastructure+"\n"+roads+"\n");
            for(var fragment:fragments){
                update(digest,fragment.index()+":"+fragment.key()+":"+fragment.mask()+"\n");
                for(var cell:fragment.cells())update(digest,cell.position().getX()+","+cell.position().getY()+","+cell.position().getZ()+","+cell.channel().ordinal()+","+cell.authority()+"\n");
            }
            return HexFormat.of().formatHex(digest.digest());
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static void update(MessageDigest digest,String value){digest.update(value.getBytes(StandardCharsets.UTF_8));}
    public static int bit(MunicipalConduitGeometry.Channel channel){return channel==MunicipalConduitGeometry.Channel.ELECTRICITY?1:2;}
    public static long chunkKey(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public String fingerprint(){return fingerprint;}public String infrastructure(){return infrastructure;}public String roads(){return roads;}
    public List<Fragment> fragments(){return fragments;}public Map<Long,List<Fragment>> chunks(){return chunks;}
    public MunicipalConduitGeometry geometry(){return geometry;}
    public boolean connectedReservation(String facility){return sources.containsKey(facility);}
    public Optional<String> source(String facility){return Optional.ofNullable(sources.get(facility));}
    public List<Integer> connection(String facility,MunicipalConduitGeometry.Channel channel){return needs.getOrDefault(new Link(facility,channel,-1),List.of());}
    public List<Integer> sourceModule(String facility,MunicipalConduitGeometry.Channel channel,int module){return needs.getOrDefault(new Link(facility,channel,module),List.of());}
}
