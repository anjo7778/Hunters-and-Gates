package com.huntersandgates.citylife;

import java.util.*;

/** Exact finite native recipe slots; this model owns no inventory or timer. */
final class MunicipalToolPlan {
    enum Kind { EMPTY, ORDINARY, OTHER }
    record Slot(Kind kind,String item,int count,int limit){
        Slot{
            Objects.requireNonNull(kind);Objects.requireNonNull(item);
            if(kind==Kind.ORDINARY){
                if(!item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")||count<1||limit<1||limit>64||count>limit)throw new IllegalArgumentException("Invalid native recipe stock");
            }else if(!item.isEmpty()||count!=0||limit!=(kind==Kind.EMPTY?64:0))throw new IllegalArgumentException("Invalid native recipe marker");
        }
        static Slot empty(){return new Slot(Kind.EMPTY,"",0,64);}
        static Slot other(){return new Slot(Kind.OTHER,"",0,0);}
    }
    enum Recipe {
        PLANKS("oak_planks",4,1,1,"L",Map.of('L',"oak_log")),
        STICKS("stick",4,1,2,"PP",Map.of('P',"oak_planks")),
        PICKAXE("iron_pickaxe",1,3,3,"III.S..S.",Map.of('I',"iron_ingot",'S',"stick"));
        final String product,pattern;final int count,width,height;final Map<Character,String> symbols;final Map<String,Integer> ingredients;
        Recipe(String product,int count,int width,int height,String pattern,Map<Character,String> raw){
            this.product="minecraft:"+product;this.count=count;this.width=width;this.height=height;this.pattern=pattern;
            var symbols=new LinkedHashMap<Character,String>();raw.forEach((key,value)->symbols.put(key,"minecraft:"+value));this.symbols=Map.copyOf(symbols);
            var needed=new LinkedHashMap<String,Integer>();for(char symbol:pattern.toCharArray())if(symbol!='.')needed.merge(this.symbols.get(symbol),1,Integer::sum);ingredients=Map.copyOf(needed);
        }
    }
    private MunicipalToolPlan(){}
    static int count(List<Slot> stock,String item){return stock.stream().filter(s->s.kind==Kind.ORDINARY&&s.item.equals(item)).mapToInt(Slot::count).sum();}
    static Optional<List<Slot>> plan(Recipe recipe,List<Slot> original,int outputLimit){
        Objects.requireNonNull(recipe);Objects.requireNonNull(original);
        if(original.isEmpty()||original.size()>27||original.stream().anyMatch(Objects::isNull)||outputLimit<1||outputLimit>64||recipe.count>64)return Optional.empty();
        var slots=new ArrayList<>(original);
        for(var ingredient:recipe.ingredients.entrySet()){
            int left=ingredient.getValue();
            for(int index=0;index<slots.size()&&left>0;index++){
                var slot=slots.get(index);if(slot.kind!=Kind.ORDINARY||!slot.item.equals(ingredient.getKey()))continue;
                int used=Math.min(left,slot.count);left-=used;slots.set(index,used==slot.count?Slot.empty():new Slot(Kind.ORDINARY,slot.item,slot.count-used,slot.limit));
            }
            if(left>0)return Optional.empty();
        }
        int left=recipe.count;
        for(int index=0;index<slots.size()&&left>0;index++){
            var slot=slots.get(index);if(slot.kind!=Kind.ORDINARY||!slot.item.equals(recipe.product)||slot.limit!=outputLimit)continue;
            int added=Math.min(left,slot.limit-slot.count);left-=added;if(added>0)slots.set(index,new Slot(Kind.ORDINARY,slot.item,slot.count+added,slot.limit));
        }
        for(int index=0;index<slots.size()&&left>0;index++)if(slots.get(index).kind==Kind.EMPTY){
            int added=Math.min(left,outputLimit);left-=added;slots.set(index,new Slot(Kind.ORDINARY,recipe.product,added,outputLimit));
        }
        return left==0?Optional.of(List.copyOf(slots)):Optional.empty();
    }
    /** One bounded prerequisite edge per call; no recursion or invented input. */
    static Optional<Recipe> next(List<Slot> stock){
        if(count(stock,"minecraft:iron_pickaxe")>0)return Optional.empty();
        if(count(stock,"minecraft:iron_ingot")<3)return Optional.empty();
        if(count(stock,"minecraft:stick")>=2)return plan(Recipe.PICKAXE,stock,1).map(ignored->Recipe.PICKAXE);
        if(count(stock,"minecraft:oak_planks")>=2)return plan(Recipe.STICKS,stock,64).map(ignored->Recipe.STICKS);
        return plan(Recipe.PLANKS,stock,64).map(ignored->Recipe.PLANKS);
    }
}
