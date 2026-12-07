package com.huntersandgates.monarch;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Reviewed reserve selection and tactical bounds; no saved or live entity ownership here. */
public final class MonarchFormationRules {
    public static final int ACTIVE_LIMIT = 3, ROSTER_LIMIT = 5;
    public enum Role { STANDARD, ASSAULT, GUARD }
    private MonarchFormationRules() {}

    public static boolean defensive(boolean player, boolean crouched, double health, double maximum) {
        return player ? crouched : Double.isFinite(health) && Double.isFinite(maximum)
                && maximum > 0 && health >= 0 && health <= maximum * .5;
    }

    /** The chosen reserve replaces one original member; never mix both special reserves. */
    public static <T> List<T> formation(List<T> owned, Function<T, Role> role, boolean defensive) {
        Role chosen = defensive ? Role.GUARD : Role.ASSAULT;
        return owned.stream().filter(unit -> role.apply(unit) == Role.STANDARD || role.apply(unit) == chosen)
                .sorted(Comparator.comparingInt(unit -> role.apply(unit) == chosen ? 0 : 1)).toList();
    }

    public static double health(Role role, double base) {
        return switch (role) {
            case STANDARD -> base;
            case ASSAULT -> Math.max(1, Math.min(64, base - 8));
            case GUARD -> Math.max(1, Math.min(64, base + 16));
        };
    }

    public static double damage(Role role, double base) {
        return switch (role) {
            case STANDARD -> base;
            case ASSAULT -> Math.min(8, Math.max(0, base + 1));
            case GUARD -> Math.min(8, Math.max(0, base - 1));
        };
    }

    public static double speed(Role role) {
        return switch (role) {
            case STANDARD -> .18;
            case ASSAULT -> .24;
            case GUARD -> .16;
        };
    }

    /** Guard members hold near their owner rather than pursuing distant hostiles. */
    public static boolean pursues(Role role, double ownerDistanceSquared) {
        return role != Role.GUARD || Double.isFinite(ownerDistanceSquared)
                && ownerDistanceSquared >= 0 && ownerDistanceSquared <= 16;
    }
}
