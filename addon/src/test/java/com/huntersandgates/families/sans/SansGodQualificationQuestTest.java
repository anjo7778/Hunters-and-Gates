package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SansGodQualificationQuestTest {
    @Test void freshEvidenceBoundedPersistenceAndSingleClaim() { SansGodQualificationQuestChecks.main(new String[0]); }
    @Test void questUsesDistinctIdsAndExistingNativeSansRoots() {
        var ids = new HashSet<String>();
        for (var goal : SansGodQualificationQuest.goals()) {
            assertTrue(ids.add(goal.challenge().id()));
            assertFalse(goal.challenge().allowsTraining());
            for (var id : goal.challenge().abilities()) {
                var ability = PowerCatalog.get().abilities().get(id);
                assertNotNull(ability, id); assertEquals("sans", ability.family(), id);
            }
        }
        assertEquals(10, ids.size());
    }
}
