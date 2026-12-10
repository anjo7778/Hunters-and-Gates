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
        // The original asset-only enrollment remains a separate frozen
        // capability, before the newer fresh timber courtyard selection.
        var fresh=rain.withWorkshopAssetRepair();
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
        for(var original:List.of(finite,rain,fresh)){
            var tag=InfrastructureSavedData.create(original).save(new CompoundTag(),h.getLevel().registryAccess());
            var saved=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
            h.assertTrue(saved.healthy()&&tag.equals(saved.save(new CompoundTag(),h.getLevel().registryAccess())),
                    "Each old and new native saved template policy round-trips exactly");
            for(var selected:List.of(absent,finite,rain,fresh)){
                var reopened=selected.withSavedTemplatePolicies(saved.plan());
                h.assertTrue(reopened.fingerprint().equals(original.fingerprint())&&reopened.facilities().equals(original.facilities()),
                        "Reopening retains the saved policy and fingerprint regardless of a current fresh selection");
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=160)
    public static void freshTimberCourtyardPreservesOldNativePolicies(GameTestHelper h){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var original=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true).withWorkshopAssetRepair();
        var fresh=original.withEmergencyTimber();
        var timber=fresh.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalTimberSupplier).findFirst().orElseThrow();
        var old=original.facility(timber.id()).orElseThrow();
        h.assertTrue(fresh.withEmergencyTimber().fingerprint().equals(fresh.fingerprint())
                &&fresh.repairSupplier().equals(original.repairSupplier())
                &&fresh.geometryFingerprint().equals(original.geometryFingerprint())&&fresh.roadFingerprint().equals(original.roadFingerprint())
                &&fresh.facilities().size()==original.facilities().size()
                &&fresh.facilities().stream().filter(f->!f.equals(original.facility(f.id()).orElseThrow())).count()==1
                &&old.footprint().equals(timber.footprint())&&old.rooms().equals(timber.rooms())
                &&old.municipalHousingPilot()==timber.municipalHousingPilot()&&timber.municipalStructuralRepairPilot(),
                "Exactly one existing original supermarket changes policy; land and utility/development lineage are unchanged");
        var root=com.huntersandgates.city.infrastructure.MunicipalTimberYard.root(timber);
        var stock=com.huntersandgates.city.infrastructure.MunicipalTimberYard.stock(timber);
        h.assertTrue(ModernFacilityTemplates.block(timber,root.getX(),root.getY(),root.getZ()).is(net.minecraft.world.level.block.Blocks.OAK_SAPLING)
                &&ModernFacilityTemplates.block(timber,root.getX(),root.getY()-1,root.getZ()).is(net.minecraft.world.level.block.Blocks.DIRT)
                &&ModernFacilityTemplates.block(timber,root.getX(),timber.groundY()+8,root.getZ()).is(net.minecraft.world.level.block.Blocks.LIGHT_BLUE_STAINED_GLASS)
                &&ModernFacilityTemplates.block(timber,stock.getX(),stock.getY(),stock.getZ()).is(net.minecraft.world.level.block.Blocks.BARREL),
                "Only native planted sapling, soil and transparent cap are authored; original stock owner survives");
        for(var plan:List.of(original,fresh)){
            var tag=InfrastructureSavedData.create(plan).save(new CompoundTag(),h.getLevel().registryAccess());
            var saved=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
            h.assertTrue(saved.healthy()&&tag.equals(saved.save(new CompoundTag(),h.getLevel().registryAccess()))
                    &&original.withSavedTemplatePolicies(saved.plan()).fingerprint().equals(plan.fingerprint())
                    &&fresh.withSavedTemplatePolicies(saved.plan()).fingerprint().equals(plan.fingerprint()),
                    "Old and new saved plans retain their exact geometry policy and fingerprint on reopen");
        }
        h.succeed();
    }
}
