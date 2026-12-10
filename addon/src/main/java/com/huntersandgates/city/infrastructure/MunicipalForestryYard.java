package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Fresh-only asset capability. No existing template is reinterpreted.
 * One original native oak sapling is a declared commissioning seed; all later
 * planting must consume actual source stock and native growth remains native.
 * Existing stock/furnace/finite ore/reservoir cells keep their coordinates.
 * The open yard and actual stair gantry allow ordinary worker navigation;
 * real native reachability and tree-growth qualification are still required. */
public final class MunicipalForestryYard {
    public static final String SUPPLIER_POLICY="modern_furnished_v14_resource_yard_supplier";
    public static final int RADIUS=6,HEIGHT=20;
    private MunicipalForestryYard(){}
    public static boolean enabled(InfrastructurePlan.Facility f){
        return f!=null&&f.kind()==FacilityKind.WORKSHOP&&SUPPLIER_POLICY.equals(f.templateId());
    }
    public static BlockPos bed(InfrastructurePlan.Facility f){
        var b=f.footprint();return new BlockPos(b.minX()+9,f.groundY()+1,b.minZ()+24);
    }
    public static AABB observationBounds(InfrastructurePlan.Facility f){
        if(!enabled(f))throw new IllegalArgumentException("Explicit fresh public forestry capability required");
        var p=bed(f);return new AABB(p.getX()-RADIUS,p.getY(),p.getZ()-RADIUS,p.getX()+RADIUS+1,p.getY()+HEIGHT+1,p.getZ()+RADIUS+1);
    }
    public static List<BlockPos> observedCells(InfrastructurePlan.Facility f){
        if(!enabled(f))return List.of();
        var result=new ArrayList<BlockPos>((2*RADIUS+1)*(2*RADIUS+1)*(HEIGHT+1));var p=bed(f);
        for(int y=0;y<=HEIGHT;y++)for(int z=-RADIUS;z<=RADIUS;z++)for(int x=-RADIUS;x<=RADIUS;x++)result.add(p.offset(x,y,z));
        return List.copyOf(result);
    }
    /** Return null outside this explicitly versioned module. The enclosing
     * template retains authority for all other actual building cells. */
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!enabled(f))return null;
        // Keep the original rear smithing table/anvil/crafting bench/blast
        // furnace and secondary storage at their exact original coordinates.
        // The open module must never erase the production chain it supplies.
        if(z>=f.footprint().depth()-5&&h>=1&&h<=3)return null;
        if(x==9&&z==24){
            if(h==0)return Blocks.DIRT.defaultBlockState();
            if(h==1)return Blocks.OAK_SAPLING.defaultBlockState();
        }
        // Real continuously rising native stairs, with actual head clearance.
        if(x==4&&z>=17&&z<=27){
            int rise=z-16;
            if(h==rise)return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
            if(h>rise&&h<=rise+3)return Blocks.AIR.defaultBlockState();
        }
        // A connected real perimeter gantry gives ordinary native walking
        // access to both sides of higher branches. Its cells are never tree
        // receipts and native growth remains free to refuse an obstruction.
        if(h==11&&((x==3||x==15)&&z>=18&&z<=30||(z==18||z==30)&&x>=3&&x<=15))return Blocks.SMOOTH_STONE.defaultBlockState();
        // A small physical upper working platform; no logical height/arrival.
        if(x>=4&&x<=6&&z>=25&&z<=27&&h==11)return Blocks.SMOOTH_STONE.defaultBlockState();
        if(x>=3&&x<=15&&z>=18&&z<=30&&h>=1&&h<=HEIGHT+1)return Blocks.AIR.defaultBlockState();
        return null;
    }
}
