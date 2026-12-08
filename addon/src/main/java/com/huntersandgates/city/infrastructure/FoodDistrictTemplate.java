package com.huntersandgates.city.infrastructure;

import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.world.FoodDistrictPlan;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Immutable original food geometry on the existing native FEATURES writer.
 * No stock, worker, recipe settlement or food ledger is created by worldgen. */
public final class FoodDistrictTemplate {
    private record Template(FoodDistrictPlan plan,Map<Long,BlockState> blocks){}
    private static final Map<InfrastructurePlan.Facility,Template> CACHE=new WeakHashMap<>();
    private FoodDistrictTemplate(){}
    public static BlockPos origin(InfrastructurePlan.Facility f){
        if(!f.foodDistrict())throw new IllegalArgumentException("Not a reserved food district");
        return new BlockPos(f.footprint().minX()+3,f.groundY(),f.footprint().minZ()+5);
    }
    private static synchronized Template template(InfrastructurePlan.Facility f){
        return CACHE.computeIfAbsent(f,key->{
            var plan=FoodSavedData.createPlan(FoodDistrictReservations.districtId(f.site()),origin(f),FoodSavedData.PERIMETER_LOGISTICS_LAYOUT);
            var blocks=new java.util.HashMap<Long,BlockState>();
            for(var p:plan.placements()){
                if(!f.footprint().contains(p.position().getX(),p.position().getZ())||p.position().getY()<f.minimumY()||p.position().getY()>f.maximumY())
                    throw new IllegalStateException("Food template escaped its original reservation: "+p.position()+" in "+f.footprint());
                blocks.put(p.position().asLong(),p.state());
            }
            return new Template(plan,Map.copyOf(blocks));
        });
    }
    public static FoodDistrictPlan plan(InfrastructurePlan.Facility f){return template(f).plan();}
    static BlockState block(InfrastructurePlan.Facility f,int x,int y,int z){
        var state=template(f).blocks().get(BlockPos.asLong(x,y,z));
        if(state!=null)return state;
        return y<f.groundY()?Blocks.SMOOTH_STONE.defaultBlockState():y==f.groundY()?Blocks.GRASS_BLOCK.defaultBlockState():Blocks.AIR.defaultBlockState();
    }
}
