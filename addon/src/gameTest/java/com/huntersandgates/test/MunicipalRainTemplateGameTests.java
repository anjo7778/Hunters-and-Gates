package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native generated geometry and saved template lineage; no Society dependency. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MunicipalRainTemplateGameTests {
    @GameTest(template="empty",timeoutTicks=600)
    public static void freshRainSupplierHasOneEmptySkyExposedCollectorAndPreservesOldSavedPolicy(GameTestHelper helper)throws Exception{
        long seed=9;var countries=CountryModel.generate(seed,new CountryConfig(1,4096,0));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var plan=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true);
        var source=plan.repairSupplier().orElseThrow();
        helper.assertTrue(source.municipalRainSupplier()&&source.municipalOreSupplier(),"Fresh admitted source has the new policy and retains the original finite ore yard");
        for(Direction facing:Direction.Plane.HORIZONTAL){
            var old=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),facing,
                    InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY,source.rooms());
            var fresh=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),facing,
                    InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY,source.rooms());
            var p=MunicipalRainCollector.position(fresh);var box=fresh.footprint();int differences=0;
            for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)
                for(int y=fresh.minimumY();y<=fresh.maximumY();y++){
                    var a=ModernFacilityTemplates.block(old,x,y,z);var b=ModernFacilityTemplates.block(fresh,x,y,z);
                    if(!java.util.Objects.equals(a,b)){
                        differences++;
                        helper.assertTrue(x==p.getX()&&y==p.getY()&&z==p.getZ()&&a.isAir()&&b.is(Blocks.CAULDRON),
                                "Only one native forecourt cell changes from air to an empty collection tank");
                    }
                    if(x==p.getX()&&z==p.getZ()&&y>p.getY())helper.assertTrue(b.isAir(),"Authored column is open to the sky");
                }
            helper.assertTrue(differences==1&&!p.equals(fresh.terminal())
                            &&fresh.usableBounds().contains(net.minecraft.world.phys.Vec3.atBottomCenterOf(p.relative(facing.getClockWise(),2))),
                    "Each facing retains a usable approach, door and terminal");
        }
        var p=MunicipalRainCollector.position(source);
        var m=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);
        m.setAccessible(true);var chunk=(ProtoChunk)m.invoke(null,helper,new ChunkPos(p),60);
        InfrastructureGeneration.build(chunk,plan);
        helper.assertTrue(chunk.getBlockState(p).is(Blocks.CAULDRON)&&chunk.getBlockState(p.above()).isAir(),
                "Actual detached original native writer builds the empty sky-exposed collector");
        var old=new InfrastructurePlan.Facility(source.id(),source.site(),source.kind(),source.footprint(),source.groundY(),source.facing(),
                InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY,source.rooms());
        var c=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        c.setAccessible(true);var oldPlan=(InfrastructurePlan)c.newInstance(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),
                plan.facilities().stream().map(f->f.equals(source)?old:f).toList(),plan.omissions(),plan.coasts());
        var saved=InfrastructureSavedData.create(oldPlan);var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
        var restored=plan.withSavedTemplatePolicies(loaded.plan());
        helper.assertTrue(loaded.healthy()&&restored.fingerprint().equals(oldPlan.fingerprint())&&restored.repairSupplier().filter(old::equals).isPresent()
                        &&!restored.repairSupplier().orElseThrow().municipalRainSupplier()
                        &&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Original ore-only saved policy, identity and native bytes survive without retrofitting a collector");
        helper.succeed();
    }
}
