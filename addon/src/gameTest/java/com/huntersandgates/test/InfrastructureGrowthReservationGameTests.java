package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** These are explicit reservation/save fixtures, not claims that land was
 * admitted by the loaded planner or that a complete worker journey ran. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureGrowthReservationGameTests {
    private InfrastructureGrowthReservationGameTests(){}

    @GameTest(template="empty",timeoutTicks=600)
    public static void appendedDistrictsPersistWithoutChangingFrozenGenerationOrGrantingCompletion(GameTestHelper h){
        var base=base();var supplier=base.repairSupplier().orElseThrow();var saved=InfrastructureSavedData.create(base);
        var first=next(base,supplier,FacilityKind.SHOP);saved.reserveGrowth(first);
        var second=next(saved.plan(),supplier,FacilityKind.HOUSE);saved.reserveGrowth(second);
        saved.growthSearchCursor(supplier.site(),FacilityKind.SHOP,7);
        h.assertTrue(saved.plan().fingerprint().equals(base.fingerprint())&&saved.plan().generationPlan().facilities().equals(base.facilities())
                &&saved.plan().facilities().size()==base.facilities().size()+2&&!saved.plan().growthFingerprint().equals(base.growthFingerprint()),
                "Append-only districts retain the exact native baseline while extending the separately signed manifest");
        h.assertTrue(first.facility().id().endsWith("/shop/1")&&second.facility().id().endsWith("/house/2")
                &&saved.plan().powerFacilities(supplier.site()).size()==7&&saved.completedChunks()==0
                &&saved.landReady(first.facility().id())&&!saved.ready(first.facility().id())&&!saved.ready(second.facility().id()),
                "Additional canonical identities neither replace HOUSE1 nor gain readiness from their reservation");
        var tag=saved.save(new CompoundTag(),h.getLevel().registryAccess());
        h.assertTrue(tag.getList("facilities",Tag.TAG_COMPOUND).size()==base.facilities().size(),"Runtime growth never enters the frozen FEATURES ledger");
        var loaded=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
        h.assertTrue(loaded.healthy()&&loaded.plan().growthReservations().equals(saved.plan().growthReservations())
                &&loaded.plan().growthFingerprint().equals(saved.plan().growthFingerprint())&&loaded.growthSearchCursor(supplier.site(),FacilityKind.SHOP)==7
                &&base.withSavedTemplatePolicies(loaded.plan()).growthFingerprint().equals(saved.plan().growthFingerprint())
                &&!loaded.ready(first.facility().id())&&!loaded.ready(second.facility().id()),
                "Exact appended geometry, source/anchor identities and bounded search progress survive native save/reopen");
        var changed=tag.copy();changed.getList("growth",Tag.TAG_COMPOUND).getCompound(0).getCompound("facility").putInt("min_x",first.facility().footprint().minX()+1);
        var rejected=InfrastructureSavedData.load(changed,h.getLevel().registryAccess());
        h.assertTrue(!rejected.healthy()&&changed.equals(rejected.save(new CompoundTag(),h.getLevel().registryAccess())),
                "Changed appended geometry preserves the unreadable save rather than silently replacing ownership");
        var duplicate=tag.copy();var rows=duplicate.getList("growth",Tag.TAG_COMPOUND);rows.add(rows.getCompound(0).copy());
        var duplicated=InfrastructureSavedData.load(duplicate,h.getLevel().registryAccess());
        h.assertTrue(!duplicated.healthy()&&duplicate.equals(duplicated.save(new CompoundTag(),h.getLevel().registryAccess())),
                "Duplicate reservation identities cannot create a second construction owner");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void districtOwnershipCollisionAndActualBlueprintBoundsRemainStrict(GameTestHelper h)throws Exception{
        var base=base();var supplier=base.repairSupplier().orElseThrow();var shop=next(base,supplier,FacilityKind.SHOP);
        var expanded=base.withGrowthReservation(shop);var house=next(expanded,supplier,FacilityKind.HOUSE);
        expanded=expanded.withGrowthReservation(house);
        for(var reservation:List.of(shop,house)){
            var f=reservation.facility();var steps=DevelopmentBlueprint.steps(f);
            long floor=steps.stream().filter(s->s.position().getY()==f.groundY()).count();
            h.assertTrue(floor==256&&steps.size()<=DevelopmentBlueprint.MAX_STEPS&&steps.size()>256
                    &&steps.stream().anyMatch(s->s.position().equals(f.terminal()))
                    &&steps.stream().anyMatch(s->s.position().equals(DevelopmentBlueprint.locker(f)))
                    &&steps.stream().noneMatch(s->DevelopmentBlueprint.initialCell(f,s.position())),
                    "The actual bounded "+f.kind()+" blueprint funds all256 floor cells, terminal and empty site locker; count="+steps.size());
            var nativeBlock=ModernFacilityTemplates.block(f,f.footprint().minX(),f.groundY(),f.footprint().minZ());
            h.assertTrue(!nativeBlock.isAir()&&DevelopmentBlueprint.initialBlock(f,f.footprint().minX(),f.groundY(),f.footprint().minZ()).isAir(),
                    "A reserved runtime foundation remains unpaid air until the real native writer consumes stock");
        }
        h.assertTrue(rejected(()->base.withGrowthReservation(new InfrastructurePlan.GrowthReservation(shop.facility(),
                        base.repairSuppliers().stream().filter(f->!f.site().equals(supplier.site())).findFirst().orElseThrow().id(),shop.anchor(),shop.frontage(),shop.roadFingerprint()))),
                "A new district cannot borrow another city's workshop source");
        final var selected=expanded;
        h.assertTrue(rejected(()->selected.withGrowthReservation(shop)),"A repeated reservation cannot duplicate the original identity");
        var b=supplier.footprint();var collision=new InfrastructurePlan.Footprint(b.minX(),b.minZ(),b.minX()+15,b.minZ()+15);
        var f=new InfrastructurePlan.Facility(shop.facility().id(),supplier.site(),FacilityKind.SHOP,collision,supplier.groundY(),Direction.NORTH,
                InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,collision,supplier.groundY()));
        h.assertTrue(rejected(()->base.withGrowthReservation(new InfrastructurePlan.GrowthReservation(f,supplier.id(),supplier.id(),f.entrance().relative(f.facing(),2).below(),shop.roadFingerprint()))),
                "Reserved growth never overlaps an existing city building");
        var factory=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);factory.setAccessible(true);
        var lot=shop.facility();var box=lot.footprint();boolean checked=false;
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++){
            if(base.reservesChunk(x,z))continue;
            var chunk=(ProtoChunk)factory.invoke(null,h,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,expanded);
            var p=new BlockPos(Math.max(box.minX(),x*16),lot.groundY(),Math.max(box.minZ(),z*16));
            h.assertTrue(chunk.getBlockState(p).isAir()&&!chunk.hasData(InfrastructureServer.CHUNK_PROOF),
                    "Native FEATURES cannot create a runtime growth foundation or a generation receipt");checked=true;
        }
        h.assertTrue(checked,"Fixture includes runtime land outside every original generation chunk");
        h.succeed();
    }

    private static boolean rejected(Runnable action){try{action.run();return false;}catch(IllegalArgumentException expected){return true;}}
    private static InfrastructurePlan.GrowthReservation next(InfrastructurePlan plan,InfrastructurePlan.Facility supplier,FacilityKind kind){
        String prefix="f/"+supplier.countryId()+"/"+supplier.cityId()+"/"+kind.name().toLowerCase(Locale.ROOT)+"/";int ordinal=kind==FacilityKind.HOUSE?2:1;
        while(plan.facility(prefix+ordinal).isPresent())ordinal++;
        for(int dz=-80;dz<=80;dz+=16)for(int dx=-80;dx<=80;dx+=16){
            int x=supplier.entrance().getX()+dx,z=supplier.entrance().getZ()+dz;var b=new InfrastructurePlan.Footprint(x,z,x+15,z+15);
            var f=new InfrastructurePlan.Facility(prefix+ordinal,supplier.site(),kind,b,supplier.groundY(),Direction.NORTH,
                    InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,b,supplier.groundY()));
            var reservation=new InfrastructurePlan.GrowthReservation(f,supplier.id(),supplier.id(),f.entrance().relative(f.facing(),2).below(),InfrastructurePlan.hash("declared-native-road-fixture"));
            try{plan.withGrowthReservation(reservation);return reservation;}catch(IllegalArgumentException unavailable){}
        }
        throw new AssertionError("No independent declared extension footprint near the original workshop");
    }
    private static InfrastructurePlan base(){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(2,8192,3));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true,true,true)
                .withWorkshopAssetRepair().withEmergencyTimber().withRegionalRecoveryCane().withAutonomousDevelopment().withConstructionWorkshops();
    }
}
