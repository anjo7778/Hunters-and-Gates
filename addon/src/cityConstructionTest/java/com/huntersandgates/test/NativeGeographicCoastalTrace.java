package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.*;
import java.nio.file.*;
import java.util.*;

/** Test-only passive observations. Never queries terrain, changes a plan,
 * grants admission, or supplies any full-construction acceptance evidence. */
public final class NativeGeographicCoastalTrace implements AutoCloseable {
    private static final ThreadLocal<NativeGeographicCoastalTrace> CURRENT=new ThreadLocal<>();
    private final NativeGeographicCoastalTrace previous;
    private final Map<String,Object> report=new LinkedHashMap<>();
    private final List<Map<String,Object>> cities=new ArrayList<>();
    private Map<String,Object> city;
    private List<Map<String,Object>> samples;
    private int countryId=-1,cityId=-1;
    private boolean closed;
    private NativeGeographicCoastalTrace(List<Country> owners,CitySitePlan plan,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,CityTerrainSurvey.Sampler source,FullWaterFootprint.Source water){
        previous=CURRENT.get();CURRENT.set(this);
        report.put("schema",1);report.put("scope","diagnostic_only_no_admission_or_native_acceptance");
        report.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));
        report.put("geometry",plan.fingerprint());report.put("terrain",terrain.fingerprint());report.put("roads",roads.fingerprint());
        report.put("sampler_class",source.getClass().getName());report.put("complete_water_source_present",water!=null);
        report.put("site_count",plan.sites().size());report.put("admitted_sites",terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).count());
        var codes=new TreeMap<Integer,String>();for(var owner:owners)codes.put(owner.id(),owner.geography()==null?"legacy":owner.geography().code());report.put("countries",codes);
    }
    public static NativeGeographicCoastalTrace begin(List<Country> owners,CitySitePlan plan,CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,CityTerrainSurvey.Sampler source,FullWaterFootprint.Source water){
        if(!Boolean.getBoolean("huntersgates.cityConstructionNative")||!Boolean.getBoolean("huntersgates.cityGeographicCandidate")||Boolean.getBoolean("huntersgates.cityConstructionReopen"))return null;
        return new NativeGeographicCoastalTrace(owners,plan,terrain,roads,source,water);
    }
    public static void candidates(CitySitePlan.Site site,List<InfrastructurePlan.Footprint> boxes){
        var t=CURRENT.get();if(t==null)return;
        t.countryId=site.countryId();t.cityId=site.cityId();t.city=new LinkedHashMap<>();t.samples=new ArrayList<>();
        t.city.put("country",t.countryId);t.city.put("city",t.cityId);t.city.put("center",List.of(site.centerX(),site.centerZ()));t.city.put("radius",site.radius());
        t.city.put("candidate_boxes",boxes.stream().map(NativeGeographicCoastalTrace::box).toList());
        t.city.put("geographic_checks",new ArrayList<Map<String,Object>>());t.city.put("sample_calls",t.samples);
        t.city.put("complete_envelope_calls",new ArrayList<Map<String,Object>>());t.cities.add(t.city);
    }
    private static List<Integer> box(InfrastructurePlan.Footprint b){return List.of(b.minX(),b.minZ(),b.maxX(),b.maxZ());}
    @SuppressWarnings("unchecked")
    public static void geographic(CitySitePlan.Site site,InfrastructurePlan.Footprint box,boolean allowed){
        var t=CURRENT.get();if(t==null||t.city==null)return;
        ((List<Map<String,Object>>)t.city.get("geographic_checks")).add(Map.of("box",box(box),"country",site.countryId(),"city",site.cityId(),"allowed",allowed));
    }
    public static void sampled(int x,int z,boolean cached,int before,int after,CityTerrainSurvey.Sample value){
        var t=CURRENT.get();if(t==null||t.city==null)return;
        if(t.samples.size()>=512){t.city.put("sample_trace_truncated",true);return;}
        var row=new LinkedHashMap<String,Object>();row.put("point",List.of(x,z));row.put("cached_before",cached);row.put("cache_size_before",before);row.put("cache_size_after",after);
        row.put("returned_sample",value!=null);if(value!=null){row.put("floor",value.oceanFloorHeight());row.put("surface",value.surfaceHeight());}
        t.samples.add(row);
    }
    @SuppressWarnings("unchecked")
    public static void envelope(InfrastructurePlan.Footprint footprint,int waterY,int depth,boolean found){
        var t=CURRENT.get();if(t==null||t.city==null)return;
        ((List<Map<String,Object>>)t.city.get("complete_envelope_calls")).add(Map.of("box",box(footprint),"water_y",waterY,"required_depth",depth,"accepted",found));
    }
    public void finish(List<CoastalSurvey.Site> sites,Throwable failure){
        report.put("status",failure==null?"original_planning_observed":"original_planning_exception");
        if(failure!=null)report.put("error",failure.toString());
        report.put("accepted_coasts",sites==null?0:sites.size());report.put("cities",cities);
        if(sites!=null)for(var row:cities)row.put("accepted",sites.stream().anyMatch(s->s.city().countryId()==(int)row.get("country")&&s.city().cityId()==(int)row.get("city")));
        try{
            var target=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("native-geographic-coastal-planning-diagnostic.json");
            Files.writeString(target,new GsonBuilder().setPrettyPrinting().create().toJson(report),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
        }catch(java.io.IOException|RuntimeException problem){com.mojang.logging.LogUtils.getLogger().warn("Could not retain optional native coastal diagnostic; original planner outcome is unchanged",problem);}
    }
    @Override public void close(){if(closed)return;closed=true;if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
}
