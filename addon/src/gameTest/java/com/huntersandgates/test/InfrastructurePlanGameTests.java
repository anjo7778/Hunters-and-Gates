package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructurePlanGameTests {
    private static InfrastructurePlan create(long seed,CountryConfig config){
        var countries=CountryModel.generate(seed,config);
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var geometry=CitySitePlan.of(seed,terrain.countries());
        var roads=RoadNetworkPlan.create(seed,terrain.countries(),geometry,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),geometry,terrain,roads);
    }
    @GameTest(template="empty",timeoutTicks=600) public static void perimeterPlannerServesLargeNativeCitiesWithoutChangingLegacyReservations(GameTestHelper helper){
        for(int radius:new int[]{512,1024,2048}){
            long seed=9;
            var countries=List.of(new CountryModel.Country(0,"Country","Government","Association",new CountryModel.Bounds(-4096,-4096,4096,4096),
                    List.of(new CountryModel.City(0,"Capital",0,0,radius,true)),CountryModel.Policy.defaults()));
            var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
            var sites=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),sites,terrain);
            var legacy=InfrastructurePlan.create(seed,terrain.countries(),sites,terrain,roads,List.of(),false,false,false);
            var next=InfrastructurePlan.createPerimeter(seed,terrain.countries(),sites,terrain,roads,List.of(),true,true,true);
            assertTrue(legacy.facilities().isEmpty(),()->"Original large-core planner must retain its frozen omissions, radius="+radius);
            var kinds=next.facilities().stream().map(InfrastructurePlan.Facility::kind).collect(java.util.stream.Collectors.toSet());
            assertTrue(kinds.containsAll(Set.of(FacilityKind.HOSPITAL,FacilityKind.RAIL_STATION,FacilityKind.APARTMENT,
                    FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.GOVERNMENT,FacilityKind.WORKSHOP)),
                    ()->"Actual perimeter search lost core services for radius="+radius+": "+next.omissions());
            var city=sites.sites().getFirst();
            for(var f:next.facilities()){
                assertFalse(f.footprint().minX()<=city.maxChunkX()*16+23&&f.footprint().maxX()>=city.minChunkX()*16-8
                        &&f.footprint().minZ()<=city.maxChunkZ()*16+23&&f.footprint().maxZ()>=city.minChunkZ()*16-8);
                assertTrue(countries.getFirst().bounds().contains(f.footprint().minX(),f.footprint().minZ()));
                assertTrue(countries.getFirst().bounds().contains(f.footprint().maxX(),f.footprint().maxZ()));
                assertFalse(InfrastructurePlan.intersectsRoad(f.footprint(),roads,16));
            }
            for(int i=0;i<next.facilities().size();i++)for(int j=i+1;j<next.facilities().size();j++)assertFalse(next.facilities().get(i).footprint().intersects(next.facilities().get(j).footprint(),17));
            assertEquals(next.fingerprint(),InfrastructurePlan.createPerimeter(seed,terrain.countries(),sites,terrain,roads,List.of(),true,true,true).fingerprint());
            var registries=helper.getLevel().registryAccess();
            var saved=InfrastructureSavedData.createPerimeter(next);var tag=saved.save(new net.minecraft.nbt.CompoundTag(),registries);
            var loaded=InfrastructureSavedData.load(tag,registries);
            assertTrue(loaded.healthy()&&loaded.plannerVersion()==2);assertEquals(next.fingerprint(),loaded.plan().fingerprint());
            assertEquals(tag,loaded.save(new net.minecraft.nbt.CompoundTag(),registries));
            var oldTag=InfrastructureSavedData.create(legacy).save(new net.minecraft.nbt.CompoundTag(),registries);
            assertFalse(oldTag.contains("planner_version"));assertEquals(1,InfrastructureSavedData.load(oldTag,registries).plannerVersion());
            for(int version:new int[]{0,1,3,Integer.MAX_VALUE}){
                var unknown=tag.copy();unknown.putInt("planner_version",version);var held=InfrastructureSavedData.load(unknown,registries);
                assertFalse(held.healthy());assertEquals(unknown,held.save(new net.minecraft.nbt.CompoundTag(),registries));
            }
            var wrongType=tag.copy();wrongType.putByte("planner_version",(byte)2);assertFalse(InfrastructureSavedData.load(wrongType,registries).healthy());
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void originalAssetsReserveEntrancesAndFurnishedRoomsWithoutOverlappingCityShells(GameTestHelper helper){
        for(long seed:new long[]{3,9,23}){
            var config=new CountryConfig(2,4096,1);var plan=create(seed,config);
            assertTrue(plan.omissions().stream().noneMatch(o->!o.kind().immersionAnnex()),()->"Missing original sites "+plan.omissions());
            assertEquals(140,plan.facilities().stream().filter(f->!f.kind().immersionAnnex()).count());
            assertEquals(4,plan.facilities().stream().filter(f->f.kind().immersionAnnex()).count()
                    +plan.omissions().stream().filter(o->o.kind().immersionAnnex()).count());
            for(var nation:CountryModel.generate(seed,config))for(var kind:List.of(FacilityKind.MILITARY_BASE,FacilityKind.RESOURCE_DEPOT)){
                long reserved=plan.facilities().stream().filter(f->f.countryId()==nation.id()&&f.kind()==kind).count();
                long omitted=plan.omissions().stream().filter(o->o.site().countryId()==nation.id()&&o.kind()==kind).count();
                assertEquals(1,reserved+omitted);
            }
            var countries=CountryModel.generate(seed,config);var cities=CitySitePlan.of(seed,countries);
            Set<String> ids=new HashSet<>();
            for(var f:plan.facilities()){
                assertTrue(ids.add(f.id()));assertEquals(71,f.groundY());
                assertTrue(f.footprint().contains(f.entrance().getX(),f.entrance().getZ()));
                assertTrue(f.footprint().contains(f.terminal().getX(),f.terminal().getZ()));
                assertTrue(countries.get(f.countryId()).bounds().contains(f.footprint().minX(),f.footprint().minZ()));
                assertTrue(countries.get(f.countryId()).bounds().contains(f.footprint().maxX(),f.footprint().maxZ()));
                for(var room:f.rooms()){assertTrue(room.minY()>=f.minimumY());assertTrue(room.maxY()<=f.maximumY());}
                for(var city:cities.sites())assertFalse(f.footprint().minX()<=city.maxChunkX()*16+15&&f.footprint().maxX()>=city.minChunkX()*16
                        &&f.footprint().minZ()<=city.maxChunkZ()*16+15&&f.footprint().maxZ()>=city.minChunkZ()*16);
            }
            for(int i=0;i<plan.facilities().size();i++)for(int j=i+1;j<plan.facilities().size();j++)assertFalse(plan.facilities().get(i).footprint().intersects(plan.facilities().get(j).footprint(),17));
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void smallestCountriesStillProvideAllCoreServicesOrExplicitBoundedOmissions(GameTestHelper helper){
        var plan=create(23,new CountryConfig(1,1024,8));
        assertEquals(252,plan.facilities().stream().filter(f->!f.kind().immersionAnnex()).count()
                +plan.omissions().stream().filter(o->!o.kind().immersionAnnex()).count());
        assertEquals(2,plan.facilities().stream().filter(f->f.kind().immersionAnnex()).count()
                +plan.omissions().stream().filter(o->o.kind().immersionAnnex()).count());
        assertTrue(plan.facilities().size()<=InfrastructurePlan.MAX_FACILITIES);
        for(int city=0;city<9;city++){
            int id=city;var local=plan.facilities().stream().filter(f->f.cityId()==id).toList();
            assertTrue(local.stream().anyMatch(f->f.kind()==FacilityKind.RAIL_STATION),()->"Dense country city "+id+" has no station");
            assertTrue(local.stream().anyMatch(f->f.kind()==FacilityKind.HOSPITAL),()->"Dense country city "+id+" has no hospital");
            assertTrue(local.stream().anyMatch(f->f.kind()==FacilityKind.HOUSE||f.kind()==FacilityKind.APARTMENT),()->"Dense country city "+id+" has no residence");
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void changingNationalNamesAndLawsCannotMovePurchasedProperty(GameTestHelper helper){
        long seed=17;var countries=CountryModel.generate(seed,new CountryConfig(2,4096,1));
        var survey=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var sites=CitySitePlan.of(seed,survey.countries());var roads=RoadNetworkPlan.create(seed,survey.countries(),sites,survey);
        var expected=InfrastructurePlan.create(seed,survey.countries(),sites,survey,roads);
        var renamed=new ArrayList<CountryModel.Country>();for(var country:survey.countries())renamed.add(country.edited("Name "+country.id(),"Capital "+country.id(),new CountryModel.Policy(CountryModel.BorderPolicy.RESIDENTS,false,false)));
        Collections.reverse(renamed);
        var actual=InfrastructurePlan.create(seed,renamed,CitySitePlan.of(seed,renamed),survey,roads);
        assertEquals(expected.fingerprint(),actual.fingerprint());assertEquals(expected.facilities(),actual.facilities());
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void inhabitedCountriesKeepNationalAirportAndDepotWithoutInventingCapitalAdmission(GameTestHelper helper){
        long seed=24;var countries=CountryModel.generate(seed,new CountryConfig(2,4096,1));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->countries.stream().map(c->c.cities().getFirst())
                .anyMatch(c->Math.abs(x-c.x())<=2*c.radius()&&Math.abs(z-c.z())<=2*c.radius())
                ?new CityTerrainSurvey.Heights(50,63):new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads);
        for(var country:countries){
            assertFalse(terrain.admitted(country.id(),0));assertTrue(terrain.admitted(country.id(),1));
            var airports=plan.facilities().stream().filter(f->f.countryId()==country.id()&&f.kind()==FacilityKind.AIRPORT).toList();
            assertEquals(1,airports.size());assertEquals(1,airports.getFirst().cityId());
            assertTrue(plan.facilities().stream().anyMatch(f->f.countryId()==country.id()&&f.cityId()==1&&f.kind()==FacilityKind.HANGAR));
            var depots=plan.facilities().stream().filter(f->f.countryId()==country.id()&&f.kind()==FacilityKind.RAIL_DEPOT).toList();
            assertEquals(1,depots.size());assertEquals(1,depots.getFirst().cityId());
            assertTrue(plan.facilities().stream().noneMatch(f->f.countryId()==country.id()&&f.cityId()==0));
        }
        var repeated=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads);
        assertEquals(plan.fingerprint(),repeated.fingerprint());
        assertTrue(plan.omissions().stream().noneMatch(o->!o.kind().immersionAnnex()));helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void admittedBuildingsRequireExactFrozenRoomsAndDigest(GameTestHelper helper){
        var plan=create(5,new CountryConfig(1,4096,0));
        var restored=InfrastructurePlan.restore(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),plan.facilities(),plan.omissions(),plan.fingerprint());
        assertEquals(plan.facilities(),restored.facilities());
        var changed=new ArrayList<>(plan.facilities());var first=changed.getFirst();
        changed.set(0,new InfrastructurePlan.Facility(first.id(),first.site(),first.kind(),first.footprint(),first.groundY()+1,first.facing(),first.templateId(),first.rooms()));
        assertThrows(IllegalArgumentException.class,()->InfrastructurePlan.restore(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),changed,plan.omissions(),plan.fingerprint()));
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200) public static void allTrainingRoomsFitSmallAcademyAndEntrancesHaveSeparatePublicTerminals(GameTestHelper helper){
        var plan=create(9,new CountryConfig(1,4096,0));
        for(var f:plan.facilities()){
            assertNotEquals(f.entrance(),f.terminal());
            if(f.kind().training()){
                assertTrue(f.rooms().stream().anyMatch(r->r.kind().equals("combat_arena")&&r.maxY()<f.groundY()));
                assertTrue(f.rooms().stream().anyMatch(r->r.kind().equals("recovery")));
            }
        }
        helper.succeed();
    }
    private static void assertTrue(boolean condition){if(!condition)throw new GameTestAssertException("Infrastructure invariant failed");}
    private static void assertTrue(boolean condition,java.util.function.Supplier<String> message){if(!condition)throw new GameTestAssertException(message.get());}
    private static void assertFalse(boolean condition){assertTrue(!condition);}
    private static void assertEquals(long expected,long actual){if(expected!=actual)throw new GameTestAssertException("Expected "+expected+" but got "+actual);}
    private static void assertEquals(Object expected,Object actual){if(!java.util.Objects.equals(expected,actual))throw new GameTestAssertException("Infrastructure identity or geometry differs");}
    private static void assertNotEquals(Object expected,Object actual){assertFalse(java.util.Objects.equals(expected,actual));}
    private static void assertThrows(Class<? extends Throwable> type,Runnable action){try{action.run();}catch(Throwable failure){if(type.isInstance(failure))return;throw new GameTestAssertException("Unexpected infrastructure rejection: "+failure);}throw new GameTestAssertException("Invalid infrastructure was accepted");}
}
