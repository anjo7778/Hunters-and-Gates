package com.huntersandgates.citylife;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        BUCKET("iron_ingot", "bucket", 3, 2, "#.#.#.", 1),
        DOOR("iron_ingot", "iron_door", 2, 3, "######", 3),
        QUARTZ_SLAB("smooth_quartz", "smooth_quartz_slab", 3, 1, "###", 6),
        STONE_SLAB("smooth_stone", "smooth_stone_slab", 3, 1, "###", 6),
        QUARTZ_STAIRS("smooth_quartz", "smooth_quartz_stairs", 3, 3, "#..##.###", 4),
        PLANKS("oak_log", "oak_planks", 1, 1, "#", 4),
        OAK_STAIRS("oak_planks", "oak_stairs", 3, 3, "#..##.###", 4),
        PRESSURE_PLATE("oak_planks", "oak_pressure_plate", 2, 1, "##", 1),
        CRAFTING_TABLE("oak_planks", "crafting_table", 2, 2, "####", 1);
        final String input, product, pattern;
        final int width,height,outputCount,inputCount;
        Recipe(String input,String product,int width,int height,String pattern,int outputCount){
            this.input="minecraft:"+input;this.product="minecraft:"+product;
            this.width=width;this.height=height;this.pattern=pattern;this.outputCount=outputCount;
            this.inputCount=(int)pattern.chars().filter(c->c=='#').count();
        }
        static Optional<Recipe> find(String item){
            for(var recipe:values())if(recipe.product.equals(item))return Optional.of(recipe);
            return Optional.empty();
        }
        Specification specification(){
            return new Specification(product,width,height,pattern.chars().mapToObj(c->c=='#'?input:"").toList(),outputCount,false);
        }
    }
    record Ingredient(String item,int count){}
    /** One declared grid for an actual installed native recipe. Wood-tag
     * recipes intentionally use the same plain oak choices as existing work. */
    record Specification(String product,int width,int height,List<String> grid,int outputCount,boolean shaped){
        Specification{
            Objects.requireNonNull(product);grid=List.copyOf(grid);
            if(product.isEmpty()||width<1||width>3||height<1||height>3||grid.size()!=width*height
                    ||outputCount<1||outputCount>64||grid.stream().allMatch(String::isEmpty)
                    ||grid.contains(product))throw new IllegalArgumentException("Invalid bounded native recipe");
        }
        List<Ingredient> ingredients(){
            var counts=new LinkedHashMap<String,Integer>();
            for(var item:grid)if(!item.isEmpty())counts.merge(item,1,Integer::sum);
            return counts.entrySet().stream().map(e->new Ingredient(e.getKey(),e.getValue())).toList();
        }
        int requirement(String item){return item==null?0:(int)grid.stream().filter(item::equals).count();}
        String describe(){return ingredients().stream().map(i->i.count()+" "+i.item()).collect(java.util.stream.Collectors.joining(" + "));}
    }
    private static final List<Specification> MIXED=List.of(
            mixed("furnace",1,Map.of('C',"cobblestone"),"CCC","C.C","CCC"),
            mixed("oak_slab",6,Map.of('P',"oak_planks"),"PPP"),
            mixed("barrel",1,Map.of('P',"oak_planks",'S',"oak_slab"),"PSP","P.P","PSP"),
            mixed("smoker",1,Map.of('L',"oak_log",'F',"furnace"),".L.","LFL",".L."),
            mixed("lectern",1,Map.of('S',"oak_slab",'B',"bookshelf"),"SSS",".B.",".S."),
            mixed("light_blue_stained_glass",8,Map.of('G',"glass",'D',"light_blue_dye"),"GGG","GDG","GGG"),
            mixed("sea_lantern",1,Map.of('S',"prismarine_shard",'C',"prismarine_crystals"),"SCS","CCC","SCS"));
    private static Specification mixed(String product,int output,Map<Character,String> keys,String... rows){
        var grid=new ArrayList<String>();int width=rows[0].length();
        for(var row:rows){
            if(row.length()!=width)throw new IllegalArgumentException("Unequal native recipe rows");
            for(char key:row.toCharArray())grid.add(key=='.'?"":"minecraft:"+Objects.requireNonNull(keys.get(key)));
        }
        return new Specification("minecraft:"+product,width,rows.length,grid,output,true);
    }
    static Optional<Specification> specification(String product){
        var original=Recipe.find(product);
        return original.isPresent()?Optional.of(original.get().specification()):MIXED.stream().filter(s->s.product().equals(product)).findFirst();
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
    /** Plain native item identity is retained for each ingredient. Component-
     * bearing or unrelated stock is represented by an untouched OTHER slot. */
    record MaterialSlot(Kind kind,String item,int count){
        MaterialSlot{
            Objects.requireNonNull(kind);Objects.requireNonNull(item);
            if(kind==Kind.EMPTY||kind==Kind.OTHER){
                if(!item.isEmpty()||count!=0)throw new IllegalArgumentException("Invalid marker slot");
            }else if(item.isEmpty()||count<1||count>64)throw new IllegalArgumentException("Invalid native material slot");
        }
    }
    record Plan(List<MaterialSlot> reserved,List<MaterialSlot> after){
        Plan{reserved=List.copyOf(reserved);after=List.copyOf(after);}
    }
    private RepairProductionPlan(){}
    /** Keep the original fourteen-recipe API and its conservation controls
     * on the same reservation algorithm used by mixed native recipes. */
    static Optional<List<Slot>> plan(Recipe recipe,List<Slot> original,int outputLimit){
        Objects.requireNonNull(recipe);Objects.requireNonNull(original);
        if(original.isEmpty()||original.size()>27||outputLimit<1||outputLimit>64)return Optional.empty();
        if(original.stream().anyMatch(Objects::isNull))return Optional.empty();
        var described=original.stream().map(s->new MaterialSlot(s.kind(),switch(s.kind()){
            case RAW->recipe.input;case PRODUCT->recipe.product;default->"";
        },s.count())).toList();
        return plan(recipe.specification(),described,outputLimit).map(p->p.after().stream().map(s->new Slot(s.kind(),s.count())).toList());
    }
    static Optional<Plan> plan(Specification recipe,List<MaterialSlot> original,int outputLimit){
        Objects.requireNonNull(recipe);Objects.requireNonNull(original);
        if(original.isEmpty()||original.size()>27||outputLimit<1||outputLimit>64)return Optional.empty();
        if(original.stream().anyMatch(s->s==null||s.kind()==Kind.PRODUCT
                &&(s.count()>outputLimit||!s.item().equals(recipe.product()))))return Optional.empty();
        var reserved=new ArrayList<>(original);
        for(var ingredient:recipe.ingredients()){
            int needed=ingredient.count();
            for(int i=0;i<reserved.size()&&needed>0;i++){
                var slot=reserved.get(i);if(slot.kind()!=Kind.RAW||!slot.item().equals(ingredient.item()))continue;
                int take=Math.min(needed,slot.count());needed-=take;
                reserved.set(i,slot.count()==take?new MaterialSlot(Kind.EMPTY,"",0):new MaterialSlot(Kind.RAW,slot.item(),slot.count()-take));
            }
            if(needed>0)return Optional.empty();
        }
        var slots=new ArrayList<>(reserved);int remaining=recipe.outputCount();
        for(int i=0;i<slots.size()&&remaining>0;i++){
            var slot=slots.get(i);if(slot.kind()!=Kind.PRODUCT)continue;
            int add=Math.min(remaining,outputLimit-slot.count());remaining-=add;
            slots.set(i,new MaterialSlot(Kind.PRODUCT,recipe.product(),slot.count()+add));
        }
        for(int i=0;i<slots.size()&&remaining>0;i++){
            if(slots.get(i).kind()!=Kind.EMPTY)continue;
            int add=Math.min(remaining,outputLimit);remaining-=add;
            slots.set(i,new MaterialSlot(Kind.PRODUCT,recipe.product(),add));
        }
        return remaining==0?Optional.of(new Plan(reserved,slots)):Optional.empty();
    }
}
