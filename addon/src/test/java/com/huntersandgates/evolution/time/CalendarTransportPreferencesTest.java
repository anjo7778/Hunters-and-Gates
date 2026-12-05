package com.huntersandgates.evolution.time;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original saved-format fixtures are explicit; the new writer does not generate its own legacy expectations. */
class CalendarTransportPreferencesTest {
    private static final CalendarPreferences.Service TRANSPORT = CalendarPreferences.Service.PUBLIC_TRANSPORT;
    private static CompoundTag original(int schema) throws Exception {
        return TagParser.parseTag(schema == 1 ? """
                {schema:1,calendar_version:1,world_seed:42L,revision:7L,
                 country_offsets:[{country:0,minutes:60}],
                 annual_notices:[{id:"festival",country:0,month:7,day:15,title:"Festival",closed_services:5}],
                 opening_windows:[{country:0,service:"ACADEMY",weekdays:31,opens_minute:540,closes_minute:1020}]}
                """ : """
                {schema:2,calendar_version:1,world_seed:42L,revision:7L,
                 country_offsets:[{country:0,minutes:60}],
                 annual_notices:[{id:"festival",country:0,month:7,day:15,title:"Festival",closed_services:13}],
                 opening_windows:[{country:0,service:"WORKSHOPS",weekdays:31,opens_minute:540,closes_minute:1020}]}
                """);
    }
    private static byte[] bytes(CompoundTag tag) throws Exception {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(tag, new DataOutputStream(bytes));
        return bytes.toByteArray();
    }
    private static CompoundTag encode(CalendarPreferences preferences) {
        return CalendarPreferencesSavedData.create(preferences).save(new CompoundTag(), null);
    }
    private static LivingTimeServer.Snapshot clock(long day, int minute, boolean enabled, boolean healthy, boolean paused) {
        return new LivingTimeServer.Snapshot(healthy, enabled, paused, 0, LivingTimeSettings.defaults().withEnabled(enabled),
                UUID.fromString("20c9ac97-f6c5-41b5-8092-92f02447b348"), CalendarLocalTimeTest.at(day, minute),
                paused ? LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE : LivingTimeState.PauseReason.NONE, "fixture");
    }

    @Test void bothOriginalCalendarVersionsKeepExactUncompressedNbtBytesAndDoNotAdoptTransport() throws Exception {
        for (int schema : List.of(1, 2)) {
            var raw = original(schema); byte[] before = bytes(raw);
            var restored = CalendarPreferencesSavedData.load(raw, null);
            assertTrue(restored.healthy(42)); assertFalse(restored.isDirty());
            assertFalse(restored.state().restricts(0, TRANSPORT));
            assertArrayEquals(before, bytes(restored.save(new CompoundTag(), null)));
        }
        assertEquals(1, encode(CalendarPreferences.defaults(42)).getInt("schema"));
    }

    @Test void transportIsTheAppendedFifthServiceAndOnlyExplicitNewHoursOrHolidayRequireSchemaThree() throws Exception {
        assertEquals(List.of("SHOPS", "RESTAURANTS", "ACADEMY", "WORKSHOPS", "PUBLIC_TRANSPORT"),
                java.util.Arrays.stream(CalendarPreferences.Service.values()).map(Enum::name).toList());
        var old = CalendarPreferencesSavedData.load(original(2), null).state();
        var window = old.withOpening(old.revision(), 0, TRANSPORT, new CalendarPreferences.OpeningWindow(31, 540, 1020));
        var holiday = old.withNotice(old.revision(), new CalendarPreferences.AnnualNotice("travel", 0, 7, 16, "Travel Holiday", 16));
        for (var next : List.of(window, holiday)) {
            var raw = encode(next); assertEquals(3, raw.getInt("schema"));
            var restored = CalendarPreferencesSavedData.load(raw, null);
            assertTrue(restored.healthy(42)); assertEquals(next, restored.state()); assertEquals(raw, restored.save(new CompoundTag(), null));
        }
        assertEquals(13, window.notices().getFirst().closedServices(), "Original service bits retain their meanings");
    }

    @Test void removingOnlyTransportRestoresTheExistingCanonicalVersionAndRetainsOriginalSettings() throws Exception {
        for (int schema : List.of(1, 2)) {
            var old = CalendarPreferencesSavedData.load(original(schema), null).state();
            var with = old.withOpening(old.revision(), 0, TRANSPORT, new CalendarPreferences.OpeningWindow(127, 600, 900));
            var removed = with.withOpening(with.revision(), 0, TRANSPORT, null);
            var expected = original(schema); expected.putLong("revision", old.revision() + 2);
            assertEquals(expected, encode(removed));
            assertEquals(old.countryOffsets(), removed.countryOffsets()); assertEquals(old.notices(), removed.notices());
        }
    }

    @Test void mislabeledTransportOrInflatedOldSchemaIsQuarantinedWithoutNormalization() throws Exception {
        var next = CalendarPreferences.defaults(42).withOpening(0, 0, TRANSPORT, new CalendarPreferences.OpeningWindow(127, 600, 900));
        for (int version : List.of(-1, 0, 1, 2, 4, Integer.MAX_VALUE)) {
            var raw = encode(next); raw.putInt("schema", version); preserved(raw);
        }
        for (int version : List.of(1, 2)) {
            var raw = original(version); raw.putInt("schema", 3); preserved(raw);
        }
    }

    @Test void wrongTransportScalarTypesUnknownBitsAndDuplicateRowsPreserveExactRawOriginal() {
        var preferences = CalendarPreferences.defaults(42)
                .withNotice(0, new CalendarPreferences.AnnualNotice("travel", 0, 1, 1, "Travel Holiday", 16))
                .withOpening(1, 0, TRANSPORT, new CalendarPreferences.OpeningWindow(127, 600, 900));
        for (int variant = 0; variant < 8; variant++) {
            var raw = encode(preferences);
            switch (variant) {
                case 0 -> raw.putLong("schema", 3L);
                case 1 -> raw.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).putByte("closed_services", (byte) 16);
                case 2 -> raw.getList("annual_notices", Tag.TAG_COMPOUND).getCompound(0).putInt("closed_services", 32);
                case 3 -> raw.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).putString("service", "PUBLIC_TRANSPORT_FUTURE");
                case 4 -> raw.getList("opening_windows", Tag.TAG_COMPOUND).add(raw.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).copy());
                case 5 -> raw.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).putLong("country", 0L);
                case 6 -> raw.getList("opening_windows", Tag.TAG_COMPOUND).getCompound(0).putInt("weekdays", 128);
                case 7 -> raw.putString("future_owner", "preserve");
            }
            preserved(raw);
        }
    }

    @Test void theDepartureCountryOffsetControlsTheWindowWithoutWritingTheClockOrOtherServices() {
        var preferences = CalendarPreferences.defaults(42).withOpening(0, 0, TRANSPORT, new CalendarPreferences.OpeningWindow(31, 540, 1020));
        var now = clock(7, 480, true, true, false); var original = now.position();
        assertFalse(CalendarOpening.assess(preferences, 0, TRANSPORT, now).open());
        var offset = preferences.withOffset(1, 0, 60);
        assertTrue(CalendarOpening.assess(offset, 0, TRANSPORT, now).open());
        assertFalse(CalendarOpening.assess(offset, 0, TRANSPORT, clock(7, 960, true, true, false)).open());
        assertTrue(CalendarOpening.assess(offset, 1, TRANSPORT, null).open());
        assertTrue(CalendarOpening.assess(offset, 0, CalendarPreferences.Service.WORKSHOPS, null).open());
        assertSame(original, now.position()); assertEquals(480, CalendarLocalTime.at(now.position(), 0).minute());
    }

    @Test void aSelectedTransportWindowDefersOnMissingDisabledOrPausedClockWhileAbsenceRetainsNativeAdmission() {
        var absent = CalendarPreferences.defaults(42);
        var selected = absent.withOpening(0, 0, TRANSPORT, new CalendarPreferences.OpeningWindow(127, 0, 1439));
        for (var now : new LivingTimeServer.Snapshot[]{null, clock(7, 600, false, true, false),
                clock(7, 600, true, false, false), clock(7, 600, true, true, true)}) {
            assertFalse(CalendarOpening.assess(selected, 0, TRANSPORT, now).open());
            assertTrue(CalendarOpening.assess(absent, 0, TRANSPORT, now).open());
        }
    }

    @Test void overnightServiceDaysAndLocalHolidayCloseNewTicketsAtTheirExactCivilBoundaries() {
        var preferences = CalendarPreferences.defaults(42).withOpening(0, 0, TRANSPORT,
                new CalendarPreferences.OpeningWindow(1 << 4, 1320, 120));
        assertTrue(CalendarOpening.assess(preferences, 0, TRANSPORT, clock(4, 1320, true, true, false)).open());
        assertTrue(CalendarOpening.assess(preferences, 0, TRANSPORT, clock(5, 119, true, true, false)).open());
        assertFalse(CalendarOpening.assess(preferences, 0, TRANSPORT, clock(5, 120, true, true, false)).open());
        var holiday = preferences.withNotice(1, CalendarInputs.holiday(0, "travel 01-06 public_transport Travel Holiday"));
        assertFalse(CalendarOpening.assess(holiday, 0, TRANSPORT, clock(5, 119, true, true, false)).open());
        assertTrue(CalendarOpening.assess(holiday, 1, TRANSPORT, null).open());
        assertEquals(16, holiday.notices().getFirst().closedServices());
        assertThrows(IllegalArgumentException.class, () -> CalendarInputs.holiday(-1, "travel 01-06 public_transport Global closure"));
        assertThrows(IllegalArgumentException.class, () -> CalendarInputs.holiday(0, "travel 01-06 public_transport,public_transport Duplicate"));
    }

    private static void preserved(CompoundTag original) {
        var expected = original.copy(); var restored = CalendarPreferencesSavedData.load(original, null);
        assertFalse(restored.healthy()); assertFalse(restored.isDirty());
        assertThrows(IllegalStateException.class, restored::state);
        original.putString("caller_modified", "not the saved original");
        assertEquals(expected, restored.save(new CompoundTag(), null));
    }
}
