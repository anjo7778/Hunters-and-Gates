package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Two declared native utility fixtures. No generated routes or completed
 * construction are authored by this service-isolation control. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAutonomousUtilityGameTests {
    private NativeSocietyAutonomousUtilityGameTests(){}

    @GameTest(template="empty",batch="huntersgates_autonomous_utility",timeoutTicks=200)
    public static void independentCivicFeedsNeverShareCapacityOrDamageAcrossSites(GameTestHelper h)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(h,false)){
            int x=900_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
            int z=900_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
            var rows=new ArrayList<InfrastructurePlan.Facility>();
            for(int site=0;site<2;site++){
                int offset=0;
                for(var kind:List.of(FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.SHOP,FacilityKind.HOUSE,FacilityKind.WORKSHOP,FacilityKind.APARTMENT)){
                    var box=new InfrastructurePlan.Footprint(x+offset,z+site*128,x+offset+kind.width()-1,z+site*128+kind.depth()-1);offset+=48;
                    String policy=kind==FacilityKind.APARTMENT?InfrastructurePlan.TEMPLATE_POLICY:
                            kind==FacilityKind.WORKSHOP?(site==0?InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_SUPPLIER_TEMPLATE_POLICY):
                            site==0?InfrastructurePlan.HOUSING_TEMPLATE_POLICY:InfrastructurePlan.GROWTH_TEMPLATE_POLICY;
                    rows.add(new InfrastructurePlan.Facility("f/0/"+site+"/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",
                            new SiteKey(0,site),kind,box,80,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,80)));
                }
            }
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),rows,List.of(),List.of());
            var saved=InfrastructureSavedData.create(plan);fixture.active.put(fixture.level,saved);fixture.state.bind(plan.fingerprint());fixture.state.density(0);
            for(var f:plan.facilities()){
                var b=f.footprint();
                for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)
                    for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){
                        fixture.level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                if(f.municipalDevelopmentLot())continue;
                fixture.state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                for(var cell:MunicipalPowerFixtures.cells(f)){
                    var p=cell.position();fixture.level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),18);
                }
                for(var cell:MunicipalWaterFixtures.cells(f)){
                    var p=cell.position();fixture.level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),18);
                }
            }
            long gold=fixture.state.totalGold();var server=fixture.level.getServer();
            for(int site=0;site<2;site++){
                var power=MunicipalPowerService.reading(server,"f/0/"+site+"/restaurant/0");
                var water=MunicipalWaterService.reading(server,"f/0/"+site+"/restaurant/0");
                h.assertTrue(power.available()&&power.capacity()==6&&power.allocated()==4
                        &&water.available()&&water.capacity()==6&&water.allocated()==3,
                        "Every local cohort uses only its own six-unit native source and commissioned consumers");
            }
            var first=plan.facility("f/0/0/government/0").orElseThrow();
            for(var cell:MunicipalPowerFixtures.cells(first))if(cell.block()==Blocks.REDSTONE_BLOCK&&cell.bit()<2)
                fixture.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),18);
            for(var cell:MunicipalWaterFixtures.cells(first))if(cell.block()==Blocks.WATER_CAULDRON)
                fixture.level.setBlock(cell.position(),Blocks.CAULDRON.defaultBlockState(),18);
            var failedPower=MunicipalPowerService.reading(server,"f/0/0/restaurant/0");
            var failedWater=MunicipalWaterService.reading(server,"f/0/0/restaurant/0");
            h.assertTrue(!failedPower.available()&&failedPower.capacity()==2&&!failedWater.available()&&failedWater.capacity()==0
                    &&MunicipalPowerService.reading(server,"f/0/1/restaurant/0").available()
                    &&MunicipalWaterService.reading(server,"f/0/1/restaurant/0").available(),
                    "One site's physical damage cannot borrow capacity from or disable the other civic feed");
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(fixture.state));
            h.assertTrue(copy.municipalPowerObservation(first.id())==4&&copy.municipalWaterObservation(first.id())==0
                    &&copy.municipalPowerObservation("f/0/1/government/0")==7&&copy.municipalWaterObservation("f/0/1/government/0")==6
                    &&copy.totalGold()==gold&&fixture.state.totalGold()==gold,
                    "Independent physical observations survive one saved owner without creating or moving currency");
        }
        h.succeed();
    }
}
