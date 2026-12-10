package com.huntersandgates.test.client;

import com.huntersandgates.currency.WorldCredits;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.network.SololevelingModVariables;

/** Disposable client-fixture proof that public Credits never debit private System Gold. */
final class WorldMoneyClientWitness {
    private final UUID owner;
    private final double privateGold;
    private final Map<String, Object> evidence;

    WorldMoneyClientWitness(ServerPlayer player, Map<String, Object> evidence) {
        owner = player.getUUID(); this.evidence = evidence;
        var state = variables(player);
        // An explicit nonzero fixture catches accidental private-wallet routing even
        // when the public account is empty. Existing private progression is retained.
        if (state.golds == 0) { state.golds = 7_319; state.syncPlayerVariables(player); }
        privateGold = state.golds;
        require(Double.isFinite(privateGold) && privateGold > 0, "Private System Gold witness must be finite and nonzero");
        evidence.put("currency", "Credits");
        evidence.put("system_gold_before", privateGold);
        evidence.put("world_credits_before", WorldCredits.balance(player));
    }

    long balance(ServerPlayer player) {
        verify(player);
        long value = WorldCredits.balance(player);
        evidence.put("world_credits_after", value);
        return value;
    }

    double systemGold(ServerPlayer player) { verify(player); return privateGold; }

    void afterRejoin(ServerPlayer player) {
        verify(player);
        evidence.put("system_gold_after_rejoin", privateGold);
        evidence.put("world_credits_after_rejoin", WorldCredits.balance(player));
    }

    private void verify(ServerPlayer player) {
        require(owner.equals(player.getUUID()) && variables(player).golds == privateGold,
                "Public Credits actions must preserve the same player's private System Gold");
        evidence.put("system_gold_after", privateGold);
    }

    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new IllegalStateException("Private System state missing from the native test player"));
    }
    private static void require(boolean valid, String reason) { if (!valid) throw new IllegalStateException(reason); }
}
