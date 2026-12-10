package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansRemoteCues;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Failure-only reads of the original cue state. No admission, publication,
 * transport drain, world loading or mutable owner accessor is invoked here. */
final class NativeRemoteCueObservation {
    static final int MAX_HISTORY = 4, MAX_DELIVERIES = 8, MAX_AUDIENCE_ROWS = 4;
    private NativeRemoteCueObservation() {}

    static Map<String, ?> facts(Entity source, ServerPlayer viewer, long castTick,
                                SansRemoteCues.Snapshot firstReceived, boolean paid, int age, int charge,
                                Vec3 muzzle, Vec3 direction) {
        var facts = new LinkedHashMap<String, Object>();
        var level = (ServerLevel) source.level();
        long now = level.getGameTime();
        facts.put("stage", "original_seven_tick_admission");
        facts.put("cast_game_tick", castTick); facts.put("game_time", now);
        facts.put("world", level.dimension().location().toString());
        facts.put("source_uuid", source.getStringUUID());
        facts.put("source_loaded", level.getEntity(source.getUUID()) == source);
        facts.put("source_removed", source.isRemoved()); facts.put("source_paid", paid);
        facts.put("source_age", age); facts.put("source_charge", charge);
        facts.put("source_position", point(source.position())); facts.put("source_muzzle", point(muzzle));
        facts.put("source_direction", point(direction));
        facts.put("viewer_uuid", viewer.getStringUUID()); facts.put("viewer_same_world", viewer.level() == level);
        facts.put("viewer_listed", level.players().contains(viewer)); facts.put("viewer_removed", viewer.isRemoved());
        facts.put("viewer_channel", viewer.connection != null && viewer.connection.hasChannel(SansRemoteCues.Snapshot.TYPE.id()));
        facts.put("viewer_position", point(viewer.position())); facts.put("viewer_eye", point(viewer.getEyePosition()));
        facts.put("viewer_bounds", box(viewer.getBoundingBox())); facts.put("viewer_velocity", point(viewer.getDeltaMovement()));
        var tracked = ((Map<?, ?>) read(null, SansRemoteCues.class, "TRACKING")).get(source);
        facts.put("tracking_registered", tracked instanceof Set<?> values && values.contains(viewer.getUUID()));
        var reservations = ((Map<?, ?>) read(null, SansRemoteCues.class, "VIEWERS")).get(viewer);
        var reservation = reservations instanceof Map<?, ?> values ? values.get(source.getUUID()) : null;
        facts.put("viewer_reservation", reservation == null ? List.of() : List.of(read(reservation, "last"), read(reservation, "nodes")));
        Object state = ((Map<?, ?>) read(null, SansRemoteCues.class, "SOURCES")).get(source);
        appendLedger(facts, state, viewer.getUUID(), now, viewer.getBoundingBox());
        if (firstReceived != null) appendFrame(facts, "first_received", firstReceived, now,
                viewer.getBoundingBox(), List.of(firstReceived.tick()), null);
        return facts;
    }

    /** Package-visible for controls against the actual private ledger shape. */
    static void appendLedger(Map<String, Object> facts, Object state, UUID viewer, long now, AABB body) {
        facts.put("ledger_present", state != null);
        if (state == null) return;
        facts.put("published_tick", read(state, "published"));
        var frame = (SansRemoteCues.Snapshot) read(state, "frame");
        if (frame == null) { facts.put("latest_frame_present", false); return; }
        facts.put("frame_identity", List.of(frame.entityId(), frame.source().toString(), frame.owner().toString(), frame.world().toString()));
        var audience = (Map<?, ?>) read(state, "audience");
        var seen = audience.get(viewer) instanceof Map<?, ?> values ? values : Map.of();
        var rows = new ArrayList<List<Object>>(); int inspected = 0;
        for (var entry : seen.entrySet()) {
            if (inspected >= SansRemoteCues.MAX_NODES || rows.size() >= MAX_AUDIENCE_ROWS) break;
            inspected++;
            if (((Number) read(entry.getKey(), "index")).intValue() == 0)
                rows.add(List.of(read(entry.getKey(), "index"), read(entry.getKey(), "began"),
                        read(entry.getValue(), "first"), read(entry.getValue(), "last")));
        }
        facts.put("audience_key_count", seen.size()); facts.put("audience_slot_zero", rows);
        facts.put("audience_scan_truncated", inspected < seen.size());
        var allDeliveries = (Map<?, ?>) read(state, "deliveries");
        var deliveries = allDeliveries.get(viewer) instanceof Deque<?> values ? values : new ArrayDeque<>();
        var deliveryTicks = new ArrayList<Object>();
        for (var tick : deliveries) { if (deliveryTicks.size() >= MAX_DELIVERIES) break; deliveryTicks.add(tick); }
        facts.put("delivery_ticks", deliveryTicks); facts.put("delivery_count", deliveries.size());
        var current = slotZero(frame); Long began = current == null ? null : frame.tick() - current.age();
        appendFrame(facts, "latest", frame, now, body, deliveryTicks, began);
        var history = (Deque<?>) read(state, "history"); int index = 0;
        facts.put("history_count", history.size()); facts.put("history_truncated", history.size() > MAX_HISTORY);
        for (var value : history) {
            if (index >= MAX_HISTORY) break;
            appendFrame(facts, "history_" + index++, (SansRemoteCues.Snapshot) value, now, body, deliveryTicks, began);
        }
    }

    private static void appendFrame(Map<String, Object> facts, String prefix, SansRemoteCues.Snapshot frame,
                                    long now, AABB body, List<?> deliveries, Long currentBegan) {
        var node = slotZero(frame); var timing = new LinkedHashMap<String, Object>();
        timing.put("tick", frame.tick()); timing.put("node_count", frame.nodes().size());
        timing.put("slot_zero_present", node != null); timing.put("now_minus_tick", now - frame.tick());
        timing.put("delivered", deliveries.contains(frame.tick()));
        if (node != null) {
            timing.put("age", node.age()); timing.put("began", frame.tick() - node.age());
            if (currentBegan != null) timing.put("same_current_birth", currentBegan == frame.tick() - node.age());
        }
        facts.put(prefix + "_timing", timing);
        if (node == null) return;
        var volume = body.inflate(.7 * node.width()); var geometry = new LinkedHashMap<String, Object>();
        geometry.put("origin", point(node.origin())); geometry.put("end", point(node.previewEnd()));
        geometry.put("width", node.width()); geometry.put("kind", node.kind());
        geometry.put("contains_origin", volume.contains(node.origin()));
        geometry.put("primary_clip", volume.clip(node.origin(), node.previewEnd()).isPresent());
        geometry.put("continuation_clips", node.continuations().stream().map(ray ->
                volume.contains(ray.start()) || volume.clip(ray.start(), ray.end()).isPresent()).toList());
        facts.put(prefix + "_geometry", geometry);
    }

    private static SansRemoteCues.Node slotZero(SansRemoteCues.Snapshot frame) {
        return frame.nodes().stream().filter(node -> node.slot() == 0).findFirst().orElse(null);
    }
    private static List<Double> point(Vec3 point) { return List.of(point.x, point.y, point.z); }
    private static List<Double> box(AABB box) { return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }
    private static Object read(Object owner, String name) { return read(owner, owner.getClass(), name); }
    private static Object read(Object owner, Class<?> type, String name) {
        try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Unavailable cue field " + name, failure); }
    }
}
