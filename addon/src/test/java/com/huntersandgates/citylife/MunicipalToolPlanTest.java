package com.huntersandgates.citylife;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalToolPlanTest {
    private static MunicipalToolPlan.Slot stock(String item,int count){return new MunicipalToolPlan.Slot(MunicipalToolPlan.Kind.ORDINARY,"minecraft:"+item,count,item.equals("iron_pickaxe")?1:64);}
    @Test void nativeMixedRecipeCanConsumeSplitInputsWithoutBorrowingForeignSlots(){
        var original=List.of(stock("iron_ingot",1),stock("iron_ingot",2),stock("stick",1),stock("stick",1),MunicipalToolPlan.Slot.other());
        var after=MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PICKAXE,original,1).orElseThrow();
        assertEquals(1,MunicipalToolPlan.count(after,"minecraft:iron_pickaxe"));assertEquals(0,MunicipalToolPlan.count(after,"minecraft:iron_ingot"));assertEquals(0,MunicipalToolPlan.count(after,"minecraft:stick"));
        assertEquals(original.getLast(),after.getLast());assertEquals(3,MunicipalToolPlan.count(original,"minecraft:iron_ingot"));assertThrows(UnsupportedOperationException.class,()->after.clear());
    }
    @Test void sufficientRawMaterialStillNeedsRoomForTheCompleteActualBatch(){
        var full=List.of(stock("oak_log",2),MunicipalToolPlan.Slot.other());
        assertTrue(MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PLANKS,full,64).isEmpty());assertEquals(2,MunicipalToolPlan.count(full,"minecraft:oak_log"));
        var freesOwnSlot=List.of(stock("oak_log",1),MunicipalToolPlan.Slot.other());
        assertEquals(4,MunicipalToolPlan.count(MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PLANKS,freesOwnSlot,64).orElseThrow(),"minecraft:oak_planks"));
    }
    @Test void threeFiniteNativeBatchesRetainSurplusAndStopOnceAToolExists(){
        List<MunicipalToolPlan.Slot> stock=List.of(stock("iron_ingot",3),stock("oak_log",1),MunicipalToolPlan.Slot.empty(),MunicipalToolPlan.Slot.empty());
        for(var expected:List.of(MunicipalToolPlan.Recipe.PLANKS,MunicipalToolPlan.Recipe.STICKS,MunicipalToolPlan.Recipe.PICKAXE)){
            assertEquals(expected,MunicipalToolPlan.next(stock).orElseThrow());stock=MunicipalToolPlan.plan(expected,stock,expected==MunicipalToolPlan.Recipe.PICKAXE?1:64).orElseThrow();
        }
        assertEquals(1,MunicipalToolPlan.count(stock,"minecraft:iron_pickaxe"));assertEquals(2,MunicipalToolPlan.count(stock,"minecraft:oak_planks"));assertEquals(2,MunicipalToolPlan.count(stock,"minecraft:stick"));assertTrue(MunicipalToolPlan.next(stock).isEmpty());
    }
    @Test void missingMetalOrComponentsCannotBecomeAnUnfundedToolingInput(){
        var insufficient=List.of(stock("iron_ingot",2),stock("oak_log",1),MunicipalToolPlan.Slot.empty());assertTrue(MunicipalToolPlan.next(insufficient).isEmpty());
        var foreignMetal=List.of(MunicipalToolPlan.Slot.other(),stock("stick",2),MunicipalToolPlan.Slot.empty());assertTrue(MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PICKAXE,foreignMetal,1).isEmpty());
        assertTrue(MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PICKAXE,List.of(),1).isEmpty());assertTrue(MunicipalToolPlan.plan(MunicipalToolPlan.Recipe.PICKAXE,insufficient,0).isEmpty());
    }
}
