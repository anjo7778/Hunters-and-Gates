package com.huntersandgates.city.infrastructure;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryGeography;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadAccessPlanner;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadGradeAdmission;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Deterministic detached land, reservation and access proofs, no generation or commissioning. */
final class NationalCapitalPerimeterTest {
    private static final long SEED = 9;
    private static final CityTerrainSurvey.Heights LAND = new CityTerrainSurvey.Heights(72,72);
    private record Input(List<Country> countries, CitySitePlan cities, CityTerrainSurvey.Result terrain,
                         RoadNetworkPlan roads) {
        InfrastructurePlan fresh() {
            return InfrastructurePlan.create(SEED,countries,cities,terrain,roads,List.of());
        }
        InfrastructurePlan replay(InfrastructurePlan saved) {
            return InfrastructurePlan.create(SEED,countries,cities,terrain,roads,saved.coasts(),saved.layout());
        }
    }

    private static Input input(String projection, int regional) {
        var map = new CountryGeography.Projection(projection,30);
        var config = new CountryConfig(1,4096,regional,(int)Math.floor(map.x(126.978)),
                (int)Math.floor(map.z(37.5665)),CountryConfig.SettlementLayout.CITIES);
        var owners = CountryGeography.generate(SEED,config,map);
        var cities = CitySitePlan.of(SEED,owners);
        var terrain = CityTerrainSurvey.survey(SEED,owners,(x,z)->LAND);
        return new Input(owners,cities,terrain,RoadNetworkPlan.create(SEED,owners,cities,terrain));
    }

    @Test void coastalApproachReachesItsReservedDoorWithinOriginalSearchBudget() {
        // Reproduce the measured Korean shelf rectangle with detached, level land.
        var first=input("mercator",4);
        // A wet northern strip causes a one-radius relocation, as on the sampled shelf.
        var terrain=CityTerrainSurvey.survey(SEED,first.countries,(x,z)->
                x>=478900&&z< -143784?new CityTerrainSurvey.Heights(61,65):LAND);
        var sites=CitySitePlan.of(SEED,terrain.countries());
        var t=new Input(terrain.countries(),sites,terrain,
                RoadNetworkPlan.create(SEED,terrain.countries(),sites,terrain));
        var box=new InfrastructurePlan.Footprint(480624,-144560,480687,-144529);
        var coasts=CoastalSurvey.survey(t.countries,t.cities,t.terrain,t.roads,
                (x,z)->box.contains(x,z)?new CityTerrainSurvey.Heights(61,65):LAND,
                new FullWaterFootprint.Source((x,z)->{
                    assertTrue(box.contains(x,z));
                    return y->y<65?FullWaterFootprint.Cell.WATER:FullWaterFootprint.Cell.AIR;
                },-64,320));
        assertEquals(1,coasts.size(),t.cities.sites().getLast().toString());
        assertEquals(box,coasts.getFirst().footprint());
        var old=InfrastructurePlan.create(SEED,t.countries,t.cities,t.terrain,t.roads,coasts,InfrastructurePlan.Layout.ORIGINAL);
        var oldAccess=RoadAccessPlanner.assess(t.roads,List.of(),old,t.countries,t.terrain);
        assertEquals(1,oldAccess.rejected().size());
        assertEquals("No bounded safe access route for f/0/4/port/0",oldAccess.rejected().getFirst().detail());
        var admitted=com.huntersandgates.transport.roads.HarborAccessAdmission.admit(
                SEED,t.countries,t.cities,t.terrain,t.roads,List.of(),coasts);
        assertEquals(coasts,admitted.accepted(),()->admitted.rejected().toString());
        var fresh=InfrastructurePlan.create(SEED,t.countries,t.cities,t.terrain,t.roads,admitted.accepted());
        var spurs=RoadAccessPlanner.create(t.roads,List.of(),fresh,t.countries,t.terrain);
        var port=fresh.facility("f/0/4/port/0").orElseThrow();
        var spur=spurs.stream().filter(s->s.id().equals(port.id())).findFirst().orElseThrow();
        assertEquals(port.entrance().getX(),spur.waypoints().getLast().x());
        assertEquals(port.entrance().getZ(),spur.waypoints().getLast().z());
        assertEquals(spurs,RoadAccessPlanner.create(t.roads,List.of(),t.replay(fresh),t.countries,t.terrain));
    }

    @Test void landReservationsHaveProtectedCoresAndAssignedPhysicalRoads() {
        for(String projection:List.of("mercator","legacy")) {
            var test = input(projection,4);
            var original = InfrastructurePlan.create(SEED,test.countries,test.cities,test.terrain,test.roads,
                    List.of(),InfrastructurePlan.Layout.ORIGINAL);
            assertTrue(original.facilities().stream().noneMatch(f->f.cityId()==0));
            var fitted = RoadGradeAdmission.fit(test.fresh(),test.roads,test.cities,test.terrain,List.of(),test.countries);
            assertEquals(InfrastructurePlan.Layout.ORDERED_PERIMETER,fitted.layout());
            for(var kind:List.of(FacilityKind.HOSPITAL,FacilityKind.RAIL_STATION,FacilityKind.ASSOCIATION,FacilityKind.GOVERNMENT))
                assertTrue(fitted.facilities().stream().anyMatch(f->f.cityId()==0 && f.kind()==kind),kind.toString());
            var access = RoadAccessPlanner.create(test.roads,List.of(),fitted,test.countries,test.terrain);
            var physical = RoadConstructionPlan.create(test.roads,test.cities,test.terrain,access,List.of(),(x,z)->LAND);
            assertEquals(fitted.facilities().size(),access.size());
            for(var facility:fitted.facilities()) {
                var site = test.cities.sites().stream().filter(s->s.cityId()==facility.cityId()).findFirst().orElseThrow();
                var box = facility.footprint();
                assertTrue(InfrastructurePlan.sameLand(test.countries.getFirst(),site,box));
                assertFalse(test.cities.sites().stream().anyMatch(s->box.minX()<=s.maxChunkX()*16+23
                        &&box.maxX()>=s.minChunkX()*16-8&&box.minZ()<=s.maxChunkZ()*16+23&&box.maxZ()>=s.minChunkZ()*16-8));
                var at = facility.entrance();
                var door = access.stream().filter(a->a.id().equals(facility.id())).findFirst().orElseThrow();
                assertEquals(new RoadNetworkPlan.Point(at.getX(),at.getZ()),door.entrance());
                assertEquals(facility.groundY(),physical.surface(at.getX(),at.getZ()).orElseThrow().floorY());
            }
        }
    }

    @Test void sameCountryOffshoreIslandCannotHostMainlandServices() {
        var test = input("mercator",4);
        var country = test.countries.getFirst();
        var projection = country.geography().projection();
        int x = (int)Math.floor(projection.x(126.53)), z = (int)Math.floor(projection.z(33.37));
        var island = new InfrastructurePlan.Footprint(x,z,x+15,z+15);
        assertTrue(country.geography().containsRectangle(x,z,x+15,z+15));
        assertFalse(InfrastructurePlan.sameLand(country,test.cities.sites().getFirst(),island));
        assertFalse(InfrastructurePlan.sameLand(country,test.cities.sites().getFirst(),
                new InfrastructurePlan.Footprint(0,0,15,15)));
    }

    @Test void sameCoordinatesReopenOnTheirOriginalPolicyOrRejectWithoutRewriting() {
        var t = input("mercator",4);
        var old = InfrastructurePlan.create(SEED,t.countries,t.cities,t.terrain,t.roads,List.of(),InfrastructurePlan.Layout.ORIGINAL);
        var fresh = t.fresh();
        assertNotEquals(old.fingerprint(),fresh.fingerprint());
        assertEquals(InfrastructurePlan.Layout.ORIGINAL,input("mercator",3).fresh().layout());
        assertThrows(IllegalArgumentException.class,()->input("mercator",3).replay(fresh));
        assertThrows(IllegalArgumentException.class,()->InfrastructureSavedData.create(fresh,false));
        var prior=InfrastructurePlan.create(SEED,t.countries,t.cities,t.terrain,t.roads,List.of(),InfrastructurePlan.Layout.NATIONAL_PERIMETER);
        assertNotEquals(prior.fingerprint(),fresh.fingerprint());
        assertEquals(prior.facilities(),fresh.facilities());
        for(var plan:List.of(old,prior,fresh)) {
            var tag = InfrastructureSavedData.create(plan,true).save(new CompoundTag(),null);
            assertEquals(plan==old?4:5,tag.getInt("schema"));
            var loaded = InfrastructureSavedData.load(tag,null);
            assertEquals(0,loaded.completedChunks());
            assertEquals(plan==fresh,loaded.plan().orderedFeatures());
            assertEquals(plan!=old,loaded.plan().nationalPerimeter());
            if(plan!=old){
                var relabeled=tag.copy();
                relabeled.putString("layout_policy",(plan==fresh?prior:fresh).layout().policy);
                reject(relabeled);
            }
            assertEquals(plan.fingerprint(),t.replay(loaded.plan()).fingerprint());
            var swap = tag.copy();
            if(plan==old){
                swap.putInt("schema",5);
                swap.putString("layout_policy",InfrastructurePlan.NATIONAL_LAYOUT);
            } else {
                swap.putInt("schema",4);
                swap.remove("layout_policy");
            }
            reject(swap);
            var invalid = tag.copy();
            invalid.putString("layout_policy","unknown");
            reject(invalid);
            invalid = tag.copy();
            invalid.putInt("schema",6);
            reject(invalid);
        }
    }

    private static void reject(CompoundTag original) {
        var blocked = InfrastructureSavedData.load(original,null);
        assertFalse(blocked.healthy());
        assertEquals(original,blocked.save(new CompoundTag(),null));
    }
}
