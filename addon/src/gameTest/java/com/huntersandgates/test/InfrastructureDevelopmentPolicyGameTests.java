package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Common native policy contracts intentionally run in the Society-absent
 * profile too. Detached native chunks use the original production writer. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureDevelopmentPolicyGameTests {
    private InfrastructureDevelopmentPolicyGameTests(){}

    @GameTest(template="empty",timeoutTicks=600)
    public static void freshAbsentDevelopmentOwnerKeepsFullOriginalShopAndExactReservations(GameTestHelper helper)throws Exception{
        var present=create(true);var absent=create(false);
        helper.assertTrue(present.repairSupplier().filter(InfrastructurePlan.Facility::municipalWaterSupplier).isPresent()
                &&absent.repairSupplier().filter(InfrastructurePlan.Facility::municipalWaterSupplier).isPresent(),
                "Fresh admission explicitly versions finite supplier reservoirs without changing optional development identity");
        var shop=present.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).findFirst().orElseThrow();
        helper.assertTrue(present.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).count()==1
                        &&present.powerFacilities().size()==4&&absent.powerFacilities().size()==4,
                "The fixture must exercise the complete original single development cohort");
        helper.assertTrue(present.geometryFingerprint().equals(absent.geometryFingerprint())
                        &&present.roadFingerprint().equals(absent.roadFingerprint())&&present.facilities().size()==absent.facilities().size()
                        &&present.omissions().equals(absent.omissions())&&present.coasts().equals(absent.coasts())&&present.islands().equals(absent.islands()),
                "Optional development cannot move roads, remove sites or change surveyed reservations");
        int changed=0;
        for(var original:present.facilities()){
            var fallback=absent.facility(original.id()).orElseThrow();
            String policy=original.templateId().equals(InfrastructurePlan.OPERATING_DEVELOPMENT_TEMPLATE_POLICY)
                    ?InfrastructurePlan.OPERATING_STRUCTURAL_REPAIR_TEMPLATE_POLICY:original.templateId();
            var expected=new InfrastructurePlan.Facility(original.id(),original.site(),original.kind(),original.footprint(),
                    original.groundY(),original.facing(),policy,original.rooms());
            helper.assertTrue(expected.equals(fallback)&&original.entrance().equals(fallback.entrance())
                            &&original.terminal().equals(fallback.terminal()),
                    "Only the explicit development cohort policy may change when its owner is absent: "+original.id());
            if(!original.templateId().equals(fallback.templateId()))changed++;
        }
        helper.assertTrue(changed==4&&!present.fingerprint().equals(absent.fingerprint())
                        &&absent.facilities().stream().noneMatch(InfrastructurePlan.Facility::municipalDevelopmentLot)
                        &&present.repairSupplier().equals(absent.repairSupplier()),
                "The whole civic/retail cohort receives one frozen structural policy; its original workshop is unchanged");
        var completeShop=absent.facility(shop.id()).orElseThrow();
        var chunks=build(helper,absent,completeShop);var box=completeShop.footprint();int superstructure=0;
        for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++)
            for(int y=completeShop.minimumY();y<=completeShop.maximumY();y++){
                var position=new BlockPos(x,y,z);var expected=ModernFacilityTemplates.block(completeShop,x,y,z);
                if(expected==null)continue;
                var chunk=chunks.get(new ChunkPos(position).toLong());
                helper.assertTrue(expected.equals(chunk.getBlockState(position)),
                        "Fresh Society-absent construction must retain every original native shop cell: "+position);
                if(expected.hasBlockEntity())helper.assertTrue(chunk.getBlockEntities().containsKey(position),
                        "Complete original construction retains its real block entities");
                if(y>completeShop.groundY()&&!expected.isAir()&&!DevelopmentBlueprint.initialCell(completeShop,position))superstructure++;
            }
        helper.assertTrue(superstructure>300,"The absent-owner profile receives the original complete building, not an unfinished reservation");
        var saved=InfrastructureSavedData.create(absent);markLand(saved,completeShop);
        helper.assertTrue(saved.ready(completeShop.id()),"The original full building uses ordinary chunk completion without a development receipt");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void dependencyChangesPreserveSavedDevelopmentAndStructuralPolicies(GameTestHelper helper)throws Exception{
        var present=create(true);var absent=create(false);
        var shop=present.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).findFirst().orElseThrow();
        var saved=InfrastructureSavedData.create(present);markLand(saved,shop);
        var before=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(before,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.landReady(shop.id())&&!loaded.ready(shop.id())
                        &&before.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "The exact native saved development remains unfinished without altering any checkpoint field");
        var reopened=absent.withSavedTemplatePolicies(loaded.plan());
        helper.assertTrue(reopened.fingerprint().equals(present.fingerprint())&&reopened.facilities().equals(present.facilities())
                        &&reopened.facility(shop.id()).orElseThrow().municipalDevelopmentLot(),
                "Reopen must retain the saved development policy even when fresh admission lacks its owner");
        var chunks=build(helper,reopened,shop);
        for(var step:DevelopmentBlueprint.steps(shop))for(var cell:step.cells())
            helper.assertTrue(chunks.get(new ChunkPos(cell.position()).toLong()).getBlockState(cell.position()).isAir(),
                    "An absent dependency cannot generate a saved development's unpaid superstructure for free");
        var oldShop=absent.facility(shop.id()).orElseThrow();var complete=InfrastructureSavedData.create(absent);markLand(complete,oldShop);
        var completeTag=complete.save(new CompoundTag(),helper.getLevel().registryAccess());
        var completeLoaded=InfrastructureSavedData.load(completeTag,helper.getLevel().registryAccess());
        var installed=present.withSavedTemplatePolicies(completeLoaded.plan());
        helper.assertTrue(completeLoaded.healthy()&&completeLoaded.ready(oldShop.id())
                        &&installed.fingerprint().equals(absent.fingerprint())&&installed.facilities().equals(absent.facilities())
                        &&completeTag.equals(completeLoaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Installing Society cannot retrofit a saved complete shop into a development lot");
        helper.succeed();
    }

    private static InfrastructurePlan create(boolean developmentAvailable){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),developmentAvailable);
    }
    private static Map<Long,ProtoChunk> build(GameTestHelper helper,InfrastructurePlan plan,InfrastructurePlan.Facility shop)throws Exception{
        var chunkMethod=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);
        chunkMethod.setAccessible(true);var chunks=new HashMap<Long,ProtoChunk>();var box=shop.footprint();
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
            for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++){
                var chunk=(ProtoChunk)chunkMethod.invoke(null,helper,new ChunkPos(x,z),60);
                InfrastructureGeneration.build(chunk,plan);chunks.put(chunk.getPos().toLong(),chunk);
            }
        return chunks;
    }
    private static void markLand(InfrastructureSavedData saved,InfrastructurePlan.Facility shop){
        var box=shop.footprint();for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
            for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)saved.markComplete(x,z);
    }
}
