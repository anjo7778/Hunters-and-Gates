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
    public static final int CISTERNS=2,MAX_CAPACITY=6,SERVICE_CISTERNS=24,SERVICE_MAX_CAPACITY=72;
    public static int cisterns(InfrastructurePlan.Facility f){return f.municipalServices()?SERVICE_CISTERNS:CISTERNS;}
    public static int demand(InfrastructurePlan.Facility f){
        if(!f.municipalServices())return demand(f.kind());
        return switch(f.kind()){
            case GOVERNMENT,FOOD_DISTRICT->0;
            case HOSPITAL,RESTAURANT->3;
            case CLINIC,WORKSHOP,APARTMENT,HOTEL,SUPERMARKET,AIRPORT,PORT->2;
            default->1;
        };
    }
    private MunicipalWaterFixtures(){}

    /** Pure coordinates of the original valve handoffs; no registry initialization. */
    public static List<BlockPos> connectionPorts(InfrastructurePlan.Facility f){
        if(!f.municipalWaterPilot())return List.of();
        var result=new ArrayList<BlockPos>();var box=f.footprint();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<cisterns(f);i++)result.add(new BlockPos(box.minX()+8+2*(f.municipalServices()?i%8:i),f.groundY()+1,
                    box.minZ()+(f.municipalServices()?22+2*(i/8):16)+1));
        }else if(MunicipalPowerFixtures.consumer(f))result.add(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-5));
        return List.copyOf(result);
    }

    public static int demand(FacilityKind kind){return switch(kind){
        case RESTAURANT->2;case SUPERMARKET,SHOP,HOUSE->1;default->0;
    };}
    public record Cell(BlockPos position,Block block,int module){}
    private static BlockState cistern(){return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);}
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalWaterPilot()||h!=1)return null;
        if(f.kind()==FacilityKind.GOVERNMENT){
            if(f.municipalServices()){
                for(int i=0;i<SERVICE_CISTERNS;i++)if(x==8+2*(i%8)){
                    int row=22+2*(i/8);
                    if(z==row)return cistern();
                    if(z==row+1)return Blocks.IRON_BLOCK.defaultBlockState();
                }
                return null;
            }
            if(x>=8&&x<=10&&(x-8)%2==0){
                if(z==16)return cistern();
                if(z==17)return Blocks.IRON_BLOCK.defaultBlockState();
            }
        }else if(MunicipalPowerFixtures.consumer(f)&&x==f.footprint().width()-5){
            if(z==f.footprint().depth()-7)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(z==f.footprint().depth()-6)return Blocks.IRON_BARS.defaultBlockState();
        }
        return null;
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalWaterPilot())return List.of();
        var box=f.footprint();var result=new ArrayList<Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<cisterns(f);i++){
                int x=8+2*(f.municipalServices()?i%8:i),z=f.municipalServices()?22+2*(i/8):16;
                result.add(new Cell(new BlockPos(box.minX()+x,f.groundY()+1,box.minZ()+z),Blocks.WATER_CAULDRON,i));
                result.add(new Cell(new BlockPos(box.minX()+x,f.groundY()+1,box.minZ()+z+1),Blocks.IRON_BLOCK,i));
            }
        }else if(MunicipalPowerFixtures.consumer(f)){
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-6),Blocks.COPPER_BLOCK,0));
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-5),Blocks.IRON_BARS,0));
        }
        return List.copyOf(result);
    }
    public static int waterLevel(BlockState state){
        return state.is(Blocks.WATER_CAULDRON)?state.getValue(LayeredCauldronBlock.LEVEL):0;
    }
}
