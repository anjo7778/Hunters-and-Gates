package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native template contracts shared by the Society-present and absent profiles. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MunicipalOperatingTemplateGameTests {
    private MunicipalOperatingTemplateGameTests(){}

    @GameTest(template="empty",timeoutTicks=600)
    public static void originalTwoHouseReservationsKeepBothConnectionsAndRejectAThird(GameTestHelper helper)throws Exception{
        var placed=new ArrayList<InfrastructurePlan.Facility>();
        for(int city=0;city<2;city++){
            placed.add(reservation(FacilityKind.GOVERNMENT,city,0,0,city*128));
            placed.add(reservation(FacilityKind.SHOP,city,0,64,city*128));
            for(int house=0;house<3;house++)placed.add(reservation(FacilityKind.HOUSE,city,house,128+house*32,city*128));
        }
        var admit=InfrastructurePlan.class.getDeclaredMethod("enrollPowerPilot",List.class,boolean.class);admit.setAccessible(true);
        @SuppressWarnings("unchecked") var enrolled=(List<InfrastructurePlan.Facility>)admit.invoke(null,placed,true);
        var reverse=new ArrayList<>(placed);Collections.reverse(reverse);
        @SuppressWarnings("unchecked") var reversed=(List<InfrastructurePlan.Facility>)admit.invoke(null,reverse,true);
        helper.assertTrue(enrolled.stream().filter(InfrastructurePlan.Facility::municipalPowerPilot).map(InfrastructurePlan.Facility::id).sorted().toList()
                        .equals(reversed.stream().filter(InfrastructurePlan.Facility::municipalPowerPilot).map(InfrastructurePlan.Facility::id).sorted().toList()),
                "Admission of the bounded two houses is independent of caller order");
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),enrolled,List.of(),List.of());
        for(int city=0;city<2;city++){
            var grid=plan.powerGridAt(new SiteKey(0,city));
            helper.assertTrue(grid.size()==4&&grid.stream().filter(f->f.kind()==FacilityKind.HOUSE).count()==2
                            &&plan.waterGridAt(new SiteKey(0,city)).equals(grid),
                    "Both original house reservations receive operating power and water at each admitted city");
            var extra=plan.facility("f/0/"+city+"/house/2").orElseThrow();
            helper.assertTrue(!extra.municipalPowerPilot()&&extra.templateId().equals(InfrastructurePlan.TEMPLATE_POLICY),
                    "An extra unsupported house remains its original reservation without silently becoming a load");
        }
        var extra=plan.facility("f/0/1/house/2").orElseThrow();var invalid=new ArrayList<>(enrolled);
        invalid.set(invalid.indexOf(extra),new InfrastructurePlan.Facility(extra.id(),extra.site(),extra.kind(),extra.footprint(),
                extra.groundY(),extra.facing(),InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY,extra.rooms()));
        boolean rejected=false;
        try{constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),invalid,List.of(),List.of());}
        catch(java.lang.reflect.InvocationTargetException failure){rejected=failure.getCause() instanceof IllegalArgumentException;}
        helper.assertTrue(rejected,"A saved grid containing a third connected house is rejected by the actual plan invariant");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=600)
    public static void operatingEquipmentKeepsRealRoomsAndIndependentSavedGeometry(GameTestHelper helper){
        int endpoints=0;
        for(var kind:FacilityKind.values()){
            if(!MunicipalPowerFixtures.operatingSupported(kind))continue;
            endpoints++;
            for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var modern=facility(kind,facing,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
                var original=facility(kind,facing,InfrastructurePlan.TEMPLATE_POLICY);
                var occupied=new HashSet<BlockPos>();
                for(var cell:MunicipalPowerFixtures.cells(modern)){
                    checkInside(helper,modern,cell.position());
                    helper.assertTrue(occupied.add(cell.position()),"Every physical bank or connection cell has one saved assignment");
                    var block=at(modern,cell.position());
                    helper.assertTrue(block!=null&&MunicipalPowerFixtures.intact(block,cell.block()),
                            "Every observed power cell is authored by its operating template");
                }
                for(var cell:MunicipalWaterFixtures.cells(modern)){
                    checkInside(helper,modern,cell.position());
                    helper.assertTrue(occupied.add(cell.position()),"Water and power equipment must not share a block");
                    var block=at(modern,cell.position());
                    helper.assertTrue(cell.block()==Blocks.WATER_CAULDRON?block.is(Blocks.CAULDRON):block.is(cell.block()),
                            "Operating water starts empty and retains each actual connection valve");
                }
                for(var pos:MunicipalWaterFixtures.operatingPositions(modern)){
                    checkInside(helper,modern,pos);
                    helper.assertTrue(occupied.add(pos),"Treatment, collection and power occupy distinct native cells");
                    helper.assertTrue(at(modern,pos)!=null&&!at(modern,pos).isAir(),"Every treatment position has real authored equipment");
                }
                for(var lamp:MunicipalPlantFixtures.residentialLamps(modern)){
                    checkInside(helper,modern,lamp);
                    helper.assertTrue(occupied.add(lamp)&&at(original,lamp).is(Blocks.SEA_LANTERN)
                            &&at(modern,lamp).is(Blocks.REDSTONE_LAMP)&&!at(modern,lamp).getValue(RedstoneLampBlock.LIT),
                            "Grid lamps replace exactly existing interior lights and start without free power");
                }
                var box=original.footprint();
                for(int y=original.groundY()+1;y<=original.maximumY();y++)
                    for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++){
                        var old=ModernFacilityTemplates.block(original,x,y,z);
                        if(old!=null&&(old.hasBlockEntity()||old.getBlock() instanceof BedBlock))
                            helper.assertTrue(old.equals(ModernFacilityTemplates.block(modern,x,y,z)),
                                    "Utility equipment cannot replace an original bed, kitchen or inventory: "+kind+" "+facing+" "+x+","+y+","+z);
                    }
                if(kind==FacilityKind.GOVERNMENT){
                    for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                        var furnace=MunicipalPlantFixtures.furnace(modern,bank);
                        helper.assertTrue(at(modern,furnace).is(Blocks.FURNACE)
                                &&at(modern,furnace).getValue(FurnaceBlock.FACING)==Direction.SOUTH
                                &&at(modern,furnace.south()).isAir(),
                                "Each native furnace has an unobstructed access face");
                    }
                    for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
                        var collector=MunicipalWaterFixtures.collector(modern,i);
                        helper.assertTrue(at(modern,collector).is(Blocks.CAULDRON),"Roof collection starts with empty native vessels");
                        for(int y=collector.getY()+1;y<=modern.maximumY();y++)
                            helper.assertTrue(at(modern,new BlockPos(collector.getX(),y,collector.getZ())).isAir(),
                                    "The original roof has no authored cover above its rain collectors");
                    }
                }
            }
        }
        helper.assertTrue(endpoints+1==MunicipalPowerFixtures.OPERATING_ENDPOINTS,
                "The supported kinds plus a second house match the bounded fourteen-endpoint layout");
        helper.succeed();
    }

    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing,String template){
        var box=new InfrastructurePlan.Footprint(-64,-128,-65+kind.width(),-129+kind.depth());
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,
                box,72,facing,template,InfrastructurePlan.rooms(kind,box,72));
    }
    private static InfrastructurePlan.Facility reservation(FacilityKind kind,int city,int ordinal,int x,int z){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/"+ordinal,new SiteKey(0,city),kind,
                box,72,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,72));
    }
    private static net.minecraft.world.level.block.state.BlockState at(InfrastructurePlan.Facility f,BlockPos pos){
        return ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
    }
    private static void checkInside(GameTestHelper helper,InfrastructurePlan.Facility f,BlockPos pos){
        helper.assertTrue(f.footprint().contains(pos.getX(),pos.getZ())&&pos.getY()>=f.minimumY()&&pos.getY()<=f.maximumY(),
                "Operating utilities must stay inside their own saved reservation");
    }
}
