package com.huntersandgates.test;

import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.compat.NativeRiceFarm;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The native two-block rice plant is deliberately outside the generic single-block crop bridge. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodRiceGameTests {
    private static final String BATCH="huntersgates_food_rice";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void nativeRiceIsOptionalAndRegistrationNeverCreatesSeeds(GameTestHelper helper){
        var e=new FoodEconomy();boolean available=NativeRiceFarm.apply(helper.getLevel(),e);
        helper.assertTrue(available==NativeFoodCatalog.installed().ready("farmersdelight"),
                "Rice is registered only for the verified native Farmer's Delight build");
        if(available){
            helper.assertTrue(e.food(NativeRiceFarm.RICE)!=null&&e.food(NativeRiceFarm.PANICLE)!=null,
                    "Both registered native rice identities exist");
            var recipe=e.recipes().stream().filter(r->r.id().equals(NativeRiceFarm.RECIPE_ID)).findFirst().orElseThrow();
            helper.assertTrue(recipe.inputs().getOrDefault(NativeRiceFarm.RICE,0)==2
                    &&recipe.outputs().getOrDefault(NativeRiceFarm.RICE,0)==2&&recipe.outputs().getOrDefault(NativeRiceFarm.PANICLE,0)==2,
                    "Two owned replacement seeds fund two native lower/top harvests");
            helper.assertTrue(e.totalCommodity(NativeRiceFarm.RICE)==0&&e.productions()==0,
                    "Recipe discovery grants no rice, seeds or harvest work");
        }else helper.assertTrue(e.recipes().stream().noneMatch(r->r.id().equals(NativeRiceFarm.RECIPE_ID)),
                "Missing optional rice never falls back to a fabricated crop");
        helper.succeed();
    }

    @GameTest(template="food_site",batch=BATCH,timeoutTicks=100)
    public static void ricePlantingDebitsARealSeedAndCannotReplaceOccupiedOrDryBeds(GameTestHelper helper){
        var e=farm(helper);if(!NativeRiceFarm.apply(helper.getLevel(),e)){helper.succeed();return;}
        var level=helper.getLevel();var bed=helper.absolutePos(new BlockPos(3,2,3));
        level.setBlock(bed.below(),Blocks.DIRT.defaultBlockState(),Block.UPDATE_CLIENTS);
        level.setBlock(bed,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);
        level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        helper.assertTrue(!NativeRiceFarm.plant(level,bed,e,"paddy"),"An empty seed store cannot plant even a valid native water bed");
        e.importStock("paddy",NativeRiceFarm.RICE,3);
        level.setBlock(bed.above(),Blocks.STONE.defaultBlockState(),Block.UPDATE_CLIENTS);
        helper.assertTrue(!NativeRiceFarm.plant(level,bed,e,"paddy")&&e.business("paddy").stock().get(NativeRiceFarm.RICE)==3,
                "A blocked upper plant space neither overwrites the block nor charges a seed");
        level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        level.setBlock(bed,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        helper.assertTrue(!NativeRiceFarm.plant(level,bed,e,"paddy"),"Native rice cannot be planted into a dry bed");
        level.setBlock(bed,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);
        helper.assertTrue(NativeRiceFarm.plant(level,bed,e,"paddy")&&e.business("paddy").stock().get(NativeRiceFarm.RICE)==2,
                "The valid paddy receives a real native young rice block and consumes one finite owned seed");
        helper.assertTrue(!NativeRiceFarm.plant(level,bed,e,"paddy")&&e.business("paddy").stock().get(NativeRiceFarm.RICE)==2,
                "Repeated commissioning cannot overwrite a living plant or issue another seed");
        level.setBlock(bed,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);helper.succeed();
    }

    @GameTest(template="food_site",batch=BATCH,timeoutTicks=120)
    public static void matureTwoBlockRiceHarvestHasOneNativeAndLedgerOwner(GameTestHelper helper){
        var e=farm(helper);if(!NativeRiceFarm.apply(helper.getLevel(),e)){helper.succeed();return;}
        var level=helper.getLevel();var beds=List.of(helper.absolutePos(new BlockPos(3,2,3)),helper.absolutePos(new BlockPos(8,2,3)));
        e.importStock("paddy",NativeRiceFarm.RICE,6);
        for(BlockPos bed:beds){
            level.setBlock(bed.below(),Blocks.DIRT.defaultBlockState(),Block.UPDATE_CLIENTS);
            level.setBlock(bed,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);
            level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
            helper.assertTrue(NativeRiceFarm.plant(level,bed,e,"paddy"),"Each native lower rice plant consumes its own founding seed");
        }
        UUID worker=UUID.randomUUID();e.addCitizen(worker,"Rice farmer",FoodEconomy.CitizenKind.CIVILIAN,
                new FoodEconomy.Position(level.dimension().location().toString(),beds.getFirst().getX(),beds.getFirst().getY(),beds.getFirst().getZ()),20);
        e.assignWorker(worker,"paddy",FoodEconomy.WorkerRole.FARMER,0,0);
        FoodEconomy.WorkGate gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return false;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return true;}
            public boolean customerPresent(UUID id,String business){return true;}
            public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){return NativeRiceFarm.harvest(level,beds,recipe);}
        };
        e.tick(0,128,gate);e.tick(3600,128,gate);
        helper.assertTrue(e.productions()==0&&e.business("paddy").activeJobs()==1,
                "Elapsed simulation time cannot fabricate panicles from young native rice");
        // Invoke the native rice growth implementation to prepare a mature fixture, rather than replacing its registry states.
        for(BlockPos bed:beds)for(int step=0;step<16;step++){
            var lower=level.getBlockState(bed);var upper=level.getBlockState(bed.above());
            if(upper.getBlock() instanceof CropBlock crop&&crop.isMaxAge(upper))break;
            if(lower.getBlock() instanceof BonemealableBlock rice)rice.performBonemeal(level,level.random,bed,lower);
        }
        var box=new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(beds.getFirst()),
                net.minecraft.world.phys.Vec3.atLowerCornerOf(beds.getLast().above())).inflate(2);
        int dropsBefore=level.getEntitiesOfClass(ItemEntity.class,box).size();
        e.tick(3700,128,gate);
        helper.assertTrue(e.productions()==1&&e.business("paddy").stock().getOrDefault(NativeRiceFarm.PANICLE,0)==2,
                "Two mature native lower/upper plants produce the exact two recorded native panicles");
        for(BlockPos bed:beds)helper.assertTrue(level.getBlockState(bed).getValue(BlockStateProperties.AGE_3)==0&&level.isEmptyBlock(bed.above()),
                "The paid seeds replant young native lower plants and remove both harvested upper blocks");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,box).size()==dropsBefore,
                "The same native rice harvest is not also spawned as collectible world item entities");
        helper.assertTrue(!NativeRiceFarm.harvest(level,beds,NativeRiceFarm.recipe()),"Harvest replay cannot collect the same young plants again");
        var loaded=FoodEconomy.fromJson(e.toJson());loaded.tick(7400,128,gate);
        helper.assertTrue(loaded.productions()==1,"Reloading paid reservations cannot bypass real rice regrowth");
        for(BlockPos bed:beds){level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);level.setBlock(bed,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);}
        helper.succeed();
    }
    private static FoodEconomy farm(GameTestHelper helper){
        var e=new FoodEconomy();var pos=helper.absolutePos(new BlockPos(3,2,3));
        e.addBusiness("paddy",FoodEconomy.BusinessKind.FARM,"Paddy",new FoodEconomy.Position(helper.getLevel().dimension().location().toString(),
                pos.getX(),pos.getY(),pos.getZ()),1000,256,0);return e;
    }
}
