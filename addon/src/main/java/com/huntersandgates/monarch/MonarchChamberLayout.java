package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/** Fixed original guardian positions shared by admission and native spawning. */
final class MonarchChamberLayout {
    private MonarchChamberLayout() {}

    // Observed natural cooldowns between paid stages took 224-373 ticks
    // in run 49126799891. Cover one 20-second preparation window without
    // changing any player cooldown, trial deadline or later cold admission.
    // One short-lived native cache ticket per chunk, with no player/attempt
    // reference. The vanilla ticket manager expires it even if nobody returns.
    static final net.minecraft.server.level.TicketType<Integer> BETWEEN_STAGES =
            net.minecraft.server.level.TicketType.create("huntersgates_chamber_handoff", Integer::compare, 400);

    static boolean keepLoaded(Kind stage, boolean returnedVictory) {
        return returnedVictory && (stage == Kind.PARTIAL || stage == Kind.COMPLETE);
    }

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
