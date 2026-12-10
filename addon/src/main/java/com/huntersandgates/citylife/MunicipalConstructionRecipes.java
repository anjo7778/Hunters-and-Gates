package com.huntersandgates.citylife;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.RecipeType;

/** Closed construction transformations, checked against the loaded native
 * recipes. Detached planning never grants an item. Only the first real batch
 * of a complete finite path may be performed by the existing work owner.
 * Furnace time and concrete hydration remain separate native world work. */
final class MunicipalConstructionRecipes {
    static final int MAX_STEPS=64,MAX_DEPTH=16,MAX_NEEDS=64;
    enum Kind { CRAFT,SMELT,HARDEN }
    record Step(Kind kind,Item input,Item output,int quantity,List<ItemStack> before,List<ItemStack> after){}
    private record Spec(String id,Kind kind,Item output,int quantity,int width,int height,List<Item> grid){
        Map<Item,Integer> inputs(){
            var inputs=new LinkedHashMap<Item,Integer>();
            for(var item:grid)if(item!=Items.AIR)inputs.merge(item,1,Integer::sum);
            return inputs;
        }
    }
    private static final Map<Item,List<Spec>> RECIPES=new LinkedHashMap<>();
    static {
        for(var recipe:RepairProductionPlan.Recipe.values())
            craft(recipe.product,item(recipe.product),recipe.outputCount,recipe.width,recipe.height,recipe.pattern,item(recipe.input));
        craft("oak_planks",Items.OAK_PLANKS,4,1,1,"#",Items.STRIPPED_OAK_LOG);
        craft("oak_slab",Items.OAK_SLAB,6,3,1,"###",Items.OAK_PLANKS);
        craft("stick",Items.STICK,4,1,2,"##",Items.OAK_PLANKS);
        craft("iron_pickaxe",Items.IRON_PICKAXE,1,3,3,"###.+..+.",Items.IRON_INGOT,Items.STICK);
        craft("oak_fence",Items.OAK_FENCE,3,3,2,"#+##+#",Items.OAK_PLANKS,Items.STICK);
        craft("barrel",Items.BARREL,1,3,3,"#+##.##+#",Items.OAK_PLANKS,Items.OAK_SLAB);
        craft("smoker",Items.SMOKER,1,3,3,".#.#+#.#.",Items.OAK_LOG,Items.FURNACE);
        craft("smoker",Items.SMOKER,1,3,3,".#.#+#.#.",Items.STRIPPED_OAK_LOG,Items.FURNACE);
        craft("paper",Items.PAPER,3,3,1,"###",Items.SUGAR_CANE);
        craft("book",Items.BOOK,1,2,2,"###+",Items.PAPER,Items.LEATHER);
        craft("bookshelf",Items.BOOKSHELF,1,3,3,"###+++###",Items.OAK_PLANKS,Items.BOOK);
        craft("lectern",Items.LECTERN,1,3,3,"###.+..#.",Items.OAK_SLAB,Items.BOOKSHELF);
        craft("quartz_block",Items.QUARTZ_BLOCK,1,2,2,"####",Items.QUARTZ);
        craft("stone_bricks",Items.STONE_BRICKS,4,2,2,"####",Items.STONE);
        craft("light_blue_stained_glass",Items.LIGHT_BLUE_STAINED_GLASS,8,3,3,"####+####",Items.GLASS,Items.LIGHT_BLUE_DYE);
        craft("sea_lantern",Items.SEA_LANTERN,1,3,3,"#+#+++#+#",Items.PRISMARINE_SHARD,Items.PRISMARINE_CRYSTALS);
        // An owned white bed needs only one dye. The alternate native wool
        // path is useful when the matching coloured wool is already held.
        craft("dye_light_blue_bed",Items.LIGHT_BLUE_BED,1,2,1,"#+",Items.WHITE_BED,Items.LIGHT_BLUE_DYE);
        craft("light_blue_bed",Items.LIGHT_BLUE_BED,1,3,2,"###+++",Items.LIGHT_BLUE_WOOL,Items.OAK_PLANKS);
        craft("white_bed",Items.WHITE_BED,1,3,2,"###+++",Items.WHITE_WOOL,Items.OAK_PLANKS);
        craft("dye_light_blue_wool",Items.LIGHT_BLUE_WOOL,1,2,1,"#+",Items.WHITE_WOOL,Items.LIGHT_BLUE_DYE);
        craft("white_wool_from_string",Items.WHITE_WOOL,1,2,2,"####",Items.STRING);
        craft("white_dye",Items.WHITE_DYE,1,1,1,"#",Items.BONE_MEAL);
        craft("white_dye_from_lily_of_the_valley",Items.WHITE_DYE,1,1,1,"#",Items.LILY_OF_THE_VALLEY);
        craft("bone_meal",Items.BONE_MEAL,3,1,1,"#",Items.BONE);
        craft("black_dye",Items.BLACK_DYE,1,1,1,"#",Items.INK_SAC);
        craft("black_dye_from_wither_rose",Items.BLACK_DYE,1,1,1,"#",Items.WITHER_ROSE);
        craft("blue_dye",Items.BLUE_DYE,1,1,1,"#",Items.LAPIS_LAZULI);
        craft("blue_dye_from_cornflower",Items.BLUE_DYE,1,1,1,"#",Items.CORNFLOWER);
        craft("light_blue_dye_from_blue_white_dye",Items.LIGHT_BLUE_DYE,2,2,1,"#+",Items.BLUE_DYE,Items.WHITE_DYE);
        craft("light_blue_dye_from_blue_orchid",Items.LIGHT_BLUE_DYE,1,1,1,"#",Items.BLUE_ORCHID);
        craft("gray_dye",Items.GRAY_DYE,2,2,1,"#+",Items.BLACK_DYE,Items.WHITE_DYE);
        craft("yellow_dye_from_dandelion",Items.YELLOW_DYE,1,1,1,"#",Items.DANDELION);
        craft("yellow_dye_from_sunflower",Items.YELLOW_DYE,2,1,1,"#",Items.SUNFLOWER);
        craft("white_concrete_powder",Items.WHITE_CONCRETE_POWDER,8,3,3,"#++++****",Items.WHITE_DYE,Items.SAND,Items.GRAVEL);
        craft("gray_concrete_powder",Items.GRAY_CONCRETE_POWDER,8,3,3,"#++++****",Items.GRAY_DYE,Items.SAND,Items.GRAVEL);
        craft("yellow_concrete_powder",Items.YELLOW_CONCRETE_POWDER,8,3,3,"#++++****",Items.YELLOW_DYE,Items.SAND,Items.GRAVEL);
        craft("polished_blackstone",Items.POLISHED_BLACKSTONE,4,2,2,"####",Items.BLACKSTONE);
        craft("polished_blackstone_slab",Items.POLISHED_BLACKSTONE_SLAB,6,3,1,"###",Items.POLISHED_BLACKSTONE);
        smelt("iron_ingot_from_smelting_raw_iron",Items.RAW_IRON,Items.IRON_INGOT);
        smelt("copper_ingot_from_smelting_raw_copper",Items.RAW_COPPER,Items.COPPER_INGOT);
        smelt("glass",Items.SAND,Items.GLASS);
        smelt("glass",Items.RED_SAND,Items.GLASS);
        smelt("smooth_quartz",Items.QUARTZ_BLOCK,Items.SMOOTH_QUARTZ);
        smelt("stone",Items.COBBLESTONE,Items.STONE);
        smelt("smooth_stone",Items.STONE,Items.SMOOTH_STONE);
        smelt("charcoal",Items.OAK_LOG,Items.CHARCOAL);
        smelt("charcoal",Items.STRIPPED_OAK_LOG,Items.CHARCOAL);
        harden(Items.WHITE_CONCRETE_POWDER,Items.WHITE_CONCRETE);
        harden(Items.GRAY_CONCRETE_POWDER,Items.GRAY_CONCRETE);
        harden(Items.YELLOW_CONCRETE_POWDER,Items.YELLOW_CONCRETE);
    }
    private MunicipalConstructionRecipes(){}
    private static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));}
    private static String id(String id){return id.contains(":")?id:"minecraft:"+id;}
    private static void add(Spec spec){RECIPES.computeIfAbsent(spec.output(),ignored->new ArrayList<>()).add(spec);}
    private static void craft(String id,Item output,int count,int width,int height,String pattern,Item... ingredients){
        var grid=new ArrayList<Item>();
        for(int i=0;i<pattern.length();i++){
            int symbol=switch(pattern.charAt(i)){case '#'->0;case '+'->1;case '*'->2;default->-1;};
            grid.add(symbol<0?Items.AIR:ingredients[symbol]);
        }
        add(new Spec(id(id),Kind.CRAFT,output,count,width,height,List.copyOf(grid)));
    }
    private static void smelt(String id,Item input,Item output){add(new Spec(id(id),Kind.SMELT,output,1,1,1,List.of(input)));}
    private static void harden(Item input,Item output){add(new Spec("",Kind.HARDEN,output,1,1,1,List.of(input)));}
    static boolean concrete(Item item){return item==Items.WHITE_CONCRETE||item==Items.GRAY_CONCRETE||item==Items.YELLOW_CONCRETE;}
    static Item powder(Item item){
        return item==Items.WHITE_CONCRETE?Items.WHITE_CONCRETE_POWDER:item==Items.GRAY_CONCRETE?Items.GRAY_CONCRETE_POWDER:
                item==Items.YELLOW_CONCRETE?Items.YELLOW_CONCRETE_POWDER:Items.AIR;
    }
    static boolean supported(String product){return product!=null&&RECIPES.containsKey(item(product));}
    static List<String> products(){return RECIPES.keySet().stream().map(i->BuiltInRegistries.ITEM.getKey(i).toString()).toList();}
    static boolean validStock(List<ItemStack> stock){
        return stock!=null&&stock.size()==27&&stock.stream().allMatch(s->s!=null&&(s.isEmpty()||s.getCount()>0&&s.getCount()<=Math.min(64,s.getMaxStackSize())));
    }
    private static boolean nativeRecipe(ServerLevel level,Spec spec){
        if(spec.kind()==Kind.HARDEN)return concrete(spec.output())&&powder(spec.output())==spec.grid().getFirst();
        var holder=level.getServer().getRecipeManager().byKey(ResourceLocation.parse(spec.id())).orElse(null);
        if(holder==null)return false;
        if(spec.kind()==Kind.SMELT){
            if(!(holder.value() instanceof SmeltingRecipe recipe))return false;
            var input=new SingleRecipeInput(new ItemStack(spec.grid().getFirst()));
            var selected=level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,input,level).orElse(null);
            return selected!=null&&recipe.matches(input,level)&&recipe.getCookingTime()>0&&selected.value().getCookingTime()>0
                    &&ItemStack.matches(recipe.assemble(input,level.registryAccess()),new ItemStack(spec.output(),spec.quantity()))
                    &&ItemStack.matches(selected.value().assemble(input,level.registryAccess()),new ItemStack(spec.output(),spec.quantity()))
                    &&recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty)
                    &&selected.value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty);
        }
        if(!(holder.value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return false;
        var grid=spec.grid().stream().map(i->i==Items.AIR?ItemStack.EMPTY:new ItemStack(i)).toList();
        var input=CraftingInput.of(spec.width(),spec.height(),grid);
        return recipe.matches(input,level)
                &&ItemStack.matches(recipe.assemble(input,level.registryAccess()),new ItemStack(spec.output(),spec.quantity()))
                &&recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty);
    }
    static Item smeltResult(Item input){
        for(var specs:RECIPES.values())for(var spec:specs)
            if(spec.kind()==Kind.SMELT&&spec.grid().getFirst()==input)return spec.output();
        return Items.AIR;
    }
    static int smeltTicks(ServerLevel level,Item input){
        for(var specs:RECIPES.values())for(var spec:specs){
            if(spec.kind()!=Kind.SMELT||spec.grid().getFirst()!=input||!nativeRecipe(level,spec))continue;
            return level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING,new SingleRecipeInput(new ItemStack(input)),level)
                    .orElseThrow().value().getCookingTime();
        }
        return 0;
    }
    static boolean smeltOutput(Item output){
        return RECIPES.getOrDefault(output,List.of()).stream().anyMatch(spec->spec.kind()==Kind.SMELT);
    }
    /** A bounded complete-path proof, including native intermediate recipes.
     * Future simulated outputs never leave this detached computation. */
    static Step firstStep(ServerLevel level,String product,List<ItemStack> stock){
        if(!level.getServer().isSameThread()||!supported(product)||!validStock(stock)||MunicipalRawSupply.count(stock,item(product))>0)return null;
        var plan=new Plan(stock);var budget=new int[]{MAX_STEPS*8};
        return supply(level,plan,item(product),1,0,budget)&&!plan.steps.isEmpty()?plan.steps.getFirst():null;
    }
    private static final class Plan {
        List<ItemStack> stock;
        final ArrayList<Step> steps=new ArrayList<>();
        Plan(List<ItemStack> stock){this.stock=new ArrayList<>(stock);}
        Plan(Plan other){this(other.stock);steps.addAll(other.steps);}
        void take(Plan other){stock=other.stock;steps.clear();steps.addAll(other.steps);}
    }
    private static boolean supply(ServerLevel level,Plan plan,Item output,int amount,int depth,int[] budget){
        if(depth>=MAX_DEPTH||amount<1||amount>64||--budget[0]<0)return false;
        while(MunicipalRawSupply.count(plan.stock,output)<amount){
            boolean made=false;
            for(var spec:RECIPES.getOrDefault(output,List.of())){
                if(plan.steps.size()>=MAX_STEPS||!nativeRecipe(level,spec))continue;
                var candidate=new Plan(plan);boolean ready=false;
                // Prerequisites may share real stock (barrel planks and the
                // planks consumed by its slabs). Re-check the whole grid
                // after producing an intermediate before accepting it.
                for(int pass=0;pass<MAX_DEPTH;pass++){
                    boolean failed=false;
                    for(var input:spec.inputs().entrySet())if(!supply(level,candidate,input.getKey(),input.getValue(),depth+1,budget)){failed=true;break;}
                    if(failed)break;
                    ready=spec.inputs().entrySet().stream().allMatch(e->MunicipalRawSupply.count(candidate.stock,e.getKey())>=e.getValue());
                    if(ready)break;
                }
                if(!ready)continue;
                var before=List.copyOf(candidate.stock);var after=new ArrayList<>(before);
                for(var input:spec.inputs().entrySet())if(!MunicipalRawSupply.remove(after,input.getKey(),input.getValue())){ready=false;break;}
                if(!ready||!MunicipalRawSupply.insert(after,new ItemStack(spec.output(),spec.quantity())))continue;
                candidate.steps.add(new Step(spec.kind(),spec.grid().getFirst(),spec.output(),spec.quantity(),before,List.copyOf(after)));
                candidate.stock=after;plan.take(candidate);made=true;break;
            }
            if(!made)return false;
        }
        return true;
    }
    /** Exact bounded shortages for the one current product. Intermediate
     * goods may satisfy a requirement directly; their leaf inputs describe
     * a finite native route when no existing finished supplier is available.
     * Selection prefers an already held path and then the fewest absent
     * leaf units. Quantities are re-read before every actual transfer. */
    static Map<String,Integer> ingredientNeeds(ServerLevel level,String product,List<ItemStack> stock){
        if(!level.getServer().isSameThread()||!supported(product)||!validStock(stock))return Map.of();
        var plan=new Needs(stock);var budget=new int[]{MAX_STEPS*8};
        if(!require(level,plan,item(product),1,0,budget)||plan.missing.size()>MAX_NEEDS)return Map.of();
        var result=new LinkedHashMap<String,Integer>();
        plan.missing.forEach((i,n)->{if(n>0)result.put(BuiltInRegistries.ITEM.getKey(i).toString(),Math.min(64,n));});
        // Fuel stays an ordinary finite native item. An already burning
        // furnace or its native fuel slot may satisfy this in the work owner.
        if(plan.smelts>0&&MunicipalRawSupply.count(stock,Items.COAL)+MunicipalRawSupply.count(stock,Items.CHARCOAL)==0)
            result.put("minecraft:coal",Math.min(64,(plan.smelts+7)/8));
        return java.util.Collections.unmodifiableMap(result);
    }
    private static final class Needs {
        final LinkedHashMap<Item,Integer> held=new LinkedHashMap<>(),missing=new LinkedHashMap<>();
        int leaves,steps,smelts;
        Needs(List<ItemStack> stock){for(var s:stock)if(!s.isEmpty()&&MunicipalRepairSupply.matches(s,s.getItem()))held.merge(s.getItem(),s.getCount(),Integer::sum);}
        Needs(Needs other){held.putAll(other.held);missing.putAll(other.missing);leaves=other.leaves;steps=other.steps;smelts=other.smelts;}
        void take(Needs other){held.clear();held.putAll(other.held);missing.clear();missing.putAll(other.missing);leaves=other.leaves;steps=other.steps;smelts=other.smelts;}
    }
    private static boolean require(ServerLevel level,Needs plan,Item output,int amount,int depth,int[] budget){
        if(depth>=MAX_DEPTH||amount<1||amount>64||--budget[0]<0)return false;
        int held=plan.held.getOrDefault(output,0),used=Math.min(held,amount),missing=amount-used;
        plan.held.put(output,held-used);if(missing==0)return true;
        plan.missing.merge(output,missing,Integer::sum);
        Needs best=null;
        for(var spec:RECIPES.getOrDefault(output,List.of())){
            if(!nativeRecipe(level,spec))continue;
            int batches=(missing+spec.quantity()-1)/spec.quantity();
            var candidate=new Needs(plan);candidate.steps+=batches;
            if(candidate.steps>MAX_STEPS)continue;
            boolean ready=true;
            for(var input:spec.inputs().entrySet())if(!require(level,candidate,input.getKey(),input.getValue()*batches,depth+1,budget)){ready=false;break;}
            if(!ready)continue;
            candidate.held.merge(output,spec.quantity()*batches-missing,Integer::sum);
            if(spec.kind()==Kind.SMELT)candidate.smelts+=batches;
            if(best==null||candidate.leaves<best.leaves||candidate.leaves==best.leaves&&candidate.steps<best.steps)best=candidate;
        }
        if(best!=null){plan.take(best);return true;}
        // A leaf remains an unpaid, unowned request. Nothing is inserted
        // into native stock, a promise, a parcel or a reconstruction cursor.
        plan.leaves+=missing;return true;
    }
}
