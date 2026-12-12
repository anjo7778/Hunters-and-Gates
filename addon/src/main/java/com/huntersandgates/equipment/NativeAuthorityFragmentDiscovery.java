package com.huntersandgates.equipment;

import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.AuthorityFragmentReceipt;
import com.huntersandgates.monarch.AuthorityFragmentRules;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.commerce.AuthorityFragmentCommerce;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import static com.huntersandgates.monarch.AuthorityFragmentReceipt.Role;

/** First Fragment discovery needs a real exceptional boss receipt, never God rank or an Authority entitlement. */
final class NativeAuthorityFragmentDiscovery {
    private NativeAuthorityFragmentDiscovery() {}
    static void defeated(NativeAegisDiscovery.ExceptionalDefeat proof) {
        if (proof == null || !proof.valid() || !com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()) return;
        var server = proof.actor().getServer();
        if (!PowerPolicyServer.authorityHealthy(server)) return;
        long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
        var event = AuthorityFragmentRules.event(proof.instance());
        if (ledger.discoveries().containsKey(event)) return;
        var provenance = new AuthorityLedger.Provenance(event, "native_absolute_being_boss_v1",
                proof.actor().level().dimension().location().toString(), proof.instance(), server.overworld().getGameTime());
        var settings = ledger.settings(); var monarch = AuthorityFragmentRules.monarch(proof.seed(), proof.instance());
        var rule = settings.npcAccess().get(monarch);
        boolean permitted = !proof.npc() || settings.npcFragmentOwnership() && rule != null && rule.fragments();
        boolean found = AuthorityFragmentRules.discovered(AuthorityFragmentRules.roll(proof.seed(), proof.instance()), settings.discoveryChancePerMillion());
        AuthorityLedger.Custody destination = null;
        if (found && permitted) {
            if (proof.actor() instanceof ServerPlayer player && !proof.npc() && AuthorityFragmentCustody.emptySlot(player) >= 0)
                destination = AuthorityFragmentCustody.inventory(player.getUUID());
            else if (proof.npc()) destination = AuthorityFragmentCommerce.discoveryDestination(server, proof.finder());
        }
        try {
            if (destination == null) {
                // Disabled, empty, or unrecoverable outcomes are permanent too. A replacement boss cannot reroll them.
                PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.discoverNone(provenance));
                return;
            }
            var id = UUID.randomUUID(); var transaction = UUID.randomUUID(); var nativeReceipt = UUID.randomUUID();
            var next = ledger.prepareDiscovery(provenance, id, monarch, destination, transaction);
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next) || !proof.valid()) return;
            var marker = new AuthorityFragmentReceipt(transaction, id, nativeReceipt, 1, Role.ISSUED);
            var stack = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(id, event, monarch, 1, transaction, nativeReceipt));
            boolean delivered = proof.actor() instanceof ServerPlayer player && !proof.npc()
                    ? AuthorityFragmentCustody.receivePlayerOriginal(player, stack, marker)
                    : AuthorityFragmentCommerce.receiveDiscovery(server, destination, stack, marker);
            if (delivered && AuthorityFragmentCustody.commitObserved(server, transaction) && proof.actor() instanceof ServerPlayer player)
                player.sendSystemMessage(Component.literal("Recovered an Authority Fragment from the exceptional dungeon encounter. Authority trials are not yet available."));
        } catch (IllegalArgumentException | IllegalStateException unavailable) {
            // A saturated/quarantined owner stops new discovery. No fallback item, reroll or alternate balance.
            com.mojang.logging.LogUtils.getLogger().warn("Authority Fragment discovery preserved without fallback: {}", unavailable.getMessage());
        }
    }
}
