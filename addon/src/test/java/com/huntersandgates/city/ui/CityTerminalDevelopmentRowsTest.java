package com.huntersandgates.city.ui;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityTerminalDevelopmentRowsTest {
    @Test
    void developmentStatusRespectsRowBudgetAndRetainsEveryObservation() {
        for (int count : new int[]{0, 1, 3, 4, 6, 7, 10}) {
            var observations = new ArrayList<String>();
            for (int i = 0; i < count; i++) observations.add("Development observation " + i);
            var rows = CityTerminalPortal.developmentRows(observations);
            assertEquals((count + 2) / 3, rows.size());
            assertEquals(observations, rows.stream().flatMap(r -> r.lines().stream()).toList());
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.get(i);
                assertFalse(row.lines().isEmpty());
                assertTrue(row.lines().size() <= 3);
                assertTrue(row.actions().isEmpty());
                assertEquals(i == 0 ? "Local development" : "Local development (continued)", row.title());
            }
            observations.clear();
            assertEquals(count, rows.stream().mapToInt(r -> r.lines().size()).sum());
        }
    }

    @Test
    void networkRowBudgetRemainsStrict() {
        assertThrows(IllegalArgumentException.class, () ->
                new CityTerminalNetwork.Row("Invalid", List.of("a", "b", "c", "d"), List.of()));
    }
}
