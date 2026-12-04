package com.huntersandgates.evolution.time;

import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarPreferencesSavedDataTest {
    private static CalendarPreferences preferences() {
        return CalendarPreferences.defaults(42).withOffset(0, 1, -300).withOffset(1, 0, 330)
                .withNotice(2, new CalendarPreferences.AnnualNotice("founding", 1, 7, 15, "Founding Day", 5))
                .withNotice(3, new CalendarPreferences.AnnualNotice("festival", -1, 12, 31, "Year's End Festival"))
                .withOpening(4, 1, CalendarPreferences.Service.ACADEMY, new CalendarPreferences.OpeningWindow(31, 540, 1020));
    }
    private static CompoundTag payload() { return CalendarPreferencesSavedData.create(preferences()).save(new CompoundTag(), null); }

    @Test void exactOriginalCountryIdsNoticesHoursAndRevisionSurviveCanonicalNbtRoundtrip() {
        var tag = payload(); var saved = CalendarPreferencesSavedData.load(tag, null);
        assertTrue(saved.healthy(42)); assertFalse(saved.healthy(43)); assertFalse(saved.isDirty());
        assertEquals(preferences(), saved.state()); assertEquals(tag, saved.save(new CompoundTag(), null));
        assertEquals(0, tag.getList("country_offsets", Tag.TAG_COMPOUND).getCompound(0).getInt("country"));
        assertEquals(-1, tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).getInt("country"));
        assertFalse(tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).contains("closed_services"));
        assertEquals(5, tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(1).getInt("closed_services"));
        tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).putString("title", "Changed caller copy");
        assertEquals(preferences(), saved.state());
    }

    @Test void unknownFieldsSchemaTypesDatesAndDuplicateIdentitiesRemainReadOnlyAndIntact() {
        for (int variant = 0; variant < 17; variant++) {
            var tag = payload();
            switch (variant) {
                case 0 -> tag.putInt("schema", 2);
                case 1 -> tag.putInt("calendar_version", 2);
                case 2 -> tag.putString("future_owned_field", "retain exactly");
                case 3 -> tag.putInt("revision", 5);
                case 4 -> tag.putLong("revision", -1);
                case 5 -> tag.getList("country_offsets", Tag.TAG_COMPOUND).getCompound(0).putInt("minutes", 0);
                case 6 -> tag.getList("country_offsets", Tag.TAG_COMPOUND).getCompound(0).putInt("country", 32);
                case 7 -> tag.getList("country_offsets", Tag.TAG_COMPOUND).add(tag.getList("country_offsets", Tag.TAG_COMPOUND).getCompound(0).copy());
                case 8 -> {
                    var notice = tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0);
                    notice.putInt("month", 2); notice.putInt("day", 29);
                }
                case 9 -> tag.getList("annual_notices", Tag.TAG_COMPOUND).add(tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).copy());
                case 10 -> tag.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).putInt("weekdays", 0);
                case 11 -> tag.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).putString("service", "UNKNOWN_OWNER");
                case 12 -> { var wrong = new ListTag(); wrong.add(StringTag.valueOf("not a compound")); tag.put("country_offsets", wrong); }
                case 13 -> tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(1).putInt("closed_services", 8);
                case 14 -> tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(1).putInt("closed_services", 0);
                case 15 -> tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(1).putByte("closed_services", (byte) 1);
                case 16 -> tag.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).putInt("closed_services", 1);
            }
            var original = tag.copy(); var loaded = CalendarPreferencesSavedData.load(tag, null);
            assertFalse(loaded.healthy(), "variant " + variant); assertFalse(loaded.isDirty());
            assertThrows(IllegalStateException.class, loaded::state);
            tag.putString("later_caller_change", "not part of original");
            assertEquals(original, loaded.save(new CompoundTag(), null), "variant " + variant);
        }
    }

    @Test void noncanonicalOrderingAndExcessiveListsCannotBeSilentlyNormalizedIntoNewPolicy() {
        var unsorted = payload(); var offsets = unsorted.getList("country_offsets", Tag.TAG_COMPOUND);
        var first = offsets.getCompound(0).copy(); var second = offsets.getCompound(1).copy();
        offsets.set(0, second); offsets.set(1, first);
        var unknown = CalendarPreferencesSavedData.load(unsorted, null);
        assertFalse(unknown.healthy()); assertEquals(unsorted, unknown.save(new CompoundTag(), null));
        var excessive = payload(); var notices = excessive.getList("annual_notices", Tag.TAG_COMPOUND);
        while (notices.size() <= CalendarPreferences.MAX_NOTICES) {
            var copy = notices.getCompound(0).copy(); copy.putString("id", "n" + notices.size()); notices.add(copy);
        }
        assertFalse(CalendarPreferencesSavedData.load(excessive, null).healthy());
    }

    @Test void stateReplacementRequiresTheExactPriorObjectOneRevisionAndSameWorld() {
        var saved = CalendarPreferencesSavedData.create(preferences()); var original = saved.state();
        saved.setDirty(false); saved.replace(original, original); assertFalse(saved.isDirty());
        var next = original.withOffset(original.revision(), 0, 60); saved.replace(original, next);
        assertTrue(saved.isDirty()); assertSame(next, saved.state());
        assertThrows(IllegalStateException.class, () -> saved.replace(original, next));
        assertThrows(IllegalArgumentException.class, () -> saved.replace(next,
                new CalendarPreferences(43, next.revision() + 1, 1, Map.of(), List.of(), Map.of())));
        assertThrows(IllegalArgumentException.class, () -> saved.replace(next,
                new CalendarPreferences(42, next.revision() + 2, 1, Map.of(), List.of(), Map.of())));
        assertThrows(IllegalStateException.class, () -> CalendarPreferencesSavedData.unreadableFile().save(new CompoundTag(), null));
    }
}
