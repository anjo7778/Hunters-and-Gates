package com.huntersandgates.families.sans;

import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Physical-fragment attunement. Every retry continues the original native custody transaction. */
public final class JudgmentAuthorityAttunement {
    static final String OBJECTIVE = JudgmentAuthorityProof.ATTUNEMENT;
    private JudgmentAuthorityAttunement() {}

    public static String attune(ServerPlayer owner) {
        String blocker = JudgmentAuthorityProgress.attunementBlocker(owner);
        if (!blocker.isEmpty()) return blocker;
        var holder = PowerHolder.player(owner.getUUID());
        if (!holder.equals(AuthorityFragmentCustody.holder(owner)) || !owner.level().dimension().equals(Level.OVERWORLD))
            return "Attune your own original Judgment fragment while present in the Overworld as a living Survival character.";
        var server = owner.server;
        try {
            var ledger = PowerPolicyServer.authorityLedger(server);
            var existing = ledger.progress(holder, "judgment").orElse(null);
            if (existing != null) return "Judgment fragment attunement is already retained (" + existing.stage()
                    + "). No additional fragment is consumed. Use /hunterjudgment enter partial, then enter authority.";
            var active = ledger.attempts().values().stream().filter(a -> a.holder().equals(holder)
                    && a.monarch().equals("judgment") && a.stage() == AuthorityLedger.Stage.ATTUNED
                    && a.status() == AuthorityLedger.AttemptStatus.ACTIVE).toList();
            if (active.size() > 1) return unavailable();
            UUID attemptId;
            if (active.isEmpty()) {
                var fragment = AuthorityFragmentCustody.ownedFragment(owner, "judgment").orElse(null);
                if (fragment == null) return "Carry one genuine, unreserved Judgment fragment in your native inventory. Copies and other holders' fragments cannot attune.";
                attemptId = UUID.randomUUID();
                long revision = PowerPolicyServer.revision(server);
                ledger = PowerPolicyServer.authorityLedger(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.beginAttempt(attemptId,
                        holder, "judgment", AuthorityLedger.Stage.ATTUNED, fragment.id(), server.overworld().getGameTime()))) return unavailable();
            } else attemptId = active.getFirst().id();

            ledger = PowerPolicyServer.authorityLedger(server);
            var attempt = ledger.attempts().get(attemptId);
            if (attempt.facts().isEmpty()) {
                var fragment = ledger.fragments().get(attempt.fragment());
                if (fragment == null || !fragment.custody().holder().filter(holder::equals).isPresent()
                        || !AuthorityFragmentCustody.authentic(server, fragment, true)) return unavailable();
                // This is a real server observation of current native qualification and the sole physical original.
                // It precedes consumption. The native debit itself is proved by the committed transaction below.
                var fact = new AuthorityLedger.Fact(UUID.randomUUID(), OBJECTIVE,
                        JudgmentAuthorityProof.encounter(attemptId, OBJECTIVE), fragment.id(), null, server.overworld().getGameTime());
                long revision = PowerPolicyServer.revision(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.recordFact(attemptId, fact))) return unavailable();
            }

            ledger = PowerPolicyServer.authorityLedger(server);
            attempt = ledger.attempts().get(attemptId);
            if (facts(attempt).size() != 1) return unavailable();
            var transactions = ledger.transactions().values().stream().filter(t -> t.kind() == AuthorityLedger.TxKind.CONSUME
                    && attemptId.equals(t.attempt())).toList();
            if (transactions.size() > 1) return unavailable();
            UUID transaction;
            if (transactions.isEmpty()) {
                var fragment = ledger.fragments().get(attempt.fragment());
                if (fragment == null || !fragment.custody().holder().filter(holder::equals).isPresent()
                        || !AuthorityFragmentCustody.authentic(server, fragment, true)) return unavailable();
                transaction = UUID.randomUUID();
                long revision = PowerPolicyServer.revision(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger,
                        ledger.prepareConsumption(transaction, fragment.id(), fragment.revision(), attemptId,
                                server.overworld().getGameTime()))) return unavailable();
            } else transaction = transactions.getFirst().id();

            if (!AuthorityFragmentCustody.finishPreparedConsumption(owner, transaction)) return unavailable();
            if (!JudgmentAuthorityProgress.attunementBlocker(owner).isEmpty()) return unavailable();
            long revision = PowerPolicyServer.revision(server);
            ledger = PowerPolicyServer.authorityLedger(server);
            attempt = ledger.attempts().get(attemptId);
            var consumed = ledger.transactions().get(transaction);
            var fragment = ledger.fragments().get(attempt.fragment());
            var evidence = facts(attempt);
            if (evidence.size() != 1 || consumed == null || fragment == null || !fragment.consumed()
                    || consumed.state() != AuthorityLedger.TxStatus.COMMITTED || consumed.nativeReceipt() == null
                    || consumed.kind() != AuthorityLedger.TxKind.CONSUME || !attemptId.equals(consumed.attempt())
                    || !fragment.id().equals(consumed.fragment()) || consumed.source().holder().filter(holder::equals).isEmpty()) return unavailable();
            if (!PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, ledger.completeAttempt(attemptId,
                    evidence, transaction, server.overworld().getGameTime()))) return unavailable();
            return "The original Judgment fragment was consumed and its native receipt saved. Attunement is complete; enter /hunterjudgment enter partial for the separate Concordance trial.";
        } catch (IllegalArgumentException | IllegalStateException rejected) { return unavailable(); }
    }

    static Set<UUID> facts(AuthorityLedger.Attempt attempt) {
        return attempt != null && attempt.stage() == AuthorityLedger.Stage.ATTUNED
                ? JudgmentAuthorityProof.qualifyingFacts(attempt) : Set.of();
    }

    private static String unavailable() {
        return "The original attunement or custody transaction could not finish. Its exact records are preserved; no replacement fragment or later Authority is granted. Retry /hunterjudgment attune after custody or save recovery.";
    }
}
