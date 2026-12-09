package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native policy/save checks on declared flat survey inputs. They do not
 * certify a generated world's routes, worker journeys or completed builds. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureAutonomousDevelopmentGameTests {
    private InfrastructureAutonomousDevelopmentGameTests(){}

    @GameTest(template="empty",timeoutTicks=600)
    public static void constructionYardsKeepLegacyGeometryAndRegionalBindings(GameTestHelper h){
        var legacy=original().withAutonomousDevelopment();var fresh=legacy.withConstructionWorkshops();
        h.assertTrue(!fresh.fingerprint().equals(legacy.fingerprint())
                &&fresh.withConstructionWorkshops().fingerprint().equals(fresh.fingerprint())
                &&fresh.repairSupplier().orElseThrow().id().equals(legacy.repairSupplier().orElseThrow().id())
                &&fresh.regionalRecoveryDonors().equals(legacy.regionalRecoveryDonors()),
                "Explicit fresh yard selection retains its original regional supplier and is idempotent");
        for(var before:legacy.facilities()){
            var after=fresh.facility(before.id()).orElseThrow();
            h.assertTrue(before.kind()==after.kind()&&before.site().equals(after.site())&&before.footprint().equals(after.footprint())
                    &&before.groundY()==after.groundY()&&before.facing()==after.facing()&&before.rooms().equals(after.rooms()),
                    "Construction processing never moves an existing reservation: "+before.id());
            if(before.municipalRepairSupplier()){
                h.assertTrue(!before.municipalConstructionWorkshop()&&after.municipalConstructionWorkshop(),
                        "Only explicitly selected fresh workshop policies acquire the processing yard");
                var basin=MunicipalConstructionYard.water(after);var work=MunicipalConstructionYard.work(after);
                h.assertTrue(ModernFacilityTemplates.block(after,basin.getX(),basin.getY(),basin.getZ()).isAir()
                        &&ModernFacilityTemplates.block(after,work.getX(),work.getY(),work.getZ()).isAir(),
                        "The fresh native basin is dry and no finished material is generated");
            }else h.assertTrue(before.equals(after),"Unrelated facility policies remain exact");
        }
        for(var selected:List.of(legacy,fresh)){
            var saved=InfrastructureSavedData.create(selected);var tag=saved.save(new CompoundTag(),h.getLevel().registryAccess());
            var copy=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
            h.assertTrue(copy.healthy()&&copy.plan().fingerprint().equals(selected.fingerprint())
                    &&fresh.withSavedTemplatePolicies(copy.plan()).fingerprint().equals(selected.fingerprint()),
                    "Both old and new processing policies reopen without retrofitting saved cells");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void freshAutonomousCohortsPreserveReservationsAndLocalSupply(GameTestHelper h){
        var original=original();var expanded=original.withAutonomousDevelopment();
        h.assertTrue(expanded.repairSuppliers().size()>1&&expanded.repairSuppliers().size()<=InfrastructurePlan.MAX_MUNICIPAL_SITES,
                "Multiple original city reservations admit bounded independent construction cohorts");
        h.assertTrue(expanded.withAutonomousDevelopment().fingerprint().equals(expanded.fingerprint())
                &&expanded.repairSupplier().equals(original.repairSupplier())
                &&expanded.regionalRecoveryDonors().equals(original.regionalRecoveryDonors())
                &&expanded.powerFacilities(original.repairSupplier().orElseThrow().site()).equals(original.powerFacilities()),
                "Repeated fresh selection preserves the exact primary cohort and original regional donors");
        h.assertTrue(expanded.geometryFingerprint().equals(original.geometryFingerprint())&&expanded.roadFingerprint().equals(original.roadFingerprint())
                &&expanded.omissions().equals(original.omissions())&&expanded.facilities().size()==original.facilities().size(),
                "Expansion reuses existing land, roads, identities and omissions");
        for(var before:original.facilities()){
            var after=expanded.facility(before.id()).orElseThrow();
            h.assertTrue(before.kind()==after.kind()&&before.site().equals(after.site())&&before.footprint().equals(after.footprint())
                    &&before.groundY()==after.groundY()&&before.facing()==after.facing()&&before.rooms().equals(after.rooms()),
                    "Every original reservation remains geometrically exact: "+before.id());
        }
        var primary=expanded.repairSupplier().orElseThrow();
        for(var supplier:expanded.repairSuppliers()){
            var cohort=expanded.powerFacilities(supplier.site());
            h.assertTrue(cohort.size()==5&&expanded.waterFacilities(supplier.site()).equals(cohort)
                    &&expanded.repairSupplier(supplier.site()).orElseThrow().equals(supplier)
                    &&cohort.stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).count()==2,
                    "Each site has its own five original utility endpoints, workshop and two deferred lots");
            for(var lot:cohort.stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).toList())
                h.assertTrue(!DevelopmentBlueprint.steps(lot).isEmpty()&&DevelopmentBlueprint.steps(lot).size()<=DevelopmentBlueprint.MAX_STEPS,
                        "Each additional lot retains a bounded real material blueprint");
            var source=cohort.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            h.assertTrue(expanded.municipalFreightOrigin(source,supplier)
                    &&(supplier.equals(primary)||!expanded.municipalFreightOrigin(source,primary)),
                    "A local source cannot silently become another site's workshop shipment");
            if(!supplier.equals(primary))for(var donor:expanded.regionalRecoveryDonors())
                h.assertTrue(expanded.municipalFreightOrigin(donor,primary)&&!expanded.municipalFreightOrigin(donor,supplier),
                        "Existing regional donors retain their original destination");
        }
        for(var selected:List.of(original,expanded)){
            var saved=InfrastructureSavedData.create(selected);var tag=saved.save(new CompoundTag(),h.getLevel().registryAccess());
            var copy=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
            h.assertTrue(copy.healthy()&&copy.plan().fingerprint().equals(selected.fingerprint())
                    &&original.withSavedTemplatePolicies(copy.plan()).fingerprint().equals(selected.fingerprint())
                    &&expanded.withSavedTemplatePolicies(copy.plan()).fingerprint().equals(selected.fingerprint()),
                    "Old and new saved policies reopen exactly, without converting existing chunks");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void multipleDevelopmentReceiptsSurviveSaveWithoutGrantingOtherLots(GameTestHelper h){
        var plan=original().withAutonomousDevelopment();var saved=InfrastructureSavedData.create(plan);
        var lots=plan.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).toList();
        h.assertTrue(lots.size()>4,"The fixture includes more than two independent development sites");
        // Deliberately authored receipt fixture, not a physical build claim.
        for(var lot:lots){var b=lot.footprint();
            for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
                for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)saved.markComplete(x,z);
        }
        for(var lot:lots.subList(0,4))saved.markDevelopmentComplete(lot.id());
        var tag=saved.save(new CompoundTag(),h.getLevel().registryAccess());
        var copy=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
        h.assertTrue(copy.healthy()&&lots.subList(0,4).stream().allMatch(f->copy.ready(f.id()))
                &&lots.subList(4,lots.size()).stream().allMatch(f->copy.landReady(f.id())&&!copy.ready(f.id())),
                "More than two paid completion receipts survive while every other lot remains unfinished");
        var duplicate=tag.copy();var rows=duplicate.getList("developments",Tag.TAG_COMPOUND);rows.add(rows.getCompound(0).copy());
        var rejected=InfrastructureSavedData.load(duplicate,h.getLevel().registryAccess());
        h.assertTrue(!rejected.healthy()&&duplicate.equals(rejected.save(new CompoundTag(),h.getLevel().registryAccess())),
                "Duplicate receipts preserve the invalid save rather than creating another completion");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void autonomousCohortRejectsMissingOrForeignSupplier(GameTestHelper h)throws Exception{
        var plan=original().withAutonomousDevelopment();
        var supplier=plan.repairSuppliers().stream().filter(f->InfrastructurePlan.GROWTH_SUPPLIER_TEMPLATE_POLICY.equals(f.templateId())).findFirst().orElseThrow();
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        for(boolean remove:List.of(true,false)){
            var rows=new ArrayList<>(plan.facilities());
            if(remove)rows.remove(supplier);
            else rows.set(rows.indexOf(supplier),new InfrastructurePlan.Facility(supplier.id(),supplier.site(),supplier.kind(),supplier.footprint(),
                    supplier.groundY(),supplier.facing(),InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,supplier.rooms()));
            boolean rejected=false;
            try{constructor.newInstance(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),rows,plan.omissions(),plan.coasts());}
            catch(java.lang.reflect.InvocationTargetException expected){rejected=expected.getCause() instanceof IllegalArgumentException;}
            h.assertTrue(rejected,"A growth cohort cannot borrow a missing or legacy supplier identity");
        }
        h.succeed();
    }

    private static InfrastructurePlan original(){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(2,8192,3));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true)
                .withWorkshopAssetRepair().withEmergencyTimber().withRegionalRecoveryCane();
    }
}
