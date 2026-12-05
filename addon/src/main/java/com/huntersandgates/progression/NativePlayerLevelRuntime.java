package com.huntersandgates.progression;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.LevelCapRules;
import net.solocraft.util.SystemPlayerAccess;

/** Native arithmetic admission and private limit feedback; never writes progression or a saved receipt. */
public final class NativePlayerLevelRuntime {
    private static final long NOTICE_INTERVAL = 1_200;
    // One constant-size weak entry per actual connected player, removed on a
    // supported observation. This is a notification budget, never an XP owner.
    private static final Map<ServerPlayer, Long> LAST_NOTICE = new WeakHashMap<>();

    public static NativePlayerLevelArithmetic.Result prepare(SololevelingModVariables.PlayerVariables state,
                                                              int resolvedCap) {
        var proposed = NativePlayerLevelArithmetic.resolve(state.Level, state.Xp, resolvedCap);
        if (!proposed.advances()) return proposed;
        double delta = proposed.gainedLevels();
        if (!Double.isFinite(state.HunterRank)
                || !NativePlayerLevelArithmetic.finiteAddition(state.Vitality, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.Strength, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.Intelligence, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.perception, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.Speed, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.Durability, delta)
                || !NativePlayerLevelArithmetic.finiteAddition(state.SkillPoints,
                    NativePlayerLevelArithmetic.skillPointsForLevels(proposed.gainedLevels())))
            return new NativePlayerLevelArithmetic.Result(NativePlayerLevelArithmetic.Status.UNSUPPORTED_BALANCE,
                    (int) state.Level, state.Xp, 0);
        return proposed;
    }

    /** Only the increasing original branch is preflighted; explicit native decreases remain untouched. */
    public static boolean permitsAdminIncrease(Entity actor, int requestedLevel,
                                               SololevelingModVariables.PlayerVariables state) {
        double delta = (double) requestedLevel - state.Level;
        if (!(delta > 0)) return true;
        int previousFloor = Math.max(0, (int) Math.floor(state.Level));
        boolean supported = Double.isFinite(state.Level)
                && NativePlayerLevelArithmetic.finiteAddition(state.Vitality, delta)
                && NativePlayerLevelArithmetic.finiteAddition(state.Strength, delta)
                && NativePlayerLevelArithmetic.finiteAddition(state.Intelligence, delta)
                && NativePlayerLevelArithmetic.finiteAddition(state.Speed, delta)
                && NativePlayerLevelArithmetic.finiteAddition(state.perception, delta)
                && NativePlayerLevelArithmetic.finiteAddition(state.SkillPoints,
                    NativePlayerLevelArithmetic.skillPointsForIncrease(requestedLevel, previousFloor));
        if (!supported) report(actor, "The requested level increase could not safely update a native balance. "
                + "Your level, XP and balances have been kept.");
        return supported;
    }

    /** The actual original consumer calls this after inspecting the current native owner. */
    public static void observed(Entity actor, NativePlayerLevelArithmetic.Status status) {
        if (status.unsupported()) report(actor, message(status));
        else if (actor instanceof ServerPlayer player) {
            synchronized (LAST_NOTICE) { LAST_NOTICE.remove(player); }
        }
    }

    /** Read-only current status for the actual owner, without inventing a migration or recovery balance. */
    public static String status(ServerPlayer player) {
        if (!canonical(player) || !SystemPlayerAccess.hasSystem(player)) return "";
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
        if (state == null) return "";
        int cap = LevelCapRules.resolveCap(player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP));
        var result = prepare(state, cap);
        return result.status().unsupported() ? message(result.status()) : "";
    }

    private static void report(Entity actor, String message) {
        if (!(actor instanceof ServerPlayer player) || !canonical(player)) return;
        long now = player.server.overworld().getGameTime();
        synchronized (LAST_NOTICE) {
            Long previous = LAST_NOTICE.get(player);
            if (previous != null && now >= previous && now - previous >= 0 && now - previous < NOTICE_INTERVAL) return;
            LAST_NOTICE.put(player, now);
        }
        player.sendSystemMessage(Component.literal(message));
    }

    private static boolean canonical(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    private static String message(NativePlayerLevelArithmetic.Status status) {
        return switch (status) {
            case UNSUPPORTED_INPUT -> "Level progression is paused because a native level or XP value is outside its supported numeric range. "
                    + "Your level and XP have been kept.";
            case NATIVE_LIMIT -> "Level progression has reached the native supported level limit. Your level and pending XP have been kept.";
            case UNREPRESENTABLE_REMAINDER -> "Level progression is paused at a numeric limit: pending XP cannot be debited exactly. "
                    + "Your level and XP have been kept.";
            case UNSUPPORTED_BALANCE -> "Level progression is paused because a native stat or skill-point balance cannot accept a finite reward. "
                    + "Your level, XP and balances have been kept.";
            default -> "";
        };
    }

    private NativePlayerLevelRuntime() {}
}
