package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.server.level.ServerPlayer;

/** Read-only qualification for learned, slot-free native modifiers. */
public final class SansPassiveRules {
    private SansPassiveRules() {}

    public static boolean qualified(ServerPlayer player, int originalLevel, PowerMastery mastery) {
        // New slot-free combat effects are not part of main's reviewed tournament
        // operator set. A native job remains owned, but cannot authorize reactions.
        return nativeQualified(player, originalLevel, mastery)
                && !com.huntersandgates.tournament.TournamentSuppression.limited(player);
    }

    private static boolean nativeQualified(ServerPlayer player, int originalLevel, PowerMastery mastery) {
        return nativeQualified(player, originalLevel, mastery, false);
    }

    /** Recheck an already captured rescue during its actual native death event.
     * Health has reached zero here; the caller still owns the original source,
     * tick and nonretiring cast-session checks before any native payment. */
    static boolean qualifiedAtDeath(ServerPlayer player, int originalLevel, PowerMastery mastery) {
        return nativeQualified(player, originalLevel, mastery, true)
                && !com.huntersandgates.tournament.TournamentSuppression.limited(player);
    }

    private static boolean nativeQualified(ServerPlayer player, int originalLevel, PowerMastery mastery,
                                           boolean deathEvent) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && com.huntersandgates.policy.PowerPolicyServer.healthy(player.getServer())
                && com.huntersandgates.policy.PowerPolicyServer.sansRangedVersion(player.getServer())==0
                && (deathEvent ? terminalOwner(player) : PowerCombat.eligible(player, PowerFamily.SANS))
                && !PowerOperations.suppressed(player)
                && NativeHunterAccess.level(player) >= SansQualification.effectiveLevel(player, originalLevel)
                && PowerProgression.earned(player, "sans").ordinal() >= mastery.ordinal();
    }

    private static boolean terminalOwner(ServerPlayer player) {
        return !player.isSpectator() && !player.isRemoved()
                && !com.huntersandgates.platform.EntityDepartureCleanup.pending(player)
                && PowerCombat.familyAdmissionOpen(player, PowerFamily.SANS)
                && NativeHunterAccess.isAwakened(player)
                && com.huntersandgates.classes.HunterClassAccess.permitsFamily(player, "sans");
    }

    public static boolean awakened(ServerPlayer player) {
        return qualified(player, 1, PowerMastery.BEGINNER);
    }

    public record StageBonus(double health, double mana, double stamina, double regeneration, double magic) {}
    private static final StageBonus NONE = new StageBonus(0, 0, 0, 0, 0);
    private static final StageBonus WARDEN = new StageBonus(.10, .10, .10, .10, .08);
    private static final StageBonus SOVEREIGN = new StageBonus(.20, .20, .15, .20, .15);
    private static final StageBonus ABSOLUTE = new StageBonus(.30, .25, .20, .25, .20);

    /** A stage replaces its predecessor; these are totals, never cumulative bonuses. */
    public static StageBonus stage(ServerPlayer player) {
        // Job maxima are still native attributes; the tournament adapter clamps
        // their final values without replacing the job or its permanent progress.
        if (!nativeQualified(player, 1, PowerMastery.BEGINNER)) return NONE;
        return switch (SansQualification.stage(player)) {
            case UNCLAIMED -> NONE;
            case SOUL_WARDEN -> WARDEN;
            case SOVEREIGN_OF_JUDGMENT -> SOVEREIGN;
            case ABSOLUTE_JUDGMENT, GOD_OF_JUDGMENT -> ABSOLUTE;
        };
    }
}
