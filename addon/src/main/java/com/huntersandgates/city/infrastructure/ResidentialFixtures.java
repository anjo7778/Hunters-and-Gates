package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Authored native household fixtures, not a second property or population owner.
 * Positions are expectations only: the caller must still check the loaded
 * blocks, construction admission and current household/property membership. */
public final class ResidentialFixtures {
    private static final int BED_SPACING=3;
    private static final BlockState AIR=Blocks.AIR.defaultBlockState();
    private static final List<Layout> APARTMENTS=List.of(
            new Layout(4,4,11,11,5,7,10,10,9,12,Direction.SOUTH),
            new Layout(19,4,23,11,19,7,23,10,21,12,Direction.SOUTH),
            new Layout(4,19,11,27,5,22,10,25,9,18,Direction.NORTH),
            new Layout(19,19,27,27,20,22,26,25,23,18,Direction.NORTH));
    private ResidentialFixtures(){}

    /** Index follows the already registered household unit, then member order.
     * Beds are HEAD blocks; native storage is initially empty. Room bounds
     * describe the private interior, excluding the common hall and stairs. */
    public record Unit(int index,List<BlockPos> beds,List<BlockPos> storage,InfrastructurePlan.Room room) {
        public Unit {
            if(index<0||room==null)throw new IllegalArgumentException("Invalid residential unit");
            beds=beds.stream().map(BlockPos::immutable).toList();
            storage=storage.stream().map(BlockPos::immutable).toList();
        }
    }

    public static List<Unit> units(InfrastructurePlan.Facility facility){
        if(!facility.kind().residential())return List.of();
        var result=new ArrayList<Unit>();
        boolean household=InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY.equals(facility.templateId());
        if(household&&facility.kind()==FacilityKind.APARTMENT){
            for(int floor=0;floor<facility.kind().floors();floor++)for(int slot=0;slot<APARTMENTS.size();slot++){
                var layout=APARTMENTS.get(slot);int y=facility.groundY()+floor*5+1;
                var room=new InfrastructurePlan.Room("residence",facility.footprint().minX()+layout.minX,y,
                        facility.footprint().minZ()+layout.minZ,facility.footprint().minX()+layout.maxX,y+3,
                        facility.footprint().minZ()+layout.maxZ);
                result.add(new Unit(floor*APARTMENTS.size()+slot,List.of(
                        position(facility,layout.bedX,y,layout.headZ),position(facility,layout.bedX+BED_SPACING,y,layout.headZ)),
                        List.of(position(facility,layout.storageX,y,layout.storageZ)),room));
            }
            return List.copyOf(result);
        }
        // Legacy templates really have only one bed per inhabited floor. Do
        // not invent capacity for their unchanged saved population or blocks.
        boolean island=facility.kind()==FacilityKind.ISLAND_ESTATE;
        int offsetX=island?16:0,offsetZ=island?8:0;
        int width=island?32:facility.footprint().width(),depth=island?32:facility.footprint().depth();
        if(width<9||depth<12)return List.of();
        int first=facility.kind()==FacilityKind.PENTHOUSE?facility.kind().floors()-2:0;
        for(int floor=first;floor<facility.kind().floors();floor++){
            int y=facility.groundY()+floor*5+1;
            var room=facility.rooms().stream().filter(r->r.kind().equals("residence")&&r.minY()==y).findFirst()
                    .orElseGet(()->new InfrastructurePlan.Room("residence",facility.footprint().minX()+offsetX+3,y,
                            facility.footprint().minZ()+offsetZ+3,facility.footprint().minX()+offsetX+width-4,y+3,
                            facility.footprint().minZ()+offsetZ+depth-4));
            var firstBed=position(facility,offsetX+5,y,offsetZ+7);
            result.add(new Unit(floor-first,household?List.of(firstBed,firstBed.offset(BED_SPACING,0,0)):List.of(firstBed),
                    List.of(position(facility,offsetX+5,y,offsetZ+10)),room));
        }
        return List.copyOf(result);
    }

    private static BlockPos position(InfrastructurePlan.Facility facility,int x,int y,int z){
        return new BlockPos(facility.footprint().minX()+x,y,facility.footprint().minZ()+z);
    }

    /** Called only after the common envelope, floors and stairs are authored. */
    static BlockState block(InfrastructurePlan.Facility facility,int x,int h,int z){
        if(!InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY.equals(facility.templateId()))return null;
        int local=(h-1)%5;
        if(facility.kind()==FacilityKind.HOUSE){
            if(local==0&&(x==5||x==5+BED_SPACING)&&(z==6||z==7))return bed(z==7);
            return null; // Preserve its existing kitchen, storage and sitting room.
        }
        for(var layout:APARTMENTS){
            boolean within=x>=layout.minX-1&&x<=layout.maxX+1&&z>=layout.minZ-1&&z<=layout.maxZ+1;
            if(!within)continue;
            boolean wall=x==layout.minX-1||x==layout.maxX+1||z==layout.minZ-1||z==layout.maxZ+1;
            if(wall){
                if(x==layout.doorX&&z==layout.doorZ&&local<=1)return Blocks.BIRCH_DOOR.defaultBlockState()
                        .setValue(DoorBlock.FACING,layout.doorFacing).setValue(DoorBlock.OPEN,true)
                        .setValue(DoorBlock.HALF,local==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
                return Blocks.WHITE_CONCRETE.defaultBlockState();
            }
            if(local!=0)return AIR;
            if((x==layout.bedX||x==layout.bedX+BED_SPACING)&&(z==layout.headZ-1||z==layout.headZ))return bed(z==layout.headZ);
            if(x==layout.storageX&&z==layout.storageZ)return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.UP);
            if(z==layout.storageZ){
                if(x==layout.bedX)return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.NORTH);
                if(x==layout.bedX+2)return Blocks.CRAFTING_TABLE.defaultBlockState();
                if(x==layout.bedX+3)return Blocks.CAULDRON.defaultBlockState();
            }
            if(x==layout.maxX&&(z==layout.headZ+1||z==layout.headZ+2))return Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.WEST);
            return AIR;
        }
        return AIR;
    }

    private static BlockState bed(boolean head){
        return Blocks.LIGHT_BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH)
                .setValue(BedBlock.PART,head?BedPart.HEAD:BedPart.FOOT);
    }
    private record Layout(int minX,int minZ,int maxX,int maxZ,int bedX,int headZ,int storageX,int storageZ,
                          int doorX,int doorZ,Direction doorFacing){}
}
