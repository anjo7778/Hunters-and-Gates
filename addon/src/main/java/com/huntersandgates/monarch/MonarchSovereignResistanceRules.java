package com.huntersandgates.monarch;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A finite allowance belonging to one manifestation, never a saved resource or a replacement for native immunity. */
public final class MonarchSovereignResistanceRules {
    public static final int MAX_RESPONSES = 3;
    public static final int MAX_PREVENTED_TICKS = 60;
    public static final int MAX_RESPONSE_TICKS = 20;
    public static final int MAX_CONTROL_TICKS = 200;

    public record Profile(String monarch, String family, String manifestation, String name,
                          Set<String> modes, String counters) {
        public Profile { modes = Set.copyOf(modes); }
        public String certificate() { return "monarch_" + monarch + "_sovereign_resistance"; }
    }

    private static final List<Profile> PROFILES = List.of(
            profile("shadow", "necromancy", "Umbral Resolve", Set.of("stasis", "soul_lock"), "roots, forced movement and suppression"),
            profile("destruction", "destruction", "Unbound Dragon", Set.of("root", "tether", "lift"), "stasis, soul locks and suppression"),
            profile("judgment", "sans", "Lucid Soul", Set.of("soul_lock", "confuse", "interrupt"), "roots, forced movement and suppression"),
            profile("frost", "ice", "Glacial Stability", Set.of("pull", "metal_pull", "lift"), "roots, stasis and suppression"),
            profile("evolution", "adaptation", "Instinctive Escape", Set.of("root", "tether", "confuse"), "stasis, soul locks and suppression"),
            profile("plague", "poison", "Distributed Will", Set.of("stasis", "interrupt"), "roots, forced movement and suppression"),
            profile("iron_body", "super_strength", "Unyielding Body", Set.of("pull", "metal_pull", "lift", "gravity_reverse"), "roots, soul locks and suppression"),
            profile("creation", "creation", "Maker's Focus", Set.of("confuse", "interrupt", "stasis"), "roots, forced movement and suppression"),
            profile("void", "dimensional_manipulation", "Spatial Equilibrium", Set.of("pull", "lift", "blue_soul", "soul_slam", "gravity_reverse"), "roots, stasis and suppression"));

    private static Profile profile(String monarch, String family, String name, Set<String> modes, String counters) {
        String technique = monarch.equals("iron_body") ? "iron" : monarch;
        return new Profile(monarch, family, "monarch_" + technique + "_manifestation", name, modes, counters);
    }

    public static List<Profile> profiles() { return PROFILES; }
    public static Profile profile(String monarch) {
        return monarch == null ? null : PROFILES.stream().filter(p -> p.monarch().equals(monarch)).findFirst().orElse(null);
    }
    public static Profile manifestation(String ability) {
        return ability == null ? null : PROFILES.stream().filter(p -> p.manifestation().equals(ability)).findFirst().orElse(null);
    }

    private final Profile profile;
    private final Set<UUID> answered = new LinkedHashSet<>();
    private int prevented;
    private long observedTick = -1;
    private boolean retired;

    public MonarchSovereignResistanceRules(Profile profile) {
        this.profile = java.util.Objects.requireNonNull(profile);
    }

    /** Read-only quote. Repeated pulses of the same original hostile cast cannot replenish or consume another response. */
    public int quote(UUID incomingCast, String mode, int remainingTicks, long tick) {
        if (retired || incomingCast == null || mode == null || !profile.modes().contains(mode) || remainingTicks < 2
                || remainingTicks > MAX_CONTROL_TICKS || tick < 0 || tick < observedTick
                || answered.contains(incomingCast) || answered.size() >= MAX_RESPONSES) return 0;
        return Math.min(remainingTicks / 2, Math.min(MAX_RESPONSE_TICKS, MAX_PREVENTED_TICKS - prevented));
    }

    /** Call only once the exact hostile control and both original paid sources are still admitted. */
    public int commit(UUID incomingCast, String mode, int remainingTicks, long tick) {
        if (tick < 0 || tick < observedTick) { close(); return 0; }
        int reduction = quote(incomingCast, mode, remainingTicks, tick);
        if (reduction <= 0) return 0;
        observedTick = tick;
        answered.add(incomingCast);
        prevented += reduction;
        return reduction;
    }

    public int responsesRemaining() { return retired ? 0 : MAX_RESPONSES - answered.size(); }
    public int ticksRemaining() { return retired ? 0 : MAX_PREVENTED_TICKS - prevented; }
    public void close() { retired = true; answered.clear(); }
}
