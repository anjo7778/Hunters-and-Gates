package com.huntersandgates.test.equipment;

import com.huntersandgates.equipment.AuthorityFragmentItem;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.AuthorityFragmentReceipt;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.commerce.AuthorityFragmentCommerce;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.solocraft.entity.HunterEntity;

/** Explicit synthetic discovery setup for custody/trial tests; this is not natural rare-boss acquisition evidence. */
public final class AuthorityFragmentFixture {
    private AuthorityFragmentFixture() {}

    public static AuthorityLedger.Fragment issue(GameTestHelper helper, ServerPlayer owner, String monarch) {
        var server = owner.getServer();
        helper.assertTrue(AuthorityFragmentCustody.holder(owner) != null && AuthorityFragmentCustody.emptySlot(owner) >= 0,
                "The custody fixture uses a real registered survival player's original inventory");
        var ledger = PowerPolicyServer.authorityLedger(server); long revision = PowerPolicyServer.revision(server);
        var event = UUID.randomUUID(); var id = UUID.randomUUID(); var transaction = UUID.randomUUID(); var receipt = UUID.randomUUID();
        var proof = new AuthorityLedger.Provenance(event, "fixture_fragment_custody", owner.level().dimension().location().toString(),
                UUID.randomUUID(), server.overworld().getGameTime());
        var next = ledger.prepareDiscovery(proof, id, monarch, AuthorityFragmentCustody.inventory(owner.getUUID()), transaction);
        helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next),
                "The explicit synthetic provenance and issuance intent reach the original world-power save before a physical item exists");
        var marker = new AuthorityFragmentReceipt(transaction, id, receipt, 1, AuthorityFragmentReceipt.Role.ISSUED);
        var stack = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(id, event, monarch, 1, transaction, receipt));
        helper.assertTrue(AuthorityFragmentCustody.receivePlayerOriginal(owner, stack, marker)
                        && AuthorityFragmentCustody.commitObserved(server, transaction),
                "The real native inventory insertion and saved receipt complete exactly one original custody transaction");
        int slot = -1;
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++)
            if (AuthorityFragmentCustody.stackCopies(owner.getInventory().getItem(i), id) == 1) { slot = i; break; }
        helper.assertTrue(slot >= 0, "The issued original actually exists in a native inventory slot");
        if (slot != owner.getInventory().selected) {
            var original = owner.getInventory().getItem(slot);
            var displaced = owner.getMainHandItem();
            owner.getInventory().setItem(slot, displaced);
            owner.setItemInHand(InteractionHand.MAIN_HAND, original);
            owner.getInventory().setChanged();
        }
        var issued = PowerPolicyServer.authorityLedger(server).fragment(id).orElseThrow();
        helper.assertTrue(issued.available() && issued.revision() == 1 && AuthorityFragmentCustody.authentic(server, issued, true),
                "The explicit custody fixture creates no trial, mastery, Authority stage or substitute inventory");
        return issued;
    }

    /** Explicit synthetic discovery prerequisite; the original NPC still receives and saves one real native Commerce lot. */
    public static AuthorityLedger.Fragment issue(GameTestHelper helper, HunterEntity owner, String monarch) {
        var server = owner.getServer(); var holder = AuthorityFragmentCustody.holder(owner);
        helper.assertTrue(holder != null, "The custody fixture uses an actual eligible managed Hunter body and original profile");
        var destination = AuthorityFragmentCommerce.discoveryDestination(server, holder.id());
        helper.assertTrue(destination != null, "The original native warehouse has an available unreserved slot");
        var ledger = PowerPolicyServer.authorityLedger(server); long revision = PowerPolicyServer.revision(server);
        var event = UUID.randomUUID(); var id = UUID.randomUUID(); var transaction = UUID.randomUUID(); var receipt = UUID.randomUUID();
        var proof = new AuthorityLedger.Provenance(event, "fixture_fragment_custody", owner.level().dimension().location().toString(),
                UUID.randomUUID(), server.overworld().getGameTime());
        helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                        ledger.prepareDiscovery(proof, id, monarch, destination, transaction)),
                "The explicit synthetic issuance intent is durably saved before the native original exists");
        var marker = new AuthorityFragmentReceipt(transaction, id, receipt, 1, AuthorityFragmentReceipt.Role.ISSUED);
        var item = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(id, event, monarch, 1, transaction, receipt));
        helper.assertTrue(AuthorityFragmentCommerce.receiveDiscovery(server, destination, item, marker)
                        && AuthorityFragmentCustody.commitObserved(server, transaction),
                "The real native Commerce owner delivers and checkpoints its one original physical Fragment");
        var issued = PowerPolicyServer.authorityLedger(server).fragment(id).orElseThrow();
        helper.assertTrue(issued.available() && issued.revision() == 1 && AuthorityFragmentCustody.authentic(server, issued, true),
                "The synthetic discovery fixture grants no trial, mastery, Authority or alternate inventory");
        return issued;
    }
}
