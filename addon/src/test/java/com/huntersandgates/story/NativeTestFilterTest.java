package com.huntersandgates.story;

import com.huntersandgates.test.support.NativeTestFilter;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeTestFilterTest {
    private static final List<String> TESTS = List.of("huntersgates:god_native_acquisition", "first.temple", "second_story", "unrelated");
    private static List<String> select(String filter, List<String> names) {
        var pattern = NativeTestFilter.pattern(filter);
        return names.stream().filter(name -> pattern.matcher(name).find()).toList();
    }
    @Test void bothSelectorsComposeIdempotentlyForExactRegexAndLegacyLiteralLists() {
        for (String filter : List.of("^huntersgates:god_native_acquisition$", "first.temple,SECOND_STORY", "temple|story"))
            assertEquals(select(filter, TESTS), select(filter, select(filter, TESTS)));
        assertEquals(List.of(TESTS.getFirst()), select("^huntersgates:god_native_acquisition$", TESTS));
        assertEquals(List.of("first.temple", "second_story"), select(" first.temple,SECOND_STORY ", TESTS));
        assertFalse(NativeTestFilter.pattern("first.temple,second_story").matcher("firstXtemple").find());
    }
    @Test void unsetSelectionPreservesTheFullSuiteAndMalformedFiltersFailClosed() {
        assertEquals(TESTS, select("", TESTS));
        assertThrows(IllegalArgumentException.class, () -> NativeTestFilter.pattern(",, "));
        assertThrows(IllegalArgumentException.class, () -> NativeTestFilter.pattern("["));
        assertThrows(IllegalArgumentException.class, () -> NativeTestFilter.pattern("x".repeat(4097)));
    }
}
