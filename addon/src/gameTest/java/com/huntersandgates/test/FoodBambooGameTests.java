package com.huntersandgates.test;

import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.compat.NativeBambooProduction;
import com.huntersandgates.food.compat.NativeCropCatalog;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.compat.NativeRiceFarm;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodBlockCheckpoint;
import com.huntersandgates.food.world.FoodProductionSites;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native producer/recipe evidence. Full normal district commissioning and
 * actual intercity navigation are exercised by their own native fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodBambooGameTests {
    private static final String BATCH="huntersgates_food_bamboo";
    private static final String STICK="minecraft:stick";
    private FoodBambooGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void regionalSticksUseTheNativeBambooRecipeAndPreserveSavedCommodityIdentity(GameTestHelper helper){
        var level=helper.getLevel();
        var holder=level.getRecipeManager().byKey(ResourceLocation.parse("minecraft:stick_from_bamboo_item")).orElseThrow();
        helper.assertTrue(holder.value() instanceof CraftingRecipe,"Construction sticks use the original native workbench recipe");
        var recipe=(CraftingRecipe)holder.value();
        var input=CraftingInput.of(1,2,List.of(new ItemStack(Items.BAMBOO),new ItemStack(Items.BAMBOO)));
        helper.assertTrue(recipe.matches(input,level),"Two actual bamboo in the native arrangement match the original recipe");
        var output=recipe.assemble(input,level.registryAccess());
        helper.assertTrue(output.is(Items.STICK)&&output.getCount()==1
                        &&recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
                "The exact two-input, one-stick native yield has no fabricated remainder");
        helper.assertTrue(!recipe.matches(CraftingInput.of(1,1,List.of(new ItemStack(Items.BAMBOO))),level),
                "One bamboo cannot produce a stick");
        var inspection=NativeFoodCatalog.scan(level);
        var plan=inspection.recipes().stream().filter(value->value.id().equals(holder.id().toString())).findFirst().orElseThrow();
        helper.assertTrue(plan.inputs().equals(Map.of(NativeBambooProduction.ITEM,2))&&plan.outputs().equals(Map.of(STICK,1))
                        &&plan.businesses().equals(Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY))
                        &&plan.role()==FoodEconomy.WorkerRole.PROCESSOR&&NativeFoodCatalog.isCurrentNativePlan(level,plan),
                "The factory processor keeps the exact currently loaded native plan");
        var proof=NativeFoodCatalog.supplyProof(level,inspection).reachable().get(STICK);
        helper.assertTrue(proof!=null&&proof.recipes().contains("minecraft:stick_from_bamboo_item")
                        &&proof.sources().contains("physical district production: minecraft:bamboo"),
                "The construction commodity traces to actual original greenhouse bamboo growth");
        var economy=new FoodEconomy();
        var savedBamboo=new FoodCatalog.Food(NativeBambooProduction.ITEM,"Existing bamboo",0,7,false,false);
        var savedStick=new FoodCatalog.Food(STICK,"Existing construction sticks",0,4,false,false);
        economy.registerFood(savedBamboo);economy.registerFood(savedStick);
        NativeFoodCatalog.apply(level,economy);NativeBambooProduction.apply(economy);
        var reopened=FoodEconomy.fromJson(economy.toJson());
        helper.assertTrue(savedBamboo.equals(reopened.food(NativeBambooProduction.ITEM))&&savedStick.equals(reopened.food(STICK)),
                "Catalog discovery never changes an existing saved item identity or price");
        helper.assertTrue(economy.totalCommodity(NativeBambooProduction.ITEM)==0&&economy.totalCommodity(STICK)==0
                        &&economy.productions()==0,"Recipe registration creates no seeds, growth or finished construction stock");
        helper.succeed();
    }

    @GameTest(template="food_site",batch=BATCH,timeoutTicks=100)
    public static void foundingUsesOnlyUnusedOriginalSoilAndRetainsTheOneTimeGuardAfterReload(GameTestHelper helper)throws Exception{
        var plan=greenhouse(helper);place(helper,plan);var site=plan.sites().getFirst();
        var level=helper.getLevel();var saved=owner(helper,site);var plots=NativeBambooProduction.plots(site);
        var cane=caneStates(helper,site);
        level.setBlock(plots.getFirst(),Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        // Grass can spread to the original dirt while the normal district
        // construction queue finishes. Native survival is still required.
        level.setBlock(plots.getLast().below(),Blocks.GRASS_BLOCK.defaultBlockState(),Block.UPDATE_ALL);
        helper.assertTrue(Blocks.BAMBOO_SAPLING.defaultBlockState().canSurvive(level,plots.getLast()),
                "The native bamboo sapling accepts actual grass on its original unused greenhouse soil");
        found(helper,saved,site);
        helper.assertTrue(level.getBlockState(plots.getFirst()).is(Blocks.STONE)
                        &&level.getBlockState(plots.getLast()).is(Blocks.BAMBOO_SAPLING),
                "Explicit founding preserves an occupied plot and plants its original unused soil even after natural grass spread");
        helper.assertTrue(saved.economy().business(site.id()).stock().getOrDefault(NativeBambooProduction.ITEM,0)==4,
                "Five finite founding bamboo pay for one real plant and retain exactly four working inputs");
        var tag=saved.save(new CompoundTag(),level.registryAccess());
        var assignments=tag.getList("crop_assignments",Tag.TAG_COMPOUND).stream().map(value->(CompoundTag)value)
                .filter(value->NativeBambooProduction.ID.equals(value.getString("recipe"))).toList();
        helper.assertTrue(assignments.size()==1&&assignments.getFirst().getLong("plot")==plots.getLast().asLong(),
                "Only actual successful planting is persisted in the original crop assignment owner");
        var reopened=FoodSavedData.load(tag,level.registryAccess());
        helper.assertTrue(reopened.healthy(),"Original schema-one crop assignments accept the exact new native crop identity");
        level.setBlock(plots.getFirst(),Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(plots.getLast(),Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
        var before=reopened.economy().toJson();found(helper,reopened,site);
        helper.assertTrue(before.equals(reopened.economy().toJson())&&plots.stream().allMatch(level::isEmptyBlock),
                "Reloading or later field damage cannot issue another founding grant or retroactively plant old sites");
        helper.assertTrue(cane.entrySet().stream().allMatch(row->level.getBlockState(row.getKey()).equals(row.getValue())),
                "Original native sugar cane cells remain unchanged");
        helper.assertTrue(plan.fingerprint().equals(greenhouse(helper).fingerprint()),
                "Bamboo founding does not change the original saved district plan or fingerprint");
        helper.succeed();
    }

    @GameTest(template="food_site",batch=BATCH,timeoutTicks=120)
    public static void nativeGrowthAndRegrowthAreRequiredForEachOriginalLedgerHarvest(GameTestHelper helper)throws Exception{
        var plan=greenhouse(helper);place(helper,plan);var site=plan.sites().getFirst();
        var level=helper.getLevel();var saved=owner(helper,site);var economy=saved.economy();
        var planted=NativeBambooProduction.commission(level,site,economy);
        var plots=planted.keySet().stream().map(BlockPos::of).sorted(java.util.Comparator.comparingLong(BlockPos::asLong)).toList();
        helper.assertTrue(plots.size()==2,"Both original unused dirt cells receive finite native bamboo saplings");
        var cane=caneStates(helper,site);UUID farmer=UUID.randomUUID();
        economy.addCitizen(farmer,"Original bamboo farmer",FoodEconomy.CitizenKind.CIVILIAN,position(helper,site.production()),30);
        economy.assignWorker(farmer,site.id(),FoodEconomy.WorkerRole.FARMER,0,0);
        FoodEconomy.WorkGate gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
            public boolean customerPresent(UUID id,String business){return false;}
            public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){
                return NativeBambooProduction.harvest(level,site,plots,recipe);
            }
        };
        economy.tick(0,128,gate);economy.tick(2000,128,gate);
        helper.assertTrue(economy.productions()==0&&economy.business(site.id()).activeJobs()==1,
                "Elapsed job time cannot turn young native saplings into construction inventory");
        int pendingStock=economy.business(site.id()).stock().getOrDefault(NativeBambooProduction.ITEM,0);
        var fertilizer=new ItemStack(Items.BONE_MEAL,2);var root=plots.getFirst();
        helper.assertTrue(BoneMealItem.growCrop(fertilizer,level,root)&&fertilizer.getCount()==1
                        &&level.getBlockState(root).is(Blocks.BAMBOO)&&level.getBlockState(root.above()).is(Blocks.BAMBOO),
                "A real finite bone-meal item invokes native sapling growth rather than installing a mature test block");
        var chunk=new ChunkPos(root);var consumed=Map.of(root.above(),Blocks.AIR.defaultBlockState());
        helper.assertTrue(FoodBlockCheckpoint.blocks(level,Map.of(root.above(),level.getBlockState(root.above()))),
                "The native grown stalk is saved by its original chunk owner before the crash-cut reproduction");
        var grownPrimary=level.getChunkSource().chunkMap.read(chunk).get(10,java.util.concurrent.TimeUnit.SECONDS).orElseThrow();
        helper.assertTrue(!FoodBlockCheckpoint.matches(grownPrimary,chunk,consumed),
                "The pre-harvest primary actually contains the still-owned native stalk");
        boolean couldSave=level.noSave;
        try{
            level.noSave=true;
            helper.assertTrue(!NativeBambooProduction.harvest(level,site,plots,NativeBambooProduction.recipe())
                            &&level.getBlockState(root.above()).is(Blocks.BAMBOO),
                    "A disabled original chunk owner prevents both physical consumption and ledger authorization");
        }finally{level.noSave=couldSave;}
        int dropped=level.getEntitiesOfClass(ItemEntity.class,site.bounds()).size();
        economy.tick(2100,128,gate);
        helper.assertTrue(economy.productions()==1&&economy.business(site.id()).stock().getOrDefault(NativeBambooProduction.ITEM,0)==pendingStock+1
                        &&level.getBlockState(root).is(Blocks.BAMBOO)&&level.isEmptyBlock(root.above()),
                "One actually removed native top credits one net original ledger unit and retains its renewable root");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,site.bounds()).size()==dropped,
                "The same bamboo is not also spawned as a collectible dropped item");
        var harvestedPrimary=level.getChunkSource().chunkMap.read(chunk).get(10,java.util.concurrent.TimeUnit.SECONDS).orElseThrow();
        helper.assertTrue(FoodBlockCheckpoint.matches(harvestedPrimary,chunk,consumed),
                "Credited Food output requires the original persisted chunk to contain the consumed top, not the old stalk");
        var vanillaSections=harvestedPrimary.copy().getList("sections",Tag.TAG_COMPOUND);
        for(var value:vanillaSections){
            var section=(CompoundTag)value;int y=section.getInt("Y");
            helper.assertTrue(y>=Byte.MIN_VALUE&&y<=Byte.MAX_VALUE,"This bounded fixture can also express the original vanilla byte format");
            section.putByte("Y",(byte)y);
        }
        var vanillaPrimary=harvestedPrimary.copy();vanillaPrimary.put("sections",vanillaSections);
        helper.assertTrue(FoodBlockCheckpoint.matches(vanillaPrimary,chunk,consumed),
                "Vanilla byte section coordinates remain compatible with the exact original persisted block palette");
        var truncatedAlias=harvestedPrimary.copy();
        for(var value:truncatedAlias.getList("sections",Tag.TAG_COMPOUND)){
            var section=(CompoundTag)value;section.putInt("Y",section.getInt("Y")+256);
        }
        helper.assertTrue(!FoodBlockCheckpoint.matches(truncatedAlias,chunk,consumed),
                "A tall-world section cannot wrap through a byte and impersonate the actual consumed crop's section");
        var malformedY=harvestedPrimary.copy();
        ((CompoundTag)malformedY.getList("sections",Tag.TAG_COMPOUND).getFirst()).putFloat("Y",-4);
        helper.assertTrue(!FoodBlockCheckpoint.matches(malformedY,chunk,consumed),
                "Other numeric types are not one of the native persisted section formats");
        var wrongChunk=harvestedPrimary.copy();wrongChunk.putInt("xPos",chunk.x+1);
        helper.assertTrue(!FoodBlockCheckpoint.matches(wrongChunk,chunk,consumed),"A different saved chunk cannot prove crop consumption");
        var missingPalette=harvestedPrimary.copy();missingPalette.remove("sections");
        helper.assertTrue(!FoodBlockCheckpoint.matches(missingPalette,chunk,consumed),"Missing persisted block palettes cannot default to air");
        var duplicateSection=harvestedPrimary.copy();var sections=duplicateSection.getList("sections",Tag.TAG_COMPOUND);
        var target=sections.stream().map(value->(CompoundTag)value)
                .filter(section->section.getInt("Y")==Math.floorDiv(root.above().getY(),16)).findFirst().orElseThrow();
        sections.add(target.copy());
        helper.assertTrue(!FoodBlockCheckpoint.matches(duplicateSection,chunk,consumed),"Duplicate persisted sections are ambiguous consumption evidence");
        helper.assertTrue(!NativeBambooProduction.harvest(level,site,List.of(site.production()),NativeBambooProduction.recipe()),
                "An assignment outside the two exact original greenhouse plots cannot authorize a harvest");
        var reopened=FoodEconomy.fromJson(economy.toJson());reopened.tick(4100,128,gate);
        helper.assertTrue(reopened.productions()==1,"Reload and a second elapsed job still require actual native regrowth");
        helper.assertTrue(BoneMealItem.growCrop(fertilizer,level,root)&&fertilizer.isEmpty(),
                "The second observed native growth consumes the final finite fertilizer item");
        int before=height(helper,root);reopened.tick(4200,128,gate);
        helper.assertTrue(reopened.productions()==2&&height(helper,root)==before-1
                        &&reopened.business(site.id()).stock().getOrDefault(NativeBambooProduction.ITEM,0)==pendingStock+2,
                "The repeated job consumes one new real top stalk and credits only its exact new native drop");
        helper.assertTrue(cane.entrySet().stream().allMatch(row->level.getBlockState(row.getKey()).equals(row.getValue()))
                        &&level.getEntitiesOfClass(ItemEntity.class,site.bounds()).size()==dropped,
                "Repeated bamboo production preserves original cane and retains one inventory owner");
        helper.succeed();
    }

    @GameTest(template="food_site",batch=BATCH,timeoutTicks=100)
    public static void originalCaneContractAlsoSavesConsumedTopsBeforeAuthorizingPaperInputs(GameTestHelper helper)throws Exception{
        var plan=greenhouse(helper);place(helper,plan);var site=plan.sites().getFirst();var level=helper.getLevel();
        var recipe=FoodCatalog.recipes().stream().filter(value->value.id().equals("huntersgates:food_sugar_cane")).findFirst().orElseThrow();
        helper.assertTrue(recipe.inputs().equals(Map.of("minecraft:sugar_cane",1))&&recipe.outputs().equals(Map.of("minecraft:sugar_cane",3)),
                "The original one-working-input, two-new-stalk cane contract is unchanged");
        helper.assertTrue(!FoodProductionSites.commitProduction(level,site,recipe),"An original young cane field cannot produce paper inputs");
        var roots=site.cropPlots().stream().filter(pos->level.getBlockState(pos).is(Blocks.SUGAR_CANE)).limit(2).toList();
        helper.assertTrue(roots.size()==2,"The actual original greenhouse retains its native cane roots");
        for(var root:roots){
            // Prepare observed growth through native random-tick behavior;
            // production itself never advances or manufactures crop growth.
            for(int count=0;count<64&&!level.getBlockState(root.above()).is(Blocks.SUGAR_CANE);count++)
                level.getBlockState(root).randomTick(level,root,level.random);
            helper.assertTrue(level.getBlockState(root.above()).is(Blocks.SUGAR_CANE),"The real native cane block grew its own top");
        }
        helper.assertTrue(FoodProductionSites.commitProduction(level,site,recipe),"Both grown tops satisfy the exact original cane job");
        for(var root:roots){
            helper.assertTrue(level.getBlockState(root).is(Blocks.SUGAR_CANE)&&level.isEmptyBlock(root.above()),
                    "Cane harvesting retains each renewable root and removes only the two observed tops");
            var chunk=new ChunkPos(root);var disk=level.getChunkSource().chunkMap.read(chunk).get(10,java.util.concurrent.TimeUnit.SECONDS).orElseThrow();
            helper.assertTrue(FoodBlockCheckpoint.matches(disk,chunk,Map.of(root.above(),Blocks.AIR.defaultBlockState())),
                    "The original chunk primary has consumed the cane before its Food output can be credited");
        }
        helper.assertTrue(!FoodProductionSites.commitProduction(level,site,recipe)&&level.getEntitiesOfClass(ItemEntity.class,site.bounds()).isEmpty(),
                "Neither immediate replay nor a second item-entity owner can supply the same cane again");
        helper.succeed();
    }

    private static FoodDistrictPlan greenhouse(GameTestHelper helper){
        return FoodDistrictPlan.plan(helper.absolutePos(new BlockPos(5,8,6)),
                List.of(new FoodDistrictPlan.BusinessSpec("native-bamboo-greenhouse","GREENHOUSE","Original bamboo greenhouse")));
    }
    private static void place(GameTestHelper helper,FoodDistrictPlan plan){
        for(int cursor=0;cursor<plan.placements().size();){
            var progress=FoodDistrictBuilder.placeStep(helper.getLevel(),plan,cursor,512);
            helper.assertTrue(progress.pausedReason().isEmpty()&&progress.nextBlock()>cursor,"Original greenhouse placement must finish without hidden skips");
            cursor=progress.nextBlock();
        }
        helper.assertTrue(FoodDistrictBuilder.commissioningReady(helper.getLevel(),plan).allowed(),
                "The entire original greenhouse is physically present before crop founding");
    }
    private static FoodSavedData owner(GameTestHelper helper,FoodDistrictPlan.Site site){
        var saved=new FoodSavedData();var economy=saved.economy();
        NativeFoodCatalog.apply(helper.getLevel(),economy);NativeRiceFarm.apply(helper.getLevel(),economy);NativeBambooProduction.apply(economy);
        // Original founding also reads the server's optional crop sources. The detached
        // owner needs their real seed/product identities before any finite seed import.
        NativeCropCatalog.apply(helper.getLevel(),economy);
        economy.addBusiness(site.id(),FoodEconomy.BusinessKind.GREENHOUSE,site.name(),position(helper,site.counter()),1000,256,0);
        return saved;
    }
    private static FoodEconomy.Position position(GameTestHelper helper,BlockPos pos){
        return new FoodEconomy.Position(helper.getLevel().dimension().location().toString(),pos.getX(),pos.getY(),pos.getZ());
    }
    private static Map<BlockPos,net.minecraft.world.level.block.state.BlockState> caneStates(GameTestHelper helper,FoodDistrictPlan.Site site){
        var result=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var plot:site.cropPlots())if(helper.getLevel().getBlockState(plot).is(Blocks.SUGAR_CANE))
            result.put(plot,helper.getLevel().getBlockState(plot));
        helper.assertTrue(!result.isEmpty(),"The fixture keeps the original real sugar-cane source");return Map.copyOf(result);
    }
    private static int height(GameTestHelper helper,BlockPos root){
        int result=0;while(result<16&&helper.getLevel().getBlockState(root.above(result)).is(Blocks.BAMBOO))result++;return result;
    }
    private static void found(GameTestHelper helper,FoodSavedData saved,FoodDistrictPlan.Site site)throws Exception{
        var method=FoodRuntime.class.getDeclaredMethod("plantFounders",net.minecraft.server.MinecraftServer.class,
                FoodSavedData.class,net.minecraft.server.level.ServerLevel.class,FoodDistrictPlan.Site.class);
        method.setAccessible(true);method.invoke(null,helper.getLevel().getServer(),saved,helper.getLevel(),site);
    }
}
