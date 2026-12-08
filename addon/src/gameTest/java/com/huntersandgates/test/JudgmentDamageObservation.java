package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.families.sans.MonarchJudgmentRules;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Bounded test-only observations of one original Judgment source and its actual hostile target. */
public final class JudgmentDamageObservation implements AutoCloseable {
    private static final int FIRST_ROWS = 8, LAST_ROWS = 40, MAX_BYTES = 64 * 1024;
    private static final Map<MonarchJudgmentDomain, JudgmentDamageObservation> ACTIVE = new IdentityHashMap<>();
    private final GameTestHelper helper;
    private final LivingEntity actor, target;
    private final MonarchJudgmentDomain controller;
    private final MonarchJudgmentRules receipts;
    private final long started;
    private final List<Map<String, Object>> first = new ArrayList<>();
    private final ArrayDeque<Map<String, Object>> last = new ArrayDeque<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private final Consumer<LivingIncomingDamageEvent> incomingHigh = event -> incoming(event, "incoming_highest");
    private final Consumer<LivingIncomingDamageEvent> incomingLow = event -> incoming(event, "incoming_lowest");
    private final Consumer<LivingDamageEvent.Pre> pre = this::pre;
    private final Consumer<LivingDamageEvent.Post> post = this::post;
    private boolean highRegistered, lowRegistered, preRegistered, postRegistered, closed, failureEmitted;
    private int eventsSeen, errors;
    private long hitCalls, activeHit;

    private JudgmentDamageObservation(GameTestHelper helper, LivingEntity actor, LivingEntity target,
            MonarchJudgmentDomain controller, MonarchJudgmentRules receipts) {
        this.helper = helper; this.actor = actor; this.target = target;
        this.controller = controller; this.receipts = receipts;
        started = helper.getLevel().getGameTime();
    }

    static JudgmentDamageObservation start(GameTestHelper helper, LivingEntity actor, LivingEntity target,
            MonarchJudgmentDomain controller, MonarchJudgmentRules receipts) {
        var value = new JudgmentDamageObservation(helper, actor, target, controller, receipts);
        try {
            if (ACTIVE.putIfAbsent(controller, value) != null) { value.errors++; return value; }
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, value.incomingHigh);
            value.highRegistered = true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, value.incomingLow);
            value.lowRegistered = true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Pre.class, value.pre);
            value.preRegistered = true;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, value.post);
            value.postRegistered = true;
            value.retain(value.row("observer_started"));
        } catch (RuntimeException | LinkageError failure) { value.errors++; }
        return value;
    }

    public record HitCall(JudgmentDamageObservation observation, long id, long previous) {}

    /** Called only around the controller's original hit invocation; never submits an extra hit. */
    public static HitCall beginHit(MonarchJudgmentDomain controller, LivingEntity passedTarget, double damage) {
        var value = ACTIVE.get(controller);
        if (value == null || value.closed) return null;
        var call = new HitCall(value, ++value.hitCalls, value.activeHit);
        value.activeHit = call.id();
        try {
            var row = value.row("original_hit_enter");
            row.put("requested_base_damage", damage);
            row.put("passed_target", identity(passedTarget));
            row.put("passed_target_is_original", passedTarget == value.target);
            value.retain(row);
        } catch (RuntimeException | LinkageError failure) { value.errors++; }
        return call;
    }

    public static void endHit(HitCall call, boolean returned, boolean result) {
        if (call == null) return;
        var value = call.observation();
        try {
            var row = value.row("original_hit_return");
            row.put("original_call_returned", returned);
            row.put("original_result", returned ? result : null);
            // The original domain still owns the later health-loss check and receipt commit.
            value.retain(row);
        } catch (RuntimeException | LinkageError failure) { value.errors++; }
        finally { value.activeHit = call.previous(); }
    }

    void observePulseAge() {
        if (closed) return;
        try { retain(row("controller_pulse_age_observed")); }
        catch (RuntimeException | LinkageError failure) { errors++; }
    }

    private void incoming(LivingIncomingDamageEvent event, String phase) {
        if (closed || event.getEntity() != target) return;
        try {
            var row = damage(phase, event.getSource());
            row.put("original_amount", event.getOriginalAmount()); row.put("amount", event.getAmount());
            row.put("canceled", event.isCanceled());
            row.put("post_attack_iframes", event.getContainer().getPostAttackInvulnerabilityTicks());
            retain(row);
        } catch (RuntimeException | LinkageError failure) { errors++; }
    }

    private void pre(LivingDamageEvent.Pre event) {
        if (closed || event.getEntity() != target) return;
        try {
            var row = damage("damage_pre_lowest", event.getSource());
            row.put("new_damage", event.getNewDamage()); retain(row);
        } catch (RuntimeException | LinkageError failure) { errors++; }
    }

    private void post(LivingDamageEvent.Post event) {
        if (closed || event.getEntity() != target) return;
        try {
            var row = damage("damage_post_lowest", event.getSource());
            row.put("original_damage", event.getOriginalDamage()); row.put("new_damage", event.getNewDamage());
            row.put("post_attack_iframes", event.getPostAttackInvulnerabilityTicks()); retain(row);
        } catch (RuntimeException | LinkageError failure) { errors++; }
    }

    private Map<String, Object> damage(String phase, DamageSource source) {
        var row = row(phase);
        row.put("damage_type", source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("unregistered"));
        row.put("bypasses_cooldown", source.is(DamageTypeTags.BYPASSES_COOLDOWN));
        row.put("source_owner", identity(source.getEntity()));
        row.put("source_owner_is_original_actor", source.getEntity() == actor);
        row.put("direct_entity", identity(source.getDirectEntity()));
        row.put("direct_entity_is_original_actor", source.getDirectEntity() == actor);
        return row;
    }

    private Map<String, Object> row(String phase) {
        eventsSeen++; counts.merge(phase, 1, Integer::sum);
        var row = new LinkedHashMap<String, Object>();
        row.put("sequence", eventsSeen); row.put("phase", phase);
        row.put("test_tick", helper.getTick()); row.put("native_game_time", helper.getLevel().getGameTime());
        row.put("elapsed_ticks", helper.getLevel().getGameTime() - started);
        row.put("active_original_hit_call", activeHit);
        row.put("controller_age", controller.controllerAge()); row.put("controller_removed", controller.isRemoved());
        row.put("discharges", controller.discharges()); row.put("returned", controller.returned());
        row.put("pending_quote", receipts.quote(target.getUUID()));
        row.put("target_health", target.getHealth()); row.put("target_absorption", target.getAbsorptionAmount());
        row.put("target_iframes", target.invulnerableTime); row.put("target_hurt_time", target.hurtTime);
        row.put("target_alive", target.isAlive()); row.put("target_removed", target.isRemoved());
        var lastSource = target.getLastDamageSource();
        row.put("target_last_damage", lastSource == null ? "none" : lastSource.getMsgId());
        row.put("actor_position", List.of(actor.getX(), actor.getY(), actor.getZ()));
        row.put("target_position", List.of(target.getX(), target.getY(), target.getZ()));
        row.put("actor_speed", actor.getAttributeValue(Attributes.MOVEMENT_SPEED));
        row.put("actor_attack", actor.getAttributeValue(Attributes.ATTACK_DAMAGE));
        return row;
    }

    private static Map<String, Object> identity(Entity entity) {
        return entity == null ? Map.of("present", false) : Map.of("present", true,
                "uuid", entity.getStringUUID(), "type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
    }

    private void retain(Map<String, Object> row) {
        if (first.size() < FIRST_ROWS) first.add(row);
        else { if (last.size() == LAST_ROWS) last.removeFirst(); last.addLast(row); }
    }

    /** Render only on failure; trimming changes diagnostic retention, never native execution. */
    String failureReport() {
        try {
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            result.put("scope", "Original Judgment hit calls and target damage events; no replayed guards, extra hits, hurt-window writes or native action changes.");
            result.put("actor", actor.getStringUUID()); result.put("target", target.getStringUUID());
            result.put("controller", controller.getStringUUID()); result.put("events_seen", eventsSeen);
            result.put("original_hit_calls", hitCalls); result.put("observer_errors", errors);
            result.put("counts", counts); result.put("first_row_limit", FIRST_ROWS); result.put("last_row_limit", LAST_ROWS);
            var rows = new ArrayList<>(first); rows.addAll(last);
            while (true) {
                result.put("events", rows); result.put("retained_events", rows.size());
                result.put("dropped_events", eventsSeen - rows.size());
                String encoded = new Gson().toJson(result);
                if (encoded.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES) return encoded;
                if (rows.size() > FIRST_ROWS) rows.remove(FIRST_ROWS);
                else if (!rows.isEmpty()) rows.removeLast();
                else return "{\"observer_metadata_exceeds_bound\":true}";
            }
        } catch (RuntimeException | LinkageError failure) {
            return "{\"observer_unavailable\":\"" + failure.getClass().getSimpleName() + "\"}";
        }
    }

    /** The existing bounded-log collector also retains these original short field records. */
    void retainFailureFields() {
        if (failureEmitted) return;
        failureEmitted = true;
        try {
            Consumer<String> sink = line -> com.mojang.logging.LogUtils.getLogger().error("{}", line);
            String name = "monarch_judgment/" + controller.getStringUUID();
            var summary = new LinkedHashMap<String, Object>();
            summary.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            summary.put("actor", actor.getStringUUID()); summary.put("target", target.getStringUUID());
            summary.put("events_seen", eventsSeen); summary.put("original_hit_calls", hitCalls);
            summary.put("observer_errors", errors); summary.put("retained_events", first.size() + last.size());
            summary.put("dropped_events", eventsSeen - first.size() - last.size());
            summary.put("first_row_limit", FIRST_ROWS); summary.put("last_row_limit", LAST_ROWS);
            new NativeFailureObservation(name + "/summary", sink).capture(() -> summary);
            var rows = new ArrayList<>(first); rows.addAll(last);
            // At most 48 rows with at most 32 scalar/compact fields per row;
            // NativeFailureObservation independently caps every emitted payload.
            for (var row : rows)
                new NativeFailureObservation(name + "/event_" + row.get("sequence"), sink).capture(() -> row);
        } catch (RuntimeException | LinkageError failure) { errors++; }
    }

    @Override public void close() {
        if (closed) return;
        closed = true; ACTIVE.remove(controller, this);
        unregister(incomingHigh, highRegistered); unregister(incomingLow, lowRegistered);
        unregister(pre, preRegistered); unregister(post, postRegistered);
    }

    private void unregister(Object observer, boolean registered) {
        if (registered) try { NeoForge.EVENT_BUS.unregister(observer); }
        catch (RuntimeException | LinkageError failure) { errors++; }
    }
}
