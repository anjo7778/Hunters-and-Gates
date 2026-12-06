package com.huntersandgates.test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Passive original RETURN observations, loadable with optional Society absent. */
public final class NativeWeaponRollObservation {
    private static final int CONSOLE_ROWS = 12, FAILURE_BYTES = 9000;
    private static final Map<HunterEntity, Rolls> TRACKED = new IdentityHashMap<>();

    static Rolls track(HunterEntity hunter, LivingEntity target) {
        var rolls = new Rolls(target);
        if (TRACKED.putIfAbsent(hunter, rolls) != null) throw new IllegalStateException("Duplicate native roll observer");
        return rolls;
    }

    static void untrack(Entity entity) { TRACKED.remove(entity); }

    /** No replacement value, native roll invocation, seed write or damage control. */
    public static void observe(HunterEntity hunter, LivingEntity target, String role, String skill,
                               double accuracy, boolean hit) {
        var evidence = TRACKED.get(hunter);
        if (evidence == null || evidence.target != target) return;
        evidence.attempts++;
        if (hit) evidence.hits++;
        evidence.accuracy = accuracy;
        try {
            float distance = hunter.distanceTo(target);
            long tick = hunter.level().getGameTime();
            evidence.history.record(tick, hunter.getUUID(), target.getUUID(), skill, accuracy, hit, distance);
            if (evidence.attempts <= CONSOLE_ROWS) {
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_NATIVE_AXE_ROLL class={} skill={} nativeHit={} accuracy={} distance={} tick={}",
                        role, skill, hit, accuracy, distance, tick);
            }
        } catch (RuntimeException | LinkageError failure) {
            // Missing observations invalidate qualification, without replacing
            // the native result or changing the original aggregate counters.
            evidence.history.fault("original_return:" + failure.getClass().getName());
        }
    }

    static final class Rolls {
        final LivingEntity target;
        final NativeWeaponRollEvidence history = new NativeWeaponRollEvidence();
        int attempts;
        int hits;
        double accuracy;
        Rolls(LivingEntity target) { this.target = target; }

        NativeWeaponRollEvidence.Snapshot snapshot() { return history.snapshot(); }

        /** Cached facts only. Full bounded rows also go in the original case receipt. */
        String failureEvidence() {
            try {
                var snapshot = snapshot();
                var lines = new ArrayList<String>(CONSOLE_ROWS + 1);
                new NativeFailureObservation("native_weapon_roll", lines::add).capture(() -> {
                    var facts = new LinkedHashMap<String, Object>();
                    facts.put("history_metadata", Map.of("attempts", attempts, "hits", hits,
                            "retained_rows", snapshot.rows().size(), "faults", snapshot.faults(),
                            "first_fault", snapshot.firstFault(),
                            "omitted_rows", snapshot.omitted(),
                            "xml_rows_omitted", Math.max(0, snapshot.rows().size() - CONSOLE_ROWS)));
                    for (int i = 0; i < Math.min(CONSOLE_ROWS, snapshot.rows().size()); i++)
                        facts.put("roll_" + (i + 1), snapshot.rows().get(i));
                    return facts;
                });
                String result = "\n" + String.join("\n", lines);
                return result.getBytes(StandardCharsets.UTF_8).length <= FAILURE_BYTES
                        ? result : unavailable("byte_budget");
            } catch (RuntimeException | LinkageError failure) {
                return unavailable("format_failure");
            }
        }

        private static String unavailable(String reason) {
            return "\nHG_NATIVE_FAILURE_OBSERVATION {\"scope\":\"OBSERVATION_ONLY_NO_ACCEPTANCE\","
                    + "\"fixture\":\"native_weapon_roll\",\"field\":\"history_unavailable\",\"value\":\""
                    + reason + "\"}";
        }
    }

    private NativeWeaponRollObservation() {}
}
