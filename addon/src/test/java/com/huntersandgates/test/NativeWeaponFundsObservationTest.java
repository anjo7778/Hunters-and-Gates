package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class NativeWeaponFundsObservationTest {
    @Test void nativeCallbacksUseOriginalServerIdentityAndKeepBothMethodBoundaries() throws Exception {
        var originalServer = new String("same value");
        var otherServer = new String("same value");
        var owner = new Object();
        var seen = new ArrayList<String>();
        try (var registration = NativeWeaponFundsEvents.listen(originalServer, owner,
                (entering, cycle) -> seen.add(entering + ":" + cycle))) {
            NativeWeaponFundsEvents.nativeMarketDaily(otherServer, 17, true);
            NativeWeaponFundsEvents.nativeMarketDaily(originalServer, 18, true);
            NativeWeaponFundsEvents.nativeMarketDaily(originalServer, 18, false);
        }
        NativeWeaponFundsEvents.nativeMarketDaily(originalServer, 19, true);
        assertEquals(List.of("true:18", "false:18"), seen);
    }

    @Test void callbackFailureCannotCancelNativeMethodOrOtherObservers() throws Exception {
        var server = new Object();
        var seen = new ArrayList<Long>();
        try (var broken = NativeWeaponFundsEvents.listen(server, new Object(), (entering, cycle) -> {
                 throw new IllegalStateException("diagnostic unavailable");
             });
             var healthy = NativeWeaponFundsEvents.listen(server, new Object(), (entering, cycle) -> seen.add(cycle))) {
            assertDoesNotThrow(() -> NativeWeaponFundsEvents.nativeMarketDaily(server, 20, true));
        }
        assertEquals(List.of(20L), seen);
    }

    @Test void staleCloseCannotRemoveLaterOriginalOwnerRegistration() throws Exception {
        var server = new Object();
        var owner = new Object();
        var seen = new ArrayList<Long>();
        java.util.function.BiConsumer<Boolean, Long> callback = (entering, cycle) -> seen.add(cycle);
        var old = NativeWeaponFundsEvents.listen(server, owner, callback);
        old.close();
        try (var current = NativeWeaponFundsEvents.listen(server, owner, callback)) {
            old.close();
            NativeWeaponFundsEvents.nativeMarketDaily(server, 21, true);
        }
        assertEquals(List.of(21L), seen);
    }

    @Test void exactOwnerDuplicateAndObservationCapacityAreBounded() throws Exception {
        var server = new Object();
        var originalOwner = new Object();
        var registrations = new ArrayList<AutoCloseable>();
        var seen = new ArrayList<Long>();
        try {
            registrations.add(NativeWeaponFundsEvents.listen(server, originalOwner, (entering, cycle) -> seen.add(cycle)));
            try (var duplicate = NativeWeaponFundsEvents.listen(server, originalOwner, (entering, cycle) -> fail("duplicate invoked"))) {
                assertFalse(duplicate.active());
                assertEquals("duplicate_owner", duplicate.availability);
            }
            for (int i = 1; i < 16; i++)
                registrations.add(NativeWeaponFundsEvents.listen(server, new Object(), (entering, cycle) -> {}));
            try (var overflow = NativeWeaponFundsEvents.listen(server, new Object(), (entering, cycle) -> fail("overflow invoked"))) {
                assertFalse(overflow.active());
                assertEquals("observer_capacity", overflow.availability);
            }
            NativeWeaponFundsEvents.nativeMarketDaily(server, 22, true);
            assertEquals(List.of(22L), seen);
        } finally {
            for (var registration : registrations) registration.close();
        }
    }

    @Test void compactFieldsPreserveNativeValuesAndCannotClaimAcceptance() {
        var lines = new ArrayList<String>();
        var fields = new NativeWeaponFundsFields("primordium_earthshaker:Tanker", lines::add);
        fields.emit("actual_native_market_daily_return", Map.of("buyer_gold", 3446L, "daily_salary", 2466L));
        assertEquals(2, lines.size());
        var values = new LinkedHashMap<String, Long>();
        for (var line : lines) {
            var row = parse(line);
            assertEquals("OBSERVATION_ONLY_NO_ACCEPTANCE", row.get("scope").getAsString());
            assertEquals("actual_native_market_daily_return", row.get("stage").getAsString());
            values.put(row.get("field").getAsString(), row.get("value").getAsLong());
        }
        assertEquals(Map.of("buyer_gold", 3446L, "daily_salary", 2466L), values);
    }

    @Test void unicodeEscapingAndFieldFloodRemainInsideRawLogBudget() {
        var lines = new ArrayList<String>();
        var fields = new NativeWeaponFundsFields("owner/\n\"".repeat(80), lines::add);
        var values = new LinkedHashMap<String, Object>();
        for (int i = 0; i < 60; i++) values.put("field_" + i, "界\n\"\\😀".repeat(200));
        fields.emit("native\nmarket".repeat(20), values);
        assertEquals(NativeWeaponFundsFields.MAX_FIELDS, lines.size());
        for (var line : lines) {
            assertFalse(line.contains("\n"));
            String payload = line.substring(NativeWeaponFundsFields.PREFIX.length());
            assertTrue(payload.getBytes(StandardCharsets.UTF_8).length <= NativeWeaponFundsFields.MAX_PAYLOAD);
            assertTrue(line.getBytes(StandardCharsets.UTF_8).length + 250 < 1024);
            var row = parse(line);
            assertTrue(row.get("fields_truncated").getAsBoolean());
            assertTrue(row.get("value_truncated").getAsBoolean());
        }
    }

    @Test void originalFailureHasReservedCapacityAndIsEmittedOnlyOnce() {
        var lines = new ArrayList<String>();
        var fields = new NativeWeaponFundsFields("owner", lines::add);
        for (int i = 0; i < 30; i++) fields.emit("actual_native_market_daily_enter", Map.of("cycle", i));
        assertFalse(fields.accepts("actual_native_market_daily_enter"));
        assertTrue(fields.accepts("original_assertion_failure"));
        fields.emit("original_assertion_failure", Map.of("failure", "original conservation failure"));
        fields.emit("original_assertion_failure", Map.of("failure", "cleanup must not replace it"));
        assertEquals(NativeWeaponFundsFields.MAX_EVENTS, lines.size());
        var original = parse(lines.getLast());
        assertEquals("original_assertion_failure", original.get("stage").getAsString());
        assertEquals("original conservation failure", original.get("value").getAsString());
        assertEquals(23, original.get("omitted_events").getAsInt());
    }

    @Test void brokenLogSinkCannotReplaceNativeAssertion() {
        var fields = new NativeWeaponFundsFields("owner", ignored -> { throw new IllegalStateException("log failure"); });
        assertDoesNotThrow(() -> fields.emit("original_assertion_failure", Map.of("failure", "native result")));
    }

    private static com.google.gson.JsonObject parse(String line) {
        assertTrue(line.startsWith(NativeWeaponFundsFields.PREFIX));
        return JsonParser.parseString(line.substring(NativeWeaponFundsFields.PREFIX.length())).getAsJsonObject();
    }
}
