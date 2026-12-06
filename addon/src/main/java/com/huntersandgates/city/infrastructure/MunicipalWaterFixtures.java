package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Versioned local cisterns and valves. Capacity is an abstract service
 * rating, not litres delivered or an inter-building pipe. */
public final class MunicipalWaterFixtures {
    public static final int CISTERNS=2,MAX_CAPACITY=6;
    private MunicipalWaterFixtures(){}
    public static int demand(FacilityKind kind){return switch(kind){
        case RESTAURANT->2;case SUPERMARKET,SHOP->1;default->0;
    };}
    public record Cell(BlockPos position,Block block,int module){}
    private static BlockState cistern(){return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);}
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalWaterPilot()||h!=1)return null;
        if(f.kind()==FacilityKind.GOVERNMENT){
            if(x>=8&&x<=10&&(x-8)%2==0){
                if(z==16)return cistern();
                if(z==17)return Blocks.IRON_BLOCK.defaultBlockState();
            }
        }else if(MunicipalPowerFixtures.consumer(f.kind())&&x==f.footprint().width()-5){
            if(z==f.footprint().depth()-7)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(z==f.footprint().depth()-6)return Blocks.IRON_BARS.defaultBlockState();
        }
        return null;
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalWaterPilot())return List.of();
        var box=f.footprint();var result=new ArrayList<Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<CISTERNS;i++){
                result.add(new Cell(new BlockPos(box.minX()+8+2*i,f.groundY()+1,box.minZ()+16),Blocks.WATER_CAULDRON,i));
                result.add(new Cell(new BlockPos(box.minX()+8+2*i,f.groundY()+1,box.minZ()+17),Blocks.IRON_BLOCK,i));
            }
        }else if(MunicipalPowerFixtures.consumer(f.kind())){
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-6),Blocks.COPPER_BLOCK,0));
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-5),Blocks.IRON_BARS,0));
        }
        return List.copyOf(result);
    }
    public static int waterLevel(BlockState state){
        return state.is(Blocks.WATER_CAULDRON)?state.getValue(LayeredCauldronBlock.LEVEL):0;
    }
}
