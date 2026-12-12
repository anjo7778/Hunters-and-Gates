package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Separate original native player receipts for the two ordered ascensions.
 * Saving Divine must not erase the Beyond receipt that is its parent. No tag
 * submitted by a caller creates the private synchronous return proof. */
final class RangedAscensionCheckpoint {
    private static final String KEY = "huntersgates:judgment_ascension_returns";
    private static final String PERSISTED = "PlayerPersisted";
    private static final UUID ZERO = new UUID(0, 0);
    private RangedAscensionCheckpoint() {}

    static final class ReturnProof {
        final ServerPlayer owner;
        final JudgmentAscension original;
        final UUID receipt;
        private final long tick;
        private final Vec3 position;
        private final CompoundTag marker;
        private ReturnProof(ServerPlayer owner, JudgmentAscension original, UUID receipt, CompoundTag marker) {
            this.owner = owner; this.original = original; this.receipt = receipt; this.marker = marker.copy();
            tick = owner.server.overworld().getGameTime(); position = owner.position();
        }
        boolean current() {
            return owner.server.isSameThread() && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner
                    && owner.serverLevel() == owner.server.overworld() && owner.serverLevel().getEntity(owner.getUUID()) == owner
                    && owner.isAlive() && !owner.isRemoved() && owner.position().equals(position)
                    && owner.server.overworld().getGameTime() == tick
                    && marker.equals(owner.getPersistentData().getCompound(PERSISTED).get(KEY));
        }
    }

    static Optional<ReturnProof> returned(ServerPlayer player, JudgmentAscension original) {
        if (player == null || original == null || !player.server.isSameThread() || !original.returnPending()
                || !original.owner().equals(player.getUUID()) || player.serverLevel() != player.server.overworld()
                || !RangedJobTrial.safe(player.serverLevel(), player, player.position())
                || !PowerPolicyServer.authorityHealthy(player.server)
                || PowerPolicyServer.authorityLedger(player.server).judgmentAscensions().get(original.attempt()) != original)
            return Optional.empty();
        var root = player.getPersistentData();
        if (root.contains(PERSISTED) && !root.contains(PERSISTED, Tag.TAG_COMPOUND)) return Optional.empty();
        var data = root.getCompound(PERSISTED);
        if (data.contains(KEY) && (!data.contains(KEY, Tag.TAG_COMPOUND) || !validMarker(data.getCompound(KEY), player.getUUID())))
            return Optional.empty();
        var marker = data.contains(KEY) ? data.getCompound(KEY).copy() : new CompoundTag();
        marker.putInt("schema", 1); marker.putUUID("owner", player.getUUID());
        UUID receipt = UUID.randomUUID(); var entry = new CompoundTag();
        entry.putUUID("attempt", original.attempt()); entry.putUUID("receipt", receipt);
        marker.put(key(original.kind()), entry); data.put(KEY, marker); root.put(PERSISTED, data);
        if (!LastJudgmentNativeCheckpoint.player(player)) return Optional.empty();
        var proof = new ReturnProof(player, original, receipt, marker);
        return proof.current() ? Optional.of(proof) : Optional.empty();
    }

    static boolean owns(ServerPlayer player, JudgmentAscension original) {
        if (player == null || original == null || !original.returnedVictory() || !original.owner().equals(player.getUUID())
                || original.returned().isEmpty()) return false;
        var root = player.getPersistentData();
        if (!root.contains(PERSISTED, Tag.TAG_COMPOUND) || !root.getCompound(PERSISTED).contains(KEY, Tag.TAG_COMPOUND)) return false;
        var marker = root.getCompound(PERSISTED).getCompound(KEY);
        if (!validMarker(marker, player.getUUID()) || !marker.contains(key(original.kind()), Tag.TAG_COMPOUND)) return false;
        var entry = marker.getCompound(key(original.kind()));
        return original.attempt().equals(entry.getUUID("attempt"))
                && original.returned().orElseThrow().receipt().equals(entry.getUUID("receipt"));
    }

    static boolean validMarker(CompoundTag marker, UUID owner) {
        if (marker == null || owner == null || ZERO.equals(owner) || !marker.contains("schema", Tag.TAG_INT) || marker.getInt("schema") != 1
                || !marker.hasUUID("owner") || !owner.equals(marker.getUUID("owner"))
                || !Set.of("schema", "owner", "beyond", "divine").containsAll(marker.getAllKeys())) return false;
        var identities = new java.util.HashSet<UUID>(); identities.add(owner);
        for (var name : new String[]{"beyond", "divine"}) if (marker.contains(name)) {
            if (!marker.contains(name, Tag.TAG_COMPOUND)) return false;
            var entry = marker.getCompound(name);
            if (!entry.getAllKeys().equals(Set.of("attempt", "receipt")) || !entry.hasUUID("attempt") || !entry.hasUUID("receipt")
                    || ZERO.equals(entry.getUUID("attempt")) || ZERO.equals(entry.getUUID("receipt"))
                    || !identities.add(entry.getUUID("attempt")) || !identities.add(entry.getUUID("receipt"))) return false;
        }
        return marker.contains("beyond") || marker.contains("divine");
    }
    private static String key(JudgmentAscension.Kind kind) {
        return kind == JudgmentAscension.Kind.BEYOND_SOVEREIGN ? "beyond" : "divine";
    }
}
