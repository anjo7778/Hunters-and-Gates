package com.huntersandgates.citylife;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.citylife.RepairProductionPlan.*;

final class RepairProductionPlanTest {
    @Test void exactInputsAndFullOutputIncludingBarsSurplus(){
        assertEquals(7,Recipe.CISTERN.inputCount);
        assertEquals(6,Recipe.BARS.inputCount);
        assertEquals(9,Recipe.COPPER.inputCount);
        assertTrue(plan(Recipe.IRON,List.of(new Slot(Kind.RAW,8)),64).isEmpty());
        assertTrue(plan(Recipe.BARS,List.of(new Slot(Kind.RAW,7),new Slot(Kind.OTHER,0)),64).isEmpty());
        var before=List.of(new Slot(Kind.RAW,6),new Slot(Kind.PRODUCT,63),new Slot(Kind.OTHER,0));
        assertEquals(List.of(new Slot(Kind.PRODUCT,15),new Slot(Kind.PRODUCT,64),new Slot(Kind.OTHER,0)),
                plan(Recipe.BARS,before,64).orElseThrow());
        assertEquals(new Slot(Kind.RAW,6),before.getFirst());
        assertTrue(Recipe.find("minecraft:diamond_block").isEmpty());
    }
    @Test void isolatedWorkshopFurnaceUsesEightPlainStoneWithoutGeneralRecipeAdmission(){
        assertEquals(8,Recipe.WORKSHOP_FURNACE.inputCount);
        assertEquals(1,Recipe.WORKSHOP_FURNACE.outputCount);
        assertTrue(Recipe.find("minecraft:furnace").isEmpty());
        assertTrue(plan(Recipe.WORKSHOP_FURNACE,List.of(new Slot(Kind.RAW,7),new Slot(Kind.EMPTY,0)),64).isEmpty());
        assertTrue(plan(Recipe.WORKSHOP_FURNACE,List.of(new Slot(Kind.RAW,9),new Slot(Kind.OTHER,0)),64).isEmpty());
        assertEquals(List.of(new Slot(Kind.RAW,1),new Slot(Kind.OTHER,0),new Slot(Kind.PRODUCT,1)),
                plan(Recipe.WORKSHOP_FURNACE,List.of(new Slot(Kind.RAW,9),new Slot(Kind.OTHER,0),new Slot(Kind.EMPTY,0)),64).orElseThrow());
    }
    @Test void generatedSlotCasesPreserveEveryUnrelatedSlotAndConserveMaterial(){
        var random=new Random(6105);
        for(var recipe:Recipe.values())for(int n=0;n<1000;n++){
            int cap=1+random.nextInt(64),size=1+random.nextInt(27);
            var original=new ArrayList<Slot>();int raw=0,product=0,empty=0,freed=0,needed=recipe.inputCount;
            for(int i=0;i<size;i++){
                var kind=Kind.values()[random.nextInt(4)];
                int count=switch(kind){case RAW->1+random.nextInt(64);case PRODUCT->1+random.nextInt(cap);default->0;};
                original.add(new Slot(kind,count));
                if(kind==Kind.RAW){raw+=count;if(needed>=count){freed++;needed-=count;}else needed=0;}
                else if(kind==Kind.PRODUCT)product+=count;
                else if(kind==Kind.EMPTY)empty++;
            }
            long room=(long)(empty+freed)*cap+original.stream().filter(s->s.kind()==Kind.PRODUCT).mapToInt(s->cap-s.count()).sum();
            var copy=List.copyOf(original);var result=plan(recipe,original,cap);
            assertEquals(raw>=recipe.inputCount&&room>=recipe.outputCount,result.isPresent());
            assertEquals(copy,original);
            if(result.isPresent()){
                var after=result.get();assertEquals(size,after.size());
                assertEquals(raw-recipe.inputCount,after.stream().filter(s->s.kind()==Kind.RAW).mapToInt(Slot::count).sum());
                assertEquals(product+recipe.outputCount,after.stream().filter(s->s.kind()==Kind.PRODUCT).mapToInt(Slot::count).sum());
                assertTrue(after.stream().filter(s->s.kind()==Kind.PRODUCT).allMatch(s->s.count()<=cap));
                for(int i=0;i<size;i++)if(original.get(i).kind()==Kind.OTHER)assertEquals(original.get(i),after.get(i));
            }
        }
    }
}
