package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.families.sans.ranged.RangedAscensionQualification;
import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification;
import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.AuthorityLedger;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.network.SololevelingModVariables;

/** Candidate native XP adapter for the seven shared Monarchs and Judgment.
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
    // A save/sync callback can synchronously ask for reconciliation. Only
    // the original server-thread transaction may write or retry a checkpoint.
    private static final Set<ServerPlayer> BUSY = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private MonarchAuthorityRewards() {}

    static void reconcile(ServerPlayer player) {
        if (player == null || player.server == null || !player.server.isSameThread()
                || player.serverLevel() != player.server.overworld() || player.isChangingDimension()
                || MonarchAuthorityTrials.ownsReturn(player)) return;
        if (!BUSY.add(player)) return;
        try { settle(player); } finally { BUSY.remove(player); }
    }

    private static void settle(ServerPlayer player) {
        String identity = route(player);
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
        var persisted = root.getCompound(PERSISTED);
        if (persisted.contains(KEY) && !persisted.contains(KEY,Tag.TAG_COMPOUND)) return;
        var markers = persisted.getCompound(KEY);
        if (!valid(markers,player.getUUID())) return;

        // Check every retained reward before mutating any native field.
        // A malformed, conflicting or foreign receipt is preserved, not reset.
        for (var stage : STAGES) {
            String key = key(identity,stage);
            if (!markers.contains(key)) continue;
            var original = certificate(player,identity,stage);
            if (original == null || !markers.getCompound(key).equals(original.marker())) return;
        }
        for (var stage : STAGES) {
            String key = key(identity,stage);
            if (markers.contains(key)) continue;
            var original = certificate(player,identity,stage);
            if (original == null) return;
            double previous = cap.Xp;
            var next = MonarchTrialRewardRules.credit(previous,stage.name());
            if (next.isEmpty()) return;
            // The world return must already exist durably. If that checkpoint
            // fails, no player XP or receipt has been written.
            var baseline = markers.copy();
            if (!PowerPolicyServer.checkpointAuthority(player.server)
                    || !identity.equals(route(player)) || !original.same(certificate(player,identity,stage))
                    || MonarchAuthorityTrials.ownsReturn(player)
                    || player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null) != cap
                    || Double.compare(previous,cap.Xp)!=0 || player.getPersistentData()!=root
                    || root.contains(PERSISTED) && root.get(PERSISTED)!=persisted
                    || !root.contains(PERSISTED) && !persisted.isEmpty()
                    || persisted.contains(KEY) && persisted.get(KEY)!=markers
                    || !persisted.contains(KEY) && !markers.isEmpty()
                    || !baseline.equals(markers)) return;
            int amount = MonarchTrialRewardRules.amount(stage.name());
            var proposed = markers.copy();
            proposed.put(key,original.marker());
            if (!valid(proposed,player.getUUID())) return;
            persisted.put(KEY,proposed);
            // Both fields belong to the original native player serialization.
            // Never retry the credit against the in-memory receipt if saving
            // fails; only retry the checkpoint. No speculative rollback.
            root.put(PERSISTED,persisted);
            cap.Xp = next.getAsDouble();
            PENDING.put(player,true);
            cap.syncPlayerVariables(player);
            if (!MonarchAuthorityNativeCheckpoint.player(player)) {
                player.sendSystemMessage(Component.literal("Authority completion XP recorded; native save confirmation pending. It will not be credited twice in this session."));
                return;
            }
            PENDING.remove(player);
            // Credit at most one stage per pass. Reacquire the live bank
            // and certificates on the next pass, after native level effects.
            player.sendSystemMessage(Component.literal("One-time " + stage.name().toLowerCase(java.util.Locale.ROOT)
                    + " Authority completion reward: +" + amount + " native Hunter XP."));
            return;
        }
    }

    private static String route(ServerPlayer p) {
        var shared = MonarchEndgameQualification.identity(p).orElse(null);
        if (shared != null) return shared.id();
        return MonarchEndgameQualification.rewardActor(p)
                && RangedLastJudgmentQualification.returnedStage(p).isPresent() ? "judgment" : null;
    }

    // A certificate is constructed only from a live, authenticated owner.
    // Re-read after the world checkpoint and require the very same object.
    private record Certificate(Object source, CompoundTag marker) {
        boolean same(Certificate other) {
            return other != null && other.source == source && other.marker.equals(marker);
        }
    }
    private static Certificate certificate(ServerPlayer p,String identity,Kind stage) {
        int xp = MonarchTrialRewardRules.amount(stage.name());
        if (xp == 0) return null;
        if (!"judgment".equals(identity)) {
            var original = MonarchEndgameQualification.returned(p,identity,stage).orElse(null);
            return original == null ? null : new Certificate(original,marker(original,xp));
        }
        // Last Judgment returns Partial. The independently checkpointed
        // portfolio completes that inheritance. Beyond is a prerequisite to
        // Divine, never a fourth payout. Legacy stage flags have no value.
        var earned = RangedLastJudgmentQualification.returnedStage(p).orElse(null);
        if (earned == null) return null;
        var owner = p.getUUID();
        if (stage == Kind.PARTIAL) {
            var h = PowerPolicyServer.lastJudgmentInheritance(p.server,owner).orElse(null);
            if (h == null || !h.returnedVictory() || !owner.equals(h.owner())) return null;
            return new Certificate(h,marker(owner,h.attempt(),h.returned().orElseThrow().receipt(),xp));
        }
        if (earned != AuthorityLedger.Stage.COMPLETE) return null;
        if (stage == Kind.COMPLETE) {
            var h = PowerPolicyServer.judgmentCompletion(p.server,owner).orElse(null);
            if (h == null || !h.completed() || !owner.equals(h.owner())) return null;
            return new Certificate(h,marker(owner,h.identity(),h.completion().orElseThrow().receipt(),xp));
        }
        if (stage != Kind.DIVINE || RangedAscensionQualification.earned(p).orElse(null) != RangedDevelopmentLimits.DIVINE)
            return null;
        var h = PowerPolicyServer.judgmentAscension(p.server,owner,JudgmentAscension.Kind.DIVINE).orElse(null);
        if (h == null || !h.returnedVictory() || !owner.equals(h.owner())) return null;
        return new Certificate(h,marker(owner,h.attempt(),h.returned().orElseThrow().receipt(),xp));
    }

    private static String key(String identity,Kind stage) { return identity + "/" + stage.name(); }
    static CompoundTag marker(MonarchAuthorityJourney original,int amount) {
        return marker(original.owner(),original.attempt(),original.returned().orElseThrow().receipt(),amount);
    }
    private static CompoundTag marker(UUID owner,UUID attempt,UUID receipt,int amount) {
        var tag = new CompoundTag();
        tag.putInt("schema",1);tag.putUUID("owner",owner);
        tag.putUUID("attempt",attempt);tag.putUUID("receipt",receipt);
        tag.putInt("xp",amount);
        return tag;
    }
    static boolean valid(CompoundTag markers,UUID owner) {
        if (markers == null || owner == null || ZERO.equals(owner)
                || markers.getAllKeys().size() > (MonarchAuthorityRules.IDENTITIES.size()+1)*STAGES.size()) return false;
        var seen = new java.util.HashSet<UUID>();
        seen.add(owner);
        seen.add(ZERO);
        for (String name : markers.getAllKeys()) {
            String[] parts = name.split("/",-1);
            if (parts.length != 2 || !(MonarchAuthorityRules.IDENTITIES.contains(parts[0]) || "judgment".equals(parts[0]))
                    || MonarchTrialRewardRules.amount(parts[1]) == 0 || !markers.contains(name,Tag.TAG_COMPOUND)) return false;
            // Settlement always writes a prefix per identity. A missing
            // predecessor below a later payment indicates damaged history,
            // not an opportunity to pay that stage again.
            if ("COMPLETE".equals(parts[1]) && !markers.contains(key(parts[0],Kind.PARTIAL))
                    || "DIVINE".equals(parts[1]) && !markers.contains(key(parts[0],Kind.COMPLETE))) return false;
            var tag = markers.getCompound(name);
            if (!tag.getAllKeys().equals(MARKER_KEYS) || !tag.contains("schema",Tag.TAG_INT) || tag.getInt("schema") != 1
                    || !tag.hasUUID("owner") || !owner.equals(tag.getUUID("owner"))
                    || !tag.hasUUID("attempt") || !seen.add(tag.getUUID("attempt"))
                    || !tag.hasUUID("receipt") || !seen.add(tag.getUUID("receipt"))
                    || !tag.contains("xp",Tag.TAG_INT) || tag.getInt("xp") != MonarchTrialRewardRules.amount(parts[1])) return false;
        }
        return true;
    }
    static boolean matches(CompoundTag marker,MonarchAuthorityJourney original) {
        return original != null && marker != null && STAGES.contains(original.kind()) && original.returnedVictory()
                && marker.equals(marker(original,MonarchTrialRewardRules.amount(original.kind().name())));
    }
    static void forget(ServerPlayer player) { PENDING.remove(player); }
}
