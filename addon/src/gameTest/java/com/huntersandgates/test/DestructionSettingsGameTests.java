package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionService;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Settings revisions follow policy changes, independently of ongoing combat records. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class DestructionSettingsGameTests {
    private DestructionSettingsGameTests() {}

    @GameTest(template="empty",timeoutTicks=40,batch="huntersgates_destruction")
    public static void combatJournalChangesKeepSettingsRevisionWhilePolicyChangesAdvanceIt(GameTestHelper h) {
        try(var fixture=TestHunters.unawakened(h)) {
            var player=fixture.player;var server=player.getServer();
            var saved=DestructionService.data(server);var ledger=saved.ledger();
            DestructionPolicy previous=ledger.policy();
            try {
                var initial=DestructionService.snapshot(player);
                h.assertTrue(initial.healthy(),"The test reads the actual world's healthy settings");
                long journalBefore=ledger.changes();
                h.assertTrue(ledger.acceptAttack(UUID.randomUUID(),server.overworld().getGameTime()),
                        "A new combat record must be admitted");
                saved.setDirty();
                h.assertTrue(ledger.changes()>journalBefore,"The combat record actually changed the journal");
                var afterCombat=DestructionService.snapshot(player);
                h.assertTrue(afterCombat.revision()==initial.revision()&&afterCombat.policy().equals(initial.policy()),
                        "Ongoing combat cannot invalidate an unchanged settings form");

                var next=previous.withMode(previous.mode()==DestructionPolicy.Mode.OFF
                        ?DestructionPolicy.Mode.VISUAL:DestructionPolicy.Mode.OFF);
                ledger.policy(next);saved.setDirty();
                var changed=DestructionService.snapshot(player);
                h.assertTrue(changed.revision()==initial.revision()+1&&changed.policy().equals(next),
                        "An actual policy change advances the settings revision exactly once");
                ledger.policy(next.withMode(next.mode()));
                h.assertTrue(DestructionService.snapshot(player).revision()==changed.revision(),
                        "An equal immutable policy does not advance the settings revision");
            } finally {
                ledger.policy(previous);saved.setDirty();
                DestructionService.snapshot(player);
            }
        }
        h.succeed();
    }
}
