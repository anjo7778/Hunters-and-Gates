package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.*;

/** Bounded raw-terrain harbor admission. Water membership is sampled, never inferred from a city label. */
public final class CoastalSurvey {
    public static final int MAX_SAMPLES_PER_CITY=24;
    public record Site(SiteKey city,InfrastructurePlan.Footprint footprint,int waterY,List<CityTerrainSurvey.Sample> samples,FullWaterFootprint.Proof fullWater){
        public Site(SiteKey city,InfrastructurePlan.Footprint footprint,int waterY,List<CityTerrainSurvey.Sample> samples){this(city,footprint,waterY,samples,null);}
        @Override public String toString(){
            String legacy="Site[city="+city+", footprint="+footprint+", waterY="+waterY+", samples="+samples;
            return legacy+(fullWater==null?"]":", fullWater="+fullWater+"]");
        }
        public Site{
            Objects.requireNonNull(city);Objects.requireNonNull(footprint);samples=List.copyOf(samples);
            if(fullWater!=null&&!fullWater.matches(footprint,waterY,4))throw new IllegalArgumentException("Complete water proof does not match its saved footprint");
            if(footprint.width()!=64||footprint.depth()!=32||waterY<63||waterY>128||samples.size()!=9)throw new IllegalArgumentException("Invalid harbor admission");
            List<int[]> points=points(footprint);for(int i=0;i<9;i++){var sample=samples.get(i);int[] p=points.get(i);
                if(sample.x()!=p[0]||sample.z()!=p[1]||sample.surfaceHeight()!=waterY||sample.surfaceHeight()-sample.oceanFloorHeight()<4)
                    throw new IllegalArgumentException("Harbor admission does not describe its exact wet footprint");}
        }
    }
    private CoastalSurvey(){}
    public static List<Site> survey(List<Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,
                                     RoadNetworkPlan roads,CityTerrainSurvey.Sampler sampler){return survey(countries,cities,terrain,roads,sampler,null);}
    public static List<Site> survey(List<Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,
                                     RoadNetworkPlan roads,CityTerrainSurvey.Sampler sampler,FullWaterFootprint.Source water){
        List<Site> result=new ArrayList<>();Map<Integer,Country> owners=new HashMap<>();for(var country:countries)owners.put(country.id(),country);
        for(var city:cities.sites()){
            if(!terrain.admitted(city.countryId(),city.cityId()))continue;
            var owner=owners.get(city.countryId());Map<Long,CityTerrainSurvey.Sample> cache=new LinkedHashMap<>();
            Site found=null;int completeAttempts=0;
            // Only the fresh national coastal proposal can look past a shallow shelf.
            // Retain the 24 raw sample and three full envelope budgets across both rings.
            boolean shelf=owner.geography()!=null && countries.size()==1 && owner.cities().size()==5
                    && city.cityId()==owner.cities().getLast().id();
            outer:for(var box:candidates(city,owner.geography()!=null,shelf)){
                int x=box.minX(),z=box.minZ();
                if(owner.geography()==null&&(!owner.bounds().contains(x-16,z-16)||!owner.bounds().contains(x+79,z+47)))continue;
                if(owner.geography()!=null&&(water==null||!GeographicCoastAdmission.allows(owner,city,box)))continue;
                if(InfrastructurePlan.intersectsRoad(box,roads,16))continue;
                if(cities.sites().stream().anyMatch(c->intersectsProtectedCity(x,z,c)))continue;
                if(result.stream().anyMatch(s->s.footprint.intersects(box,128)))continue;
                var points=points(box);int[] center=points.get(4);
                var sample=sample(center[0],center[1],cache,sampler);if(sample==null)break outer;
                if(sample.surfaceHeight()-sample.oceanFloorHeight()<4||sample.surfaceHeight()<63||sample.surfaceHeight()>128)continue;
                List<CityTerrainSurvey.Sample> grid=new ArrayList<>();boolean suitable=true;
                for(int[] point:points){var next=sample(point[0],point[1],cache,sampler);if(next==null){suitable=false;break;}grid.add(next);if(next.surfaceHeight()!=sample.surfaceHeight()||next.surfaceHeight()-next.oceanFloorHeight()<4){suitable=false;break;}}
                if(suitable){
                    FullWaterFootprint.Proof proof=null;
                    if(water!=null){if(completeAttempts++>=3)break outer;var complete=water.inspect(box,sample.surfaceHeight(),4);if(complete.isEmpty())continue;proof=complete.get();}
                    found=new Site(new SiteKey(city.countryId(),city.cityId()),box,sample.surfaceHeight(),grid,proof);break outer;
                }
                if(cache.size()>=MAX_SAMPLES_PER_CITY)break outer;
            }
            if(found!=null)result.add(found);
        }
        return List.copyOf(result);
    }
    /** The original finite geometry, also usable before a fresh geographic layout
     * publishes. Candidates confer no water, infrastructure or route admission. */
    public static List<InfrastructurePlan.Footprint> candidates(CitySitePlan.Site city){return candidates(city,false);}
    /** Explicit geographic cities search outside their complete protected core.
     * Legacy callers retain the original center/fallback geometry. Both use
     * exactly the original directions/distances, footprints and world guard. */
    public static List<InfrastructurePlan.Footprint> candidates(CitySitePlan.Site city,boolean geographic){
        return candidates(city, geographic, false);
    }
    private static List<InfrastructurePlan.Footprint> candidates(CitySitePlan.Site city,boolean geographic,boolean shelf){
        Objects.requireNonNull(city);
        int[][] directions={{0,-1},{1,0},{0,1},{-1,0},{-1,-1},{1,1},{1,-1},{-1,1}};
        boolean fromPerimeter=geographic||searchTrappedByCity(city,directions);
        var result=new ArrayList<InfrastructurePlan.Footprint>();
        // Preserve every original proposal in its original order. A farther
        // site must still pass the 2048-block same-landmass test, road/access
        // checks, the protected core, and all 2048 original water columns.
        int[] distances=shelf?new int[]{192,320,448,768,1152,1664}:new int[]{192,320,448};
        for(int distance:distances)for(int[] direction:directions){
            var corner=candidateCorner(city,direction,distance,fromPerimeter);
            int x=corner[0],z=corner[1];
            // Never clamp a vessel footprint or sample beyond the original world guard.
            if(x-16< -2_000_000||z-16< -2_000_000||x+79>=2_000_000||z+47>=2_000_000)continue;
            result.add(new InfrastructurePlan.Footprint(x,z,x+63,z+31));
        }
        return List.copyOf(result);
    }
    private static boolean searchTrappedByCity(CitySitePlan.Site city,int[][] directions){
        for(int distance:new int[]{192,320,448})for(int[] direction:directions){
            var corner=candidateCorner(city,direction,distance,false);
            if(!intersectsProtectedCity(corner[0],corner[1],city))return false;
        }
        return true;
    }
    private static int[] candidateCorner(CitySitePlan.Site city,int[] direction,int distance,boolean fromPerimeter){
        int anchorX=city.centerX(),anchorZ=city.centerZ();
        if(fromPerimeter){
            if(direction[0]<0)anchorX=city.minChunkX()*16;
            else if(direction[0]>0)anchorX=city.maxChunkX()*16+15;
            if(direction[1]<0)anchorZ=city.minChunkZ()*16;
            else if(direction[1]>0)anchorZ=city.maxChunkZ()*16+15;
        }
        int x=Math.floorDiv(anchorX+direction[0]*distance-32,16)*16;
        int z=Math.floorDiv(anchorZ+direction[1]*distance-16,16)*16;
        return new int[]{x,z};
    }
    private static boolean intersectsProtectedCity(int x,int z,CitySitePlan.Site city){
        return x<=city.maxChunkX()*16+31&&x+63>=city.minChunkX()*16-16
                &&z<=city.maxChunkZ()*16+31&&z+31>=city.minChunkZ()*16-16;
    }
    private static CityTerrainSurvey.Sample sample(int x,int z,Map<Long,CityTerrainSurvey.Sample> cache,CityTerrainSurvey.Sampler sampler){
        long key=((long)x<<32)|(z&0xffffffffL);var sample=cache.get(key);if(sample!=null)return sample;
        if(cache.size()>=MAX_SAMPLES_PER_CITY)return null;var heights=sampler.sample(x,z);
        sample=new CityTerrainSurvey.Sample(x,z,heights.oceanFloorHeight(),heights.surfaceHeight());cache.put(key,sample);return sample;
    }
    private static List<int[]> points(InfrastructurePlan.Footprint b){List<int[]> result=new ArrayList<>();for(int z:new int[]{b.minZ(),(b.minZ()+b.maxZ())/2,b.maxZ()})for(int x:new int[]{b.minX(),(b.minX()+b.maxX())/2,b.maxX()})result.add(new int[]{x,z});return result;}
}
