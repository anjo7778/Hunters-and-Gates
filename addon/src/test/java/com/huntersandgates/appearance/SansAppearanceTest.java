package com.huntersandgates.appearance;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SansAppearanceTest {
    @Test void presetsMatchBundledDefinition() throws Exception {
        try (var input = SansAppearance.class.getResourceAsStream("/assets/huntersgates/appearance/sans.json")) {
            assertNotNull(input);
            JsonObject definition = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(SansAppearance.POWER_ID, definition.get("power").getAsString());
            assertEquals("classic", definition.get("default_preset").getAsString());
            var presets = definition.getAsJsonObject("presets");
            assertEquals(new HashSet<>(SansAppearance.presetIds()), presets.keySet());
            for (String id : SansAppearance.presetIds()) {
                var expected = presets.getAsJsonObject(id);
                var actual = SansAppearance.preset(id);
                assertEquals(id, actual.presetId());
                assertEquals(expected.get("intensity").getAsDouble(), actual.intensity());
                for (var channel : SansAppearance.Channel.values()) {
                    assertEquals(expected.getAsJsonObject("palette").get(channel.id()).getAsString(),
                            SansAppearance.hex(actual.rgb(channel)));
                }
                assertEquals(actual, SansAppearance.decode(actual.encode()).orElseThrow());
                assertTrue(actual.encode().length() <= SansAppearance.MAX_ENCODED_LENGTH);
            }
            assertEquals("#32ADFF", SansAppearance.hex(SansAppearance.SEMANTIC_BLUE));
        }
    }

    @Test void customColorsAreImmutableAndRoundTrip() {
        var original = SansAppearance.preset("crimson");
        var custom = original.withColor(SansAppearance.Channel.EYE, 0x123456).withIntensity(.9375);
        assertEquals("custom", custom.presetId());
        assertEquals(0xFF303D, original.rgb(SansAppearance.Channel.EYE));
        assertEquals(0x123456, custom.rgb(SansAppearance.Channel.EYE));
        assertEquals(custom, SansAppearance.decode(custom.encode()).orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> custom.colors().put(SansAppearance.Channel.EYE, 0));
        var mutable = new EnumMap<>(custom.colors());
        var copy = new SansAppearance(custom.intensity(), mutable);
        mutable.put(SansAppearance.Channel.EYE, 0);
        assertEquals(0x123456, copy.rgb(SansAppearance.Channel.EYE));
    }

    @Test void invalidInputDoesNotBecomeAValidSnapshot() {
        var classic = SansAppearance.CLASSIC;
        assertThrows(IllegalArgumentException.class, () -> classic.withIntensity(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> classic.withIntensity(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> classic.withIntensity(.09));
        assertThrows(IllegalArgumentException.class, () -> classic.withIntensity(1.01));
        assertThrows(IllegalArgumentException.class, () -> classic.withColor(SansAppearance.Channel.EYE, -1));
        assertThrows(IllegalArgumentException.class, () -> classic.withColor(SansAppearance.Channel.EYE, 0x1000000));
        for (String value : new String[]{"#abc", "0x112233", "red", "FF223344", " FF303D"}) {
            assertThrows(IllegalArgumentException.class, () -> SansAppearance.parseRgb(value));
        }
        assertEquals(0xFF303D, SansAppearance.parseRgb("#ff303d"));
        assertEquals(0xFF303D, SansAppearance.parseRgb("ff303d"));
        for (String raw : new String[]{"", "9:0.5:FFFFFF", "1:NaN:FFFFFF", "1:0.8:FFFFFF",
                classic.encode().replaceFirst("1:", "2:"), classic.encode().replace("0.85", "Infinity"),
                classic.encode() + ",FFFFFF", "a".repeat(129)}) {
            assertTrue(SansAppearance.decode(raw).isEmpty(), raw);
        }
        assertTrue(SansAppearance.decode(null).isEmpty());
    }

    @Test void glowDoesNotMakeBlackMaterialEmitLightOrHideBeamCore() {
        var dark = SansAppearance.CLASSIC.withColor(SansAppearance.Channel.BEAM_CORE, 0)
                .withColor(SansAppearance.Channel.SKULL, 0).withIntensity(.1);
        assertEquals(0xFF000000, dark.opaqueArgb(SansAppearance.Channel.SKULL));
        assertEquals(0xFF919191, dark.readableBeamCoreArgb());
        assertEquals(26, dark.glowArgb(SansAppearance.Channel.EYE) >>> 24);
        assertEquals(0xFFFFFFFF, SansAppearance.CLASSIC.readableBeamCoreArgb());
    }
}
