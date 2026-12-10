package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import java.util.Arrays;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native state/codec components only; does not certify a generated harbor or route. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FullWaterFootprintGameTests {
    private static NoiseColumn column(BlockState surface){
        BlockState[] blocks=new BlockState[384];Arrays.fill(blocks,Blocks.AIR.defaultBlockState());
        Arrays.fill(blocks,0,120,Blocks.STONE.defaultBlockState());Arrays.fill(blocks,120,128,Blocks.WATER.defaultBlockState());
        blocks[127]=surface;return new NoiseColumn(-64,blocks);
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void fullWaterFootprintRejectsActualFrozenAndWaterloggedSolidNativeStates(GameTestHelper h){
        var box=new InfrastructurePlan.Footprint(0,0,63,31);
        var original=column(Blocks.WATER.defaultBlockState());
        var water=new FullWaterFootprint.Source(FullWaterFootprint.nativeColumns((x,z)->original),-64,320);
        var proof=water.inspect(box,64,4).orElseThrow();h.assertTrue(proof.columns()==2048,"Every original native column is covered");
        for(var bad:new BlockState[]{Blocks.ICE.defaultBlockState(),Blocks.PACKED_ICE.defaultBlockState(),Blocks.BLUE_ICE.defaultBlockState(),
                Blocks.FROSTED_ICE.defaultBlockState(),Blocks.SNOW_BLOCK.defaultBlockState(),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true)}){
            var obstruction=column(bad);
            var changed=new FullWaterFootprint.Source(FullWaterFootprint.nativeColumns((x,z)->x==7&&z==9?obstruction:original),-64,320);
            h.assertTrue(changed.inspect(box,64,4).isEmpty(),"Frozen or solid waterlogged native state must not pass: "+bad);
            boolean denied=false;try{changed.requireReplay(box,64,4,proof);}catch(IllegalStateException expected){denied=true;}
            h.assertTrue(denied,"Actual changed interior must also refuse saved replay");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void fullWaterFootprintPolicySurvivesNativeNbtAndRejectsErasedSchema(GameTestHelper h){
        var countries=com.huntersandgates.country.CountryModel.generate(17,new com.huntersandgates.country.CountryConfig(1,4096,0));
        var terrain=com.huntersandgates.worldgen.CityTerrainSurvey.survey(17,countries,(x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(80,80));
        var cities=com.huntersandgates.worldgen.CitySitePlan.of(17,terrain.countries());
        var roads=com.huntersandgates.transport.RoadNetworkPlan.create(17,terrain.countries(),cities,terrain);
        var original=column(Blocks.WATER.defaultBlockState());
        var water=new FullWaterFootprint.Source(FullWaterFootprint.nativeColumns((x,z)->original),-64,320);
        var coasts=CoastalSurvey.survey(terrain.countries(),cities,terrain,roads,(x,z)->new com.huntersandgates.worldgen.CityTerrainSurvey.Heights(56,64),water);
        h.assertTrue(coasts.size()==1&&coasts.getFirst().fullWater()!=null,"Use a genuine full-footprint admitted plan, not a codec-only empty fixture");
        var plan=InfrastructurePlan.create(17,terrain.countries(),cities,terrain,roads,coasts);
        var saved=InfrastructureSavedData.create(plan,true);var tag=saved.save(new net.minecraft.nbt.CompoundTag(),h.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());
        h.assertTrue(tag.getInt("schema")==4&&loaded.healthy()&&loaded.fullWaterFootprints()&&loaded.plan().fingerprint().equals(plan.fingerprint()),"Exact original evidence and policy survive the native codec");
        var candidateV3=tag.copy();candidateV3.putInt("schema",3);
        var restoredV3=InfrastructureSavedData.load(candidateV3,h.getLevel().registryAccess());
        h.assertTrue(restoredV3.healthy()&&restoredV3.fullWaterFootprints()&&restoredV3.plan().fingerprint().equals(plan.fingerprint()),
                "Previously saved candidate water schema three remains explicit and distinct from accepted native parking schema three");
        var ambiguous=candidateV3.copy();ambiguous.putString("source",com.huntersandgates.city.infrastructure.NativeParkingEndpoint.POLICY);
        var refused=InfrastructureSavedData.load(ambiguous,h.getLevel().registryAccess());
        h.assertTrue(!refused.healthy()&&refused.save(new net.minecraft.nbt.CompoundTag(),h.getLevel().registryAccess()).equals(ambiguous),
                "A mixed native-parking/water envelope cannot borrow either owner's schema or erase its original bytes");
        var coast=loaded.plan().coasts().getFirst();water.requireReplay(coast.footprint(),coast.waterY(),4,coast.fullWater());
        var erased=tag.copy();erased.putInt("schema",2);erased.remove("water_policy");
        h.assertTrue(!InfrastructureSavedData.load(erased,h.getLevel().registryAccess()).healthy(),"Erased policy cannot silently fall back to legacy admission");
        var missing=tag.copy();missing.getList("coasts",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove("full_water");
        var rejected=InfrastructureSavedData.load(missing,h.getLevel().registryAccess());
        h.assertTrue(!rejected.healthy()&&rejected.save(new net.minecraft.nbt.CompoundTag(),h.getLevel().registryAccess()).equals(missing),"Incomplete evidence is quarantined with its original native bytes");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void fullWaterFootprintRestoreChecksQuarantineWithoutCreatingAnOwner(GameTestHelper h){
        var level=h.getLevel();
        var factory=new net.minecraft.world.level.saveddata.SavedData.Factory<com.huntersandgates.city.infrastructure.ModernGenerationQuarantine>(
                ()->{throw new AssertionError("A read-only restore check cannot create a native construction owner");},
                com.huntersandgates.city.infrastructure.ModernGenerationQuarantine::load,null);
        var before=level.getDataStorage().get(factory,com.huntersandgates.city.infrastructure.ModernGenerationQuarantine.NAME);
        boolean dirty=before!=null&&before.isDirty();
        com.huntersandgates.city.infrastructure.ModernGenerationQuarantine.requireSavedUsable(level);
        var after=level.getDataStorage().get(factory,com.huntersandgates.city.infrastructure.ModernGenerationQuarantine.NAME);
        h.assertTrue(before==after&&(after==null||after.isDirty()==dirty),"Actual native restore validation reads the existing failure boundary without creating, replacing or dirtying its owner");
        h.succeed();
    }

}
