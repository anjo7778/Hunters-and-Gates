package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedCompletionAchievements;
import com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification;
import com.huntersandgates.policy.AuthorityLedgerCodec;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.util.VesselClaimSavedData;

/** Separate actual-profile negative components. The prior native Job is the
 * declared fixture start; no Last Judge, achievement or completed stage is
 * supplied through the original world owner. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentCompletionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=18_000,batch="alpha2_completion_paid_native_gallery")
    public static void actualReturnedPartialAndPaidNativeDungeonAchievementsEarnCompleteAuthority(GameTestHelper helper) {
        NativeLastJudgmentGameTests.startPaidVictoryThen(helper, NativeLastJudgmentFixtures.Start.ENDGAME_C_LICENSE_COMPONENT,
                (h, fixture) -> new NativeLastJudgmentGameTests.Continuation() {
            final NativeLastJudgmentCompletionProbe complete = new NativeLastJudgmentCompletionProbe(h, fixture);
            NativeLastJudgmentVerdictProbe verdict;
            public boolean tick() {
                if (verdict == null) {
                    if (!complete.tick()) return false;
                    complete.finishObservation();
                    verdict = new NativeLastJudgmentVerdictProbe(h, fixture);
                }
                return verdict.tick();
            }
            public void close() {
                try { if (verdict != null) verdict.close(); }
                finally { complete.close(); }
            }
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=160,batch="alpha2_completion_copied_marker")
    public static void copiedPlayerCompletionReceiptCannotUpgradeARealHistoricalJobOwner(GameTestHelper helper) {
        var fixture = NativeLastJudgmentFixtures.open(helper);
        var driver = new Object() {
            boolean done;
            void tick() {
                if (done) return;
                fixture.tick(); if (!fixture.ready()) return;
                var player = fixture.player; var server = player.server;
                var originalTag = player.getPersistentData().copy();
                boolean hadPersisted = originalTag.contains("PlayerPersisted");
                var previousReceipt = originalTag.getCompound("PlayerPersisted").get("huntersgates:judgment_completion");
                var ledger = PowerPolicyServer.authorityLedger(server);
                var authority = AuthorityLedgerCodec.write(ledger);
                var claims = VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(), server.registryAccess()).copy();
                var inventory = player.getInventory().save(new ListTag());
                double mana = HunterMana.current(player); float health = player.getHealth();
                try {
                    helper.assertTrue(PowerPolicyServer.lastJudgmentInheritance(server, player.getUUID()).isEmpty()
                                    && PowerPolicyServer.judgmentCompletion(server, player.getUUID()).isEmpty(),
                            "The real historical Job supplies neither a returned Partial nor a Complete achievement history");
                    var forged = new CompoundTag(); forged.putInt("schema", 1); forged.putUUID("owner", player.getUUID());
                    forged.putUUID("portfolio", UUID.randomUUID()); forged.putUUID("parent", UUID.randomUUID());
                    forged.putUUID("parent_return", UUID.randomUUID()); forged.putUUID("receipt", UUID.randomUUID());
                    var persisted = player.getPersistentData().getCompound("PlayerPersisted");
                    persisted.put("huntersgates:judgment_completion", forged); player.getPersistentData().put("PlayerPersisted", persisted);
                    helper.assertTrue(RangedLastJudgmentQualification.earnedStage(player).isEmpty()
                                    && !RangedLastJudgmentQualification.hasInitialAuthority(player)
                                    && PowerPolicyServer.judgmentCompletion(server, player.getUUID()).isEmpty()
                                    && RangedCompletionAchievements.status(player).contains("defeat the Last Judge"),
                            "A correctly shaped copied player receipt cannot create its missing original returned parent, achievements or later Authority");
                    helper.assertTrue(PowerPolicyServer.authorityLedger(server) == ledger
                                    && authority.equals(AuthorityLedgerCodec.write(PowerPolicyServer.authorityLedger(server)))
                                    && claims.equals(VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(), server.registryAccess()))
                                    && inventory.equals(player.getInventory().save(new ListTag()))
                                    && HunterMana.current(player) == mana && player.getHealth() == health,
                            "All rejection/read paths preserve the exact original Authority owner, native claims, inventory, mana and health");
                } finally {
                    var root = player.getPersistentData();
                    var persisted = root.getCompound("PlayerPersisted");
                    if (previousReceipt == null) persisted.remove("huntersgates:judgment_completion");
                    else persisted.put("huntersgates:judgment_completion", previousReceipt.copy());
                    if (!hadPersisted && persisted.isEmpty()) root.remove("PlayerPersisted");
                }
                helper.assertTrue(originalTag.equals(player.getPersistentData()), "Only the declared negative player-tag mutation is restored byte-exactly");
                done = true; fixture.close(); helper.succeed();
            }
        };
        helper.onEachTick(driver::tick);
    }
}
