package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import java.util.UUID;

/**
 * One server-verified route through an authored personal challenge. The personal owner supplies
 * the actual pre-completion snapshot and credited observations. Never deserialize a client claim.
 * This transient proof neither records outcomes nor modifies the recipient's portfolio.
 */
public record CovenantDevelopment(UUID agreement, PowerHolder hunter, SovereignCovenant.Stage target,
                                  String challenge, FamilyProgress before, MasteryEvidence training,
                                  MasteryEvidence outcome) {
    boolean qualifies(SovereignCovenant.Owner owner, SovereignCovenant slot, SovereignCovenant.Stage requested) {
        if (!slot.id().equals(agreement) || !slot.hunter().equals(hunter) || requested != target
                || challenge == null || before == null || training == null || outcome == null
                || !training.training() || outcome.training() || training.eventId().equals(outcome.eventId()))
            return false;
        var ability = PowerCatalog.get().abilities().get(outcome.abilityId());
        var drill = PowerCatalog.get().abilities().get(training.abilityId());
        if (ability == null || drill == null || !ability.family().equals(drill.family())) return false;
        var family = ability.family();
        var portfolio = owner.personal(hunter);
        var progress = portfolio == null ? null : portfolio.families().get(family);
        if (progress == null || !progress.completed().contains(challenge)
                || progress.lastOutcomeTick() < outcome.tick() || before.completed().contains(challenge)) return false;
        var effective = owner.effective(hunter, family);
        if (effective == null) return false;

        var rules = PowerMasteryCatalog.challenges(family);
        var rule = rules.stream().filter(c -> c.id().equals(challenge)).findFirst().orElse(null);
        var evidence = before.evidence().get(challenge);
        if (rule == null || evidence == null || !rule.accepts(training)
                || !evidence.events().contains(training.eventId()) || training.tick() > evidence.lastTick()
                || !evidence.pairs().contains(training.encounterId() + ":" + training.targetId())) return false;
        // Replay the final observation on the immutable snapshot, never on the live portfolio.
        var completed = before.observe(rules, outcome);
        var mastery = PowerMastery.min(progress.earned(), effective);
        return completed.completed().contains(challenge)
                && progress.completed().containsAll(completed.completed())
                && progress.earned().compareTo(completed.earned()) >= 0
                && mastery.compareTo(rule.unlocks()) >= 0
                && mastery.compareTo(ability.requiredMastery()) >= 0
                && mastery.compareTo(drill.requiredMastery()) >= 0;
    }
}
