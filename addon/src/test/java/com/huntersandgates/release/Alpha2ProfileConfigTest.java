package com.huntersandgates.release;

import static org.junit.jupiter.api.Assertions.*;
import com.electronwill.nightconfig.core.CommentedConfig;
import java.util.List;
import org.junit.jupiter.api.Test;

class Alpha2ProfileConfigTest {
    @Test void missingSettingStillReceivesTheOriginalLegacyDefault() {
        var config = CommentedConfig.inMemory();
        Alpha1Profile.SPEC.correct(config);
        Object value = config.get("profile");
        assertEquals("legacy", value);
        assertEquals(Alpha1Policy.LEGACY, Alpha1Policy.configured(value));
    }

    @Test void neoForgeCorrectionPreservesEveryExactSupportedSelection() {
        for (String profile : new String[]{"legacy", "alpha1-awakening-v1", "alpha2-age-of-monarchs-v1"}) {
            var config = CommentedConfig.inMemory();
            config.set("profile", profile);
            Alpha1Profile.SPEC.correct(config);
            Object value = config.get("profile");
            assertEquals(profile, value);
            assertEquals(profile, Alpha1Policy.configured(value));
        }
    }

    @Test void neoForgeDoesNotCorrectUnknownOrWrongTypeSelectionsIntoLegacy() {
        for (Object invalid : new Object[]{"unknown", "", "alpha2-age-of-monarchs-v1 ",
                " alpha1-awakening-v1", "legacy\n", true, 2, 2.0, List.of("alpha2-age-of-monarchs-v1")}) {
            var config = CommentedConfig.inMemory();
            config.set("profile", invalid);
            Alpha1Profile.SPEC.correct(config);
            Object value = config.get("profile");
            assertEquals(invalid, value);
            assertThrows(IllegalStateException.class, () -> Alpha1Policy.configured(value));
        }
        var config = CommentedConfig.inMemory();
        var nested = config.createSubConfig();
        nested.set("name", "alpha2-age-of-monarchs-v1");
        config.set("profile", nested);
        Alpha1Profile.SPEC.correct(config);
        Object value = config.get("profile");
        assertSame(nested, value);
        assertThrows(IllegalStateException.class, () -> Alpha1Policy.configured(value));
    }
}
