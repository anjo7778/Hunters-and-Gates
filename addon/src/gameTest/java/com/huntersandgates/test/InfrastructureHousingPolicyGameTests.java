package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Common native planning/unit contracts also available without Society.
 * Detached chunk construction proves reservation policy, not paid occupancy. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureHousingPolicyGameTests {
    private InfrastructureHousingPolicyGameTests(){}
    @GameTest(template="empty",timeoutTicks=600)
    public static void freshHousingReusesExactReservedGeometryAndRetainsLegacyShop(GameTestHelper h){
        var old=create(true,false);var housing=create(true,true);var absent=create(false,false);
        h.assertTrue(create(false,false,true).fingerprint().equals(absent.fingerprint()),
                "A rain request without the development owner preserves the original finite-supplier admission");
        var house=housing.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalHousingLot).findFirst().orElseThrow();
        h.assertTrue(housing.powerFacilities().size()==5&&old.powerFacilities().size()==4
                &&housing.powerFacilities().stream().allMatch(InfrastructurePlan.Facility::municipalHousingPilot)
                &&housing.facilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).count()==2,
                "Only the explicit fresh five-site cohort adds its one existing HOUSE/0 reservation");
        h.assertTrue(old.geometryFingerprint().equals(housing.geometryFingerprint())&&old.roadFingerprint().equals(housing.roadFingerprint())
                &&old.omissions().equals(housing.omissions())&&old.facilities().size()==housing.facilities().size(),
                "Housing does not acquire new land, roads, omissions or facility identities");
        for(var f:old.facilities()){
            var next=housing.facility(f.id()).orElseThrow();
            h.assertTrue(f.kind()==next.kind()&&f.site().equals(next.site())&&f.footprint().equals(next.footprint())
                    &&f.groundY()==next.groundY()&&f.facing()==next.facing()&&f.rooms().equals(next.rooms())
                    &&f.entrance().equals(next.entrance())&&f.terminal().equals(next.terminal()),"Original reservation remains exact: "+f.id());
        }
        var shop=old.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).findFirst().orElseThrow();
        h.assertTrue(DevelopmentBlueprint.steps(shop).equals(DevelopmentBlueprint.steps(housing.facility(shop.id()).orElseThrow())),
                "The original393-step shop construction blueprint remains unchanged");
        h.assertTrue(absent.facilities().stream().noneMatch(InfrastructurePlan.Facility::municipalDevelopmentLot)
                &&!old.facility(house.id()).orElseThrow().municipalHousingPilot(),"Legacy and absent-owner admission remain complete original housing");
        h.assertTrue(absent.withSavedTemplatePolicies(housing).fingerprint().equals(housing.fingerprint())
                &&housing.withSavedTemplatePolicies(old).fingerprint().equals(old.fingerprint()),
                "Reopening preserves either saved policy without a retrofit or automatic completion");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=600)
    public static void reservedHouseHasNoFreeContentsAndGroupsOneNativeBedItem(GameTestHelper h)throws Exception{
        var plan=create(true,true);var house=plan.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalHousingLot).findFirst().orElseThrow();
        var steps=DevelopmentBlueprint.steps(house);
        var beds=steps.stream().filter(step->step.item()==Items.LIGHT_BLUE_BED).toList();
        h.assertTrue(beds.size()==1&&beds.getFirst().cells().size()==2,"Original bed foot and head share exactly one unpaid native bed item");
        h.assertTrue(steps.stream().flatMap(step->step.cells().stream()).noneMatch(cell->cell.state().is(Blocks.WATER_CAULDRON))
                &&steps.stream().anyMatch(step->step.item()==Items.CAULDRON&&step.cells().getFirst().state().is(Blocks.CAULDRON)),
                "The new housing kitchen consumes an empty cauldron; a metal item cannot manufacture water");
        var price=Class.forName("com.huntersandgates.citylife.DevelopmentPolicy").getDeclaredMethod("price",String.class);price.setAccessible(true);
        for(var step:steps)h.assertTrue((Long)price.invoke(null,BuiltInRegistries.ITEM.getKey(step.item()).toString())>0,
                "Every native housing input has a finite original-currency supply quote: "+step.item());
        var create=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);create.setAccessible(true);
        var chunks=new HashMap<Long,ProtoChunk>();var b=house.footprint();var saved=InfrastructureSavedData.create(plan);
        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++){
            var chunk=(ProtoChunk)create.invoke(null,h,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,plan);chunks.put(chunk.getPos().toLong(),chunk);saved.markComplete(x,z);
        }
        for(var step:steps)for(var cell:step.cells())h.assertTrue(chunks.get(new ChunkPos(cell.position()).toLong()).getBlockState(cell.position()).isAir(),
                "Chunk completion cannot supply an unpaid housing cell: "+cell.position());
        h.assertTrue(saved.landReady(house.id())&&!saved.ready(house.id()),"The physical land receipt is not construction or occupancy");
        var copy=InfrastructureSavedData.load(saved.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(copy.healthy()&&copy.landReady(house.id())&&!copy.ready(house.id()),"Native save preserves the unfinished reserved house");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=600)
    public static void mixedHousingUtilityCohortCannotBeRestored(GameTestHelper h)throws Exception{
        var plan=create(true,true);var facilities=new ArrayList<>(plan.facilities());
        int index=0;while(!facilities.get(index).municipalHousingLot())index++;
        var house=facilities.get(index);facilities.set(index,new InfrastructurePlan.Facility(house.id(),house.site(),house.kind(),house.footprint(),house.groundY(),house.facing(),InfrastructurePlan.TEMPLATE_POLICY,house.rooms()));
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        boolean denied=false;
        try{constructor.newInstance(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),facilities,plan.omissions(),plan.coasts());}
        catch(InvocationTargetException expected){denied=expected.getCause() instanceof IllegalArgumentException;}
        h.assertTrue(denied,"A missing or mixed fifth utility member cannot silently expand the original cohort capacity");
        h.succeed();
    }
    private static InfrastructurePlan create(boolean development,boolean housing){
        return create(development,housing,false);
    }
    private static InfrastructurePlan create(boolean development,boolean housing,boolean rain){
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),development,housing,rain);
    }
}
