package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Farmer's Delight 1.3.4's waterlogged lower rice and native upper panicles. The pinned native loot
 * returns one rice from the lower plant and one panicle from a mature upper plant with an empty tool.
 * Both halves are harvested into the ledger and the already-paid seed replants the young lower half.
 * No upstream class is linked, and missing or incompatible registrations disable this adapter.
 */
public final class NativeRiceFarm {
    public static final String RECIPE_ID="huntersgates:native_crop/farmersdelight/rice_paddy";
    public static final String RICE="farmersdelight:rice";
    public static final String PANICLE="farmersdelight:rice_panicle";
    private static final ResourceLocation LOWER=ResourceLocation.parse(RICE);
    private static final ResourceLocation UPPER=ResourceLocation.parse("farmersdelight:rice_panicles");
    private NativeRiceFarm(){}

    public record Plants(BlockState young,BlockState lowerMature,BlockState upperMature){}
    public static Optional<Plants> plants(){
        if(!NativeFoodCatalog.installed().ready("farmersdelight")||!BuiltInRegistries.BLOCK.containsKey(LOWER)
                ||!BuiltInRegistries.BLOCK.containsKey(UPPER)||!BuiltInRegistries.ITEM.containsKey(LOWER)
                ||!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(PANICLE)))return Optional.empty();
        BlockState lower=BuiltInRegistries.BLOCK.get(LOWER).defaultBlockState();
        Block upper=BuiltInRegistries.BLOCK.get(UPPER);
        if(!lower.hasProperty(BlockStateProperties.AGE_3)||!(upper instanceof CropBlock crop)||crop.getMaxAge()!=3)return Optional.empty();
        BlockState young=lower.setValue(BlockStateProperties.AGE_3,0);
        if(!young.getFluidState().is(FluidTags.WATER)||young.getFluidState().getAmount()!=8)return Optional.empty();
        return Optional.of(new Plants(young,lower.setValue(BlockStateProperties.AGE_3,3),crop.getStateForAge(3)));
    }
    public static FoodCatalog.Recipe recipe(){
        return new FoodCatalog.Recipe(RECIPE_ID,Set.of(FoodEconomy.BusinessKind.FARM,FoodEconomy.BusinessKind.GREENHOUSE,
                FoodEconomy.BusinessKind.AGRICULTURAL_CENTER),Map.of(RICE,2),Map.of(RICE,2,PANICLE,2),
                3600,FoodEconomy.WorkerRole.FARMER,0,0);
    }
    /** Registration is read-only with respect to all world stocks and crops. */
    public static boolean apply(ServerLevel level,FoodEconomy economy){
        requireThread(level);if(plants().isEmpty())return false;
        for(String id:List.of(RICE,PANICLE))if(economy.food(id)==null){
            ItemStack stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
            economy.registerFood(new FoodCatalog.Food(id,stack.getHoverName().getString(),0,2,false,false));
        }
        economy.registerRecipe(recipe());return true;
    }

    /** Requires an existing source-water bed and one owned seed; never grants or replaces a crop. */
    public static boolean plant(ServerLevel level,BlockPos bed,FoodEconomy economy,String businessId){
        requireThread(level);var definition=plants().orElse(null);
        if(definition==null||!level.hasChunkAt(bed)||!level.hasChunkAt(bed.above())||economy.business(businessId)==null||economy.food(RICE)==null
                ||!level.getBlockState(bed).is(Blocks.WATER)||level.getFluidState(bed).getAmount()!=8
                ||!level.isEmptyBlock(bed.above())||!definition.young().canSurvive(level,bed))return false;
        BlockState original=level.getBlockState(bed);
        if(!economy.exportStock(businessId,RICE,1))return false;
        if(level.setBlock(bed,definition.young(),Block.UPDATE_ALL))return true;
        level.setBlock(bed,original,Block.UPDATE_ALL);
        if(!economy.importStock(businessId,RICE,1))throw new IllegalStateException("Rice seed refund lost reserved stock space");
        return false;
    }

    /** Called only for a completed recipe whose two replacement seeds already belong to the job. */
    public static boolean harvest(ServerLevel level,Collection<BlockPos> beds,FoodCatalog.Recipe recipe){
        requireThread(level);var definition=plants().orElse(null);
        if(definition==null||!recipe().equals(recipe))return false;
        var selected=new ArrayList<BlockPos>();
        var originals=new LinkedHashMap<BlockPos,BlockState>();
        var output=new LinkedHashMap<String,Integer>();
        for(BlockPos bed:beds.stream().distinct().sorted().toList()){
            if(!level.hasChunkAt(bed)||!level.hasChunkAt(bed.above()))continue;
            BlockState lower=level.getBlockState(bed),upper=level.getBlockState(bed.above());
            if(!lower.is(definition.young().getBlock())||!lower.hasProperty(BlockStateProperties.AGE_3)
                    ||lower.getValue(BlockStateProperties.AGE_3)!=3||!upper.is(definition.upperMature().getBlock())
                    ||!(upper.getBlock() instanceof CropBlock crop)||!crop.isMaxAge(upper)
                    ||!lower.canSurvive(level,bed)||!upper.canSurvive(level,bed.above()))continue;
            var actual=new LinkedHashMap<String,Integer>();
            if(!collectDrops(actual,Block.getDrops(lower,level,bed,null))
                    ||!collectDrops(actual,Block.getDrops(upper,level,bed.above(),null)))return false;
            // Preserve the native result exactly. Datapack-modified yields require an explicit new adapter.
            if(!actual.equals(Map.of(RICE,1,PANICLE,1)))return false;
            if(level.getBlockState(bed)!=lower||level.getBlockState(bed.above())!=upper)return false;
            selected.add(bed.immutable());originals.put(bed.immutable(),lower);originals.put(bed.above().immutable(),upper);
            actual.forEach((id,count)->output.merge(id,count,Math::addExact));if(selected.size()==2)break;
        }
        if(selected.size()!=2||!output.equals(recipe.outputs()))return false;
        for(var original:originals.entrySet())if(level.getBlockState(original.getKey())!=original.getValue())return false;
        for(BlockPos bed:selected){
            // Flag 2 avoids a second vanilla break/drop path. The paid young lower block keeps source water.
            if(!level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS)
                    ||!level.setBlock(bed,definition.young(),Block.UPDATE_CLIENTS)){
                originals.forEach((pos,state)->level.setBlock(pos,state,Block.UPDATE_CLIENTS));return false;
            }
        }
        return true;
    }
    private static boolean collectDrops(Map<String,Integer> into,List<ItemStack> drops){
        for(ItemStack drop:drops){
            if(drop.isEmpty())continue;
            if(!ItemStack.isSameItemSameComponents(drop,drop.getItem().getDefaultInstance()))return false;
            String id=BuiltInRegistries.ITEM.getKey(drop.getItem()).toString();
            if(!id.equals(RICE)&&!id.equals(PANICLE))return false;
            into.merge(id,drop.getCount(),Math::addExact);
        }
        return true;
    }
    private static void requireThread(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Native rice farming must run on the server thread");
    }
}
