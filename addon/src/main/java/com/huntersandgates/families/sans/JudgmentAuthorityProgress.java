package com.huntersandgates.families.sans;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerProgression;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.solocraft.api.HunterMana;

/** Genuine native qualification and exact Hall-attempt journaling into the existing world-power owner. */
public final class JudgmentAuthorityProgress {
    private JudgmentAuthorityProgress() {}

    public static String attunementBlocker(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL || HunterMana.isFree(player))
            return "Authority attunement requires your living native Survival character.";
        if (!PowerPolicyServer.authorityHealthy(player.server)) return "The existing world Authority records are unavailable; original data is preserved.";
        var nativeJob = JudgmentNativeAccess.view(player);
        if (nativeJob.isEmpty() || !nativeJob.get().ownsSans() || !nativeJob.get().system()
                || !nativeJob.get().soulWarden() || !nativeJob.get().nativeFinished())
            return "Complete native Job Change and own the authentic Soul Warden Vessel and System before attuning a Judgment fragment.";
        if (!SansQualification.newTranscendent(player)
                || PowerProgression.effective(player, "sans").ordinal() < PowerMastery.TRANSCENDENT.ordinal()
                || JudgmentTrialStore.read(player).filter(s -> s.certified(JudgmentTrialProgress.Trial.JOB_CHANGE)).isEmpty())
            return "Earn Transcendent Sans, all six Master branches, the actual Transcendent trial and native Judgment job trial before attunement.";
        return "";
    }

    static String lockReason(ServerPlayer player, AuthorityLedger.Stage goal) {
        String nativeBlocker = attunementBlocker(player);
        if (!nativeBlocker.isEmpty()) return nativeBlocker;
        var ledger = PowerPolicyServer.authorityLedger(player.server);
        var previous = ledger.progress(PowerHolder.player(player.getUUID()), "judgment");
        if (previous.isEmpty()) return "Attune one genuine owned Judgment fragment through its original custody and consumption before entering a later trial.";
        if (!attunedQualified(ledger, previous.get())) return "The original physical Judgment attunement has no matching native custody and consumption proof.";
        var expected = goal == AuthorityLedger.Stage.PARTIAL ? AuthorityLedger.Stage.ATTUNED : AuthorityLedger.Stage.PARTIAL;
        if (goal == AuthorityLedger.Stage.ATTUNED || previous.get().stage() != expected)
            return previous.get().stage().ordinal() >= goal.ordinal() ? "This Authority stage is already complete. No duplicate fragment or grant is issued."
                    : "Complete the distinct Partial Authority concordance before the four-room Authority trial.";
        if (goal == AuthorityLedger.Stage.COMPLETE && !partialQualified(ledger, previous.get()))
            return "The distinct Partial Authority concordance has no matching completed native encounter proof.";
        return "";
    }

    private static boolean partialQualified(AuthorityLedger ledger, AuthorityLedger.Progress progress) {
        var partial = ledger.attempts().get(progress.partial());
        return attunedQualified(ledger, progress) && partial != null && partial.status() == AuthorityLedger.AttemptStatus.COMPLETED
                && partial.stage() == AuthorityLedger.Stage.PARTIAL && partial.holder().equals(progress.holder())
                && partial.fragment().equals(progress.fragment()) && JudgmentAuthorityProof.qualifyingFacts(partial).size() == 1;
    }

    private static boolean attunedQualified(AuthorityLedger ledger, AuthorityLedger.Progress progress) {
        var attuned = ledger.attempts().get(progress.attunement());
        if (attuned == null || attuned.status() != AuthorityLedger.AttemptStatus.COMPLETED
                || attuned.stage() != AuthorityLedger.Stage.ATTUNED || !attuned.holder().equals(progress.holder())
                || !attuned.fragment().equals(progress.fragment()) || JudgmentAuthorityProof.qualifyingFacts(attuned).size() != 1) return false;
        var transaction = ledger.transactions().get(attuned.consumedBy());
        return transaction != null && transaction.kind() == AuthorityLedger.TxKind.CONSUME
                && transaction.state() == AuthorityLedger.TxStatus.COMMITTED && transaction.nativeReceipt() != null
                && transaction.fragment().equals(progress.fragment()) && attuned.id().equals(transaction.attempt())
                && transaction.source().holder().filter(progress.holder()::equals).isPresent();
    }

    /** Read-only complete proof, independently required in addition to the original actual Authority trial certificate. */
    public static boolean completeQualified(ServerPlayer player) {
        if (!attunementBlocker(player).isEmpty()) return false;
        var ledger = PowerPolicyServer.authorityLedger(player.server);
        var progress = ledger.progress(PowerHolder.player(player.getUUID()), "judgment").orElse(null);
        if (progress == null || progress.stage() != AuthorityLedger.Stage.COMPLETE || !partialQualified(ledger, progress)) return false;
        var attempt = ledger.attempts().get(progress.complete());
        return attempt != null && attempt.status() == AuthorityLedger.AttemptStatus.COMPLETED
                && attempt.holder().equals(PowerHolder.player(player.getUUID())) && attempt.fragment().equals(progress.fragment())
                && attempt.stage() == AuthorityLedger.Stage.COMPLETE && JudgmentAuthorityProof.qualifyingFacts(attempt).size() == 4;
    }

    /** Partial is a real distinct earned encounter, never fragment possession or a legacy trial bit. */
    public static boolean partialQualified(ServerPlayer player) {
        if (!attunementBlocker(player).isEmpty()) return false;
        var ledger = PowerPolicyServer.authorityLedger(player.server);
        var progress = ledger.progress(PowerHolder.player(player.getUUID()), "judgment").orElse(null);
        return progress != null && progress.stage().ordinal() >= AuthorityLedger.Stage.PARTIAL.ordinal()
                && partialQualified(ledger, progress);
    }

    public static String describe(ServerPlayer player) {
        String blocker = attunementBlocker(player);
        if (!blocker.isEmpty()) return blocker;
        var progress = PowerPolicyServer.authorityLedger(player.server).progress(PowerHolder.player(player.getUUID()), "judgment");
        return progress.map(p -> "Judgment Authority: " + p.stage() + "; original consumed fragment and exact encounter journals retained. "
                + (p.stage() == AuthorityLedger.Stage.ATTUNED ? "/hunterjudgment enter partial"
                    : p.stage() == AuthorityLedger.Stage.PARTIAL ? "/huntersans condemn marks one observed hostile for your funded sources; /hunterjudgment enter authority starts the separate full trial."
                    : "Complete trial proof required together with its native certificate."))
                .orElse("Judgment Authority: no attunement. Carry a genuine Judgment fragment and use /hunterjudgment attune; later trials are separate.");
    }

    /** Recovery projects only the exact durably successful full attempt; it cannot complete rooms or manufacture a grant. */
    public static boolean reconcileCertificate(ServerPlayer player) {
        return completeQualified(player) && JudgmentTrialStore.projectCompletedAuthority(player);
    }

    static Optional<Binding> begin(ServerPlayer player, AuthorityLedger.Stage stage, UUID attemptId) {
        if (attemptId == null || !lockReason(player, stage).isEmpty()) return Optional.empty();
        var server = player.server;
        var ledger = PowerPolicyServer.authorityLedger(server);
        var holder = PowerHolder.player(player.getUUID());
        var progress = ledger.progress(holder, "judgment").orElseThrow();
        long now = server.overworld().getGameTime();
        if (now < 0) return Optional.empty();
        try {
            // These are continuous encounters. A previous process/session cannot supply a partial-room resume.
            for (var old : ledger.attempts().values()) if (old.holder().equals(holder) && old.monarch().equals("judgment")
                    && old.status() == AuthorityLedger.AttemptStatus.ACTIVE && old.stage() != AuthorityLedger.Stage.ATTUNED) {
                long priorRevision = PowerPolicyServer.revision(server);
                var prior = PowerPolicyServer.authorityLedger(server);
                if (!PowerPolicyServer.updateAuthorityLedger(server, priorRevision, prior, prior.abandonAttempt(old.id(), now)))
                    return Optional.empty();
            }
            long revision = PowerPolicyServer.revision(server);
            ledger = PowerPolicyServer.authorityLedger(server);
            var next = ledger.beginAttempt(attemptId, holder, "judgment", stage, progress.fragment(), now);
            return PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, next)
                    ? Optional.of(new Binding(player, attemptId, stage, progress.fragment())) : Optional.empty();
        } catch (IllegalArgumentException | IllegalStateException rejected) { return Optional.empty(); }
    }

    static final class Binding {
        private final ServerPlayer owner;
        private final UUID id, fragment;
        private final AuthorityLedger.Stage stage;
        private boolean terminal;
        private Binding(ServerPlayer owner, UUID id, AuthorityLedger.Stage stage, UUID fragment) {
            this.owner = owner; this.id = id; this.stage = stage; this.fragment = fragment;
        }
        boolean live() {
            if (terminal || !attunementBlocker(owner).isEmpty()) return false;
            var ledger = PowerPolicyServer.authorityLedger(owner.server);
            var attempt = ledger.attempts().get(id);
            return attempt != null && attempt.status() == AuthorityLedger.AttemptStatus.ACTIVE
                    && attempt.holder().equals(PowerHolder.player(owner.getUUID())) && attempt.monarch().equals("judgment")
                    && attempt.fragment().equals(fragment) && attempt.stage() == stage;
        }
        boolean room(JudgmentTrialRules.Attempt proof, int previousCheckpoint) {
            if (!live() || proof == null || !proof.id().equals(id) || !proof.owner().equals(owner.getUUID())
                    || proof.partial() != (stage == AuthorityLedger.Stage.PARTIAL) || !proof.advancedFrom(previousCheckpoint)) return false;
            var completed = proof.completion();
            if (completed == null || completed.source() == null || completed.target() == null) return false;
            String objective = switch (completed.chamber()) {
                case ATTUNEMENT -> completed.kind() == JudgmentTrialRules.Kind.GUARDIAN_DEFEAT ? JudgmentAuthorityProof.PARTIAL : "";
                case RESTRAINT -> completed.kind() == JudgmentTrialRules.Kind.GUARDIAN_DEFEAT ? "judgment_authority_restraint" : "";
                case RESISTANCE -> completed.kind() == JudgmentTrialRules.Kind.GUARDIAN_DEFEAT ? "judgment_authority_resistance" : "";
                case COORDINATION -> completed.kind() == JudgmentTrialRules.Kind.WAVE_CLEAR ? "judgment_authority_coordination" : "";
                case COLOSSUS -> completed.kind() == JudgmentTrialRules.Kind.BOSS_DEFEAT ? "judgment_authority_finale" : "";
                default -> "";
            };
            long age = owner.serverLevel().getGameTime() - completed.tick();
            long eventTick = owner.server.overworld().getGameTime() - age;
            if (objective.isEmpty() || !JudgmentAuthorityProof.objectives(stage).contains(objective)
                    || age < 0 || age > 2 || eventTick < 0) return false;
            long revision = PowerPolicyServer.revision(owner.server);
            var ledger = PowerPolicyServer.authorityLedger(owner.server);
            var fact = new AuthorityLedger.Fact(completed.source(), objective, JudgmentAuthorityProof.encounter(id, objective),
                    completed.target(), null, eventTick);
            try { return PowerPolicyServer.updateAuthorityLedger(owner.server, revision, ledger, ledger.recordFact(id, fact)); }
            catch (IllegalArgumentException | IllegalStateException rejected) { return false; }
        }
        boolean complete(JudgmentTrialRules.Attempt proof) {
            if (!live() || proof == null || !proof.complete() || !proof.id().equals(id)
                    || proof.partial() != (stage == AuthorityLedger.Stage.PARTIAL)) return false;
            long revision = PowerPolicyServer.revision(owner.server);
            var ledger = PowerPolicyServer.authorityLedger(owner.server);
            var attempt = ledger.attempts().get(id);
            var facts = JudgmentAuthorityProof.qualifyingFacts(attempt);
            if (facts.isEmpty()) return false;
            var progress = ledger.progress(PowerHolder.player(owner.getUUID()), "judgment").orElseThrow();
            var attunement = ledger.attempts().get(progress.attunement());
            if (attunement == null || attunement.consumedBy() == null) return false;
            try {
                boolean saved = PowerPolicyServer.updateAuthorityLedger(owner.server, revision, ledger,
                        ledger.completeAttempt(id, facts, attunement.consumedBy(), owner.server.overworld().getGameTime()));
                if (saved) terminal = true;
                return saved;
            } catch (IllegalArgumentException | IllegalStateException rejected) { return false; }
        }
        void abandon() {
            if (terminal || owner.getServer() == null || !owner.server.isSameThread() || !PowerPolicyServer.authorityHealthy(owner.server)) return;
            var ledger = PowerPolicyServer.authorityLedger(owner.server);
            var attempt = ledger.attempts().get(id);
            if (attempt == null || attempt.status() != AuthorityLedger.AttemptStatus.ACTIVE) { terminal = true; return; }
            long revision = PowerPolicyServer.revision(owner.server);
            try { terminal = PowerPolicyServer.updateAuthorityLedger(owner.server, revision, ledger,
                    ledger.abandonAttempt(id, owner.server.overworld().getGameTime())); }
            catch (IllegalArgumentException | IllegalStateException rejected) { /* Preserve unsettled journal; never fabricate completion. */ }
        }
    }
}
