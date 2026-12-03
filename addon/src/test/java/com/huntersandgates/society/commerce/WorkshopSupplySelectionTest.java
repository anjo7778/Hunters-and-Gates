package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.WorkshopSupplyCatalog;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopSupplySelectionTest {
    private static final String INGOT="huntersgates:argentite_ingot";
    private static final String PATTERN="slrforge:sword_blade_pattern";
    private static final String FUEL=WorkshopSupplyCatalog.FUEL;
    private static final NativeStationWorkPlan.Stage SHAPING=NativeStationWorkPlan.requirements(
        ResourceLocation.parse("huntersgates:forgeworks/shaping/argentite_sword_blade")).orElseThrow();
    private static WorkshopSupplySelection.Offer offer(String id,int count,long price,boolean local){
        return new WorkshopSupplySelection.Offer(UUID.randomUUID(),id,count,price,local);
    }
    @Test void noSpeculativePurchaseWithoutCompleteQualifiedSupplyRoute(){
        var ingots=offer(INGOT,2,3,true);
        var pattern=offer(PATTERN,1,2,true);
        var fuel=offer(FUEL,1,4,true);
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),List.of(ingots),100,"SHAPING",0,true).isEmpty());
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),List.of(ingots,pattern,fuel),8,"SHAPING",0,true).isEmpty());
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),List.of(ingots,pattern,fuel),100,"SHAPING",0,false).isEmpty());
        var plan=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),List.of(ingots,pattern,fuel),9,"SHAPING",0,true).getFirst();
        assertEquals(9,plan.price());assertEquals(4,plan.missing());assertTrue(plan.fuelNeeded());
        assertEquals(Set.of(ingots,pattern,fuel),Set.copyOf(plan.offers()));
        assertTrue(WorkshopSupplySelection.plans(List.of(),Map.of(),List.of(ingots,pattern,fuel),100,"SHAPING",100,true).isEmpty());
    }
    @Test void prioritizeLocalWholeLotsAndNeverBuyLargeSurplusOrDuplicatePattern(){
        var local=offer(INGOT,1,3,true);var remote=offer(INGOT,1,2,false);
        var excess=offer(INGOT,64,1,true);
        var plans=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(INGOT,1,PATTERN,1),
            List.of(excess,remote,local),10,"SHAPING",50,false);
        assertEquals(List.of(local),plans.getFirst().offers());
        assertThrows(IllegalArgumentException.class,()->offer(PATTERN,2,1,true));
        assertThrows(IllegalArgumentException.class,()->offer("minecraft:bedrock",1,1,true));
        var supplied=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(INGOT,2,PATTERN,1),
            List.of(local,remote),10,"SHAPING",50,false).getFirst();
        assertTrue(supplied.offers().isEmpty());assertFalse(supplied.fuelNeeded());
    }
    @Test void expensiveLocalPreferenceCannotHideCompleteAffordableRoute(){
        var local=offer(INGOT,2,8,true);
        var remote=offer(INGOT,2,2,false);
        var pattern=offer(PATTERN,1,4,true);
        var fuel=offer(FUEL,1,4,true);
        var all=List.of(local,remote,pattern,fuel);
        var affordable=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),all,10,"SHAPING",0,true).getFirst();
        assertEquals(10,affordable.price());assertEquals(Set.of(remote,pattern,fuel),Set.copyOf(affordable.offers()));
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),all,9,"SHAPING",0,true).isEmpty());
        var localFirst=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),all,16,"SHAPING",0,true).getFirst();
        assertEquals(Set.of(local,pattern,fuel),Set.copyOf(localFirst.offers()));
    }
    @Test void oneCheapUnitCannotStrandAnOtherwiseAffordableBundle(){
        var single=offer(INGOT,1,2,true);var bundle=offer(INGOT,2,3,true);
        var pattern=offer(PATTERN,1,1,true);
        var plan=WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(),List.of(single,bundle,pattern),4,"SHAPING",50,false).getFirst();
        assertEquals(4,plan.price());assertEquals(Set.of(bundle,pattern),Set.copyOf(plan.offers()));
        assertEquals(3,plan.missing());assertFalse(plan.fuelNeeded());
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(PATTERN,1),List.of(single,single),10,"SHAPING",50,false).isEmpty(),
            "One real lot cannot appear as two independent offers");
        assertTrue(WorkshopSupplySelection.plans(List.of(SHAPING),Map.of(PATTERN,1),List.of(single),10,"SHAPING",50,false).isEmpty(),
            "One insufficient original is never counted twice");
    }
    @Test void fuelCrystalIsAdditionalToAnyCrystalConsumedByRecipe(){
        var stage=NativeStationWorkPlan.stages().stream().filter(s->s.inputs().contains(FUEL)).findFirst().orElseThrow();
        int required=Collections.frequency(stage.inputs(),FUEL);
        assertEquals(required,WorkshopSupplySelection.needs(stage,false).get(FUEL));
        assertEquals(required+1,WorkshopSupplySelection.needs(stage,true).get(FUEL));
    }
}
