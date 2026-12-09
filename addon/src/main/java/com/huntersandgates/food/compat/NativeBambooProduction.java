package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodBlockCheckpoint;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Original greenhouse bamboo. The established district layout is unchanged;
 * only explicit new-district founding may plant its two unused dirt cells.
 * Subsequent output requires native growth and removes an actual top stalk. */
public final class NativeBambooProduction {
    public static final String ITEM="minecraft:bamboo";
    public static final String ID=NativeCropCatalog.PREFIX+"minecraft/bamboo";
    private NativeBambooProduction(){}

    public static FoodCatalog.Recipe recipe(){
        return new FoodCatalog.Recipe(ID,Set.of(FoodEconomy.BusinessKind.GREENHOUSE),Map.of(ITEM,1),Map.of(ITEM,2),
                2000,FoodEconomy.WorkerRole.FARMER,0,0);
    }

    /** Catalog entries grant neither plants nor stock. Existing saved item
     * metadata remains authoritative when this recipe is discovered later. */
    public static void apply(FoodEconomy economy){
        if(economy.food(ITEM)==null)economy.registerFood(new FoodCatalog.Food(ITEM,"Bamboo",0,2,false,false));
        economy.registerRecipe(recipe());
    }

    public static List<BlockPos> plots(FoodDistrictPlan.Site site){
        return site!=null&&site.kind().equals("GREENHOUSE")
                ?List.of(site.floorOrigin().offset(14,1,8),site.floorOrigin().offset(14,1,11)):List.of();
    }

    /** Called inside the original one-time cropAssignments founding guard.
     * Four working inputs plus one seed for each viable real plot are the
     * complete finite founding allocation. No old district is upgraded by a
     * catalog reload, and an existing block is never replaced. */
    public static Map<Long,String> commission(ServerLevel level,FoodDistrictPlan.Site site,FoodEconomy economy){
        requireThread(level);
        var eligible=plots(site).stream().filter(plot->plantable(level,plot)).toList();
        var business=site==null?null:economy.business(site.id());
        if(eligible.isEmpty()||business==null||business.kind()!=FoodEconomy.BusinessKind.GREENHOUSE
                ||economy.food(ITEM)==null||!economy.importStock(site.id(),ITEM,4+eligible.size()))return Map.of();
        var planted=new LinkedHashMap<Long,String>();
        for(var plot:eligible){
            if(!plantable(level,plot)||!economy.exportStock(site.id(),ITEM,1))continue;
            if(level.setBlock(plot,Blocks.BAMBOO_SAPLING.defaultBlockState(),Block.UPDATE_ALL))planted.put(plot.asLong(),ID);
            else if(!economy.importStock(site.id(),ITEM,1))throw new IllegalStateException("Reserved bamboo seed refund lost its original capacity");
        }
        return Map.copyOf(planted);
    }

    private static boolean plantable(ServerLevel level,BlockPos plot){
        return level.hasChunkAt(plot)&&!level.isOutsideBuildHeight(plot.above(2))
                &&level.getWorldBorder().isWithinBounds(plot)
                &&(level.getBlockState(plot.below()).is(Blocks.DIRT)||level.getBlockState(plot.below()).is(Blocks.GRASS_BLOCK))
                &&level.isEmptyBlock(plot)&&level.isEmptyBlock(plot.above())&&level.isEmptyBlock(plot.above(2))
                &&Blocks.BAMBOO_SAPLING.defaultBlockState().canSurvive(level,plot);
    }

    /** The original Food job already owns its one working-input reservation.
     * Its two-unit output returns that input and credits only one observed
     * native drop. Removing the highest stalk preserves the renewable root;
     * no forced growth, dropped duplicate item or offscreen harvest occurs. */
    public static boolean harvest(ServerLevel level,FoodDistrictPlan.Site site,Collection<BlockPos> assigned,FoodCatalog.Recipe recipe){
        requireThread(level);
        var allowed=plots(site);
        if(!recipe().equals(recipe)||assigned==null||assigned.isEmpty()||assigned.size()>allowed.size()
                ||!allowed.containsAll(assigned))return false;
        for(var root:assigned){
            if(!level.hasChunkAt(root)||!level.getWorldBorder().isWithinBounds(root)
                    ||!level.getBlockState(root).is(Blocks.BAMBOO))continue;
            BlockPos top=root;
            for(int height=1;height<16;height++){
                var next=root.above(height);
                if(level.isOutsideBuildHeight(next)||!level.getBlockState(next).is(Blocks.BAMBOO))break;
                top=next;
            }
            if(top.equals(root)||level.getBlockState(top.above()).is(Blocks.BAMBOO))continue;
            var state=level.getBlockState(top);var drops=Block.getDrops(state,level,top,null);
            if(drops.isEmpty()||drops.stream().anyMatch(stack->!stack.is(Items.BAMBOO)||!NativeFoodCatalog.acceptsCommodity(stack))
                    ||drops.stream().mapToInt(stack->stack.getCount()).sum()!=1)continue;
            var changed=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            changed.put(top,Blocks.AIR.defaultBlockState());changed.put(root,level.getBlockState(root));
            changed.put(top.below(),level.getBlockState(top.below()));
            if(!FoodBlockCheckpoint.available(level,changed.keySet())
                    ||!level.setBlock(top,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL))return false;
            // Native neighbor updates may change the retained stalk's leaves.
            changed.put(root,level.getBlockState(root));changed.put(top.below(),level.getBlockState(top.below()));
            return FoodBlockCheckpoint.blocks(level,changed);
        }
        return false;
    }

    private static void requireThread(ServerLevel level){
        if(level==null||!level.getServer().isSameThread())throw new IllegalStateException("Native bamboo production requires the original server thread");
    }
}
