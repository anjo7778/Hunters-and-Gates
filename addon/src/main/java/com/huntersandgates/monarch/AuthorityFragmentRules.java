package com.huntersandgates.monarch;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A versioned independent roll for one already authenticated exceptional native instance. */
public final class AuthorityFragmentRules {
    public static final int BASIS = 1_000_000;
    // Keep this table stable: a saved empty outcome is just as final as a discovery.
    public static final List<String> MONARCHS = List.of("shadow", "destruction", "judgment", "frost",
            "evolution", "plague", "iron_body", "creation", "void");
    private AuthorityFragmentRules() {}

    public static UUID event(UUID instance) {
        Objects.requireNonNull(instance);
        return UUID.nameUUIDFromBytes(("huntersgates:authority_exceptional_boss_v1/" + instance)
                .getBytes(StandardCharsets.UTF_8));
    }

    public static int roll(long seed, UUID instance) {
        Objects.requireNonNull(instance);
        return (int) Long.remainderUnsigned(mix(seed ^ 0x62b4bf911ec755e3L
                ^ mix(instance.getMostSignificantBits()) ^ mix(instance.getLeastSignificantBits())), BASIS);
    }

    public static String monarch(long seed, UUID instance) {
        Objects.requireNonNull(instance);
        int index = (int) Long.remainderUnsigned(mix(seed ^ 0x1ed7ba32798fb623L
                ^ mix(instance.getMostSignificantBits()) ^ mix(instance.getLeastSignificantBits())), MONARCHS.size());
        return MONARCHS.get(index);
    }

    public static boolean discovered(int roll, int chancePerMillion) {
        if (roll < 0 || roll >= BASIS || chancePerMillion < 0 || chancePerMillion > BASIS)
            throw new IllegalArgumentException("Invalid Authority discovery odds");
        return roll < chancePerMillion;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
