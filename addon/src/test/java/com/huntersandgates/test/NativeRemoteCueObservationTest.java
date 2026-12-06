package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.SansRemoteCues;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeRemoteCueObservationTest {
    private static final UUID VIEWER = new UUID(1, 2), SOURCE = new UUID(3, 4), OWNER = new UUID(5, 6);
    private static final AABB BODY = new AABB(-.3, 0, 109.7, .3, 1.8, 110.3);

    @Test void absentExistingLedgerIsReportedWithoutInventedState() {
        var facts = new LinkedHashMap<String, Object>();
        NativeRemoteCueObservation.appendLedger(facts, null, VIEWER, 106, BODY);
        assertEquals(Map.of("ledger_present", false), facts);
    }

    @Test void realPrivateLedgerShapeIsReadWithoutChangingIdentityHistoryOrDeliveries() throws Exception {
        var state = state(104, 5); var facts = new LinkedHashMap<String, Object>();
        var history = deque(state, "history"); var beforeHistory = List.copyOf(history);
        var deliveries = map(state, "deliveries"); var beforeDeliveries = List.copyOf((Deque<?>) deliveries.get(VIEWER));
        var audience = map(state, "audience"); var beforeAudience = Map.copyOf((Map<?, ?>) audience.get(VIEWER));
        Object originalFrame = get(state, "frame");
        NativeRemoteCueObservation.appendLedger(facts, state, VIEWER, 106, BODY);
        assertSame(originalFrame, get(state, "frame")); assertEquals(104L, get(state, "published"));
        assertEquals(beforeHistory, List.copyOf(history)); assertEquals(beforeDeliveries, List.copyOf((Deque<?>) deliveries.get(VIEWER)));
        assertEquals(beforeAudience, audience.get(VIEWER));
        assertEquals(List.of(List.of(0, 99L, 100L, 104L)), facts.get("audience_slot_zero"));
        assertEquals(true, row(facts, "history_0_timing").get("same_current_birth"));
        assertEquals(true, row(facts, "history_0_timing").get("delivered"));
        assertEquals(6L, row(facts, "history_0_timing").get("now_minus_tick"));
        assertEquals(true, row(facts, "history_0_geometry").get("primary_clip"));
    }

    @Test void changedBirthIdentityRemainsDistinctFromAnOlderDeliveredWarning() throws Exception {
        var facts = new LinkedHashMap<String, Object>();
        NativeRemoteCueObservation.appendLedger(facts, state(104, 4), VIEWER, 106, BODY);
        assertEquals(100L, row(facts, "latest_timing").get("began"));
        assertEquals(99L, row(facts, "history_0_timing").get("began"));
        assertEquals(false, row(facts, "history_0_timing").get("same_current_birth"));
        assertEquals(List.of(List.of(0, 99L, 100L, 104L)), facts.get("audience_slot_zero"));
    }

    @Test void broadAudienceProximityDoesNotConcealAnOlderRayMissingTheActualBody() throws Exception {
        var body = BODY.move(20, 0, 0); var facts = new LinkedHashMap<String, Object>();
        assertTrue(SansRemoteCues.near(body.getCenter(), frame(100, 1).nodes()));
        NativeRemoteCueObservation.appendLedger(facts, state(104, 5), VIEWER, 106, body);
        assertEquals(false, row(facts, "history_0_geometry").get("contains_origin"));
        assertEquals(false, row(facts, "history_0_geometry").get("primary_clip"));
    }

    @Test void surplusOriginalRowsAreExplicitlyBoundedAndFitTheExistingFailureEnvelope() throws Exception {
        var state = state(104, 5); var history = deque(state, "history");
        for (int i = 0; i < 20; i++) history.add(frame(108 + i, 9 + i));
        var seen = new LinkedHashMap<Object, Object>();
        for (int i = 0; i < 20; i++) seen.put(record("Key", new Class<?>[]{int.class, long.class}, 0, 99L + i),
                record("Seen", new Class<?>[]{long.class, long.class}, 100L, 104L));
        map(state, "audience").put(VIEWER, seen);
        var deliveries = new ArrayDeque<Long>(); for (long i = 0; i < 20; i++) deliveries.add(i);
        map(state, "deliveries").put(VIEWER, deliveries);
        var facts = new LinkedHashMap<String, Object>();
        // The live observer has24 fixed identity/geometry fields; the original
        // first received frame uses at most two additional fields.
        for (int i = 0; i < 24; i++) facts.put("identity_" + i, i);
        NativeRemoteCueObservation.appendLedger(facts, state, VIEWER, 106, BODY);
        assertEquals(true, facts.get("history_truncated")); assertEquals(true, facts.get("audience_scan_truncated"));
        assertEquals(4, ((List<?>) facts.get("audience_slot_zero")).size());
        assertEquals(8, ((List<?>) facts.get("delivery_ticks")).size());
        assertEquals(20, facts.get("delivery_count")); assertFalse(facts.containsKey("history_4_timing"));
        assertTrue(facts.size() + 2 <= NativeFailureObservation.MAX_FIELDS);
        var lines = new ArrayList<String>(); new NativeFailureObservation("sans_remote_cue", lines::add).capture(() -> facts);
        assertEquals(facts.size(), lines.size());
        for (var line : lines) assertTrue(line.getBytes(StandardCharsets.UTF_8).length <=
                NativeFailureObservation.PREFIX.length() + NativeFailureObservation.MAX_PAYLOAD_BYTES);
        assertEquals(22, history.size()); assertEquals(20, deliveries.size()); assertEquals(20, seen.size());
    }

    @Test void anUnavailablePrivateFieldIsDiagnosticOnlyAndCannotReplaceTheOriginalFailure() {
        var lines = new ArrayList<String>();
        assertDoesNotThrow(() -> new NativeFailureObservation("sans_remote_cue", lines::add).capture(() -> {
            var facts = new LinkedHashMap<String, Object>();
            NativeRemoteCueObservation.appendLedger(facts, new Object(), VIEWER, 106, BODY); return facts;
        }));
        assertEquals(1, lines.size()); assertTrue(lines.getFirst().contains("observation_read_failure"));
    }

    private static SansRemoteCues.Snapshot frame(long tick, int age) {
        return new SansRemoteCues.Snapshot(1, SOURCE, OWNER, ResourceLocation.fromNamespaceAndPath("minecraft", "overworld"), tick,
                "gaster_blaster", "", List.of(new SansRemoteCues.Node(0, new Vec3(0, 1, 0), new Vec3(0, 0, 1),
                        0, 256, age, 30, 2, 1.5f, PowerConstructEntity.BLASTER)));
    }
    private static Object state(long tick, int age) throws Exception {
        Object state = record("Source", new Class<?>[0]);
        set(state, "published", tick); set(state, "frame", frame(tick, age));
        deque(state, "history").add(frame(100, 1)); deque(state, "history").add(get(state, "frame"));
        map(state, "deliveries").put(VIEWER, new ArrayDeque<>(List.of(100L, tick)));
        map(state, "audience").put(VIEWER, new LinkedHashMap<>(Map.of(
                record("Key", new Class<?>[]{int.class, long.class}, 0, 99L),
                record("Seen", new Class<?>[]{long.class, long.class}, 100L, tick))));
        return state;
    }
    private static Object record(String nested, Class<?>[] types, Object... args) throws Exception {
        Constructor<?> constructor = Class.forName(SansRemoteCues.class.getName() + "$" + nested).getDeclaredConstructor(types);
        constructor.setAccessible(true); return constructor.newInstance(args);
    }
    private static Field field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field;
    }
    private static Object get(Object owner, String name) throws Exception { return field(owner, name).get(owner); }
    private static void set(Object owner, String name, Object value) throws Exception { field(owner, name).set(owner, value); }
    @SuppressWarnings("unchecked") private static Map<Object, Object> map(Object owner, String name) throws Exception { return (Map<Object, Object>) get(owner, name); }
    @SuppressWarnings("unchecked") private static Deque<Object> deque(Object owner, String name) throws Exception { return (Deque<Object>) get(owner, name); }
    @SuppressWarnings("unchecked") private static Map<String, Object> row(Map<String, Object> facts, String name) { return (Map<String, Object>) facts.get(name); }
}
