package com.huntersandgates.citylife;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Bounded slot accounting for one registered native recipe execution. */
final class RepairProductionPlan {
    enum Recipe {
        REDSTONE("redstone", "redstone_block", 3, 3, "#########", 1),
        COPPER("copper_ingot", "copper_block", 3, 3, "#########", 1),
        IRON("iron_ingot", "iron_block", 3, 3, "#########", 1),
        BARS("iron_ingot", "iron_bars", 3, 2, "######", 16),
        CISTERN("iron_ingot", "cauldron", 3, 3, "#.##.####", 1),
        IRON_DOOR("iron_ingot", "iron_door", 2, 3, "######", 3),
        QUARTZ_SLAB("smooth_quartz", "smooth_quartz_slab", 3, 1, "###", 6),
        STONE_SLAB("smooth_stone", "smooth_stone_slab", 3, 1, "###", 6),
        QUARTZ_STAIRS("smooth_quartz", "smooth_quartz_stairs", 3, 3, "#..##.###", 4),
        OAK_PLANKS("oak_log", "oak_planks", 1, 1, "#", 4),
        OAK_STAIRS("oak_planks", "oak_stairs", 3, 3, "#..##.###", 4),
        OAK_PLATE("oak_planks", "oak_pressure_plate", 2, 1, "##", 1),
        CRAFTING_TABLE("oak_planks", "crafting_table", 2, 2, "####", 1),
        BUCKET("iron_ingot", "bucket", 3, 2, "#.#.#.", 1),
        WORKSHOP_FURNACE("cobblestone", "furnace", 3, 3, "####.####", 1);
        final String input, product, pattern;
        final int width,height,outputCount,inputCount;
        Recipe(String input,String product,int width,int height,String pattern,int outputCount){
            this.input="minecraft:"+input;this.product="minecraft:"+product;
            this.width=width;this.height=height;this.pattern=pattern;this.outputCount=outputCount;
            this.inputCount=(int)pattern.chars().filter(c->c=='#').count();
        }
        static Optional<Recipe> find(String item){
            // Self-repair hardware is deliberately excluded from general repair/development production.
            for(var recipe:values())if(recipe!=WORKSHOP_FURNACE&&recipe.product.equals(item))return Optional.of(recipe);
            return Optional.empty();
        }
    }
    enum Kind { EMPTY, RAW, PRODUCT, OTHER }
    record Slot(Kind kind,int count){
        Slot{
            Objects.requireNonNull(kind);
            if(kind==Kind.EMPTY||kind==Kind.OTHER){
                if(count!=0)throw new IllegalArgumentException("Invalid marker slot");
            }else if(count<1||count>64)throw new IllegalArgumentException("Invalid native stock count");
        }
    }
    private RepairProductionPlan(){}
    static Optional<List<Slot>> plan(Recipe recipe,List<Slot> original,int outputLimit){
        Objects.requireNonNull(recipe);Objects.requireNonNull(original);
        if(original.isEmpty()||original.size()>27||outputLimit<1||outputLimit>64)return Optional.empty();
        if(original.stream().anyMatch(s->s==null||s.kind()==Kind.PRODUCT&&s.count()>outputLimit))return Optional.empty();
        var slots=new ArrayList<>(original);int needed=recipe.inputCount;
        for(int i=0;i<slots.size()&&needed>0;i++){
            var slot=slots.get(i);if(slot.kind()!=Kind.RAW)continue;
            int take=Math.min(needed,slot.count());needed-=take;
            slots.set(i,slot.count()==take?new Slot(Kind.EMPTY,0):new Slot(Kind.RAW,slot.count()-take));
        }
        if(needed>0)return Optional.empty();
        int remaining=recipe.outputCount;
        for(int i=0;i<slots.size()&&remaining>0;i++){
            var slot=slots.get(i);if(slot.kind()!=Kind.PRODUCT)continue;
            int add=Math.min(remaining,outputLimit-slot.count());remaining-=add;
            slots.set(i,new Slot(Kind.PRODUCT,slot.count()+add));
        }
        for(int i=0;i<slots.size()&&remaining>0;i++){
            if(slots.get(i).kind()!=Kind.EMPTY)continue;
            int add=Math.min(remaining,outputLimit);remaining-=add;
            slots.set(i,new Slot(Kind.PRODUCT,add));
        }
        return remaining==0?Optional.of(List.copyOf(slots)):Optional.empty();
    }
}
