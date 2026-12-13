package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.network.SololevelingModVariables;

/** Candidate native XP adapter for the seven shared Monarch trials.
 * Only a real durable returned certificate can earn a stage reward. The XP
 * bank remains native SLR, and the receipt is in the same persisted player
 * snapshot as that bank. No kill XP, new experience owner or level grant.
 * Native death, relog and integrated-player checkpoint replay must still
 * qualify before release. */
final class MonarchAuthorityRewards {
    static final String KEY = "huntersgates:monarch_stage_xp_v1";
    private static final String PERSISTED = "PlayerPersisted";
    private static final Set<String> MARKER_KEYS = Set.of("schema","owner","attempt","receipt","xp");
    private static final List<Kind> STAGES = List.of(Kind.PARTIAL,Kind.COMPLETE,Kind.DIVINE);
    private static final UUID ZERO = new UUID(0,0);
    private static final WeakHashMap<ServerPlayer,Boolean> PENDING = new WeakHashMap<>();
    private MonarchAuthorityRewards() {}

    static void reconcile(ServerPlayer player) {
        if (player == null || player.server == null || !player.server.isSameThread()
                || player.serverLevel() != player.server.overworld() || player.isChangingDimension()
                || MonarchAuthorityTrials.ownsReturn(player)) return;
        var identity = MonarchEndgameQualification.identity(player).orElse(null);
        if (identity == null) return;
        if (PENDING.containsKey(player)) {
            if (!MonarchAuthorityNativeCheckpoint.player(player)) return;
            PENDING.remove(player);
            player.sendSystemMessage(Component.literal("Authority completion XP checkpoint settled."));
        }
        var cap = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        if (cap == null) return;
        var root = player.getPersistentData();
        if (root.contains(PERSISTED) && !root.contains(PERSISTED,Tag.TAG_COMPOUND)) return;
        var persisted = root.getCompound(PERSISTED).copy();
        if (persisted.contains(KEY) && !persisted.contains(KEY,Tag.TAG_COMPOUND)) return;
        var markers = persisted.getCompound(KEY).copy();
        if (!valid(markers,player.getUUID())) return;

        // Check every retained reward before mutating any native field.
        // A malformed, conflicting or foreign receipt is preserved, not reset.
        for (var stage : STAGES) {
            var original = MonarchEndgameQualification.returned(player,identity.id(),stage).orElse(null);
            String key = key(identity.id(),stage);
            if (markers.contains(key) && (original == null || !matches(markers.getCompound(key),original))) return;
        }
        for (var stage : STAGES) {
            String key = key(identity.id(),stage);
            if (markers.contains(key)) continue;
            var original = MonarchEndgameQualification.returned(player,identity.id(),stage).orElse(null);
            if (original == null) continue;
            var next = MonarchTrialRewardRules.credit(cap.Xp,stage.name());
            if (next.isEmpty()) return;
            // The world return must already exist durably. If that checkpoint
            // fails, no player XP or receipt has been written.
            if (!PowerPolicyServer.checkpointAuthority(player.server)
                    || !MonarchEndgameQualification.retained(player,original)) return;
            int amount = MonarchTrialRewardRules.amount(stage.name());
            markers.put(key,marker(original,amount));
            persisted.put(KEY,markers.copy());
            // Both fields belong to the original native player serialization.
            // Never retry the credit against the in-memory receipt if saving
            // fails; only retry the checkpoint. No speculative rollback.
            root.put(PERSISTED,persisted.copy());
            cap.Xp = next.getAsDouble();
            PENDING.put(player,true);
            cap.syncPlayerVariables(player);
            if (!MonarchAuthorityNativeCheckpoint.player(player)) {
                player.sendSystemMessage(Component.literal("Authority completion XP recorded; native save confirmation pending. It will not be credited twice in this session."));
                return;
            }
            PENDING.remove(player);
            player.sendSystemMessage(Component.literal("One-time " + stage.name().toLowerCase(java.util.Locale.ROOT)
                    + " Authority completion reward: +" + amount + " native Hunter XP."));
        }
    }

    private static String key(String identity,Kind stage) { return identity + "/" + stage.name(); }
    static CompoundTag marker(MonarchAuthorityJourney original,int amount) {
        var tag = new CompoundTag();
        tag.putInt("schema",1);tag.putUUID("owner",original.owner());
        tag.putUUID("attempt",original.attempt());tag.putUUID("receipt",original.returned().orElseThrow().receipt());
        tag.putInt("xp",amount);
        return tag;
    }
    static boolean valid(CompoundTag markers,UUID owner) {
        if (markers == null || owner == null || markers.getAllKeys().size() > 21) return false;
        for (String name : markers.getAllKeys()) {
            String[] parts = name.split("/",-1);
            if (parts.length != 2 || !MonarchAuthorityRules.IDENTITIES.contains(parts[0])
                    || MonarchTrialRewardRules.amount(parts[1]) == 0 || !markers.contains(name,Tag.TAG_COMPOUND)) return false;
            var tag = markers.getCompound(name);
            if (!tag.getAllKeys().equals(MARKER_KEYS) || !tag.contains("schema",Tag.TAG_INT) || tag.getInt("schema") != 1
                    || !tag.hasUUID("owner") || !owner.equals(tag.getUUID("owner"))
                    || !tag.hasUUID("attempt") || ZERO.equals(tag.getUUID("attempt"))
                    || !tag.hasUUID("receipt") || ZERO.equals(tag.getUUID("receipt"))
                    || !tag.contains("xp",Tag.TAG_INT) || tag.getInt("xp") != MonarchTrialRewardRules.amount(parts[1])) return false;
        }
        return true;
    }
    static boolean matches(CompoundTag marker,MonarchAuthorityJourney original) {
        return original != null && original.returnedVictory()
                && marker.equals(marker(original,MonarchTrialRewardRules.amount(original.kind().name())));
    }
    static void forget(ServerPlayer player) { PENDING.remove(player); }
}
