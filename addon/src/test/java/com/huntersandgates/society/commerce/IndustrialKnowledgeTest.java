package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.EquipmentPriceRules.Grade;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.IndustrialKnowledge.*;

class IndustrialKnowledgeTest {
    @Test void eraSuppliesContextNotInventedProduction(){
        assertEquals(new Terms(Status.UNOBSERVED,0),terms(Era.UNKNOWN,Grade.X,null));
        assertEquals(new Terms(Status.EXPERIMENTAL,1),terms(Era.FIRST_AWAKENING,Grade.C,null));
        assertEquals(new Terms(Status.EXPERIMENTAL,2),terms(Era.VETERAN,Grade.X,null));
        assertEquals(new Terms(Status.HISTORICAL_CONTEXT,0),terms(Era.ESTABLISHED,Grade.A,null));
        assertEquals(new Terms(Status.EXPERIMENTAL,1),terms(Era.DEVELOPING,Grade.S,null));
    }
    @Test void actualRepeatedManufacturingOutweighsEraContext(){
        var first=new Evidence(1,5,5);
        assertEquals(new Terms(Status.MANUFACTURED,0),terms(Era.FIRST_AWAKENING,Grade.X,first));
        var repeated=first.observe(6).observe(8);
        assertEquals(new Evidence(3,5,8),repeated);
        assertEquals(new Terms(Status.REPEATED,0),terms(Era.UNKNOWN,Grade.X,repeated));
        assertThrows(IllegalArgumentException.class,()->repeated.observe(7));
        assertEquals(Long.MAX_VALUE,new Evidence(Long.MAX_VALUE,0,1).observe(2).completedOrders());
    }
    @Test void canonicalCountryAndRecipeIdentitiesDoNotAlias(){
        var first=new Key(42,0,"huntersgates:argentite_ingot","huntersgates:argentite_ingot");
        assertNotEquals(first,new Key(42,1,first.recipe(),first.item()));
        assertNotEquals(first,new Key(43,0,first.recipe(),first.item()));
        assertNotEquals(first,new Key(42,0,"huntersgates:another_recipe",first.item()));
        assertThrows(IllegalArgumentException.class,()->new Key(42,32,first.recipe(),first.item()));
        assertThrows(IllegalArgumentException.class,()->new Key(42,0,"display name",first.item()));
    }
}
