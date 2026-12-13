package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/** Fixed original guardian positions shared by admission and native spawning. */
final class MonarchChamberLayout {
    private MonarchChamberLayout() {}

    static final BlockPos READINESS = new BlockPos(16,81,25);

    static BlockPos guardian(int index) {
        if (index < 0 || index >= 6) throw new IllegalArgumentException("Unknown guardian slot");
        return new BlockPos(8 + (index % 3) * 8, 81, 17 + (index / 3) * 8);
    }

    /** A FULL or block-ticking chunk can still lack native entity ticking.
     * Retain the original readiness point, including in the three-body trial. */
    static Optional<BlockPos> firstInactive(Kind kind, Predicate<BlockPos> entityTicking) {
        if (!MonarchAuthorityRules.combat(kind)) throw new IllegalArgumentException("Combat stage required");
        if (!entityTicking.test(READINESS)) return Optional.of(READINESS);
        for (int i=0; i<MonarchAuthorityRules.opponents(kind); i++) {
            BlockPos at = guardian(i);
            if (!at.equals(READINESS) && !entityTicking.test(at)) return Optional.of(at);
        }
        return Optional.empty();
    }
}
