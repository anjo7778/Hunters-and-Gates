package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Direction;

/** Fresh-only detached land admission. The original infrastructure manifest
 * owns every reserved cell; the original food owner retains production/stock. */
public final class FoodDistrictReservations {
    public static final int MAX_DISTRICTS=6,MAX_HEIGHT_CANDIDATES=128;
    private FoodDistrictReservations(){}
    public static String districtId(SiteKey site){return "city_food_"+site.countryId()+"_"+site.cityId();}
    public static String retailId(SiteKey site){return "f/"+site.countryId()+"/"+site.cityId()+"/shop/99";}
    private static InfrastructurePlan.Facility food(SiteKey site,int x,int z,int y){
        return new InfrastructurePlan.Facility("f/"+site.countryId()+"/"+site.cityId()+"/food_district/0",site,
                FacilityKind.FOOD_DISTRICT,new InfrastructurePlan.Footprint(x,z,x+91,z+113),y,Direction.NORTH,
                InfrastructurePlan.FOOD_TEMPLATE_POLICY,List.of());
    }
    private static InfrastructurePlan.Facility retail(InfrastructurePlan.Facility food){
        var b=food.footprint();int x=b.minX()+3,z=b.minZ()-16;
        var box=new InfrastructurePlan.Footprint(x,z,x+15,z+15);
        return new InfrastructurePlan.Facility(retailId(food.site()),food.site(),FacilityKind.SHOP,box,food.groundY(),Direction.WEST,
                InfrastructurePlan.FOOD_RETAIL_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,box,food.groundY()));
    }
    private static boolean clear(InfrastructurePlan plan,List<InfrastructurePlan.Facility> added,InfrastructurePlan.Footprint box,
                                 Country country,CitySitePlan cities,RoadNetworkPlan roads){
        if(box.minX()<country.bounds().minX()+16||box.maxX()>=country.bounds().maxX()-16
                ||box.minZ()<country.bounds().minZ()+16||box.maxZ()>=country.bounds().maxZ()-16)return false;
        if(plan.facilities().stream().anyMatch(f->f.footprint().intersects(box,f.kind()==FacilityKind.PORT?128:18))
                ||added.stream().anyMatch(f->f.footprint().intersects(box,18)))return false;
        if(cities.sites().stream().anyMatch(c->box.minX()<=c.maxChunkX()*16+23&&box.maxX()>=c.minChunkX()*16-8
                &&box.minZ()<=c.maxChunkZ()*16+23&&box.maxZ()>=c.minChunkZ()*16-8))return false;
        return !InfrastructurePlan.intersectsRoad(box,roads,16);
    }
    private static boolean dry(InfrastructurePlan.Footprint box,int grade,CityTerrainSurvey.Sampler sampler){
        int minimum=Integer.MAX_VALUE,maximum=Integer.MIN_VALUE;
        for(int x:new int[]{box.minX(),Math.floorDiv(box.minX()+box.maxX(),2),box.maxX()})
            for(int z:new int[]{box.minZ(),Math.floorDiv(box.minZ()+box.maxZ(),2),box.maxZ()}){
                var height=sampler.sample(x,z);int floor=height.oceanFloorHeight();
                if(floor<64||height.surfaceHeight()>floor+1||Math.abs((long)grade-floor)>12)return false;
                minimum=Math.min(minimum,floor);maximum=Math.max(maximum,floor);
            }
        return maximum-minimum<=6;
    }
    private record Candidate(int x,int z,long distance){}
    public static InfrastructurePlan create(InfrastructurePlan plan,List<Country> countries,CitySitePlan cities,
                                            CityTerrainSurvey.Result terrain,RoadNetworkPlan roads,CityTerrainSurvey.Sampler sampler){
        if(plan.nativePlan()||!plan.foodDistricts().isEmpty()||!plan.geometryFingerprint().equals(cities.fingerprint())
                ||!plan.roadFingerprint().equals(roads.fingerprint()))throw new IllegalArgumentException("Food admission requires its original fresh infrastructure geometry");
        var added=new ArrayList<InfrastructurePlan.Facility>();int sampled=0;
        for(var site:cities.sites()){
            if(added.size()/2>=MAX_DISTRICTS||sampled>=MAX_HEIGHT_CANDIDATES)break;
            if(!terrain.admitted(site.countryId(),site.cityId()))continue;
            var country=countries.stream().filter(c->c.id()==site.countryId()).findFirst().orElseThrow();
            var key=new SiteKey(site.countryId(),site.cityId());
            int grade=plan.bySite(key).stream().filter(f->f.kind()!=FacilityKind.PORT&&f.kind()!=FacilityKind.ISLAND_ESTATE)
                    .mapToInt(InfrastructurePlan.Facility::groundY).findFirst().orElse(-1);
            if(grade<0)continue;
            var candidates=new ArrayList<Candidate>();int cx=Math.floorDiv(site.centerX(),16),cz=Math.floorDiv(site.centerZ(),16);
            int radius=Math.max(32,Math.ceilDiv(site.radius()+240,16));
            for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
                int x=(cx+dx)*16,z=(cz+dz)*16;
                // Spend the finite candidate budget on the perimeter, rather
                // than consuming it with the interior of a large native city.
                if(x<=site.maxChunkX()*16+23&&x+91>=site.minChunkX()*16-8
                        &&z-16<=site.maxChunkZ()*16+23&&z+113>=site.minChunkZ()*16-8)continue;
                long ox=(long)x+46-site.centerX(),oz=(long)z+57-site.centerZ();
                candidates.add(new Candidate(x,z,ox*ox+oz*oz));
            }
            candidates.sort(Comparator.comparingLong(Candidate::distance).thenComparingInt(Candidate::z).thenComparingInt(Candidate::x));
            for(var candidate:candidates.subList(0,Math.min(2048,candidates.size()))){
                var food=food(key,candidate.x(),candidate.z(),grade);var shop=retail(food);
                if(!clear(plan,added,food.footprint(),country,cities,roads)||!clear(plan,added,shop.footprint(),country,cities,roads))continue;
                if(++sampled>MAX_HEIGHT_CANDIDATES)break;
                if(!dry(food.footprint(),grade,sampler)||!dry(shop.footprint(),grade,sampler))continue;
                added.add(food);added.add(shop);break;
            }
        }
        if(added.isEmpty())throw new IllegalStateException("No safe dry complete food-district reservation was admitted; choose another new-world site or disable food generation");
        return plan.appendFoodReservations(added);
    }
    static void validate(List<InfrastructurePlan.Facility> facilities){
        var foods=facilities.stream().filter(InfrastructurePlan.Facility::foodDistrict).toList();
        if(foods.size()>MAX_DISTRICTS||foods.stream().map(InfrastructurePlan.Facility::site).distinct().count()!=foods.size()
                ||facilities.stream().filter(InfrastructurePlan.Facility::foodRetail).count()!=foods.size())
            throw new IllegalArgumentException("Invalid complete food-district cohort");
        for(var source:foods){
            var expectedFood=food(source.site(),source.footprint().minX(),source.footprint().minZ(),source.groundY());
            var expectedShop=retail(source);
            if(!source.equals(expectedFood)||facilities.stream().noneMatch(expectedShop::equals))
                throw new IllegalArgumentException("Food district lost its original paired retail geometry");
        }
    }
    /** Reopen the original frozen rows without sampling terrain or planning new land. */
    public static InfrastructurePlan restore(InfrastructurePlan base,InfrastructurePlan saved,List<Country> countries,CitySitePlan cities,RoadNetworkPlan roads){
        if(saved.foodDistricts().size()>MAX_DISTRICTS)throw new IllegalArgumentException("Too many saved food districts");
        var added=new ArrayList<InfrastructurePlan.Facility>();
        for(var source:saved.foodDistricts()){
            var expected=retail(source);var peer=saved.facility(expected.id()).orElseThrow();
            if(!expected.equals(peer)||base.bySite(source.site()).isEmpty())throw new IllegalArgumentException("Saved food retail geometry changed");
            var country=countries.stream().filter(c->c.id()==source.countryId()).findFirst().orElseThrow();
            if(!clear(base,added,source.footprint(),country,cities,roads)||!clear(base,added,peer.footprint(),country,cities,roads))
                throw new IllegalArgumentException("Saved food reservation conflicts with its original owners");
            added.add(source);added.add(peer);
        }
        return added.isEmpty()?base:base.appendFoodReservations(added);
    }
}
