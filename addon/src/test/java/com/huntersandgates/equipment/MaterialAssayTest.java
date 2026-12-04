package com.huntersandgates.equipment;

import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialAssayTest {
    @Test void onlyTheNineReviewedOriginalRecipesCanDescribeAnAssay(){
        var inputs=new HashSet<String>();var recipes=new HashSet<String>();
        for(var metal:GateDepositPlan.Metal.values()){
            var original=new MaterialAssay(metal,50);
            assertEquals(original,MaterialAssay.forRecipe(original.recipe(),50).orElseThrow());
            assertTrue(inputs.add(original.input()));assertTrue(recipes.add(original.recipe()));
            assertEquals(original.recipe(),original.output());assertEquals("minecraft:coal",original.fuel());
        }
        assertEquals(9,recipes.size());assertEquals(9,MaterialAssay.MAX_RECIPES);
        assertTrue(MaterialAssay.forRecipe("minecraft:iron_ingot",50).isEmpty());
        assertTrue(MaterialAssay.forRecipe("huntersgates:eternal_aegis",50).isEmpty());
        assertTrue(MaterialAssay.forRecipe("huntersgates:mithril_ingot",-1).isEmpty());
    }
    @Test void elapsedTimeOrPartialWorkCannotBecomeACompletedResearchReceipt(){
        var assay=new MaterialAssay(GateDepositPlan.Metal.MITHRIL,100);
        assertTrue(assay.validEscrow("WORKING",0,3,100,2,1));
        assertTrue(assay.validEscrow("WORKING",2,3,900,2,1));
        assertFalse(assay.validEscrow("READY",2,3,900,0,1));
        assertFalse(assay.validEscrow("READY",3,3,102,0,1));
        assertFalse(assay.validEscrow("READY",3,3,103,2,1));
        assertFalse(assay.validEscrow("WORKING",3,3,103,2,1));
        assertTrue(assay.validEscrow("READY",3,3,103,0,1));
        assertThrows(IllegalArgumentException.class,()->new MaterialAssay.Discovery(UUID.randomUUID(),UUID.randomUUID(),assay,10,3,102,500));
    }
    @Test void CancelledOriginalsAndClaimedOutputsHaveDifferentCustodyShapes(){
        var assay=new MaterialAssay(GateDepositPlan.Metal.ARGENTITE,10);
        assertTrue(assay.validEscrow("CANCELLED",1,3,11,2,0));
        assertFalse(assay.validEscrow("CANCELLED",1,3,11,2,1));
        assertFalse(assay.validEscrow("CANCELLED",3,3,13,2,0));
        assertTrue(assay.validEscrow("CLAIMED",1,3,11,0,0));
        assertTrue(assay.validEscrow("CLAIMED",3,3,13,0,0));
        assertFalse(assay.validEscrow("CLAIMED",3,3,13,0,1));
    }
    @Test void aRetryMustMatchEveryOriginalPaidWorkField(){
        var assay=new MaterialAssay(GateDepositPlan.Metal.ADAMANTITE,30);
        var id=UUID.randomUUID();var specialist=UUID.randomUUID();
        var first=new MaterialAssay.Discovery(id,specialist,assay,100,2,33,600);
        assertTrue(first.sameWork(new MaterialAssay.Discovery(id,specialist,assay,100,2,33,900)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(UUID.randomUUID(),specialist,assay,100,2,33,600)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(id,UUID.randomUUID(),assay,100,2,33,600)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(id,specialist,assay,101,2,33,600)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(id,specialist,assay,100,1,33,600)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(id,specialist,assay,100,2,34,600)));
        assertFalse(first.sameWork(new MaterialAssay.Discovery(id,specialist,new MaterialAssay(GateDepositPlan.Metal.MITHRIL,30),100,2,33,600)));
        assertThrows(IllegalArgumentException.class,()->new MaterialAssay.Discovery(id,specialist,assay,0,2,33,600));
    }
}
