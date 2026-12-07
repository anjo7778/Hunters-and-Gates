package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact native template writing and saved supplier lineage, without Society. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MunicipalReserveTemplateGameTests {
    @GameTest(template="empty",timeoutTicks=600)
    public static void freshReserveAuthorsSixIsolatedSourcesAndPreservesRainOnlySaves(GameTestHelper helper)throws Exception{
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true);
        var source=plan.repairSupplier().orElseThrow();
        helper.assertTrue(source.municipalReserveSupplier()&&source.municipalRainSupplier()&&source.municipalOreSupplier(),
                "Fresh commissioned supplier retains rain and ore and adds a finite reserve");
        for(Direction facing:Direction.Plane.HORIZONTAL){
            var old=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),facing,
                    InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY,source.rooms());
            var fresh=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),facing,
                    InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY,source.rooms());
            var cells=MunicipalReserveIntake.waterCells(fresh);var expected=new HashSet<BlockPos>();
            helper.assertTrue(cells.size()==6&&new HashSet<>(cells).size()==6,"Six distinct physical sources");
            for(var p:cells){
                expected.add(p);expected.add(p.above());
                helper.assertTrue(block(fresh,p).is(Blocks.WATER)&&block(fresh,p).getFluidState().isSource()
                        &&block(fresh,p.above()).is(Blocks.GLASS),"Full native source under its inspection cover");
                for(var side:Direction.values())if(side!=Direction.UP)
                    helper.assertTrue(block(fresh,p.relative(side)).is(Blocks.SMOOTH_STONE),"Each source is enclosed, not connected to another source");
            }
            var pump=MunicipalReserveIntake.pump(fresh);var power=MunicipalReserveIntake.power(fresh);
            expected.add(pump);expected.add(power);
            var feet=pump.south(2);
            helper.assertTrue(expected.size()==14&&block(old,pump).isAir()&&block(old,power).isAir()
                    &&block(fresh,pump).is(Blocks.REDSTONE_LAMP)&&block(fresh,power).is(Blocks.REDSTONE_BLOCK)
                    &&fresh.usableBounds().contains(Vec3.atBottomCenterOf(feet))&&block(fresh,feet).isAir()
                    &&block(fresh,feet.above()).isAir()&&!block(fresh,feet.below()).isAir(),
                    "The local powered intake retains a free standing approach");
            var differences=new HashSet<BlockPos>();var b=fresh.footprint();
            for(int x=b.minX();x<=b.maxX();x++)for(int z=b.minZ();z<=b.maxZ();z++)
                for(int y=fresh.minimumY();y<=fresh.maximumY();y++){
                    var p=new BlockPos(x,y,z);
                    if(!java.util.Objects.equals(block(old,p),block(fresh,p)))differences.add(p);
                }
            helper.assertTrue(differences.equals(expected),"Only the fourteen explicitly authored reserve/pump blocks change");
            helper.assertTrue(MunicipalReserveIntake.waterCells(old).isEmpty(),"Older rain-only template owns no reserve stock");
        }
        var positions=new HashSet<BlockPos>();
        for(var p:MunicipalReserveIntake.waterCells(source)){positions.add(p);for(var side:Direction.values())positions.add(p.relative(side));}
        positions.add(MunicipalReserveIntake.pump(source));positions.add(MunicipalReserveIntake.power(source));
        var chunks=new HashMap<ChunkPos,ProtoChunk>();
        var m=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);
        m.setAccessible(true);
        for(var p:positions){
            var key=new ChunkPos(p);
            if(!chunks.containsKey(key)){var chunk=(ProtoChunk)m.invoke(null,helper,key,60);InfrastructureGeneration.build(chunk,plan);chunks.put(key,chunk);}
            helper.assertTrue(chunks.get(key).getBlockState(p).equals(block(source,p)),"Detached native writer preserves exact reservoir cells");
        }
        var old=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),source.facing(),
                InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY,source.rooms());
        var c=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        c.setAccessible(true);
        var oldPlan=(InfrastructurePlan)c.newInstance(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),
                plan.facilities().stream().map(f->f.equals(source)?old:f).toList(),plan.omissions(),plan.coasts());
        var tag=InfrastructureSavedData.create(oldPlan).save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
        var restored=plan.withSavedTemplatePolicies(loaded.plan());
        helper.assertTrue(loaded.healthy()&&restored.fingerprint().equals(oldPlan.fingerprint())
                &&restored.repairSupplier().filter(old::equals).isPresent()
                &&!restored.repairSupplier().orElseThrow().municipalReserveSupplier()
                &&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Older rain-only plan and saved bytes remain unchanged; no free retrofit stock");
        helper.succeed();
    }
    private static net.minecraft.world.level.block.state.BlockState block(InfrastructurePlan.Facility f,BlockPos p){
        return ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
    }
}
