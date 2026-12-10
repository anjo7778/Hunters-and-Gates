package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Original one-storey buildings with item-backed native installation.
 * Legacy reservations retain their generated commissioning cells. Runtime
 * expansion pays for its shallow foundation, terminal and empty locker too. */
public final class DevelopmentBlueprint {
    public static final int MAX_STEPS=2048;
    public record Cell(BlockPos position,BlockState state){}
    public record Step(List<Cell> cells,Item item){
        public Step{cells=List.copyOf(cells);if(cells.isEmpty()||cells.size()>2||item==Items.AIR)throw new IllegalArgumentException("Unsupported development step");}
        public BlockPos position(){return cells.getFirst().position();}
    }
    private DevelopmentBlueprint(){}
    public static BlockPos locker(InfrastructurePlan.Facility f){return new BlockPos(f.footprint().minX()+4,f.groundY()+1,f.footprint().maxZ()-3);}
    public static boolean initialCell(InfrastructurePlan.Facility f,BlockPos p){
        return !f.municipalExpansionLot()&&(p.getY()<=f.groundY()||p.equals(f.terminal())||p.equals(locker(f)));
    }
    public static BlockState initialBlock(InfrastructurePlan.Facility f,int x,int y,int z){
        var original=ModernFacilityTemplates.block(f,x,y,z);
        return !f.municipalDevelopmentLot()||original==null||initialCell(f,new BlockPos(x,y,z))?original:Blocks.AIR.defaultBlockState();
    }
    public static List<Step> steps(InfrastructurePlan.Facility f){
        if(!f.municipalDevelopmentLot())return List.of();
        var result=new ArrayList<Step>();var b=f.footprint();
        // Put the original native half-slab trim in reach before the upper
        // walls close line of sight; the top band and roof precede layer four. Slabs support this placement
        // natively; no temporary scaffold or free material is generated.
        int[] heights=f.municipalExpansionLot()?new int[]{0,1,2,3,6,5,4}:new int[]{1,2,3,6,5,4};
        for(int height:heights)for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
            int y=f.groundY()+height;
            var p=new BlockPos(x,y,z);if(initialCell(f,p))continue;
            var expected=ModernFacilityTemplates.block(f,x,y,z);if(expected==null||expected.isAir())continue;
            if(!expected.getFluidState().isEmpty()||expected.getBlock().asItem()==Items.AIR)throw new IllegalArgumentException("Unfunded development cell");
            if(expected.getBlock() instanceof DoorBlock){
                if(expected.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)continue;
                var upper=ModernFacilityTemplates.block(f,x,y+1,z);
                if(upper==null||!upper.is(expected.getBlock())||upper.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER)throw new IllegalArgumentException("Incomplete original door");
                result.add(new Step(List.of(new Cell(p,expected),new Cell(p.above(),upper)),expected.getBlock().asItem()));
            }else if(expected.getBlock() instanceof BedBlock){
                if(expected.getValue(BedBlock.PART)==BedPart.HEAD)continue;
                var headPos=p.relative(expected.getValue(BedBlock.FACING));
                var head=ModernFacilityTemplates.block(f,headPos.getX(),headPos.getY(),headPos.getZ());
                if(head==null||!head.is(expected.getBlock())||head.getValue(BedBlock.PART)!=BedPart.HEAD
                        ||head.getValue(BedBlock.FACING)!=expected.getValue(BedBlock.FACING)||initialCell(f,headPos))
                    throw new IllegalArgumentException("Incomplete original bed");
                result.add(new Step(List.of(new Cell(p,expected),new Cell(headPos,head)),expected.getBlock().asItem()));
            }else result.add(new Step(List.of(new Cell(p,expected)),expected.getBlock().asItem()));
        }
        if(result.isEmpty()||result.size()>MAX_STEPS)throw new IllegalArgumentException("Unbounded development blueprint");
        return List.copyOf(result);
    }
    /** Inspection of an already installed original cell allows intact
     * full-block copper surface aging. Immediate write and rollback must
     * still use matches(), which requires the original block identity. */
    public static boolean matchesInstalled(BlockState actual,BlockState original){
        return matches(actual,original)||original.is(Blocks.COPPER_BLOCK)
                &&MunicipalPowerFixtures.fullCopper(actual.getBlock());
    }
    /** Native connection/door states may change normally after placement;
     * construction acceptance does not reset those gameplay states. */
    public static boolean matches(BlockState actual,BlockState original){
        if(!actual.is(original.getBlock()))return false;
        for(var property:original.getProperties()){
            if(java.util.Set.of("north","south","east","west","shape","open","powered","lit","occupied").contains(property.getName()))continue;
            if(!actual.getValue(property).equals(original.getValue(property)))return false;
        }
        return true;
    }
}
