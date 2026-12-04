package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class StoryControlLayoutTest {
    @Test void campaignActionsStayInsideThePanelAndAboveNavigationAtSupportedSizes() {
        for (int width : new int[]{224, 304, 464, 624, 780}) for (int count = 0; count <= 8; count++) {
            var layout = StoryControlLayout.forChoices(width, count);
            for (int i = 0; i < count; i++) {
                assertTrue(layout.x(8, i) >= 8);
                assertTrue(layout.x(8, i) + layout.buttonWidth() <= width + 8);
                assertTrue(layout.y(360, i) + 20 < 360 - 28);
                for (int j = 0; j < i; j++) {
                    boolean overlap = layout.x(8, i) < layout.x(8, j) + layout.buttonWidth()
                            && layout.x(8, j) < layout.x(8, i) + layout.buttonWidth()
                            && layout.y(360, i) < layout.y(360, j) + 20
                            && layout.y(360, j) < layout.y(360, i) + 20;
                    assertFalse(overlap);
                }
            }
            var text = new ReadingLayout(360 - layout.reservedHeight(), 76, 11, 100, 0);
            assertTrue(text.y(text.end - 1) + 11 < layout.y(360, 0));
        }
    }
}
