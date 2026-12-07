package com.huntersandgates.test.equipment;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.MonarchAuthorityProof;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Explicit synthetic trial-history prerequisites for native effect tests, never proof of natural discovery/trial earning. */
public final class MonarchAuthorityRuntimeFixture {
    private MonarchAuthorityRuntimeFixture() {}

    public static void attuned(GameTestHelper helper, LivingEntity actor) {
        String monarch = MonarchNativeAccess.identity(actor).orElseThrow();
        var fragment = actor instanceof ServerPlayer player ? AuthorityFragmentFixture.issue(helper, player, monarch)
                : AuthorityFragmentFixture.issue(helper, (HunterEntity) actor, monarch);
        String result = MonarchAuthorityTrials.attune(actor);
        var ledger = PowerPolicyServer.authorityLedger(actor.getServer()); var holder = AuthorityFragmentCustody.holder(actor);
        helper.assertTrue(ledger.fragment(fragment.id()).orElseThrow().consumed()
                        && MonarchAuthorityProof.qualified(ledger, holder, monarch, Stage.ATTUNED),
                "After explicit fixture discovery, production attunement consumes the one actual native item or lot and records its original receipt: " + result);
    }

    /** Call finish after the next normal native tick; payment fact timing is never fabricated by changing a clock. */
    public static PendingStage beginSyntheticStage(GameTestHelper helper, LivingEntity actor, Stage stage) {
        helper.assertTrue(stage == Stage.PARTIAL || stage == Stage.COMPLETE, "Runtime prerequisite setup authors only an explicit later-stage journal");
        var server = actor.getServer(); String monarch = MonarchNativeAccess.identity(actor).orElseThrow();
        var holder = AuthorityFragmentCustody.holder(actor); var ledger = PowerPolicyServer.authorityLedger(server);
        var progress = ledger.progress(holder, monarch).orElseThrow(); var instance = UUID.randomUUID(); var attempt = UUID.randomUUID();
        var nativeReceipt = new GateDepositLedger.Receipt("sololeveling:dungeon_dimension_s", 9, GateDepositPlan.count(9));
        helper.assertTrue(GateDepositLedger.get(server).reserve(instance, nativeReceipt) == GateDepositLedger.Claim.RESERVED,
                "The native exceptional-history receipt is explicitly synthetic prerequisite setup, not claimed dungeon acquisition evidence");
        long now = server.overworld().getGameTime();
        update(helper, actor, old -> old.beginAttempt(attempt, holder, monarch, stage, progress.fragment(), now));
        update(helper, actor, old -> old.recordFact(attempt, new Fact(attempt, MonarchAuthorityProof.header(monarch, stage), instance,
                actor.getUUID(), null, now)));
        return new PendingStage(actor, attempt, instance, stage, now);
    }

    public record PendingStage(LivingEntity actor, UUID attempt, UUID instance, Stage stage, long startedAt) {
        public void finish(GameTestHelper helper) {
            var server = actor.getServer(); long now = server.overworld().getGameTime();
            helper.assertTrue(now > startedAt, "The explicit fixture advances through the next ordinary server tick, without modifying any native clock");
            String monarch = MonarchNativeAccess.identity(actor).orElseThrow(); var holder = AuthorityFragmentCustody.holder(actor);
            var targets = new ArrayList<UUID>(); var casts = new ArrayList<UUID>();
            for (var goal : MonarchAuthorityProof.goals(monarch, stage)) {
                var target = goal.targetReference() >= 0 && goal.sameTarget() ? targets.get(goal.targetReference()) : UUID.randomUUID();
                UUID cast = goal.incoming() ? null
                        : goal.castReference() >= 0 && goal.sameCast() ? casts.get(goal.castReference()) : UUID.randomUUID();
                if (cast != null && !PowerPolicyServer.authorityLedger(server).attempts().get(attempt).facts().containsKey(MonarchAuthorityProof.paymentEvent(cast)))
                    update(helper, actor, ledger -> ledger.recordFact(attempt, new Fact(MonarchAuthorityProof.paymentEvent(cast),
                            MonarchAuthorityProof.paymentObjective(holder, goal.ability()), instance, actor.getUUID(), cast, now)));
                update(helper, actor, ledger -> ledger.recordFact(attempt, new Fact(UUID.randomUUID(),
                        MonarchAuthorityProof.objective(monarch, stage, goal), instance, target, cast, now)));
                targets.add(target); casts.add(cast);
            }
            update(helper, actor, ledger -> ledger.recordFact(attempt, new Fact(MonarchAuthorityProof.terminalEvent(holder, instance),
                    MonarchAuthorityProof.terminal(monarch, stage), instance, UUID.randomUUID(), null, now)));
            var ledger = PowerPolicyServer.authorityLedger(server); var progress = ledger.progress(holder, monarch).orElseThrow();
            var consume = ledger.attempts().get(progress.attunement()).consumedBy();
            var facts = MonarchAuthorityProof.qualifyingFacts(ledger.attempts().get(attempt));
            helper.assertTrue(!facts.isEmpty(), "The explicitly synthetic journal satisfies every canonical goal, cast/target relation and terminal receipt shape");
            update(helper, actor, old -> old.completeAttempt(attempt, facts, consume, now));
            helper.assertTrue(stage == Stage.PARTIAL ? MonarchAuthorityTrials.partialQualified(actor) : MonarchAuthorityTrials.completeQualified(actor),
                    "The native effect test now has explicitly staged prerequisites, the actual native claim and the original consumed physical Fragment");
        }
    }

    private static void update(GameTestHelper helper, LivingEntity actor, UnaryOperator<AuthorityLedger> change) {
        var server = actor.getServer(); var previous = PowerPolicyServer.authorityLedger(server); long revision = PowerPolicyServer.revision(server);
        helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, previous, change.apply(previous)),
                "Each explicit prerequisite transition reaches the same original world-power journal");
    }
}
