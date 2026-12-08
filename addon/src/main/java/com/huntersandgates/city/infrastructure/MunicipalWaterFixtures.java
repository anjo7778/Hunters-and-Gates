package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Versioned cisterns, local plumbing and treatment equipment. Old saved
 * cistern templates keep their original filled cells and service rating. */
public final class MunicipalWaterFixtures {
    public static final int CISTERNS=2,MAX_CAPACITY=6;
    public static final int OPERATING_CISTERNS=5,OPERATING_CAPACITY=15;
    private MunicipalWaterFixtures(){}
    public static int demand(FacilityKind kind){return switch(kind){
        case RESTAURANT->2;case SUPERMARKET,SHOP->1;default->0;
    };}
    public static int demand(InfrastructurePlan.Facility f){
        return f.municipalOperatingUtilities()?(f.kind()==FacilityKind.GOVERNMENT?0:1):demand(f.kind());
    }
    public static int cisterns(InfrastructurePlan.Facility f){return f.municipalOperatingUtilities()?OPERATING_CISTERNS:CISTERNS;}
    private static int tankX(int index){
        if(index<0||index>=OPERATING_CISTERNS)throw new IllegalArgumentException("Invalid cistern index");
        return index==4?22:8+2*index;
    }
    public static BlockPos cistern(InfrastructurePlan.Facility f,int index){return local(f,tankX(index),1,16);}
    public static BlockPos wastewater(InfrastructurePlan.Facility f,int index){return local(f,tankX(index),1,22);}
    public static BlockPos collector(InfrastructurePlan.Facility f,int index){return local(f,tankX(index),f.kind().floors()*5+1,16);}
    public static BlockPos filterStorage(InfrastructurePlan.Facility f){return local(f,16,1,24);}
    private static BlockPos local(InfrastructurePlan.Facility f,int x,int h,int z){
        return new BlockPos(f.footprint().minX()+x,f.groundY()+h,f.footprint().minZ()+z);
    }
    public static List<Cell> pumpCells(InfrastructurePlan.Facility f){
        if(!f.municipalOperatingUtilities()||f.kind()!=FacilityKind.GOVERNMENT)return List.of();
        return List.of(new Cell(local(f,18,1,24),Blocks.IRON_BLOCK,0),new Cell(local(f,19,1,24),Blocks.COPPER_BLOCK,0));
    }
    public static List<Cell> wastewaterValves(InfrastructurePlan.Facility f){
        if(!f.municipalOperatingUtilities()||f.kind()!=FacilityKind.GOVERNMENT)return List.of();
        var cells=new ArrayList<Cell>();
        for(int i=0;i<OPERATING_CISTERNS;i++){
            cells.add(new Cell(local(f,tankX(i),1,23),Blocks.IRON_BARS,i));
            cells.add(new Cell(local(f,tankX(i),1,24),Blocks.COPPER_BLOCK,i));
        }
        return List.copyOf(cells);
    }
    public static List<BlockPos> operatingPositions(InfrastructurePlan.Facility f){
        if(!f.municipalOperatingUtilities()||f.kind()!=FacilityKind.GOVERNMENT)return List.of();
        var positions=new ArrayList<BlockPos>();
        for(int i=0;i<OPERATING_CISTERNS;i++){positions.add(wastewater(f,i));positions.add(collector(f,i));}
        pumpCells(f).forEach(c->positions.add(c.position()));
        wastewaterValves(f).forEach(c->positions.add(c.position()));
        positions.add(filterStorage(f));return List.copyOf(positions);
    }
    public record Cell(BlockPos position,Block block,int module){}
    private static BlockState cistern(){return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);}
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalWaterPilot())return null;
        if(f.municipalOperatingUtilities()&&f.kind()==FacilityKind.GOVERNMENT){
            if(x>=8&&x<=14&&(x-8)%2==0||x==22){
                if(z==16&&h==f.kind().floors()*5+1||z==22&&h==1)return Blocks.CAULDRON.defaultBlockState();
                if(h==1&&z==23)return Blocks.IRON_BARS.defaultBlockState();
                if(h==1&&z==24)return Blocks.COPPER_BLOCK.defaultBlockState();
            }
            if(h==1&&z==24){
                if(x==16)return Blocks.BARREL.defaultBlockState();
                if(x==18)return Blocks.IRON_BLOCK.defaultBlockState();
                if(x==19)return Blocks.COPPER_BLOCK.defaultBlockState();
            }
        }
        if(h!=1)return null;
        if(f.kind()==FacilityKind.GOVERNMENT){
            if(x>=8&&x<8+2*Math.min(cisterns(f),4)&&(x-8)%2==0||f.municipalOperatingUtilities()&&x==22){
                if(z==16)return f.municipalOperatingUtilities()?Blocks.CAULDRON.defaultBlockState():cistern();
                if(z==17)return Blocks.IRON_BLOCK.defaultBlockState();
            }
        }else if(MunicipalPowerFixtures.powerConsumer(f)&&x==f.footprint().width()-5){
            int meter=f.footprint().depth()-(MunicipalPowerFixtures.consumer(f.kind())?7:11);
            if(z==meter)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(z==meter+1)return Blocks.IRON_BARS.defaultBlockState();
        }
        return null;
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalWaterPilot())return List.of();
        var box=f.footprint();var result=new ArrayList<Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<cisterns(f);i++){
                result.add(new Cell(cistern(f,i),Blocks.WATER_CAULDRON,i));
                result.add(new Cell(cistern(f,i).south(),Blocks.IRON_BLOCK,i));
            }
        }else if(MunicipalPowerFixtures.powerConsumer(f)){
            int meter=box.maxZ()-(MunicipalPowerFixtures.consumer(f.kind())?6:10);
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,meter),Blocks.COPPER_BLOCK,0));
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,meter+1),Blocks.IRON_BARS,0));
        }
        return List.copyOf(result);
    }
    public static int waterLevel(BlockState state){
        return state.is(Blocks.WATER_CAULDRON)?state.getValue(LayeredCauldronBlock.LEVEL):0;
    }
    public static boolean tank(BlockState state){return state.is(Blocks.CAULDRON)||state.is(Blocks.WATER_CAULDRON);}
    public static BlockState contents(int amount){
        if(amount<0||amount>3)throw new IllegalArgumentException("Invalid cauldron contents");
        return amount==0?Blocks.CAULDRON.defaultBlockState():cistern().setValue(LayeredCauldronBlock.LEVEL,amount);
    }
}
