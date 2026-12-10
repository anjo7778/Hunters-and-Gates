package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native authored supplier geometry and saved policy admission without Society. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MunicipalOperatingSupplierTemplateGameTests {
    @GameTest(template="empty",timeoutTicks=600)
    public static void operatingSupplierStockUsesOnlyOriginalAirAndRetainsEveryLegacyCell(GameTestHelper h)throws Exception{
        var plan=plan();var sources=plan.repairSuppliers();
        h.assertTrue(sources.size()==2&&plan.repairSupplier().orElseThrow().templateId().equals(InfrastructurePlan.OPERATING_PRIMARY_SUPPLIER_TEMPLATE_POLICY),
                "The original cohort retains its explicit primary supplier while the added city receives one local supplier");
        h.assertTrue(sources.stream().map(InfrastructurePlan.Facility::site).distinct().count()==sources.size()
                        &&sources.stream().anyMatch(f->f.templateId().equals(InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY)),
                "One admitted operating workshop serves each own city without a foreign fallback");
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        constructor.setAccessible(true);
        var chunkFactory=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);
        chunkFactory.setAccessible(true);
        for(var source:sources){
            h.assertTrue(plan.repairSupplierAt(source.site()).filter(source::equals).isPresent(),"Site lookup retains the actual saved local supplier identity");
            for(var facing:Direction.Plane.HORIZONTAL){
                var fresh=copy(source,facing,source.templateId());var legacy=copy(source,facing,InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY);
                var cells=MunicipalOreYard.cells(fresh);var old=MunicipalOreYard.cells(legacy);
                h.assertTrue(cells.size()==63&&old.size()==48&&cells.subList(0,48).equals(old),
                        "New supplier keeps all forty-eight original indexed resources and adds exactly fifteen finite cells");
                var positions=new HashSet<BlockPos>();var indices=new HashSet<Integer>();var added=new HashSet<BlockPos>();
                for(var cell:cells){
                    var pos=cell.position();
                    h.assertTrue(positions.add(pos)&&indices.add(cell.index())&&fresh.footprint().contains(pos.getX(),pos.getZ())
                                    &&pos.getY()>=fresh.minimumY()&&pos.getY()<=fresh.maximumY()
                                    &&cell.equals(MunicipalOreYard.cell(fresh,pos))&&block(fresh,pos).is(cell.resource().block),
                            "Each actual resource has one bounded, stable index and exactly its authored native material");
                    if(cell.index()>=48){added.add(pos);h.assertTrue(block(legacy,pos).isAir(),
                            "New finite stock replaces only previous air, preserving walls, doors, stairs and furnishings in every facing");}
                }
                h.assertTrue(cells.stream().filter(c->c.resource()==MunicipalOreYard.Resource.OAK).count()==7
                                &&cells.stream().filter(c->c.resource()==MunicipalOreYard.Resource.STONE).count()==8,
                        "Finite timber and native stone quantities match their retained receipt indices");
                var reserved=new HashSet<>(MunicipalReserveIntake.waterCells(fresh));
                reserved.add(MunicipalReserveIntake.pump(fresh));reserved.add(MunicipalReserveIntake.power(fresh));
                reserved.add(MunicipalOreYard.stock(fresh));reserved.add(MunicipalOreYard.furnace(fresh));
                reserved.add(MunicipalRainCollector.position(fresh));
                h.assertTrue(Collections.disjoint(positions,reserved),"Finite material cells do not overlap stock, machinery or original water sources");
                var differences=new HashSet<BlockPos>();var box=fresh.footprint();
                for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)
                    for(int y=fresh.minimumY();y<=fresh.maximumY();y++){
                        var pos=new BlockPos(x,y,z);if(!Objects.equals(block(fresh,pos),block(legacy,pos)))differences.add(pos);
                    }
                h.assertTrue(differences.equals(added),"Only the fifteen declared new source cells change the frozen reserve workshop geometry");
                @SuppressWarnings("unchecked") var actual=(InfrastructurePlan)constructor.newInstance(plan.seed(),plan.geometryFingerprint(),plan.roadFingerprint(),
                        plan.facilities().stream().map(f->f.equals(source)?fresh:f).toList(),plan.omissions(),plan.coasts());
                var chunks=new HashMap<ChunkPos,ProtoChunk>();
                for(var cell:cells){
                    var key=new ChunkPos(cell.position());
                    if(!chunks.containsKey(key)){
                        var chunk=(ProtoChunk)chunkFactory.invoke(null,h,key,60);InfrastructureGeneration.build(chunk,actual);chunks.put(key,chunk);
                    }
                    h.assertTrue(chunks.get(key).getBlockState(cell.position()).equals(block(fresh,cell.position())),
                            "The actual chunk-local native writer agrees with every admitted finite resource cell");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void savedReserveAndPlainDistrictWorkshopsDoNotGainOperatingStockOnReopen(GameTestHelper h)throws Exception{
        var fresh=plan();var primary=fresh.repairSupplier().orElseThrow();
        var before=fresh.facilities().stream().map(f->f.equals(primary)?copy(f,f.facing(),InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY)
                :f.municipalOperatingSupplier()?copy(f,f.facing(),InfrastructurePlan.TEMPLATE_POLICY):f).toList();
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        var old=(InfrastructurePlan)constructor.newInstance(fresh.seed(),fresh.geometryFingerprint(),fresh.roadFingerprint(),before,fresh.omissions(),fresh.coasts());
        var tag=InfrastructureSavedData.create(old).save(new CompoundTag(),h.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,h.getLevel().registryAccess());var restored=fresh.withSavedTemplatePolicies(loaded.plan());
        h.assertTrue(loaded.healthy()&&restored.fingerprint().equals(old.fingerprint())&&restored.repairSuppliers().size()==1
                        &&MunicipalOreYard.cells(restored.repairSupplier().orElseThrow()).size()==48
                        &&tag.equals(loaded.save(new CompoundTag(),h.getLevel().registryAccess())),
                "Earlier v5 utility plans retain the saved v4 forty-eight-cell primary stock and plain extra workshops byte-for-byte");
        for(var f:old.facilities()){
            var retained=restored.facility(f.id()).orElseThrow();
            h.assertTrue(f.equals(retained),"Reopening preserves exact original policy, footprint, orientation and rooms");
        }
        h.succeed();
    }

    private static InfrastructurePlan plan(){
        long seed=31;
        var countries=List.of(new Country(0,"Supplier fixture","Council","Association",new Bounds(-8192,-8192,8192,8192),
                List.of(new City(0,"Primary",-2048,0,64,true),new City(1,"District",2048,0,64,false)),Policy.defaults()));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var roads=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        return InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,roads,List.of(),true);
    }
    private static InfrastructurePlan.Facility copy(InfrastructurePlan.Facility f,Direction facing,String template){
        return new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),f.footprint(),f.groundY(),facing,template,f.rooms());
    }
    private static net.minecraft.world.level.block.state.BlockState block(InfrastructurePlan.Facility f,BlockPos pos){
        return ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
    }
}
