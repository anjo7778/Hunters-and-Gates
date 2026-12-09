package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Fresh admission and native saved-policy compatibility. No generated-world
 * construction, worker journey or successful asset repair is claimed here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureWorkshopAssetPolicyGameTests {
    private InfrastructureWorkshopAssetPolicyGameTests(){}

    @GameTest(template="empty",timeoutTicks=160)
    public static void freshAssetAdmissionPreservesNativeLayoutAndExactSavedPolicies(GameTestHelper h){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var absent=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),false,false,false);
        var finite=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true);
        var rain=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true);
        // Retain the earlier explicit asset cohort and compare the new fresh
        // autonomy policy before ordinary road admission.
        var fresh=rain.withWorkshopAssetRepair();
        var autonomous=fresh.withWorkshopAutonomy();
        var processing=autonomous.withMaterialProcessing();var regional=processing.withRegionalFreight();
        h.assertTrue(regional.repairSupplier().orElseThrow().municipalRegionalFreight()
                &&regional.repairSupplier().orElseThrow().municipalMaterialProcessing()
                &&regional.repairSupplier().orElseThrow().municipalStorageRecovery()
                &&!processing.repairSupplier().orElseThrow().municipalRegionalFreight()
                &&regional.withRegionalFreight().fingerprint().equals(regional.fingerprint())
                &&!processing.fingerprint().equals(regional.fingerprint()),
                "Physical regional freight has a fresh-only saved policy while retaining finite native processing and salvage");
        h.assertTrue(autonomous.repairSupplier().orElseThrow().municipalWorkshopAutonomy()
                &&autonomous.withWorkshopAutonomy().fingerprint().equals(autonomous.fingerprint())
                &&!autonomous.fingerprint().equals(fresh.fingerprint())
                &&!fresh.repairSupplier().orElseThrow().municipalWorkshopAutonomy(),
                "New autonomous production has its own saved identity and cannot silently widen an older hardware policy");
        h.assertTrue(absent.withWorkshopAssetRepair().fingerprint().equals(absent.fingerprint())
                &&finite.withWorkshopAssetRepair().fingerprint().equals(finite.fingerprint())
                &&fresh.withWorkshopAssetRepair().fingerprint().equals(fresh.fingerprint()),
                "Absent and older supplier capabilities remain unchanged, and fresh asset enrollment is idempotent");
        var before=rain.repairSupplier().orElseThrow();var source=fresh.repairSupplier().orElseThrow();
        h.assertTrue(source.municipalWorkshopAssetRepair()&&source.municipalRainWaterSupplier()
                &&source.municipalWaterSupplier()&&source.municipalOreSupplier()&&source.municipalRepairSupplier()
                &&!source.municipalMaterialRepairPilot()&&!source.municipalStructuralRepairPilot()
                &&!source.municipalProcurementPilot()&&!source.municipalPowerPilot()
                &&before.templateId().equals(InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)
                &&!fresh.fingerprint().equals(rain.fingerprint()),
                "The one new supplier identity carries existing production capabilities without entering an unrelated repair or power cohort");
        h.assertTrue(rain.geometryFingerprint().equals(fresh.geometryFingerprint())&&rain.roadFingerprint().equals(fresh.roadFingerprint())
                &&rain.omissions().equals(fresh.omissions())&&rain.coasts().equals(fresh.coasts())&&rain.islands().equals(fresh.islands())
                &&rain.powerFacilities().equals(fresh.powerFacilities())&&rain.facilities().size()==fresh.facilities().size(),
                "Fresh hardware admission cannot add land, another utility endpoint, omissions, roads or facilities");
        int changed=0;
        for(var old:rain.facilities()){
            var updated=fresh.facility(old.id()).orElseThrow();
            var expected=old.equals(before)?new InfrastructurePlan.Facility(old.id(),old.site(),old.kind(),old.footprint(),
                    old.groundY(),old.facing(),InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,old.rooms()):old;
            h.assertTrue(updated.equals(expected),"Only the original supplier template identity may change");
            if(!old.equals(updated))changed++;
        }
        h.assertTrue(changed==1,"Exactly one original supplier opts into hardware repair");
        for(int y=source.minimumY();y<=source.maximumY();y++)
            for(int z=source.footprint().minZ();z<=source.footprint().maxZ();z++)
                for(int x=source.footprint().minX();x<=source.footprint().maxX();x++)
                    h.assertTrue(Objects.equals(ModernFacilityTemplates.block(before,x,y,z),ModernFacilityTemplates.block(source,x,y,z)),
                            "Every native cell retains its original layout; the new policy adds no replacement inventory or hardware");
        for(var original:List.of(finite,rain,fresh,autonomous,processing,regional)){
            var tag=InfrastructureSavedData.create(original).save(new CompoundTag(),h.getLevel().registryAccess());
            var saved=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
            h.assertTrue(saved.healthy()&&tag.equals(saved.save(new CompoundTag(),h.getLevel().registryAccess())),
                    "Each old and new native saved template policy round-trips exactly");
            for(var selected:List.of(absent,finite,rain,fresh,autonomous,processing,regional)){
                var reopened=selected.withSavedTemplatePolicies(saved.plan());
                h.assertTrue(reopened.fingerprint().equals(original.fingerprint())&&reopened.facilities().equals(original.facilities()),
                        "Reopening retains the saved policy and fingerprint regardless of a current fresh selection");
            }
        }
        h.succeed();
    }
}
