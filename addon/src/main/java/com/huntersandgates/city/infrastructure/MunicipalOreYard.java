package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Finite commissioned public ore stockpile, not a natural vein or ore
 * generator. Only the fresh versioned workshop template authors these cells. */
public final class MunicipalOreYard {
    public static final int PER_KIND=12, CELL_COUNT=48, OPERATING_CELL_COUNT=63;
    public enum Resource {
        REDSTONE(Blocks.REDSTONE_ORE,Items.REDSTONE),
        IRON(Blocks.IRON_ORE,Items.RAW_IRON),
        COPPER(Blocks.COPPER_ORE,Items.RAW_COPPER),
        COAL(Blocks.COAL_ORE,Items.COAL),
        OAK(Blocks.OAK_LOG,Items.OAK_LOG),
        STONE(Blocks.STONE,Items.COBBLESTONE);
        public final Block block;
        public final Item drop;
        Resource(Block block,Item drop){this.block=block;this.drop=drop;}
    }
    public record Cell(int index,BlockPos position,Resource resource){}
    private MunicipalOreYard(){}
    public static BlockPos stock(InfrastructurePlan.Facility f){
        var b=f.footprint();return new BlockPos(b.minX()+6,f.groundY()+1,b.minZ()+12);
    }
    public static BlockPos furnace(InfrastructurePlan.Facility f){
        var b=f.footprint();return new BlockPos(b.minX()+10,f.groundY()+1,b.minZ()+12);
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalOreSupplier())return List.of();
        var b=f.footprint();var result=new ArrayList<Cell>(CELL_COUNT);
        for(var resource:Resource.values())if(resource.ordinal()<4)for(int i=0;i<PER_KIND;i++){
            int row=resource.ordinal();
            result.add(new Cell(row*PER_KIND+i,new BlockPos(b.minX()+16+i,f.groundY()+1,b.minZ()+11+4*row),resource));
        }
        if(f.municipalOperatingSupplier()){
            for(int i=0;i<7;i++)result.add(new Cell(48+i,new BlockPos(b.minX()+16+i,f.groundY()+1,b.minZ()+27),Resource.OAK));
            for(int i=0;i<8;i++)result.add(new Cell(55+i,new BlockPos(b.minX()+20+i,f.groundY()+1,b.minZ()+25),Resource.STONE));
        }
        return List.copyOf(result);
    }
    public static Cell cell(InfrastructurePlan.Facility f,BlockPos p){
        if(!f.municipalOreSupplier()||p.getY()!=f.groundY()+1)return null;
        int x=p.getX()-f.footprint().minX()-16,z=p.getZ()-f.footprint().minZ()-11;
        if(f.municipalOperatingSupplier()){
            if(z==16&&x>=0&&x<7)return new Cell(48+x,p.immutable(),Resource.OAK);
            if(z==14&&x>=4&&x<12)return new Cell(55+x-4,p.immutable(),Resource.STONE);
        }
        if(x<0||x>=PER_KIND||z<0||z>12||z%4!=0)return null;
        var resource=Resource.values()[z/4];
        return new Cell(resource.ordinal()*PER_KIND+x,p.immutable(),resource);
    }
}
