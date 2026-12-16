package com.huntersandgates.society.gate;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;

/** Public assessments are observations, never the native gate's actual rank or raid authority. */
public final class GateAssessmentService {
    public static final String KEY = "huntersgates:gate_assessment";
    private static final Set<String> FIELDS = Set.of("schema", "initial", "reported", "verified", "observed_at", "observer");
    private GateAssessmentService() {}

    /** One deterministic, uncommon error for eligible newly assessed gates; no reroll on menu or reload. */
    public static int initialAssessment(UUID gate, long worldSeed, int actualRank) {
        if (actualRank < 2 || actualRank > 9) return actualRank;
        long value = gate.getMostSignificantBits() ^ Long.rotateLeft(gate.getLeastSignificantBits(), 23) ^ worldSeed;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return ((value ^ (value >>> 31)) & 31L) == 0 ? actualRank - 1 : actualRank;
    }

    public static void project(ServerPlayer player, Entity gate, CompoundTag snapshot) {
        if (player == null || gate == null || snapshot == null || !snapshot.getBoolean("valid")
                || !(gate.level() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)
                || !GuildGateHelper.isDeployableGate(gate)) return;
        CompoundTag assessment = read(gate);
        if (assessment == null && !gate.getPersistentData().contains(KEY)
                && ModernWorldServer.enabled(level)) {
            int actual = DungeonExpansionCompatibility.gateRank(gate);
            if (!supported(actual)) return;
            int reported = initialAssessment(gate.getUUID(), level.getSeed(), actual);
            assessment = new CompoundTag();
            assessment.putInt("schema", 1); assessment.putInt("initial", reported); assessment.putInt("reported", reported);
            assessment.putBoolean("verified", false); assessment.putLong("observed_at", -1);
            assessment.putString("observer", ""); gate.getPersistentData().put(KEY, assessment);
        }
        // Malformed or future data stays untouched. It cannot become an invented public assessment.
        if (assessment == null) return;
        int reported = assessment.getInt("reported");
        snapshot.putInt("gateRank", reported);
        snapshot.putString("gateRankLabel", DungeonExpansionCompatibility.rankLabel(reported));
        snapshot.putString("assessmentState", assessment.getBoolean("verified") ? "FIELD_VERIFIED" : "PROVISIONAL");
        snapshot.putInt("assessmentInitialRank", assessment.getInt("initial"));
        if (!assessment.getBoolean("verified")) {
            snapshot.putString("gateLabel", "Provisional " + DungeonExpansionCompatibility.rankLabel(reported) + "-Rank Gate");
        }
    }

    /** Called after the native entry confirmation, including its original occupancy and fare commit. */
    public static void confirmedEntry(ServerPlayer player, Entity gate) {
        if (player == null || gate == null || !(gate.level() instanceof ServerLevel level)) return;
        CompoundTag assessment = read(gate);
        if (assessment == null || assessment.getBoolean("verified")) return;
        if (!OccupiedRaid.confirmsPlayer(gate.getUUID(), player.getUUID(),
                player.getPersistentData(), gate.getPersistentData())) return;
        int actual = DungeonExpansionCompatibility.gateRank(gate), before = assessment.getInt("reported");
        if (!supported(actual)) return;
        assessment.putInt("reported", actual); assessment.putBoolean("verified", true);
        assessment.putLong("observed_at", Math.max(0, level.getGameTime()));
        assessment.putString("observer", player.getUUID().toString());
        if (actual != before) {
            player.sendSystemMessage(Component.literal("Gate assessment corrected: the registered "
                    + DungeonExpansionCompatibility.rankLabel(before) + " rank underestimated the "
                    + DungeonExpansionCompatibility.rankLabel(actual) + "-rank threat. The Association record has been updated."));
        }
    }

    private static boolean supported(int rank) { return rank >= 1 && rank <= 9; }

    public static CompoundTag read(Entity gate) {
        if (gate == null || !gate.getPersistentData().contains(KEY, Tag.TAG_COMPOUND)) return null;
        CompoundTag tag = gate.getPersistentData().getCompound(KEY);
        if (!tag.getAllKeys().equals(FIELDS) || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.contains("initial", Tag.TAG_INT) || !tag.contains("reported", Tag.TAG_INT)
                || !tag.contains("verified", Tag.TAG_BYTE) || !tag.contains("observed_at", Tag.TAG_LONG)
                || !tag.contains("observer", Tag.TAG_STRING) || !supported(tag.getInt("initial"))
                || !supported(tag.getInt("reported"))) return null;
        if (!tag.getBoolean("verified")) {
            if (tag.getLong("observed_at") != -1 || !tag.getString("observer").isEmpty()
                    || tag.getInt("reported") != tag.getInt("initial")) return null;
        } else {
            if (tag.getLong("observed_at") < 0) return null;
            try { UUID.fromString(tag.getString("observer")); } catch (IllegalArgumentException malformed) { return null; }
        }
        return tag;
    }
}
