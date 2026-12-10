package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.FacilityKind;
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
        var legacy=create(true,false,false);var noRain=create(true,false,true);var fresh=create(true,true,true);
        var legacyAbsent=create(false,false,false);var absent=create(false,false,true);var absentRequested=create(false,true,true);
        assertFreshResidentialSelection(helper,legacy,noRain);
        assertFreshResidentialSelection(helper,legacyAbsent,absent);
        helper.assertTrue(absent.fingerprint().equals(absentRequested.fingerprint())
                        &&absent.facilities().equals(absentRequested.facilities()),
                "With the same fresh household policy, a missing owner cannot change the finite supplier or development admission");
        var source=noRain.repairSupplier().orElseThrow();var updated=fresh.repairSupplier().orElseThrow();
        helper.assertTrue(source.templateId().equals(InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY)
                        &&source.equals(legacy.repairSupplier().orElseThrow())
                        &&updated.templateId().equals(InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)&&updated.municipalRainWaterSupplier(),
                "Only explicit rain admission changes the original finite supplier in a fresh household world");
        helper.assertTrue(noRain.geometryFingerprint().equals(fresh.geometryFingerprint())&&noRain.roadFingerprint().equals(fresh.roadFingerprint())
                        &&noRain.omissions().equals(fresh.omissions())&&noRain.coasts().equals(fresh.coasts())&&noRain.islands().equals(fresh.islands())
                        &&noRain.facilities().size()==fresh.facilities().size(),
                "The capability cannot change geography, roads, accepted land or omissions");
        int changed=0;for(var f:noRain.facilities()){
            var next=fresh.facility(f.id()).orElseThrow();
            var expected=f.equals(source)?new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),f.facing(),
                    InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY,f.rooms()):f;
            helper.assertTrue(next.equals(expected)&&next.entrance().equals(f.entrance())&&next.terminal().equals(f.terminal()),
                    "Every original identity, footprint, grade, room and access point survives fresh selection");
            if(!f.equals(next))changed++;
        }
        helper.assertTrue(changed==1&&!noRain.fingerprint().equals(fresh.fingerprint()),
                "Exactly one newly selected supplier receives its explicit different saved policy");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=160)
    public static void capabilityChangesNeverRewriteSavedFiniteOrRainPolicies(GameTestHelper helper){
        var finite=create(true,false,false);var freshFinite=create(true,false,true);var rain=create(true,true,true);
        var absent=create(false,false,false);var freshAbsent=create(false,false,true);
        for(var original:List.of(finite,freshFinite,rain)){
            var saved=InfrastructureSavedData.create(original);var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
            var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
            helper.assertTrue(loaded.healthy()&&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                    "Native saved supplier and development policies round-trip without changes");
            for(var selected:List.of(finite,freshFinite,rain,absent,freshAbsent)){
                var reopened=selected.withSavedTemplatePolicies(loaded.plan());
                helper.assertTrue(reopened.fingerprint().equals(original.fingerprint())&&reopened.facilities().equals(original.facilities()),
                        "Reopen honors exact saved supplier and cohort policies despite different fresh capabilities");
            }
        }
        helper.succeed();
    }
    private static void assertFreshResidentialSelection(GameTestHelper helper,InfrastructurePlan legacy,InfrastructurePlan fresh){
        helper.assertTrue(legacy.seed()==fresh.seed()&&legacy.geometryFingerprint().equals(fresh.geometryFingerprint())
                        &&legacy.roadFingerprint().equals(fresh.roadFingerprint())&&legacy.omissions().equals(fresh.omissions())
                        &&legacy.coasts().equals(fresh.coasts())&&legacy.islands().equals(fresh.islands())
                        &&legacy.facilities().size()==fresh.facilities().size(),
                "Fresh household selection cannot move original reservations or change geography, roads or omissions");
        int households=0;
        for(var original:legacy.facilities()){
            boolean residence=original.kind()==FacilityKind.APARTMENT||original.kind()==FacilityKind.HOUSE;
            if(residence){
                helper.assertTrue(original.templateId().equals(InfrastructurePlan.TEMPLATE_POLICY),
                        "The unchanged legacy planner must retain its original v4 residence policy");
                households++;
            }
            var expected=residence?new InfrastructurePlan.Facility(original.id(),original.site(),original.kind(),original.footprint(),
                    original.groundY(),original.facing(),InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,original.rooms()):original;
            var actual=fresh.facility(original.id()).orElseThrow();
            helper.assertTrue(actual.equals(expected)&&actual.entrance().equals(original.entrance())&&actual.terminal().equals(original.terminal()),
                    "Only fresh residential templates may differ; municipal development, supplier and exact access remain original");
        }
        helper.assertTrue(households>0&&!legacy.fingerprint().equals(fresh.fingerprint()),
                "Fresh v6 households must be explicit while the original legacy v4 plan remains distinct");
    }
    private static InfrastructurePlan create(boolean development,boolean rain,boolean fresh){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return fresh?InfrastructurePlan.createFresh(seed,terrain.countries(),cities,terrain,roads,List.of(),development,rain)
                :InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),development);
    }
}
