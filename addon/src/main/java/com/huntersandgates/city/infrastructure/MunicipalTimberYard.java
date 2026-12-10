package com.huntersandgates.city.infrastructure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Fresh-only native oak courtyards in the original supermarket and versioned regional reserves.
 * Its transparent cap admits light but limits oversized native tree features.
 * The template never authors logs or leaf loot. */
public final class MunicipalTimberYard {
    private MunicipalTimberYard(){}
    public static final int MIN_X=18, MAX_X=28, MIN_Z=6, MAX_Z=16, CAP=8;
    public static BlockPos root(InfrastructurePlan.Facility f){
        return new BlockPos(f.footprint().minX()+23,f.groundY()+1,f.footprint().minZ()+11);
    }
    public static BlockPos stock(InfrastructurePlan.Facility f){
        return new BlockPos(f.footprint().minX()+4,f.groundY()+1,f.footprint().maxZ()-3);
    }
    public static boolean supports(InfrastructurePlan.Facility f){return f.municipalTimberSupplier()||f.regionalForestry();}
    /** Only the dedicated growing volume is a resource, never a park,
     * decorative timber, nearby player block or greenhouse glass. */
    public static boolean plantCell(InfrastructurePlan.Facility f,BlockPos p){
        if(!supports(f))return false;
        int x=p.getX()-f.footprint().minX(),z=p.getZ()-f.footprint().minZ(),h=p.getY()-f.groundY();
        return x>MIN_X&&x<MAX_X&&z>MIN_Z&&z<MAX_Z&&h>=1&&h<CAP;
    }
    public static boolean resource(InfrastructurePlan.Facility f,BlockPos p,BlockState actual){
        return plantCell(f,p)&&(actual.is(Blocks.OAK_LOG)||actual.is(Blocks.OAK_LEAVES)||actual.is(Blocks.OAK_SAPLING));
    }
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!supports(f)||x<MIN_X||x>MAX_X||z<MIN_Z||z>MAX_Z||h<0)return null;
        // A regional government building has an upper floor. Keep its
        // dedicated greenhouse open above the transparent cap for daylight.
        if(h>CAP)return f.regionalForestry()?Blocks.AIR.defaultBlockState():null;
        boolean root=x==23&&z==11;
        if(h==0)return root?Blocks.DIRT.defaultBlockState():null;
        if(h==CAP||h>=5&&(x==MIN_X||x==MAX_X||z==MIN_Z||z==MAX_Z))
            return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        return root&&h==1?Blocks.OAK_SAPLING.defaultBlockState():Blocks.AIR.defaultBlockState();
    }
}
