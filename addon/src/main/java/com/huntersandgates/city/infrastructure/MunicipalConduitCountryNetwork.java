package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Derived country layouts are bounded cached views of original global
 * construction authority. This class never owns stock, funding or a save. */
public final class MunicipalConduitCountryNetwork {
    public static final int LOCAL_SLOTS=MunicipalConduitNetworkLayout.MAX_FRAGMENTS;
    public static final int COUNTRY_SLOTS=32,ID_SLOTS=COUNTRY_SLOTS*LOCAL_SLOTS,MAX_CACHED_COUNTRIES=8;
    public record Entry(int country,MunicipalConduitNetworkLayout layout){
        public Entry{if(country<0||country>=COUNTRY_SLOTS||layout==null)throw new IllegalArgumentException("Invalid native country partition");}
        public int globalId(MunicipalConduitNetworkLayout.Fragment fragment){
            if(fragment.index()>=layout.fragments().size()||layout.fragments().get(fragment.index())!=fragment)
                throw new IllegalArgumentException("Foreign original conduit fragment");
            return country*LOCAL_SLOTS+fragment.index();
        }
    }
    private static final class Extent {
        int minX=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
        void include(int x,int z){minX=Math.min(minX,x);minZ=Math.min(minZ,z);maxX=Math.max(maxX,x);maxZ=Math.max(maxZ,z);}
        boolean chunk(int x,int z){return x>=Math.floorDiv(minX-2,16)&&x<=Math.floorDiv(maxX+2,16)&&z>=Math.floorDiv(minZ-2,16)&&z<=Math.floorDiv(maxZ+2,16);}
    }
    private final InfrastructurePlan infrastructure;private final RoadConstructionPlan roads;
    private final RoadNetworkPlan graph;private final CitySitePlan cities;private final String fingerprint;
    private final Map<Integer,Extent> extents;
    private final LinkedHashMap<Integer,Entry> cache=new LinkedHashMap<>(16,.75f,true);
    public MunicipalConduitCountryNetwork(InfrastructurePlan infrastructure,RoadConstructionPlan roads,RoadNetworkPlan graph,CitySitePlan cities){
        this.infrastructure=Objects.requireNonNull(infrastructure);this.roads=Objects.requireNonNull(roads);this.graph=Objects.requireNonNull(graph);this.cities=Objects.requireNonNull(cities);
        if(!infrastructure.roadFingerprint().equals(roads.snapshot().graph())||!graph.fingerprint().equals(roads.snapshot().graph())
                ||!infrastructure.geometryFingerprint().equals(cities.fingerprint())||!roads.snapshot().geometry().equals(cities.fingerprint()))
            throw new IllegalArgumentException("Country partitions require exact original global plans");
        var bounds=new TreeMap<Integer,Extent>();
        for(var f:infrastructure.facilities())if(f.municipalDistribution()){
            var extent=bounds.computeIfAbsent(f.countryId(),ignored->new Extent());extent.include(f.footprint().minX(),f.footprint().minZ());extent.include(f.footprint().maxX(),f.footprint().maxZ());
        }
        if(bounds.isEmpty())throw new IllegalArgumentException("No original physical municipal countries");
        for(var street:roads.snapshot().streets()){var extent=bounds.get(street.city().countryId());if(extent!=null){extent.include(street.first().x(),street.first().z());extent.include(street.second().x(),street.second().z());}}
        for(var spur:roads.snapshot().access()){var extent=bounds.get(spur.city().countryId());if(extent!=null)for(var point:spur.waypoints())extent.include(point.x(),point.z());}
        var nodes=new HashMap<String,RoadNetworkPlan.Node>();for(var node:graph.nodes())nodes.put(node.id(),node);
        for(var edge:graph.edges())if(edge.kind()==RoadNetworkPlan.EdgeKind.LOCAL){
            var from=Objects.requireNonNull(nodes.get(edge.from()));var to=Objects.requireNonNull(nodes.get(edge.to()));
            var extent=bounds.get(from.countryId());if(extent!=null&&from.countryId()==to.countryId())for(var point:edge.waypoints())extent.include(point.x(),point.z());
        }
        extents=Collections.unmodifiableMap(bounds);
        try{fingerprint=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(("municipal-country-conduits/v1\n"+infrastructure.fingerprint()+"\n"+roads.fingerprint()+"\n"+graph.fingerprint()+"\n"+cities.fingerprint()+"\n").getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    public String fingerprint(){return fingerprint;}
    public Set<Integer> countries(){return extents.keySet();}
    public synchronized int cachedCountries(){return cache.size();}
    public synchronized List<Entry> cachedEntries(){return List.copyOf(cache.values());}
    public synchronized Entry country(int id){
        if(!extents.containsKey(id))throw new IllegalArgumentException("Unknown original municipal country");
        var known=cache.get(id);if(known!=null)return known;
        var entry=new Entry(id,MunicipalConduitNetworkLayout.forCountry(infrastructure,roads,graph,cities,id));cache.put(id,entry);
        if(cache.size()>MAX_CACHED_COUNTRIES)cache.remove(cache.keySet().iterator().next());
        return entry;
    }
    public Optional<Entry> facility(String id){return infrastructure.facility(id).filter(InfrastructurePlan.Facility::municipalDistribution).map(f->country(f.countryId()));}
    public List<Entry> chunk(int x,int z){var found=new ArrayList<Entry>();for(var entry:extents.entrySet())if(entry.getValue().chunk(x,z))found.add(country(entry.getKey()));return List.copyOf(found);}
    public static int countryOf(int index){if(index<0||index>=ID_SLOTS)throw new IllegalArgumentException("Invalid persisted country fragment");return index/LOCAL_SLOTS;}
    public static int localOf(int index){countryOf(index);return index%LOCAL_SLOTS;}
}
