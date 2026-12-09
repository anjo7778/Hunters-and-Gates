package com.huntersandgates.test.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import me.daddychurchill.CityWorld.Plugins.ShapeProvider_Vanilla;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Test-only bounded metadata selection. An original accepted site and a
 * forecast of its municipal context choose where to ask the original API;
 * only returned original lots can qualify the existing physical fixture. */
final class NativePopulationMetadata {
    record Result(List<LotInfo> lots,List<Map<String,Object>> trace,long elapsedMillis,String failure){}
    private record Candidate(CitySites.Site site,int x,int z,double draw){}
    private static final int DISCOVERY_RADIUS=4096,LOCAL_RADIUS=1536,MAX_LOTS=512;
    private static final long DISCOVERY_MILLIS=120_000,LOCAL_MILLIS=90_000;

    static Result find(ServerLevel level,Predicate<List<LotInfo>> localCluster){
        var trace=new ArrayList<Map<String,Object>>();var found=new LinkedHashMap<ChunkPos,LotInfo>();
        long started=System.nanoTime();
        try{
            var nearest=CityWorldAPI.nearestCity(level,BlockPos.ZERO,DISCOVERY_RADIUS,DISCOVERY_MILLIS).orElseThrow();
            trace.add(Map.of("stage","original_nearest_city","position",List.of(nearest.getX(),nearest.getY(),nearest.getZ()),
                    "radius",DISCOVERY_RADIUS,"budget_ms",DISCOVERY_MILLIS));
            if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator nativeGenerator))
                throw new IllegalStateException("Population metadata requires the original CityWorld generator");
            var generator=nativeGenerator.getContext(level);var sites=nativeGenerator.citySites();
            if(generator==null||sites==null||!(generator.shapeProvider instanceof ShapeProvider_Vanilla)
                    ||!generator.vanillaTerrain||!generator.getSettings().includeMunicipalities)
                throw new IllegalStateException("The unchanged native vanilla municipal selector is unavailable");
            long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(LOCAL_MILLIS);
            int cell=sites.cell();
            if(cell<160)throw new IllegalStateException("Unbounded original city-site cell size");
            var accepted=new LinkedHashMap<String,CitySites.Site>();
            // knownVerdictAt only reads the original ConcurrentHashMap. It
            // neither judges another site nor requests terrain/world chunks.
            for(int x=Math.floorDiv(-DISCOVERY_RADIUS,cell);x<=Math.floorDiv(DISCOVERY_RADIUS,cell);x++)
                for(int z=Math.floorDiv(-DISCOVERY_RADIUS,cell);z<=Math.floorDiv(DISCOVERY_RADIUS,cell);z++){
                    var verdict=sites.knownVerdictAt(x*cell,z*cell);var row=new LinkedHashMap<String,Object>();
                    row.put("stage","original_cached_site");row.put("cell",List.of(x,z));row.put("known",verdict!=null);
                    if(verdict!=null){
                        var site=verdict.site();row.put("refusals",Objects.toString(verdict.refusals(),""));
                        if(site!=null){
                            row.put("centre",List.of(site.centreX(),site.centreZ()));row.put("radius",site.radius());
                            row.put("districts",site.districts());row.put("level",site.level());row.put("water",site.water());row.put("near",site.near());
                            boolean inBounds=Math.hypot(site.centreX(),site.centreZ())<=DISCOVERY_RADIUS;row.put("inside_discovery_radius",inBounds);
                            if(inBounds)accepted.put(site.centreX()+":"+site.centreZ(),site);
                        }
                    }
                    trace.add(row);
                }
            var candidates=new ArrayList<Candidate>();
            for(var site:accepted.values()){
                // Under the unchanged two-district preset radius=160. Read
                // the actual original radius; never manufacture a site.
                if(site.radius()<=0||site.radius()>LOCAL_RADIUS)continue;
                int minX=Math.floorDiv((int)Math.floor(site.centreX()-.8*site.radius())-80,160)*10;
                int maxX=Math.floorDiv((int)Math.ceil(site.centreX()+.8*site.radius())-80,160)*10;
                int minZ=Math.floorDiv((int)Math.floor(site.centreZ()-.8*site.radius())-80,160)*10;
                int maxZ=Math.floorDiv((int)Math.ceil(site.centreZ()+.8*site.radius())-80,160)*10;
                int forecastCount=0;
                for(int x=minX;x<=maxX;x+=10)for(int z=minZ;z<=maxZ;z+=10){
                    double dx=(x+5)*16.0-site.centreX(),dz=(z+5)*16.0-site.centreZ();
                    double distance=Math.hypot(dx,dz)/site.radius();
                    if(Math.abs(dx)<=80&&Math.abs(dz)<=80||distance<.35||distance>=.8)continue;
                    // PlatMap.getOddsGenerator calls this original pure
                    // factory. No shared/random stream is advanced here.
                    double draw=generator.shapeProvider.getMacroOddsGeneratorAt(x,z).getRandomDouble();
                    boolean municipal=draw>=.35&&draw<.50;
                    trace.add(Map.of("stage","municipal_forecast","site",List.of(site.centreX(),site.centreZ()),
                            "map_origin",List.of(x,z),"distance_over_radius",distance,"original_macro_draw",draw,
                            "forecast_only",true,"municipal",municipal));
                    if(municipal){candidates.add(new Candidate(site,x,z,draw));forecastCount++;}
                }
                trace.add(Map.of("stage","site_forecast_count","site",List.of(site.centreX(),site.centreZ()),"municipal_maps",forecastCount));
            }
            candidates.sort(Comparator.comparingDouble((Candidate c)->Math.hypot(c.site.centreX(),c.site.centreZ()))
                    .thenComparingInt(Candidate::x).thenComparingInt(Candidate::z));
            for(var candidate:candidates){
                if(System.nanoTime()>=deadline||found.size()>=MAX_LOTS)break;
                var anchor=new BlockPos((candidate.x+5)*16,generator.streetLevel,(candidate.z+5)*16);
                // This original API plans metadata only. The following
                // original context read verifies the forecast before any
                // population lot search or fixture chunk allocation.
                CityWorldAPI.lotAtAsync(level,anchor).get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
                var map=generator.peekPlatMap(candidate.x,candidate.z);
                var actual=map==null?"":map.context.getClass().getSimpleName();
                trace.add(Map.of("stage","original_planned_context","map_origin",List.of(candidate.x,candidate.z),
                        "context",actual,"original_macro_draw",candidate.draw,"site",List.of(candidate.site.centreX(),candidate.site.centreZ())));
                if(!actual.equals("MunicipalContext"))continue;
                long remaining=Math.max(0,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime()));
                if(remaining==0)break;
                var rows=CityWorldAPI.findLots(level,anchor,NativePopulationMetadata::candidate,LOCAL_RADIUS,MAX_LOTS-found.size(),remaining);
                for(var lot:rows){if(found.size()>=MAX_LOTS&&!found.containsKey(lot.chunk()))break;found.putIfAbsent(lot.chunk(),lot);}
                trace.add(Map.of("stage","original_local_lot_query","anchor",List.of(anchor.getX(),anchor.getY(),anchor.getZ()),
                        "radius",LOCAL_RADIUS,"remaining_budget_ms",remaining,"returned",rows.size(),"retained_unique_lots",found.size()));
                if(localCluster.test(List.copyOf(found.values())))break;
            }
            trace.add(Map.of("stage","bounded_search_complete","accepted_cached_sites",accepted.size(),"forecast_candidates",candidates.size(),
                    "retained_lots",found.size(),"local_budget_ms",LOCAL_MILLIS,"local_elapsed_ms",LOCAL_MILLIS-Math.max(0,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime()))));
            return new Result(List.copyOf(found.values()),List.copyOf(trace),TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started),"");
        }catch(Exception failure){
            trace.add(Map.of("stage","metadata_search_failure","failure",failure.toString()));
            return new Result(List.copyOf(found.values()),List.copyOf(trace),TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started),failure.toString());
        }
    }
    private static boolean candidate(LotInfo lot){
        return lot.lotClass().equals("HouseLot")||lot.lotClass().equals("GovernmentBuildingLot")
                ||lot.lotClass().equals("StoreBuildingLot")&&lot.isShop();
    }
    private NativePopulationMetadata(){}
}
