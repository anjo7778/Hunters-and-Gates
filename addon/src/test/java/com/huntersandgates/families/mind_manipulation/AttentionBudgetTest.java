package com.huntersandgates.families.mind_manipulation;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AttentionBudgetTest {
    @Test void releasingAttentionCannotRefundOrRecontrolTheSameTarget() {
        var budget = new AttentionBudget(6);
        var first = UUID.randomUUID();
        assertTrue(budget.engage(first));
        budget.release(first);
        assertFalse(budget.engage(first));
        assertEquals(5, budget.remaining());
        for (int i=0; i<5; i++) { var target=UUID.randomUUID(); assertTrue(budget.engage(target)); budget.release(target); }
        assertFalse(budget.engage(UUID.randomUUID()));
        assertEquals(0, budget.remaining());
    }
    @Test void concurrentLinksStayBoundedEvenWithUnspentAttention() {
        var budget = new AttentionBudget(6);
        var first = UUID.randomUUID();
        assertTrue(budget.engage(first));
        assertTrue(budget.engage(UUID.randomUUID()));
        assertTrue(budget.engage(UUID.randomUUID()));
        assertFalse(budget.engage(UUID.randomUUID()));
        budget.release(first);
        assertTrue(budget.engage(UUID.randomUUID()));
        assertEquals(3, budget.active());
        assertThrows(IllegalArgumentException.class, () -> new AttentionBudget(7));
    }
}
