package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.*;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.network.SololevelingModVariables;

/** Disposable client-mod setup, never included in production. The six historical native-event
 * receipts below are explicitly synthetic prerequisites, not evidence that this player discovered
 * a fragment or played a trial. The separate native earning GameTest owns that qualification.
 * The subsequent sources, payments, cooldowns, geometry and retirements are actual production code. */
final class JudgmentAuthorityClientFixture implements AutoCloseable {
    static final long HISTORY_TICKS = 4201;
    private static final String PROVENANCE = "client_fixture_judgment_complete_history";
    private final ServerPlayer player;
    private final CompoundTag portfolioBefore;
    private final String trialBefore;
    private MonarchQualificationFixture.Scope nativeScope;
    private boolean closed;
    private AuthorityLedger.Progress progress;
    private JudgmentAuthorityClientFixture(ServerPlayer player) {
        this.player = player;
        portfolioBefore = player.getData(PowerProfiles.PROGRESSION).copy();
        trialBefore = player.getData(JudgmentStoreClientTestAccess.state().get());
    }

    static JudgmentAuthorityClientFixture prepare(ServerPlayer player) {
        if (player == null || !player.server.isSameThread() || player.server.overworld().getGameTime() < HISTORY_TICKS)
            throw new AssertionError("Synthetic client history requires a real server clock old enough for every ordered trial fact");
        var scope = new JudgmentAuthorityClientFixture(player);
        try { scope.qualify(); return scope; }
        catch (Throwable failure) {
            try { scope.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private void qualify() {
        PowerCombat.clear(player);
        nativeScope = MonarchQualificationFixture.prepare(player, MonarchTechniques.JUDGMENT_DOMAIN);
        var original = PowerProgression.get(player).orElseThrow();
        var old = original.families().get("sans");
        var completed = new HashSet<>(old.completed());
        for (var certificate : SansBranchMastery.certificates()) completed.add(certificate.challenge().id());
        var family = new FamilyProgress(PowerMastery.TRANSCENDENT, completed, old.evidence(), old.legacyAbilities(), old.lastOutcomeTick());
        var next = original.progress("sans", family);
        if (!next.equals(original) && !PowerProgression.updatePlayer(player, original.revision(), next))
            throw new AssertionError("Explicit client-only six-branch Transcendent prerequisite setup failed");
        var vars = state(); vars.Level = vars.prevLevel = Math.max(100, vars.Level);
        player.setData(JudgmentStoreClientTestAccess.state().get(), new JudgmentTrialProgress(player.getUUID(),
                JudgmentTrialProgress.Trial.JOB_CHANGE.bit() | JudgmentTrialProgress.Trial.TRANSCENDENCE.bit(), null, null, 0).encode());
        PowerProfiles.ensureAwakening(player);
        if (!JudgmentAuthorityProgress.attunementBlocker(player).isEmpty())
            throw new AssertionError("The real native Soul Warden/System and prior-stage gates rejected the synthetic client fixture: "
                    + JudgmentAuthorityProgress.attunementBlocker(player));

        var holder = PowerHolder.player(player.getUUID());
        var existing = ledger().progress(holder, "judgment").orElse(null);
        if (existing == null) installHistory(holder);
        else {
            var fragment = ledger().fragments().get(existing.fragment());
            if (fragment == null || !fragment.provenance().source().equals(PROVENANCE)
                    || existing.stage() != AuthorityLedger.Stage.COMPLETE)
                throw new AssertionError("The disposable client fixture refuses to replace a real or incomplete Authority journey");
        }
        progress = ledger().progress(holder, "judgment").orElseThrow();
        if (!JudgmentAuthorityProgress.completeQualified(player) || !JudgmentAuthorityProgress.reconcileCertificate(player)
                || !SansQualification.trueAuthority(player) || SansQualification.godQualified(player))
            throw new AssertionError("A fully constrained synthetic COMPLETE chain did not satisfy the actual independent production gate");
        // One finite resource setup, before any of the independently paid sources. No per-cast refill.
        vars.Mana = HunterMana.maximum(player); vars.MP = vars.Mana; vars.syncPlayerVariables(player);
        for (String id : List.of("sans_final_judgment", "sans_absolute_dominion", "sans_authority", "gaster_blaster", "sans_infinite_corridor")) {
            NativeHunterAccess.learn(player, PowerCatalog.get().abilities().get(id).name());
            AbilityCooldowns.clear(player, "huntersgates", id); // Isolated scene setup, never an in-scene retry.
        }
        SansAutomaticControls.configure(player, 0, false); SansAutomaticControls.configureBones(player, false);
        SansBlasterProfiles.preferred(player, SansBlasterProfiles.Profile.STANDARD); SansBlasterProfiles.extended(player, false);
    }

    private void installHistory(PowerHolder holder) {
        long start = player.server.overworld().getGameTime() - HISTORY_TICKS;
        UUID fragment = UUID.randomUUID(), issue = UUID.randomUUID(), consume = UUID.randomUUID();
        UUID attuned = UUID.randomUUID(), partial = UUID.randomUUID(), complete = UUID.randomUUID();
        var custody = new AuthorityLedger.Custody(AuthorityLedger.CustodyKind.PLAYER_INVENTORY, player.getUUID(), player.getUUID());
        var provenance = new AuthorityLedger.Provenance(UUID.randomUUID(), PROVENANCE,
                player.level().dimension().location().toString(), UUID.randomUUID(), start);
        advance(l -> l.prepareDiscovery(provenance, fragment, "judgment", custody, issue));
        advance(l -> l.commit(issue, UUID.randomUUID(), start));
        advance(l -> l.beginAttempt(attuned, holder, "judgment", AuthorityLedger.Stage.ATTUNED, fragment, start));
        fact(attuned, JudgmentAuthorityProof.ATTUNEMENT, fragment, start);
        advance(l -> l.prepareConsumption(consume, fragment, l.fragments().get(fragment).revision(), attuned, start));
        advance(l -> l.commit(consume, UUID.randomUUID(), start));
        complete(attuned, consume, start);
        advance(l -> l.beginAttempt(partial, holder, "judgment", AuthorityLedger.Stage.PARTIAL, fragment, start));
        fact(partial, JudgmentAuthorityProof.PARTIAL, UUID.randomUUID(), start + 600);
        complete(partial, consume, start + 600);
        advance(l -> l.beginAttempt(complete, holder, "judgment", AuthorityLedger.Stage.COMPLETE, fragment, start + 600));
        var objectives = JudgmentAuthorityProof.objectives(AuthorityLedger.Stage.COMPLETE);
        long[] elapsed = {1800, 3000, 4200, 4201};
        for (int i = 0; i < objectives.size(); i++) fact(complete, objectives.get(i), UUID.randomUUID(), start + elapsed[i]);
        complete(complete, consume, start + HISTORY_TICKS);
    }

    private void fact(UUID attempt, String objective, UUID target, long tick) {
        var fact = new AuthorityLedger.Fact(UUID.randomUUID(), objective, JudgmentAuthorityProof.encounter(attempt, objective), target, null, tick);
        advance(l -> l.recordFact(attempt, fact));
    }
    private void complete(UUID attempt, UUID consume, long tick) {
        var facts = JudgmentAuthorityProof.qualifyingFacts(ledger().attempts().get(attempt));
        if (facts.isEmpty()) throw new AssertionError("Synthetic history violated the actual ordered family proof contract");
        advance(l -> l.completeAttempt(attempt, facts, consume, tick));
    }
    private void advance(UnaryOperator<AuthorityLedger> operation) {
        long revision = PowerPolicyServer.revision(player.server); var expected = ledger(); var next = operation.apply(expected);
        if (next == expected || next.revision() != expected.revision() + 1
                || !PowerPolicyServer.updateAuthorityLedger(player.server, revision, expected, next))
            throw new AssertionError("Explicit client history did not pass the original one-operation durable owner CAS");
    }
    private AuthorityLedger ledger() { return PowerPolicyServer.authorityLedger(player.server); }
    private SololevelingModVariables.PlayerVariables state() {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }

    Map<String,Object> evidence() {
        return Map.of("setup", "synthetic_complete_authority_history", "progression_playthrough", false,
                "native_selection", nativeScope.evidence(), "original_typed_ledger_constraints", true,
                "native_physical_fragment_acquisition_observed", false, "native_trial_gameplay_observed", false,
                "all_fact_timestamps_nonfuture", ledger().attempts().get(progress.complete()).endedAt() <= player.server.overworld().getGameTime(),
                "fragment_uuid", progress.fragment().toString(), "complete_attempt_uuid", progress.complete().toString(),
                "initial_resource_fixture", "one_finite_native_mana_maximum");
    }

    @Override public void close() {
        if (closed) return; closed = true;
        try { if (nativeScope != null) nativeScope.close(); }
        finally {
            PowerCombat.clear(player);
            player.setData(PowerProfiles.PROGRESSION, portfolioBefore.copy());
            player.setData(JudgmentStoreClientTestAccess.state().get(), trialBefore);
        }
    }
}
