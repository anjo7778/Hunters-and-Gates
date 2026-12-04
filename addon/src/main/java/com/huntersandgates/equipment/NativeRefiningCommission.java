package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/** Exact native smelting recipes used by the existing paid offscreen specialist escrow. */
public final class NativeRefiningCommission {
    public record Plan(ItemStack output,List<ItemStack> inputs,int[] used,int cookingTicks){
        public Plan {output=output.copy();inputs=inputs.stream().map(ItemStack::copy).toList();used=used.clone();}
    }
    private static String name(GateDepositPlan.Metal metal){return metal.name().toLowerCase(Locale.ROOT);}
    public static ResourceLocation recipeId(GateDepositPlan.Metal metal){
        return ResourceLocation.fromNamespaceAndPath("huntersgates",name(metal)+"_ingot");
    }
    private static Optional<GateDepositPlan.Metal> metal(ResourceLocation recipe){
        return Arrays.stream(GateDepositPlan.Metal.values()).filter(m->recipeId(m).equals(recipe)).findFirst();
    }
    public static boolean approved(ResourceLocation recipe){return metal(recipe).isPresent();}
    private static AbstractCookingRecipe recipe(net.minecraft.server.level.ServerLevel level,GateDepositPlan.Metal metal){
        var holder=level.getServer().getRecipeManager().byKey(recipeId(metal)).orElse(null);
        if(holder==null||!(holder.value() instanceof AbstractCookingRecipe r)||r.getType()!=RecipeType.SMELTING
            ||r.isSpecial()||r.getIngredients().size()!=1)return null;
        var output=r.getResultItem(level.registryAccess());
        int ticks=switch(metal){case ARGENTITE,MITHRIL,ADAMANTITE,ORICHALCUM->200;
            case AETHERIUM,ABYSSIUM,ASTRALITE->240;case VOIDSTEEL,PRIMORDIUM->300;};
        if(output.isEmpty()||output.getCount()!=1||!BuiltInRegistries.ITEM.getKey(output.getItem()).equals(recipeId(metal))
            ||r.getCookingTime()!=ticks)return null;
        return r;
    }
    public static Optional<ResourceLocation> find(ServerPlayer player,String query){
        if(player==null||player.getServer()==null||query==null||query.isBlank())return Optional.empty();
        String value=query.trim();
        for(var metal:GateDepositPlan.Metal.values()){
            var r=recipe(player.serverLevel(),metal);
            if(r!=null&&(recipeId(metal).toString().equals(value)
                ||r.getResultItem(player.registryAccess()).getHoverName().getString().equalsIgnoreCase(value)))return Optional.of(recipeId(metal));
        }
        return Optional.empty();
    }
    public static Optional<Plan> prepare(ServerPlayer player,ResourceLocation recipeId){
        return prepare(player,recipeId,false);
    }
    /** Assays must consume the exact selected original, not another matching inventory stack. */
    public static Optional<Plan> prepareHeld(ServerPlayer player,ResourceLocation recipeId){
        return prepare(player,recipeId,true);
    }
    private static Optional<Plan> prepare(ServerPlayer player,ResourceLocation recipeId,boolean held){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())return Optional.empty();
        var metal=metal(recipeId).orElse(null);if(metal==null)return Optional.empty();
        var recipe=recipe(player.serverLevel(),metal);if(recipe==null)return Optional.empty();
        var raw=BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId()));
        int size=player.getInventory().items.size(),rawSlot=-1,fuelSlot=-1;
        if(held){
            int selected=player.getInventory().selected;
            if(!net.minecraft.world.entity.player.Inventory.isHotbarSlot(selected))return Optional.empty();
            var sample=player.getInventory().getItem(selected);
            if(!sample.is(raw)||!recipe.getIngredients().getFirst().test(sample))return Optional.empty();
            rawSlot=selected;
        }
        for(int i=0;i<size;i++){
            var candidate=player.getInventory().getItem(i);
            if(rawSlot<0&&candidate.is(raw)&&recipe.getIngredients().getFirst().test(candidate))rawSlot=i;
            if(fuelSlot<0&&candidate.is(Items.COAL))fuelSlot=i;
        }
        if(rawSlot<0||fuelSlot<0||rawSlot==fuelSlot)return Optional.empty();
        var input=player.getInventory().getItem(rawSlot).copyWithCount(1);
        var fuel=player.getInventory().getItem(fuelSlot).copyWithCount(1);
        var nativeInput=new SingleRecipeInput(input);
        if(!recipe.matches(nativeInput,player.serverLevel()))return Optional.empty();
        var result=recipe.assemble(nativeInput,player.registryAccess());
        if(!ItemStack.matches(result,recipe.getResultItem(player.registryAccess()))||result.getCount()!=1)return Optional.empty();
        int[] used=new int[size];used[rawSlot]=1;used[fuelSlot]=1;
        return Optional.of(new Plan(result,List.of(input,fuel),used,recipe.getCookingTime()));
    }
    /** The same exact native recipe contract, using real NPC-owned input and fuel. */
    public static Optional<ItemStack> refine(net.minecraft.server.level.ServerLevel level,ResourceLocation id,ItemStack raw,ItemStack fuel){
        if(fuel==null||fuel.isEmpty()||!fuel.is(Items.COAL))return Optional.empty();
        return preview(level,id,raw);
    }
    /** Read-only exact recipe check for procurement; never reserves or creates stock. */
    public static Optional<ItemStack> preview(net.minecraft.server.level.ServerLevel level,ResourceLocation id,ItemStack raw){
        if(level==null||!level.getServer().isSameThread()||raw==null||raw.getCount()!=1)return Optional.empty();
        var metal=metal(id).orElse(null);
        if(metal==null||!raw.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId()))))return Optional.empty();
        var recipe=recipe(level,metal);if(recipe==null)return Optional.empty();
        var input=new SingleRecipeInput(raw.copy());
        if(!recipe.matches(input,level))return Optional.empty();
        var result=recipe.assemble(input,level.registryAccess());
        return !result.isEmpty()&&result.getCount()==1&&ItemStack.matches(result,recipe.getResultItem(level.registryAccess()))
            ?Optional.of(result):Optional.empty();
    }
    private NativeRefiningCommission(){}
}
