package com.huntersandgates.client.settings;

import com.huntersandgates.platform.PowerCatalog;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class SettingsGlyphsTest {
    @Test void eachCurrentFamilyHasDistinctValidArtwork() {
        var seen = new HashSet<SettingsGlyphs.Glyph>();
        for (String id : PowerCatalog.get().families().keySet()) {
            assertTrue(SettingsGlyphs.contains(id), "Missing settings glyph: " + id);
            var glyph = SettingsGlyphs.get(id);
            assertTrue(seen.add(glyph), "Duplicate settings glyph: " + id);
            int visible = 0;
            for (int y = 0; y < SettingsGlyphs.SIZE; y++) {
                for (int x = 0; x < SettingsGlyphs.SIZE; x++) {
                    int color = glyph.colorAt(x, y);
                    if (color != 0) {
                        assertEquals(255, color >>> 24);
                        visible++;
                    }
                }
            }
            assertTrue(visible >= 12, "Unreadable blank glyph: " + id);
        }
        assertEquals(PowerCatalog.get().families().size(), SettingsGlyphs.count());
    }

    @Test void futureFamilyFallbackIsSafe() {
        assertFalse(SettingsGlyphs.contains("future_unregistered_family"));
        assertNotNull(SettingsGlyphs.get("future_unregistered_family"));
    }
}
