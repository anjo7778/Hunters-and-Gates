package com.huntersandgates.citylife;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

final class CityCounterActivityTest {
    @BeforeAll static void bootstrapNativeBlocks(){
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing){
        var footprint=new InfrastructurePlan.Footprint(-96,128,-96+kind.width()-1,128+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",
                new SiteKey(0,0),kind,footprint,71,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,71));
    }
    @Test void allFourOriginalEntrancesAdmitOnlyTheBoundedGroundFloorApproach(){
        for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
            var f=facility(FacilityKind.SHOP,facing);
            BlockPos e=f.entrance(),door=e.relative(facing.getOpposite(),2),interior=e.relative(facing.getOpposite(),3);
            assertTrue(CityCounterActivity.groundFloorApproach(f,e.relative(facing,4)));
            assertFalse(CityCounterActivity.groundFloorApproach(f,e.relative(facing,5)));
            assertFalse(CityCounterActivity.groundFloorApproach(f,e.above(5)));
            assertTrue(CityCounterActivity.entranceCell(f,door));
            assertTrue(CityCounterActivity.entranceCell(f,door.relative(facing.getClockWise())));
            assertFalse(CityCounterActivity.entranceCell(f,door.relative(facing.getClockWise(),2)));
            assertFalse(CityCounterActivity.insideGroundShell(f,door));
            assertTrue(CityCounterActivity.insideGroundShell(f,interior));
            assertTrue(ModernFacilityTemplates.block(f,door.getX(),door.getY(),door.getZ()).is(Blocks.IRON_DOOR));
            assertTrue(ModernFacilityTemplates.block(f,door.getX(),door.getY()+1,door.getZ()).is(Blocks.IRON_DOOR));
            var nodes=new java.util.ArrayList<Node>();
            for(int i=-4;i<=3;i++){var pos=i<0?e.relative(facing,-i):e.relative(facing.getOpposite(),i);nodes.add(new Node(pos.getX(),pos.getY(),pos.getZ()));}
            var path=new Path(nodes,interior,true);
            assertTrue(CityCounterActivity.localRoute(path,interior,f,false,p->true,door::equals));
            assertFalse(CityCounterActivity.localRoute(path,interior,f,false,p->true,p->false));
            assertFalse(CityCounterActivity.localRoute(path,interior,f,false,p->!p.equals(door),door::equals));
            assertFalse(CityCounterActivity.localRoute(path,interior,f,true,p->true,door::equals));
            var bypass=new Path(List.of(nodes.getFirst(),nodes.getLast()),interior,true);
            assertFalse(CityCounterActivity.localRoute(bypass,interior,f,false,p->true,door::equals));
        }
    }
    @Test void localPathsRejectWrongFloorAndExteriorDetoursAfterEntry(){
        var f=facility(FacilityKind.HOSPITAL,Direction.NORTH);
        var start=f.entrance().south(3);var goal=start.south(3);
        var nodes=List.of(new Node(start.getX(),start.getY(),start.getZ()),
                new Node(start.getX(),start.getY()+5,start.getZ()+1),new Node(goal.getX(),goal.getY(),goal.getZ()));
        assertFalse(CityCounterActivity.localRoute(new Path(nodes,goal,true),goal,f,true,p->true,p->true));
        var detour=List.of(nodes.getFirst(),new Node(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),nodes.getLast());
        assertFalse(CityCounterActivity.localRoute(new Path(detour,goal,true),goal,f,true,p->true,p->true));
    }
    @Test void stableRoleCandidatesStayOnSeparateSidesAndRemainBounded(){
        BlockPos counter=new BlockPos(-37,71,110);
        for(int seed=-20;seed<=20;seed++){
            var staff=CityCounterActivity.candidates(counter,true,seed);
            var customer=CityCounterActivity.candidates(counter,false,seed);
            assertEquals(4,staff.size());assertEquals(5,customer.size());
            assertEquals(staff.size(),new HashSet<>(staff).size());
            assertEquals(customer.size(),new HashSet<>(customer).size());
            assertTrue(staff.stream().allMatch(p->p.getX()<counter.getX()&&p.getY()==counter.getY()));
            assertTrue(customer.stream().allMatch(p->p.getX()>counter.getX()&&p.getY()==counter.getY()));
            assertEquals(staff,CityCounterActivity.candidates(counter,true,seed));
        }
    }
    @Test void exactCompleteLoadedPathRequired(){
        BlockPos goal=new BlockPos(7,80,9),start=new BlockPos(7,80,7);
        var nodes=List.of(new Node(7,80,7),new Node(7,80,8),new Node(7,80,9));
        assertTrue(CityCounterActivity.exactPath(new Path(nodes,goal,true),goal,p->true));
        assertFalse(CityCounterActivity.exactPath(null,goal,p->true));
        assertFalse(CityCounterActivity.exactPath(new Path(nodes,goal,false),goal,p->true));
        assertFalse(CityCounterActivity.exactPath(new Path(nodes,start,true),goal,p->true));
        assertFalse(CityCounterActivity.exactPath(new Path(nodes.subList(0,2),goal,true),goal,p->true));
        assertFalse(CityCounterActivity.exactPath(new Path(nodes,goal,true),goal,p->!p.equals(new BlockPos(7,80,8))));
    }
    @Test void originalAuthoredFacilitiesHaveBothRolePositionsWithoutClearingFurniture(){
        for(var kind:List.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.HOSPITAL,FacilityKind.CLINIC)){
            for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
                var footprint=new InfrastructurePlan.Footprint(-96,128,-96+kind.width()-1,128+kind.depth()-1);
                var facility=new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",
                        new SiteKey(0,0),kind,footprint,71,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,71));
                var counter=CityTerminalAccess.interiorPosition(facility).orElseThrow();
                assertTrue(ModernFacilityTemplates.block(facility,counter.getX(),counter.getY(),counter.getZ()).is(Blocks.LECTERN));
                for(boolean staff:new boolean[]{false,true}){
                    assertTrue(CityCounterActivity.candidates(counter,staff,0).stream().anyMatch(pos->
                            ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ()).isAir()
                            &&ModernFacilityTemplates.block(facility,pos.getX(),pos.getY()+1,pos.getZ()).isAir()
                            &&ModernFacilityTemplates.block(facility,pos.getX(),pos.getY()-1,pos.getZ()).is(Blocks.SMOOTH_QUARTZ)),
                            kind+" "+facing+" "+staff);
                }
            }
        }
    }
}
