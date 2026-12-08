package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MunicipalDistrictPowerGameTests {
    private MunicipalDistrictPowerGameTests(){}

    @GameTest(template="empty",timeoutTicks=600)
    public static void freshDistrictPowerTemplatesRemainLocalAndPersist(GameTestHelper helper){
        long seed=9;
        var countries=CountryModel.generate(seed,new CountryConfig(2,8192,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());
        var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true);
        var primary=plan.powerFacilities();
        var districts=plan.allPowerFacilities().stream().filter(InfrastructurePlan.Facility::municipalDistrictPower).toList();
        helper.assertTrue(primary.size()>=2&&primary.size()<=4&&!districts.isEmpty(),
                "Two admitted civic/retail cities must exercise distinct grids");
        helper.assertTrue(plan.allPowerFacilities().stream().map(InfrastructurePlan.Facility::site).distinct().count()==2,
                "Both reserved cities have separate power groups");
        helper.assertTrue(plan.waterFacilities().equals(primary.stream().filter(InfrastructurePlan.Facility::municipalWaterPilot).toList()),
                "The original water and development cohort has not expanded");
        for(var endpoint:plan.allPowerFacilities()){
            var group=plan.powerGridAt(endpoint.site());
            helper.assertTrue(group.contains(endpoint)&&group.size()>=2
                    &&group.size()<=(endpoint.municipalEssentialPower()?MunicipalPowerFixtures.EXPANDED_ENDPOINTS:4)
                    &&group.stream().allMatch(other->other.site().equals(endpoint.site()))
                    &&group.stream().filter(other->other.kind()==FacilityKind.GOVERNMENT).count()==1,
                    "Each endpoint belongs only to its original country's city");
            for(var cell:MunicipalPowerFixtures.cells(endpoint)){
                var p=cell.position();var actual=ModernFacilityTemplates.block(endpoint,p.getX(),p.getY(),p.getZ());
                helper.assertTrue(actual!=null&&MunicipalPowerFixtures.intact(actual,cell.block()),"Original native feeder/meter cell is in the admitted template: "+p);
            }
            if(endpoint.municipalDistrictPower())helper.assertTrue(!endpoint.municipalWaterPilot()
                    &&!endpoint.municipalProcurementPilot()&&!endpoint.municipalDevelopmentLot(),
                    "District feed adds no competing water, repair or development owner");
        }
        helper.assertTrue(districts.stream().anyMatch(f->f.municipalEssentialPower()&&f.kind()==FacilityKind.HOSPITAL)
                &&districts.stream().anyMatch(f->f.municipalEssentialPower()&&f.kind()==FacilityKind.APARTMENT),
                "Admitted hospital and apartment are now real district endpoints");
        for(var source:districts.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).toList()){
            helper.assertTrue(MunicipalPowerFixtures.cells(source).size()==12&&MunicipalPowerFixtures.unitsPerFeed(source)==4,
                    "Expanded source requires six original paired physical modules");
            var legacy=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),
                    source.groundY(),source.facing(),InfrastructurePlan.DISTRICT_POWER_TEMPLATE_POLICY,source.rooms());
            helper.assertTrue(MunicipalPowerFixtures.cells(legacy).size()==6&&MunicipalPowerFixtures.unitsPerFeed(legacy)==2
                    &&MunicipalPowerFixtures.cells(source).containsAll(MunicipalPowerFixtures.cells(legacy)),
                    "Frozen legacy templates retain exactly their original cells and rating");
        }
        var saved=InfrastructureSavedData.create(plan);
        var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.plan().fingerprint().equals(plan.fingerprint())
                &&loaded.plan().allPowerFacilities().equals(plan.allPowerFacilities())
                &&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "The exact saved plan retains every independent grid and its template lineage");
        helper.succeed();
    }
}
