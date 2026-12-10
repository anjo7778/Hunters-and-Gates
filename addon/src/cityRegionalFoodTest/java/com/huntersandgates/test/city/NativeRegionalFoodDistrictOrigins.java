package com.huntersandgates.test.city;

import com.huntersandgates.food.FoodSavedData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** The same original unrotated district translations for metadata and physical
 * admission. No block, owner, query budget or placement approval is supplied. */
final class NativeRegionalFoodDistrictOrigins {
    private record Dimensions(int maxX,BlockPos warehouseDock){}
    private static final Dimensions DIMENSIONS=dimensions();
    private NativeRegionalFoodDistrictOrigins(){}
    private static Dimensions dimensions(){
        var template=FoodSavedData.createPlan("regional_native",BlockPos.ZERO);
        var warehouse=template.sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
        int maxX=template.placements().stream().mapToInt(p->p.position().getX()).max().orElseThrow();
        return new Dimensions(maxX,warehouse.loadingDock());
    }
    static List<BlockPos> all(BlockPos service){
        int x=service.getX(),z=service.getZ(),y=service.getY();
        var result=new ArrayList<BlockPos>();
        for(int raise:new int[]{1,2}){
            result.add(new BlockPos(x+22,y+raise,z-DIMENSIONS.warehouseDock().getZ()));
            result.add(new BlockPos(x-DIMENSIONS.maxX()-20,y+raise,z-DIMENSIONS.warehouseDock().getZ()));
            result.add(new BlockPos(x-DIMENSIONS.warehouseDock().getX(),y+raise,z+22));
        }
        return List.copyOf(result);
    }
    /** Height does not change horizontal metadata coverage. Physical admission
     * still evaluates both original heights and all original preflight gates. */
    static List<BlockPos> horizontal(BlockPos service){return all(service).subList(0,3);}
}
