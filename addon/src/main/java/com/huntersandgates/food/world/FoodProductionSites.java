package com.huntersandgates.food.world;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.FoodLivestockCustody;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Physical production counterpart. Each commit follows the economy's already-paid input reservation. */
public final class FoodProductionSites {
    private FoodProductionSites() {}

    /** Native growth, harvest and animal custody must be observed; input escrow alone is not their output. */
    public static boolean requiresPhysicalProduction(String kind, FoodCatalog.Recipe recipe) {
        return recipe.populationDelta() != 0 || recipe.id().startsWith("huntersgates:native_crop/")
                || switch (kind) {
                    case "FARM", "GREENHOUSE", "AGRICULTURAL_CENTER", "LIVESTOCK", "FISHERY" -> true;
                    default -> false;
                };
    }

    public static boolean ready(ServerLevel level, FoodDistrictPlan.Site site) {
        if (!FoodDistrictBuilder.ready(level, site) || !FoodDistrictBuilder.walkable(level, site.production())) return false;
        for(BlockPos riceBed:site.riceBeds())
            if(!level.getFluidState(riceBed).is(net.minecraft.tags.FluidTags.WATER)||!level.getFluidState(riceBed).isSource())return false;
        if (site.kind().equals("LIVESTOCK"))
            return !site.livestockPens().isEmpty() && site.livestockPens().stream().allMatch(p -> level.getBlockState(p.offset(0, 0, -3)).is(Blocks.OAK_FENCE_GATE));
        if (site.kind().equals("FISHERY"))
            return level.getBlockState(site.floorOrigin().offset(4, 0, 9)).is(Blocks.WATER)
                    && level.getBlockState(site.floorOrigin().offset(12, 0, 9)).is(Blocks.WATER);
        if (!site.cropPlots().isEmpty()) {
            // Missing plants require an explicit replant with the economy's seeds; no free restoration of player harvests.
            for (BlockPos plot : site.cropPlots()) {
                BlockState state = level.getBlockState(plot);
                if (state.isAir() && (site.optionalPlots().contains(plot)||site.coffeePlots().contains(plot))
                        && level.getBlockState(plot.below()).is(Blocks.FARMLAND)) continue;
                if (!(state.getBlock() instanceof CropBlock) && !state.is(Blocks.SUGAR_CANE) && !state.is(Blocks.COCOA)
                        && !state.is(Blocks.PUMPKIN_STEM) && !state.is(Blocks.ATTACHED_PUMPKIN_STEM)) return false;
            }
            return true;
        }
        return level.getBlockState(site.floorOrigin().offset(13, 1, 14)).is(Blocks.SMOKER)
                && level.getBlockState(site.floorOrigin().offset(14, 1, 14)).is(Blocks.CRAFTING_TABLE);
    }

    /** Return false without a world edit when native plants/animals cannot satisfy a completed job. */
    public static boolean commitProduction(ServerLevel level, FoodDistrictPlan.Site site, FoodCatalog.Recipe recipe) {
        return commitProduction(level,null,site,recipe);
    }
    public static boolean commitProduction(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,FoodCatalog.Recipe recipe){
        requireThread(level);
        if (!ready(level, site)) return false;
        if (recipe.id().equals("huntersgates:food_water_fill"))
            return site.kind().equals("FISHERY") && level.getFluidState(site.floorOrigin().offset(4, 0, 9)).isSource()
                    && level.getBlockState(site.floorOrigin().offset(4, 0, 9)).is(Blocks.WATER);
        if (recipe.id().equals("huntersgates:food_water_bottle"))
            return level.getBlockState(site.floorOrigin().offset(12, 1, 14)).is(Blocks.WATER_CAULDRON);
        if (site.kind().equals("LIVESTOCK") || site.kind().equals("FISHERY")) {
            if (recipe.id().equals("huntersgates:food_kelp")) return harvestKelp(level, site, recipe);
            if(!FoodLivestockCustody.productionAllowed(level,owner,site)
                    ||!owner.economy().hasProductionReservation(site.id(),recipe)
                    ||population(level,owner,site)<recipe.minimumPopulation())return false;
            if (recipe.populationDelta() > 0) {
                Class<? extends Mob> species;
                if (recipe.id().equals("huntersgates:herd_breeding")) species = Cow.class;
                else if (recipe.id().equals("huntersgates:poultry_breeding")) species = Chicken.class;
                else if (recipe.id().equals("huntersgates:pig_breeding")) species = Pig.class;
                else {
                    long cod = animals(level,owner,site).stream().filter(Cod.class::isInstance).count();
                    long salmon = animals(level,owner,site).stream().filter(Salmon.class::isInstance).count();
                    species = cod >= 2 && (cod <= salmon || salmon < 2) ? Cod.class : Salmon.class;
                }
                if (animals(level,owner,site).stream().filter(species::isInstance).count() < 2) return false;
                return FoodLivestockCustody.breed(level,owner,site,recipe,species);
            }
            if (recipe.populationDelta() < 0) {
                Class<? extends Mob> species = recipe.id().equals("huntersgates:herd_harvest") ? Cow.class
                        : recipe.id().equals("huntersgates:poultry_harvest") ? Chicken.class
                        : recipe.id().equals("huntersgates:pig_harvest") ? Pig.class
                        : recipe.id().equals("huntersgates:salmon_harvest") ? Salmon.class : Cod.class;
                var animals = animals(level,owner,site).stream().filter(species::isInstance).toList();
                int count = -recipe.populationDelta();
                if (animals.size() < count + 2) return false;
                return FoodLivestockCustody.harvest(level,owner,site,recipe,animals.stream().limit(count).toList());
            }
            if (recipe.id().equals("huntersgates:dairy")) return animals(level,owner,site).stream().filter(Cow.class::isInstance).count() >= 2;
            if (recipe.id().equals("huntersgates:eggs")) return collectNativeEggs(level,owner,site,recipe.outputs().getOrDefault("minecraft:egg", 0));
            return true;
        }
        if (site.cropPlots().isEmpty()) return true;
        String id = recipe.id();
        var mutations = new ArrayList<Runnable>();
        if (id.equals("huntersgates:food_pumpkin")) {
            var fruit = new ArrayList<BlockPos>();
            for (BlockPos stem : site.cropPlots()) for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos pos = stem.relative(direction);
                if (level.getBlockState(pos).is(Blocks.PUMPKIN) && !fruit.contains(pos)) fruit.add(pos);
            }
            int needed = recipe.outputs().getOrDefault("minecraft:pumpkin", 0);
            if (needed == 0 || fruit.size() < needed) return false;
            fruit.stream().limit(needed).forEach(pos -> mutations.add(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)));
        } else if (id.equals("huntersgates:food_sugar_cane")) {
            var tops = new ArrayList<BlockPos>();
            for (BlockPos base : site.cropPlots()) if (level.getBlockState(base).is(Blocks.SUGAR_CANE))
                for (int y = 2; y >= 1; y--) if (level.getBlockState(base.above(y)).is(Blocks.SUGAR_CANE)) tops.add(base.above(y));
            int needed = Math.max(1, recipe.outputs().getOrDefault("minecraft:sugar_cane", 0) - recipe.inputs().getOrDefault("minecraft:sugar_cane", 0));
            if (tops.size() < needed) return false;
            var consumed=tops.stream().limit(needed).toList();
            if(!FoodBlockCheckpoint.available(level,consumed))return false;
            var expected=new java.util.LinkedHashMap<BlockPos,BlockState>();
            for(var pos:consumed){
                if(!level.setBlock(pos,Blocks.AIR.defaultBlockState(),2))return false;
                expected.put(pos,Blocks.AIR.defaultBlockState());
            }
            return FoodBlockCheckpoint.blocks(level,expected);
        } else if (id.equals("huntersgates:food_cocoa")) {
            BlockPos mature = site.cropPlots().stream().filter(p -> level.getBlockState(p).is(Blocks.COCOA)
                    && level.getBlockState(p).getValue(CocoaBlock.AGE) == 2).findFirst().orElse(null);
            if (mature == null) return false;
            mutations.add(() -> level.setBlock(mature, level.getBlockState(mature).setValue(CocoaBlock.AGE, 0), 2));
        } else {
            var crop = switch (id) {
                case "huntersgates:food_wheat" -> Blocks.WHEAT;
                case "huntersgates:food_carrots" -> Blocks.CARROTS;
                case "huntersgates:food_potatoes" -> Blocks.POTATOES;
                case "huntersgates:food_beetroot" -> Blocks.BEETROOTS;
                default -> null;
            };
            if (!(crop instanceof CropBlock type)) return false;
            int needed = recipe.outputs().entrySet().stream().filter(e -> !e.getKey().endsWith("_seeds")).mapToInt(java.util.Map.Entry::getValue).max().orElse(1);
            var mature = site.cropPlots().stream().filter(p -> level.getBlockState(p).is(crop) && type.isMaxAge(level.getBlockState(p))).limit(needed).toList();
            if (mature.size() < needed) return false;
            for (BlockPos pos : mature) mutations.add(() -> level.setBlock(pos, crop.defaultBlockState(), 2));
        }
        mutations.forEach(Runnable::run);
        return true;
    }

    private static boolean harvestKelp(ServerLevel level, FoodDistrictPlan.Site site, FoodCatalog.Recipe recipe) {
        int needed = recipe.outputs().getOrDefault("minecraft:kelp", 0) - recipe.inputs().getOrDefault("minecraft:kelp", 0);
        var grown = site.cropPlots().stream().filter(p -> level.getBlockState(p).is(Blocks.KELP_PLANT)
                && level.getBlockState(p.above()).is(Blocks.KELP)).limit(needed).toList();
        if (needed < 1 || grown.size() < needed) return false;
        for (BlockPos base : grown) {
            level.setBlock(base.above(), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(base, Blocks.KELP.defaultBlockState(), 2);
        }
        return true;
    }
    private static boolean collectNativeEggs(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,int needed) {
        if (needed < 1 || animals(level,owner,site).stream().filter(Chicken.class::isInstance).count() < 2) return false;
        var eggs = level.getEntitiesOfClass(ItemEntity.class, site.bounds(), e -> e.isAlive() && e.getItem().is(Items.EGG));
        if (eggs.stream().mapToInt(e -> e.getItem().getCount()).sum() < needed) return false;
        int remaining = needed;
        for (ItemEntity egg : eggs) {
            int take = Math.min(remaining, egg.getItem().getCount());
            egg.getItem().shrink(take); remaining -= take;
            if (egg.getItem().isEmpty()) egg.discard();
            if (remaining == 0) break;
        }
        return true;
    }

    /** Native animals are finite, persistent identities; read only already loaded entities. */
    public static int population(ServerLevel level, FoodDistrictPlan.Site site) { return animals(level, site).size(); }
    public static int population(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        return FoodLivestockCustody.canObserve(level,owner,site)?animals(level,owner,site).size():-1;
    }
    public static List<Mob> animals(ServerLevel level, FoodDistrictPlan.Site site) {
        return animals(level,FoodRuntime.existingData(level.getServer()),site);
    }
    public static List<Mob> animals(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        var observed=observedAnimals(level,site);
        if(owner==null||!owner.healthy()||!owner.hasLivestockRoster(site.id()))return observed;
        FoodLivestockCustody.reconcile(level,owner,site,observed);
        return observed.stream().filter(a->a.isAlive()&&FoodLivestockCustody.owns(owner,level,site.id(),a)).toList();
    }
    /** Observation alone grants neither ownership nor permission to found or harvest a herd. */
    public static List<Mob> observedAnimals(ServerLevel level,FoodDistrictPlan.Site site){
        if (!FoodDistrictBuilder.fullyLoaded(level,site)) return List.of();
        return level.getEntitiesOfClass(Mob.class, site.bounds().inflate(2), animal -> animal.isAlive()
                && FoodLivestockCustody.isStock(animal)&&animal.getPersistentData().getString(FoodLivestockCustody.SITE_KEY).equals(site.id()))
                .stream().sorted(Comparator.comparing(a -> a.getUUID().toString())).toList();
    }
    /** Legacy callers can observe bodies, but cannot grant native identities or remove arbitrary survivors. */
    public static int synchronizePopulation(ServerLevel level, FoodDistrictPlan.Site site, int expected, boolean allowIncrease) {
        requireThread(level);
        if (expected < 0 || expected > 32) throw new IllegalArgumentException("Invalid native herd size");
        return population(level, site);
    }
    private static void requireThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Food production must run on the server thread");
    }
}
