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

final class CityCounterActivityTest {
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
