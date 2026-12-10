package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan.AccessSpur;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.*;

/** Optional original offshore estates. The complete water-ring footprint is
 * surveyed before reservation; the template builds its own bounded island and
 * helicopter apron inside that footprint, without a mainland road or teleport. */
public final class IslandSurvey {
    public static final int MAX_SAMPLES_PER_COUNTRY=48,MAX_SITES=64;
    public record Site(SiteKey city,InfrastructurePlan.Footprint footprint,int waterY,List<CityTerrainSurvey.Sample> samples,FullWaterFootprint.Proof fullWater) {
        public Site(SiteKey city,InfrastructurePlan.Footprint footprint,int waterY,List<CityTerrainSurvey.Sample> samples){this(city,footprint,waterY,samples,null);}
        @Override public String toString(){
            String legacy="Site[city="+city+", footprint="+footprint+", waterY="+waterY+", samples="+samples;
            return legacy+(fullWater==null?"]":", fullWater="+fullWater+"]");
        }
        public Site {
            Objects.requireNonNull(city);Objects.requireNonNull(footprint);samples=List.copyOf(samples);
            if(fullWater!=null&&!fullWater.matches(footprint,waterY,5))throw new IllegalArgumentException("Complete water proof does not match its saved footprint");
            if(footprint.width()!=64||footprint.depth()!=64||waterY<63||waterY>96||samples.size()!=9)
                throw new IllegalArgumentException("Invalid island admission");
            var points=points(footprint);
            for(int index=0;index<points.size();index++){
                var sample=samples.get(index);var point=points.get(index);
                if(sample.x()!=point[0]||sample.z()!=point[1]||sample.surfaceHeight()!=waterY||sample.surfaceHeight()-sample.oceanFloorHeight()<5)
                    throw new IllegalArgumentException("Island admission does not describe its exact wet reservation");
            }
        }
    }
    public record Result(List<Site> sites,List<SiteKey> rejected){public Result{sites=List.copyOf(sites);rejected=List.copyOf(rejected);}}
    private IslandSurvey(){}
    public static Result survey(long seed,List<Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,
                                RoadNetworkPlan roads,InfrastructurePlan facilities,List<AccessSpur> access,CityTerrainSurvey.Sampler sampler){return survey(seed,countries,cities,terrain,roads,facilities,access,sampler,null);}
    public static Result survey(long seed,List<Country> countries,CitySitePlan cities,CityTerrainSurvey.Result terrain,
                                RoadNetworkPlan roads,InfrastructurePlan facilities,List<AccessSpur> access,CityTerrainSurvey.Sampler sampler,FullWaterFootprint.Source water){
        List<Site> result=new ArrayList<>();List<SiteKey> rejected=new ArrayList<>();
        for(var country:countries.stream().sorted(Comparator.comparingInt(Country::id)).toList()){
            var coast=facilities.facilities().stream().filter(f->f.countryId()==country.id()&&f.kind()==FacilityKind.PORT)
                    .min(Comparator.comparing(InfrastructurePlan.Facility::id)).orElse(null);
            // Luxury offshore plots are intentionally rare, with at most one
            // admitted estate per country and a fixed raw-height call budget.
            if(coast==null&&Math.floorMod(CountryModel.mixed(seed,0x69736c616e64L+country.id()),4)!=0)continue;
            var city=cities.sites().stream().filter(c->c.countryId()==country.id()&&terrain.admitted(c.countryId(),c.cityId())&&(coast==null||c.cityId()==coast.cityId()))
                    .min(Comparator.comparingInt(CitySitePlan.Site::cityId)).orElse(null);
            if(city==null)continue;var key=new SiteKey(city.countryId(),city.cityId());
            Map<Long,CityTerrainSurvey.Sample> samples=new LinkedHashMap<>();Site found=null;int completeAttempts=0;
            int[][] directions={{0,-1},{1,0},{0,1},{-1,0},{-1,-1},{1,1},{1,-1},{-1,1}};
            List<int[]> candidates=new ArrayList<>();
            if(coast!=null){int cx=(coast.footprint().minX()+coast.footprint().maxX())/2,cz=(coast.footprint().minZ()+coast.footprint().maxZ())/2;
                var seaward=coast.facing().getOpposite();for(int distance:new int[]{160,192,224}){
                    candidates.add(new int[]{cx+seaward.getStepX()*distance,cz+seaward.getStepZ()*distance});
                    for(var direction:directions)candidates.add(new int[]{cx+direction[0]*distance,cz+direction[1]*distance});
                }
            }
            for(int distance:new int[]{384,512,640,768})for(var direction:directions)candidates.add(new int[]{city.centerX()+direction[0]*distance,city.centerZ()+direction[1]*distance});
            outer:for(var candidate:candidates){
                int x=Math.floorDiv(candidate[0]-32,16)*16,z=Math.floorDiv(candidate[1]-32,16)*16;
                if(x-16< -2_000_000||z-16< -2_000_000||x+79>=2_000_000||z+79>=2_000_000)continue;
                var box=new InfrastructurePlan.Footprint(x,z,x+63,z+63);
                if(country.geography()!=null&&(water==null||!GeographicCoastAdmission.allows(country,city,box)))continue;
                if(country.geography()==null&&(!country.bounds().contains(x-16,z-16)||!country.bounds().contains(x+79,z+79))
                        ||InfrastructurePlan.intersectsRoad(box,roads,32)
                        ||facilities.facilities().stream().anyMatch(f->f.footprint().intersects(box,64))
                        ||cities.sites().stream().anyMatch(c->x<=c.maxChunkX()*16+63&&x+63>=c.minChunkX()*16-48&&z<=c.maxChunkZ()*16+63&&z+63>=c.minChunkZ()*16-48)
                        ||access.stream().anyMatch(a->intersects(box,a)))continue;
                var points=points(box);var middle=points.get(4);var center=sample(middle[0],middle[1],samples,sampler);
                if(center==null)break outer;
                if(center.surfaceHeight()<63||center.surfaceHeight()>96||center.surfaceHeight()-center.oceanFloorHeight()<5)continue;
                List<CityTerrainSurvey.Sample> grid=new ArrayList<>();boolean wet=true;
                for(var point:points){var value=sample(point[0],point[1],samples,sampler);
                    if(value==null||value.surfaceHeight()!=center.surfaceHeight()||value.surfaceHeight()-value.oceanFloorHeight()<5){wet=false;break;}
                    grid.add(value);
                }
                if(wet){
                    FullWaterFootprint.Proof proof=null;
                    if(water!=null){if(completeAttempts++>=3)break outer;var complete=water.inspect(box,center.surfaceHeight(),5);if(complete.isEmpty())continue;proof=complete.get();}
                    found=new Site(key,box,center.surfaceHeight(),grid,proof);break outer;
                }
                if(samples.size()>=MAX_SAMPLES_PER_COUNTRY)break outer;
            }
            if(found==null)rejected.add(key);else result.add(found);
        }
        return new Result(result,rejected);
    }
    private static boolean intersects(InfrastructurePlan.Footprint box,AccessSpur access){
        for(int i=1;i<access.waypoints().size();i++){
            var a=access.waypoints().get(i-1);var b=access.waypoints().get(i);
            if(box.minX()-32<=Math.max(a.x(),b.x())&&box.maxX()+32>=Math.min(a.x(),b.x())
                    &&box.minZ()-32<=Math.max(a.z(),b.z())&&box.maxZ()+32>=Math.min(a.z(),b.z()))return true;
        }return false;
    }
    private static CityTerrainSurvey.Sample sample(int x,int z,Map<Long,CityTerrainSurvey.Sample> cache,CityTerrainSurvey.Sampler sampler){
        long key=((long)x<<32)|(z&0xffffffffL);var found=cache.get(key);if(found!=null)return found;
        if(cache.size()>=MAX_SAMPLES_PER_COUNTRY)return null;
        var height=sampler.sample(x,z);var sample=new CityTerrainSurvey.Sample(x,z,height.oceanFloorHeight(),height.surfaceHeight());cache.put(key,sample);return sample;
    }
    static List<int[]> points(InfrastructurePlan.Footprint box){List<int[]> points=new ArrayList<>();
        for(int z:new int[]{box.minZ(),(box.minZ()+box.maxZ())/2,box.maxZ()})for(int x:new int[]{box.minX(),(box.minX()+box.maxX())/2,box.maxX()})points.add(new int[]{x,z});return points;}
}
