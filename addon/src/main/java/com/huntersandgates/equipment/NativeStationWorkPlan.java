package com.huntersandgates.equipment;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Read-only material reservation planning for the pinned native Forgeworks
 * two-slot station. Never manufactures an item, pays mana, mutates a lot or
 * operates a station. A future physical worker must authenticate stock and
 * station ownership, reserve the exact debits, and collect the real output.
 */
public final class NativeStationWorkPlan {
    public static final int MAX_STOCK_LOTS=64;
    public record Stage(String recipe,String output,List<String> inputs,String pattern,int tier,int mana,int time){
        public Stage{
            inputs=List.copyOf(inputs);
            if(recipe==null||output==null||!recipe.startsWith("huntersgates:forgeworks/")
                    ||!output.startsWith("huntersgates:")||inputs.isEmpty()||inputs.size()>64
                    ||new HashSet<>(inputs).size()>2||tier<1||tier>6||mana<1||time<1)
                throw new IllegalArgumentException("Invalid reviewed native station stage");
        }
        public String mode(){return pattern==null?"ASSEMBLY":"SHAPING";}
    }
    /** Stock positions are indexes into the caller's exact, ordered stock snapshot. */
    public record Debit(int stockIndex,int count){
        public Debit{if(stockIndex<0||stockIndex>=MAX_STOCK_LOTS||count<1)throw new IllegalArgumentException("Invalid material debit");}
    }
    public record Plan(Stage stage,List<Debit> debits,List<ItemStack> inputs,ItemStack pattern){
        public Plan{
            Objects.requireNonNull(stage);debits=List.copyOf(debits);
            inputs=inputs.stream().map(ItemStack::copy).toList();
            pattern=pattern.copy();
        }
        @Override public List<ItemStack> inputs(){return inputs.stream().map(ItemStack::copy).toList();}
        @Override public ItemStack pattern(){return pattern.copy();}
    }
    private static final Map<ResourceLocation,Stage> INDEX=index();
    private static Map<ResourceLocation,Stage> index(){
        var result=new LinkedHashMap<ResourceLocation,Stage>();
        for(var stage:NativeStationStages.ALL)
            if(result.putIfAbsent(ResourceLocation.parse(stage.recipe()),stage)!=null)
                throw new IllegalStateException("Duplicate native station recipe: "+stage.recipe());
        return Map.copyOf(result);
    }
    public static List<Stage> stages(){return NativeStationStages.ALL;}
    public static Optional<Stage> requirements(ResourceLocation id){return id==null?Optional.empty():Optional.ofNullable(INDEX.get(id));}

    private record Api(Constructor<?> input,Method cache){
        static Optional<Api> load(){
            try{
                return Optional.of(new Api(Class.forName("net.slrforge.recipe.StationRecipeInput")
                    .getConstructor(List.class,ItemStack.class),
                    Class.forName("net.slrforge.util.StationRecipes").getMethod("of",Level.class,RecipeType.class)));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return Optional.empty();}
        }
    }
    private static final class Lazy{static final Optional<Api> API=Api.load();}
    private static ItemStack registered(String id){
        var key=ResourceLocation.parse(id);
        if(!BuiltInRegistries.ITEM.containsKey(key))return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }
    private static boolean ordinary(ItemStack stack,ItemStack exemplar){
        return !stack.isEmpty()&&!exemplar.isEmpty()&&stack.getCount()<=stack.getMaxStackSize()
            &&ItemStack.matches(stack.copyWithCount(1),exemplar);
    }
    private static int integer(Object recipe,String method)throws ReflectiveOperationException{
        return ((Number)recipe.getClass().getMethod(method).invoke(recipe)).intValue();
    }

    /**
     * Reserve only plain, component-identical ingredients. Extra stock is left
     * outside the physical station. A reusable pattern is separate from the
     * consumed material debits. No direct recipe.assemble or fallback route.
     */
    @SuppressWarnings("unchecked")
    public static Optional<Plan> plan(ServerLevel level,ResourceLocation id,List<ItemStack> stock,ItemStack pattern){
        if(level==null||!level.getServer().isSameThread()||!ModList.get().isLoaded("slrforge")
                ||stock==null||stock.size()>MAX_STOCK_LOTS||pattern==null)return Optional.empty();
        var stage=requirements(id).orElse(null);
        if(stage==null)return Optional.empty();
        for(var stack:stock)if(stack==null||(!stack.isEmpty()&&stack.getCount()>stack.getMaxStackSize()))return Optional.empty();
        if(stage.pattern()==null?!pattern.isEmpty():pattern.getCount()!=1||!ordinary(pattern,registered(stage.pattern())))
            return Optional.empty();
        var counts=new LinkedHashMap<String,Integer>();
        for(String ingredient:stage.inputs())counts.merge(ingredient,1,Integer::sum);
        var debits=new ArrayList<Debit>();
        var packed=new ArrayList<ItemStack>(2);
        for(var entry:counts.entrySet()){
            var exemplar=registered(entry.getKey());
            if(exemplar.isEmpty()||entry.getValue()>exemplar.getMaxStackSize())return Optional.empty();
            int missing=entry.getValue();
            ItemStack representative=ItemStack.EMPTY;
            for(int i=0;i<stock.size()&&missing>0;i++){
                var actual=stock.get(i);
                if(!ordinary(actual,exemplar))continue;
                int take=Math.min(missing,actual.getCount());
                if(representative.isEmpty())representative=actual.copyWithCount(1);
                debits.add(new Debit(i,take));missing-=take;
            }
            if(missing!=0||representative.isEmpty())return Optional.empty();
            packed.add(representative.copyWithCount(entry.getValue()));
        }
        while(packed.size()<2)packed.add(ItemStack.EMPTY);
        var api=Lazy.API.orElse(null);
        if(api==null)return Optional.empty();
        try{
            var holder=level.getRecipeManager().byKey(id).orElse(null);
            if(holder==null)return Optional.empty();
            var recipe=(Recipe<RecipeInput>)holder.value();
            var type=ResourceLocation.parse("slrforge:"+(stage.pattern()==null?"assembly":"shaping"));
            if(!type.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()))
                    ||recipe.isSpecial()||integer(recipe,"tier")!=stage.tier()
                    ||integer(recipe,"mana")!=stage.mana()||integer(recipe,"time")!=stage.time())return Optional.empty();
            var declared=recipe.getResultItem(level.registryAccess());
            if(!ItemStack.matches(declared,registered(stage.output()))||declared.isEmpty())return Optional.empty();
            var profile=EquipmentMarketValue.profile(declared).orElse(null);
            if(profile==null||profile.unique()||profile.grade().discoveryOnly())return Optional.empty();
            var input=(RecipeInput)api.input.newInstance(packed.stream().map(ItemStack::copy).toList(),pattern.copy());
            if(!recipe.matches(input,level))return Optional.empty();
            // The actual station chooses the first matching donor recipe, so
            // any competing cache entry makes this work reservation unsafe.
            var cache=(List<?>)api.cache.invoke(null,level,recipe.getType());
            int matches=0;
            for(var candidate:cache){
                if(!(candidate instanceof Recipe<?> nativeRecipe))return Optional.empty();
                if(((Recipe<RecipeInput>)nativeRecipe).matches(input,level)){
                    if(candidate!=recipe||++matches!=1)return Optional.empty();
                }
            }
            if(matches!=1)return Optional.empty();
            // Reject reloads which made any one declared material unit or
            // the required reusable shaping pattern unnecessary.
            for(int i=0;i<2;i++){
                if(packed.get(i).isEmpty())continue;
                var shortInput=new ArrayList<ItemStack>(packed.stream().map(ItemStack::copy).toList());
                shortInput.get(i).shrink(1);
                if(recipe.matches((RecipeInput)api.input.newInstance(shortInput,pattern.copy()),level))return Optional.empty();
            }
            if(stage.pattern()!=null&&recipe.matches((RecipeInput)api.input.newInstance(
                    packed.stream().map(ItemStack::copy).toList(),ItemStack.EMPTY),level))return Optional.empty();
            return Optional.of(new Plan(stage,debits,packed,pattern));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){return Optional.empty();}
    }
    private NativeStationWorkPlan(){}
}
