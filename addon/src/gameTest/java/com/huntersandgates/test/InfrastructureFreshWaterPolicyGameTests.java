package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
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

/** Pure fresh capability and native SavedData contracts, available without
 * optional Society classes. This does not claim a natural rainfall outcome. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureFreshWaterPolicyGameTests {
    private InfrastructureFreshWaterPolicyGameTests(){}
    @GameTest(template="empty",timeoutTicks=160)
    public static void freshRainRequiresExplicitOwnerCapabilityAndPreservesReservations(GameTestHelper helper){
        var old=create(true,false,false);var fresh=create(true,true,true);var noRain=create(true,false,true);
        var absent=create(false,false,false);var absentRequested=create(false,true,true);
        helper.assertTrue(old.fingerprint().equals(noRain.fingerprint())&&absent.fingerprint().equals(absentRequested.fingerprint()),
                "Legacy overloads and a missing owner retain their original finite supplier and development policy");
        var source=old.repairSupplier().orElseThrow();var updated=fresh.repairSupplier().orElseThrow();
        helper.assertTrue(source.templateId().equals(InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY)
                        &&updated.templateId().equals(InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)&&updated.municipalRainWaterSupplier(),
                "Only explicit fresh admission selects the native rain-supplier policy");
        helper.assertTrue(old.geometryFingerprint().equals(fresh.geometryFingerprint())&&old.roadFingerprint().equals(fresh.roadFingerprint())
                        &&old.omissions().equals(fresh.omissions())&&old.coasts().equals(fresh.coasts())&&old.islands().equals(fresh.islands())
                        &&old.facilities().size()==fresh.facilities().size(),
                "The capability cannot change geography, roads, accepted land or omissions");
        int changed=0;for(var f:old.facilities()){
            var next=fresh.facility(f.id()).orElseThrow();
            var expected=f.equals(source)?new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                    InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,f.rooms()):f;
            helper.assertTrue(next.equals(expected)&&next.entrance().equals(f.entrance())&&next.terminal().equals(f.terminal()),
                    "Every original identity, footprint, grade, room and access point survives fresh selection");
            if(!f.equals(next))changed++;
        }
        helper.assertTrue(changed==1&&!old.fingerprint().equals(fresh.fingerprint()),
                "Exactly one newly selected supplier receives its explicit different saved policy");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=160)
    public static void capabilityChangesNeverRewriteSavedFiniteOrRainPolicies(GameTestHelper helper){
        var finite=create(true,false,false);var rain=create(true,true,true);var absent=create(false,false,false);
        for(var original:List.of(finite,rain)){
            var saved=InfrastructureSavedData.create(original);var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
            var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
            helper.assertTrue(loaded.healthy()&&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                    "Native saved supplier and development policies round-trip without changes");
            for(var selected:List.of(finite,rain,absent)){
                var reopened=selected.withSavedTemplatePolicies(loaded.plan());
                helper.assertTrue(reopened.fingerprint().equals(original.fingerprint())&&reopened.facilities().equals(original.facilities()),
                        "Reopen honors exact saved supplier and cohort policies despite different fresh capabilities");
            }
        }
        helper.succeed();
    }
    private static InfrastructurePlan create(boolean development,boolean rain,boolean fresh){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return fresh?InfrastructurePlan.createFresh(seed,terrain.countries(),cities,terrain,roads,List.of(),development,rain)
                :InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),development);
    }
}
