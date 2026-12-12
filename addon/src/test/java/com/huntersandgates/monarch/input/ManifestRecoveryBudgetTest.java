package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.ManifestRecoveryBudget;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManifestRecoveryBudgetTest {
    @Test void activationOrBaseRecoveryAloneCannotSelfFundManifestation(){
        var budget=new ManifestRecoveryBudget(ManifestRecoveryBudget.Resource.PLAYER_MANA);
        try(var permit=budget.naturalRecovery(1,1000,1000)){assertEquals(0,permit.maximumAdditional());permit.committed(0);}
        assertTrue(budget.upkeepPaid(1,10));
        try(var permit=budget.naturalRecovery(2,100,100)){assertEquals(5,permit.maximumAdditional());permit.committed(5);}
        try(var permit=budget.naturalRecovery(3,100,100)){assertEquals(0,permit.maximumAdditional());}
        assertTrue(budget.withinPaidBound());
    }
    @Test void abundantUpkeepCannotExceedHalfThisPlayerRecoveryOrActualRoom(){
        var budget=new ManifestRecoveryBudget(ManifestRecoveryBudget.Resource.PLAYER_MANA);budget.upkeepPaid(1,1000);
        try(var permit=budget.naturalRecovery(1,10,1000)){assertEquals(5,permit.maximumAdditional());assertFalse(permit.permits(5.0000001));permit.committed(5);}
        try(var permit=budget.naturalRecovery(2,10,2)){assertEquals(2,permit.maximumAdditional());permit.committed(2);}
        try(var permit=budget.naturalRecovery(3,0,1000)){assertEquals(0,permit.maximumAdditional());}
    }
    @Test void nativeIntegerFatigueRoundsAcrossRealEventsWithoutASeparateBankOrFutureBurst(){
        var budget=new ManifestRecoveryBudget(ManifestRecoveryBudget.Resource.NATIVE_NPC_FATIGUE);budget.upkeepPaid(1,10);
        try(var permit=budget.naturalRecovery(1,1,100)){assertEquals(0,permit.maximumAdditional());permit.committed(0);}
        try(var permit=budget.naturalRecovery(2,1,100)){assertEquals(1,permit.maximumAdditional());assertFalse(permit.permits(.5));permit.committed(1);}
        try(var permit=budget.naturalRecovery(3,100,0)){assertEquals(0,permit.maximumAdditional());}
        try(var permit=budget.naturalRecovery(4,0,100)){assertEquals(0,permit.maximumAdditional());}
        assertTrue(budget.withinPaidBound());
    }
    @Test void replayNestedRecoveryAndEndedSourcesCannotGrantAdditionalNativeResource(){
        var budget=new ManifestRecoveryBudget(ManifestRecoveryBudget.Resource.PLAYER_MANA);
        assertTrue(budget.upkeepPaid(1,10));assertFalse(budget.upkeepPaid(1,10));
        var permit=budget.naturalRecovery(1,10,10);
        assertThrows(IllegalStateException.class,()->budget.naturalRecovery(2,10,10));
        permit.committed(5);assertFalse(permit.permits(5));
        assertThrows(IllegalStateException.class,()->budget.naturalRecovery(1,10,10));
        budget.end();assertFalse(budget.upkeepPaid(2,10));
        assertThrows(IllegalStateException.class,()->budget.naturalRecovery(2,10,10));
    }
}
