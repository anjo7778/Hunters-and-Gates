package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Versioned native cogeneration plant and local service equipment. Every
 * physical cell stays inside its saved property. The inter-property connection
 * remains the immutable city's logical grid; no road or buried cable is inferred. */
public final class MunicipalPlantFixtures {
    private MunicipalPlantFixtures(){}

    public static BlockPos furnace(InfrastructurePlan.Facility f,int bank){
        if(!f.municipalOperatingUtilities()||f.kind()!=FacilityKind.GOVERNMENT||bank<0||bank>=MunicipalPowerFixtures.FEEDS)
            throw new IllegalArgumentException("No operating generator bank in this saved template");
        return position(f,16+2*bank,1,17);
    }

    /** Short conductors join each native furnace to its bank. A separate iron
     * transformer sits above each conductor, leaving the furnace front open. */
    public static List<MunicipalPowerFixtures.Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalOperatingUtilities())return List.of();
        var result=new ArrayList<MunicipalPowerFixtures.Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++){
                int x=16+2*bank;
                for(int z=14;z<=16;z++)result.add(new MunicipalPowerFixtures.Cell(position(f,x,1,z),Blocks.COPPER_BLOCK,bank));
                result.add(new MunicipalPowerFixtures.Cell(furnace(f,bank),Blocks.FURNACE,bank));
                result.add(new MunicipalPowerFixtures.Cell(position(f,x,2,15),Blocks.IRON_BLOCK,bank));
            }
        }else if(MunicipalPowerFixtures.powerConsumer(f)){
            int x=f.footprint().width()-5,z=MunicipalPowerFixtures.meterZ(f);
            result.add(new MunicipalPowerFixtures.Cell(position(f,x+1,1,z),Blocks.COPPER_BLOCK,0));
            result.add(new MunicipalPowerFixtures.Cell(position(f,x,2,z),Blocks.IRON_BLOCK,0));
        }
        return List.copyOf(result);
    }

    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalOperatingUtilities())return null;
        if(f.kind()==FacilityKind.GOVERNMENT&&x>=16&&x<=20&&(x-16)%2==0){
            if(h==1&&z>=14&&z<=16)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(h==1&&z==17)return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.SOUTH);
            if(h==2&&z==15)return Blocks.IRON_BLOCK.defaultBlockState();
        }else if(MunicipalPowerFixtures.powerConsumer(f)&&z==MunicipalPowerFixtures.meterZ(f)){
            if(h==1&&x==f.footprint().width()-4)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(h==2&&x==f.footprint().width()-5)return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return null;
    }

    /** Exactly the existing interior ceiling lights, with the new saved
     * policy replacing their always-on block with an initially dark lamp. */
    public static List<BlockPos> residentialLamps(InfrastructurePlan.Facility f){
        if(!f.municipalOperatingUtilities()||!f.kind().residential())return List.of();
        var lights=new ArrayList<BlockPos>();
        for(int h=4;h<f.kind().floors()*5;h+=5)
            for(int x=4;x<f.footprint().width()-3;x+=8)
                for(int z=4;z<f.footprint().depth()-3;z+=8)lights.add(position(f,x,h,z));
        return List.copyOf(lights);
    }

    private static BlockPos position(InfrastructurePlan.Facility f,int x,int h,int z){
        return new BlockPos(f.footprint().minX()+x,f.groundY()+h,f.footprint().minZ()+z);
    }
}
