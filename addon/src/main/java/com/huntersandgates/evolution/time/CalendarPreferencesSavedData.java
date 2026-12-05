package com.huntersandgates.evolution.time;

import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Strict, bounded preferences beside the original clock. Unknown payloads stay intact and read-only. */
public final class CalendarPreferencesSavedData extends SavedData {
    public static final String NAME = "huntersgates_calendar_preferences";
    public static final int SCHEMA = 3;
    private static final int LEGACY_SCHEMA = 1;
    private static final int WORKSHOP_SCHEMA = 2;
    private CalendarPreferences state;
    private final CompoundTag original;
    private final boolean unreadable;

    private CalendarPreferencesSavedData(CalendarPreferences state, CompoundTag original, boolean unreadable) {
        this.state = state; this.original = original == null ? null : original.copy(); this.unreadable = unreadable;
    }
    public static CalendarPreferencesSavedData create(CalendarPreferences state) {
        var saved = new CalendarPreferencesSavedData(Objects.requireNonNull(state), null, false);
        saved.setDirty(); return saved;
    }
    public static CalendarPreferencesSavedData unreadableFile() { return new CalendarPreferencesSavedData(null, null, true); }
    public boolean healthy() { return state != null && !unreadable; }
    public boolean healthy(long seed) { return healthy() && state.worldSeed() == seed; }
    public CalendarPreferences state() {
        if (!healthy()) throw new IllegalStateException("Calendar preferences are preserved read-only");
        return state;
    }
    public void replace(CalendarPreferences expected, CalendarPreferences next) {
        Objects.requireNonNull(next);
        if (!healthy() || state != expected) throw new IllegalStateException("Calendar preferences changed before commit");
        if (state.equals(next)) return;
        if (next.worldSeed() != state.worldSeed() || next.calendarVersion() != state.calendarVersion()
                || next.revision() != Math.incrementExact(state.revision()))
            throw new IllegalArgumentException("Invalid calendar preferences transition");
        state = next; setDirty();
    }

    public static CalendarPreferencesSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            keys(root, "schema", "calendar_version", "world_seed", "revision", "country_offsets", "annual_notices", "opening_windows");
            int schema = integer(root, "schema");
            if (schema != LEGACY_SCHEMA && schema != WORKSHOP_SCHEMA && schema != SCHEMA)
                throw new IllegalArgumentException("Unsupported calendar preferences schema");
            var offsets = new TreeMap<Integer, Integer>();
            for (Tag entry : list(root, "country_offsets", CalendarPreferences.MAX_COUNTRIES)) {
                var tag = (CompoundTag) entry; keys(tag, "country", "minutes");
                if (offsets.put(integer(tag, "country"), integer(tag, "minutes")) != null)
                    throw new IllegalArgumentException("Duplicate country offset");
            }
            var notices = new ArrayList<CalendarPreferences.AnnualNotice>();
            for (Tag entry : list(root, "annual_notices", CalendarPreferences.MAX_NOTICES)) {
                var tag = (CompoundTag) entry;
                if (tag.contains("closed_services")) keys(tag, "id", "country", "month", "day", "title", "closed_services");
                else keys(tag, "id", "country", "month", "day", "title");
                notices.add(new CalendarPreferences.AnnualNotice(string(tag, "id", 32), integer(tag, "country"),
                        integer(tag, "month"), integer(tag, "day"), string(tag, "title", CalendarPreferences.MAX_NOTICE_TITLE),
                        tag.contains("closed_services") ? integer(tag, "closed_services") : 0));
            }
            var openings = new TreeMap<CalendarPreferences.ScheduleKey, CalendarPreferences.OpeningWindow>();
            for (Tag entry : list(root, "opening_windows", CalendarPreferences.MAX_COUNTRIES * CalendarPreferences.Service.values().length)) {
                var tag = (CompoundTag) entry; keys(tag, "country", "service", "weekdays", "opens_minute", "closes_minute");
                var key = new CalendarPreferences.ScheduleKey(integer(tag, "country"),
                        CalendarPreferences.Service.valueOf(string(tag, "service", 16)));
                var value = new CalendarPreferences.OpeningWindow(integer(tag, "weekdays"), integer(tag, "opens_minute"), integer(tag, "closes_minute"));
                if (openings.put(key, value) != null) throw new IllegalArgumentException("Duplicate opening window");
            }
            var state = new CalendarPreferences(longNumber(root, "world_seed"), longNumber(root, "revision"),
                    integer(root, "calendar_version"), offsets, notices, openings);
            // Ordering, scalar types and absence of default offsets are part of the canonical bounded format.
            if (!encode(state).equals(root)) throw new IllegalArgumentException("Noncanonical calendar preferences");
            return new CalendarPreferencesSavedData(state, null, false);
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) {
            return new CalendarPreferencesSavedData(null, root, false);
        }
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        if (original != null) return original.copy();
        if (!healthy()) throw new IllegalStateException("Cannot replace an unreadable calendar preferences file");
        return encode(state);
    }
    private static CompoundTag encode(CalendarPreferences state) {
        // Unchanged original services retain their exact canonical version.
        // Each appended service requires its own explicitly selected version.
        boolean workshop = state.openings().keySet().stream().anyMatch(key -> key.service() == CalendarPreferences.Service.WORKSHOPS)
                || state.notices().stream().anyMatch(notice -> notice.closes(CalendarPreferences.Service.WORKSHOPS));
        boolean transport = state.openings().keySet().stream().anyMatch(key -> key.service() == CalendarPreferences.Service.PUBLIC_TRANSPORT)
                || state.notices().stream().anyMatch(notice -> notice.closes(CalendarPreferences.Service.PUBLIC_TRANSPORT));
        var root = new CompoundTag(); root.putInt("schema", transport ? SCHEMA : workshop ? WORKSHOP_SCHEMA : LEGACY_SCHEMA);
        root.putInt("calendar_version", state.calendarVersion());
        root.putLong("world_seed", state.worldSeed()); root.putLong("revision", state.revision());
        var offsets = new ListTag();
        state.countryOffsets().forEach((country, minutes) -> {
            var tag = new CompoundTag(); tag.putInt("country", country); tag.putInt("minutes", minutes); offsets.add(tag);
        });
        root.put("country_offsets", offsets);
        var notices = new ListTag();
        for (var notice : state.notices()) {
            var tag = new CompoundTag(); tag.putString("id", notice.id()); tag.putInt("country", notice.country());
            tag.putInt("month", notice.month()); tag.putInt("day", notice.day()); tag.putString("title", notice.title());
            if (notice.closedServices() != 0) tag.putInt("closed_services", notice.closedServices());
            notices.add(tag);
        }
        root.put("annual_notices", notices);
        var openings = new ListTag();
        state.openings().forEach((key, window) -> {
            var tag = new CompoundTag(); tag.putInt("country", key.country()); tag.putString("service", key.service().name());
            tag.putInt("weekdays", window.weekdays()); tag.putInt("opens_minute", window.opensMinute()); tag.putInt("closes_minute", window.closesMinute());
            openings.add(tag);
        });
        root.put("opening_windows", openings); return root;
    }
    private static void keys(CompoundTag tag, String... fields) {
        if (!tag.getAllKeys().equals(Set.of(fields))) throw new IllegalArgumentException("Unknown or missing calendar preferences fields");
    }
    private static int integer(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Expected int " + key);
        return tag.getInt(key);
    }
    private static long longNumber(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Expected long " + key);
        return tag.getLong(key);
    }
    private static String string(CompoundTag tag, String key, int maximum) {
        if (!tag.contains(key, Tag.TAG_STRING)) throw new IllegalArgumentException("Expected string " + key);
        String text = tag.getString(key);
        if (text.isEmpty() || text.length() > maximum) throw new IllegalArgumentException("Unsupported text " + key);
        return text;
    }
    private static ListTag list(CompoundTag tag, String key, int maximum) {
        if (!tag.contains(key, Tag.TAG_LIST) || !(tag.get(key) instanceof ListTag list)
                || list.size() > maximum || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Unsupported list " + key);
        return list;
    }
}
