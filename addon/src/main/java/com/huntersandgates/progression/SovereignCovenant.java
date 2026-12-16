package com.huntersandgates.progression;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.GateRaidRoster;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/**
 * One consensual Disciple technique and optional earned promotions, stored by the existing server owner.
 * This rule never acquires a family, copies mastery, certifies a job or pays for a cast.
 */
public final class SovereignCovenant {
    public enum State { OFFERED, ACTIVE, REFUSED, REVOKED, DEPARTED }

    /**
     * Server-thread operations only. Principal is the authenticated actor, never a guild,
     * delegate or packet field. Resolve both holders independently by stable identity.
     * Return null for unavailable information. The current eligible patron identity must
     * support the exact catalog skill. Return the roster ID for a Monarch.
     * Compatibility includes the Hunter's live role, individual suitability,
     * life status and current policy. Read personal portfolios only.
     */
    public interface Owner {
        PowerHolder principal();
        /** Server-side HunterMortality.recorded for the native Hunter ID. Absence is not death.
         * Unresolved authority must still fail eligiblePatron. Never infer death from a missing actor. */
        boolean recordedHunterDeath(UUID nativeHunter);
        String eligiblePatron(PowerHolder patron, PowerCatalog.Ability technique);
        boolean compatible(PowerHolder hunter, PowerCatalog.Ability technique);
        PowerPortfolio personal(PowerHolder holder);
        PowerMastery effective(PowerHolder holder, String family);
        SovereignCovenant current(PowerHolder hunter);
        /** Atomically check the current slot, apply capacity/resource policy for new access,
         * persist the transition and retire grant-scoped effects on exit. Release only remaining
         * reservations for that agreement, never refund committed casts or touch personal skills.
         * Death cleanup can run without either principal present. */
        boolean replace(SovereignCovenant expected, SovereignCovenant next);
    }

    public enum Stage { DISCIPLE, CHOSEN, APOSTLE }

    /**
     * Optional server policy. Return null unless this exact promotion is authorized for the
     * living pair, role, potential and specialization. Resolve personal witnesses and their
     * provenance independently on proposal and acceptance. Reject borrowed or recycled credit.
     * replace must check current authority, tier capacity and costs atomically on acceptance.
     * Refusal, departure and revocation must remain possible without payment or eligibility.
     */
    public interface PromotionOwner extends Owner {
        CovenantDevelopment development(SovereignCovenant agreement, Stage target);
    }

    /** Private deliberation only. Even a willing Apostle has no reservation or dispatch authority. */
    public enum MissionChoice { UNAVAILABLE, CONFLICTING_DUTY, RECOVERING, DECLINED, WILLING }

    /** Server-only reference for the operation owner at issue time. Never backfill older requests. */
    public Optional<UUID> apostleAppointment() {
        return activeStage().orElse(null) == Stage.APOSTLE ? Optional.of(apostle.request) : Optional.empty();
    }

    /** Original request, agreement and accepted appointment, paired with the current roster observation. */
    public record GateInvitation(UUID request, UUID agreement, UUID appointment, PowerHolder patron, PowerHolder hunter,
                                 GateRaidRoster.Hunter candidate) {}

    public interface MissionOwner extends Owner {
        /** Resolve the exact open request, Gate and current roster on the server thread.
         * Return null on cancellation, reassignment, uncertain commitments or missing guild authority. */
        GateInvitation currentInvitation(UUID request);
        LifeState.View nativeLife(UUID hunter);
        /** The recipient's independent NPC decision or authenticated player answer to this request.
         * No response means null. Never infer consent from an appointment, officer or client flag. */
        Boolean willing(GateInvitation invitation);
    }

    /** Re-evaluate before booking. A task decision never replaces the agreement or settles a cost. */
    public static MissionChoice reviewMission(MissionOwner owner, PowerHolder hunter, UUID agreement, UUID request) {
        if (owner == null || hunter == null || agreement == null || request == null
                || !hunter.equals(owner.principal())) return MissionChoice.UNAVAILABLE;
        var slot = owner.current(hunter);
        if (slot == null || !agreement.equals(slot.id) || !hunter.equals(slot.hunter)
                || slot.activeStage().orElse(null) != Stage.APOSTLE || slot.patronDied(owner))
            return MissionChoice.UNAVAILABLE;
        var technique = slot.basicTechnique();
        if (technique == null || !slot.identity.equals(owner.eligiblePatron(slot.patron, technique)))
            return MissionChoice.UNAVAILABLE;
        var invitation = owner.currentInvitation(request);
        if (invitation == null || !request.equals(invitation.request) || !agreement.equals(invitation.agreement)
                || !slot.apostle.request.equals(invitation.appointment)
                || !slot.patron.equals(invitation.patron) || !hunter.equals(invitation.hunter))
            return MissionChoice.UNAVAILABLE;
        var candidate = invitation.candidate;
        if (candidate == null || !hunter.id().equals(candidate.id()) || !candidate.alive())
            return MissionChoice.UNAVAILABLE;
        if (hunter.kind() == PowerHolder.Kind.NATIVE_HUNTER) {
            var life = owner.nativeLife(hunter.id());
            if (life == null || !hunter.id().equals(life.id()) || !life.active() || owner.recordedHunterDeath(hunter.id()))
                return MissionChoice.UNAVAILABLE;
            if (life.routine() == LifeState.Routine.RECOVERING) return MissionChoice.RECOVERING;
        }
        if (candidate.reserved()) return MissionChoice.CONFLICTING_DUTY;
        if (!candidate.issues().isEmpty()) return MissionChoice.UNAVAILABLE;
        var answer = owner.willing(invitation);
        if (answer == null) return MissionChoice.UNAVAILABLE;
        return answer ? MissionChoice.WILLING : MissionChoice.DECLINED;
    }

    private final UUID id;
    private final PowerHolder patron, hunter;
    private final String identity, skill;
    private final State state;
    private final Promotion chosen, apostle;

    private SovereignCovenant(UUID id, PowerHolder patron, PowerHolder hunter, String identity, String skill, State state) {
        this(id, patron, hunter, identity, skill, state, null, null);
    }

    private SovereignCovenant(UUID id, PowerHolder patron, PowerHolder hunter, String identity, String skill,
                              State state, Promotion chosen, Promotion apostle) {
        this.id = Objects.requireNonNull(id);
        if (!pair(patron, hunter)) throw new IllegalArgumentException("Invalid covenant holders");
        MasteryEvidence.requireId(identity);
        MasteryEvidence.requireId(skill);
        this.patron = patron;
        this.hunter = hunter;
        this.identity = identity;
        this.skill = skill;
        this.state = Objects.requireNonNull(state);
        this.chosen = chosen;
        this.apostle = apostle;
        if (apostle != null && (chosen == null || !chosen.accepted || !apostle.separateFrom(chosen))
                || chosen != null && (state == State.OFFERED || state == State.REFUSED)
                || state != State.ACTIVE && pending() != null)
            throw new IllegalArgumentException("Inconsistent covenant advancement");
    }

    public UUID id() { return id; }
    public PowerHolder patron() { return patron; }
    public PowerHolder hunter() { return hunter; }
    public String skill() { return skill; }
    public State state() { return state; }

    /** Display only. The grant describes an agreement, never personal ownership or permission to cast. */
    public record GrantView(String inheritedSkill, State state, Optional<Stage> stage, Optional<Stage> proposedStage) {}

    /**
     * Resolve a single open agreement on each roster read. The server supplies the subject
     * and reference. Never send the stored agreement, proof IDs or a cached stage to viewers.
     * Public facts and retained observations stay with their existing disclosure owners.
     */
    public static Optional<GrantView> report(Owner owner, PowerHolder hunter, UUID agreement) {
        if (owner == null || hunter == null || agreement == null) return Optional.empty();
        var viewer = owner.principal();
        if (viewer == null || viewer.kind() == PowerHolder.Kind.ENTITY_HUNTER) return Optional.empty();
        var slot = owner.current(hunter);
        if (slot == null || !slot.open() || !slot.hunter.equals(hunter) || !slot.id.equals(agreement))
            return Optional.empty();
        boolean recipient = hunter.equals(viewer);
        if (!recipient && !slot.patron.equals(viewer)) return Optional.empty();
        var skill = slot.basicTechnique();
        if (skill == null || PowerMasteryCatalog.challenges(skill.family()).stream().noneMatch(slot::exclusiveChallenge))
            return Optional.empty();
        // Check the patron's own authority. Recomputing borrowing eligibility here would
        // disclose changes in the recipient's private techniques or compatibility.
        if (!recipient && (slot.patronDied(owner) || !slot.identity.equals(owner.eligiblePatron(viewer, skill))))
            return Optional.empty();
        Optional<Stage> proposed = slot.pending() == null ? Optional.empty()
                : Optional.of(slot.apostle == null ? Stage.CHOSEN : Stage.APOSTLE);
        return Optional.of(new GrantView(slot.skill, slot.state, slot.activeStage(), proposed));
    }

    private static boolean pair(PowerHolder a, PowerHolder b) {
        return a != null && b != null && a.kind() != PowerHolder.Kind.ENTITY_HUNTER
                && b.kind() != PowerHolder.Kind.ENTITY_HUNTER && !a.id().equals(b.id());
    }

    private boolean open() { return state == State.OFFERED || state == State.ACTIVE; }

    /** Static catalogue facts only. Keep unavailable agreements readable for departure and revocation. */
    private PowerCatalog.Ability basicTechnique() {
        var ability = PowerCatalog.get().abilities().get(skill);
        if (ability == null || !"awakening".equals(ability.tier())
                || MonarchTechniques.requiredIdentity(skill).isPresent()) return null;
        // Other eligible patrons still require their own authenticated owner and exact skill check.
        var job = MonarchRoster.byId(identity);
        if (job.isPresent() && !HunterAdvancements.supports(job.get(), ability)) return null;
        return ability;
    }

    private boolean exclusiveChallenge(MasteryChallenge challenge) {
        return challenge.abilities().size() == 1 && challenge.abilities().contains(skill);
    }

    private boolean patronDied(Owner owner) {
        return patron.kind() == PowerHolder.Kind.NATIVE_HUNTER && owner.recordedHunterDeath(patron.id());
    }

    private boolean eligible(Owner owner) {
        if (patronDied(owner) || (hunter.kind() == PowerHolder.Kind.NATIVE_HUNTER
                && owner.recordedHunterDeath(hunter.id()))) return false;
        var ability = basicTechnique();
        if (ability == null || !identity.equals(owner.eligiblePatron(patron, ability))
                || !owner.compatible(hunter, ability)) return false;
        var source = owner.personal(patron);
        var recipient = owner.personal(hunter);
        if (source == null || recipient == null || recipient.owns(ability.family())) return false;
        var progress = source.families().get(ability.family());
        var effective = owner.effective(patron, ability.family());
        if (progress == null || effective == null) return false;
        // A certified class baseline can raise earned mastery without any technique witnesses.
        // Only an authored challenge exclusive to this technique proves its personal use.
        var mastery = PowerMastery.min(progress.earned(), effective);
        return mastery.compareTo(ability.requiredMastery()) >= 0
                && PowerMasteryCatalog.challenges(ability.family()).stream().anyMatch(challenge ->
                    exclusiveChallenge(challenge)
                    && progress.completed().contains(challenge.id()) && mastery.compareTo(challenge.unlocks()) >= 0);
    }

    public static Optional<UUID> offer(Owner owner, PowerHolder hunter, String skill) {
        var patron = owner.principal();
        if (!pair(patron, hunter) || skill == null) return Optional.empty();
        var current = owner.current(hunter);
        if (current != null && (!hunter.equals(current.hunter) || current.open())) return Optional.empty();
        var ability = PowerCatalog.get().abilities().get(skill);
        if (ability == null || !ability.tier().equals("awakening")) return Optional.empty();
        var identity = owner.eligiblePatron(patron, ability);
        if (identity == null || identity.isBlank()) return Optional.empty();
        var next = new SovereignCovenant(UUID.randomUUID(), patron, hunter, identity, skill, State.OFFERED);
        return next.eligible(owner) && owner.replace(current, next) ? Optional.of(next.id) : Optional.empty();
    }

    /** Refusal and departure never depend on continuing compatibility or a present patron. */
    public static boolean decide(Owner owner, PowerHolder hunter, UUID expected, State decision) {
        if (hunter == null || expected == null || decision == null) return false;
        var old = owner.current(hunter);
        if (old == null || !old.id.equals(expected) || !old.hunter.equals(hunter) || !old.open()) return false;
        boolean recipient = hunter.equals(owner.principal());
        boolean allowed = switch (decision) {
            case ACTIVE -> recipient && old.state == State.OFFERED && old.eligible(owner);
            case REFUSED -> recipient && old.state == State.OFFERED;
            case DEPARTED -> recipient && old.state == State.ACTIVE;
            case REVOKED -> old.patron.equals(owner.principal());
            case OFFERED -> false;
        };
        return allowed && owner.replace(old, old.transition(decision));
    }

    private SovereignCovenant transition(State next) {
        return new SovereignCovenant(id, patron, hunter, identity, skill, next,
                accepted(chosen), accepted(apostle));
    }

    /** Server lifecycle callback. Retry against the same slot after a failed commit or restart.
     * A stale notification cannot revoke a replacement, even between the same two holders. */
    public static boolean reconcilePatronDeath(Owner owner, PowerHolder patron, PowerHolder hunter, UUID agreement) {
        if (owner == null || !pair(patron, hunter) || agreement == null) return false;
        var slot = owner.current(hunter);
        return slot != null && slot.open() && slot.id.equals(agreement) && slot.patron.equals(patron)
                && slot.hunter.equals(hunter) && slot.patronDied(owner)
                && owner.replace(slot, slot.transition(State.REVOKED));
    }

    /** Immediate basic loan inquiry only. For a prior selection use mayBorrowSelected. */
    public static boolean mayBorrow(Owner owner, PowerHolder hunter, UUID expected, String skill) {
        return mayBorrow(owner, hunter, expected, skill, null);
    }

    /** Supply the original server-private slot, never one reconstructed from client data or
     * backfilled from the current grant. Pending offers do not change the accepted appointment.
     * This checks only the exact inherited technique, never a personal variant or an entire family. */
    public static boolean mayBorrowSelected(Owner owner, SovereignCovenant selected, String skill) {
        return selected != null && selected.state == State.ACTIVE && selected.skill.equals(skill)
                && mayBorrow(owner, selected.hunter, selected.id, skill, selected);
    }

    private static boolean mayBorrow(Owner owner, PowerHolder hunter, UUID expected, String skill,
                                     SovereignCovenant selected) {
        if (owner == null || hunter == null || !hunter.equals(owner.principal())) return false;
        var current = owner.current(hunter);
        if (current == null || current.state != State.ACTIVE || !current.id.equals(expected)
                || !hunter.equals(current.hunter) || !current.skill.equals(skill)) return false;
        if (selected != null && (!current.patron.equals(selected.patron) || !current.identity.equals(selected.identity)
                || !Objects.equals(accepted(current.chosen), accepted(selected.chosen))
                || !Objects.equals(accepted(current.apostle), accepted(selected.apostle)))) return false;
        return current.eligible(owner);
    }

    private static Promotion accepted(Promotion promotion) {
        return promotion != null && promotion.accepted ? promotion : null;
    }

    // Pending proposals are grant-scoped. Only references survive restart, never a second mastery history.
    private record Promotion(UUID request, String family, String challenge, UUID training, UUID outcome,
                             boolean accepted) {
        private Promotion {
            MasteryEvidence.requireId(family);
            MasteryEvidence.requireId(challenge);
            if (training.equals(outcome)) throw new IllegalArgumentException("Repeated promotion evidence");
        }

        boolean separateFrom(Promotion other) {
            return !request.equals(other.request) && !(family.equals(other.family) && challenge.equals(other.challenge))
                    && !training.equals(other.training) && !training.equals(other.outcome)
                    && !outcome.equals(other.training) && !outcome.equals(other.outcome);
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putUUID("request", request);
            tag.putString("family", family);
            tag.putString("challenge", challenge);
            tag.putUUID("training", training);
            tag.putUUID("outcome", outcome);
            tag.putBoolean("accepted", accepted);
            return tag;
        }

        static Promotion read(CompoundTag root, String key) {
            if (!root.contains(key)) return null;
            var tag = root.getCompound(key);
            if (!tag.hasUUID("request") || !tag.hasUUID("training") || !tag.hasUUID("outcome"))
                throw new IllegalArgumentException("Missing promotion references");
            return new Promotion(tag.getUUID("request"), tag.getString("family"), tag.getString("challenge"),
                    tag.getUUID("training"), tag.getUUID("outcome"), tag.getBoolean("accepted"));
        }
    }

    /** Active stage of this agreement. No new technique, identity or ability follows from a title. */
    public Optional<Stage> activeStage() {
        if (state != State.ACTIVE) return Optional.empty();
        if (apostle != null && apostle.accepted) return Optional.of(Stage.APOSTLE);
        return Optional.of(chosen != null && chosen.accepted ? Stage.CHOSEN : Stage.DISCIPLE);
    }

    private Promotion pending() {
        if (apostle != null && !apostle.accepted) return apostle;
        return chosen != null && !chosen.accepted ? chosen : null;
    }

    public Optional<UUID> pendingPromotion() {
        return Optional.ofNullable(pending()).map(Promotion::request);
    }

    private Promotion verify(PromotionOwner owner, Stage target, UUID request) {
        if (!eligible(owner)) return null;
        var proof = owner.development(this, target);
        if (proof == null || !proof.qualifies(owner, this, target)) return null;
        String family = PowerCatalog.get().abilities().get(proof.outcome().abilityId()).family();
        var result = new Promotion(request, family, proof.challenge(), proof.training().eventId(),
                proof.outcome().eventId(), false);
        return chosen == null || target == Stage.CHOSEN || result.separateFrom(chosen) ? result : null;
    }

    private SovereignCovenant withPromotion(Stage target, Promotion value) {
        return new SovereignCovenant(id, patron, hunter, identity, skill, state,
                target == Stage.CHOSEN ? value : chosen, target == Stage.APOSTLE ? value : apostle);
    }

    public static Optional<UUID> proposePromotion(PromotionOwner owner, PowerHolder hunter, UUID agreement, Stage target) {
        if (hunter == null || target == null || target == Stage.DISCIPLE) return Optional.empty();
        var slot = owner.current(hunter);
        var prerequisite = target == Stage.CHOSEN ? Stage.DISCIPLE : Stage.CHOSEN;
        if (slot == null || slot.activeStage().orElse(null) != prerequisite || !slot.id.equals(agreement)
                || !slot.hunter.equals(hunter) || !slot.patron.equals(owner.principal()) || slot.pending() != null)
            return Optional.empty();
        var next = slot.verify(owner, target, UUID.randomUUID());
        return next != null && owner.replace(slot, slot.withPromotion(target, next))
                ? Optional.of(next.request) : Optional.empty();
    }

    /** The recipient can decline without the patron, proof or capacity still being available. */
    public static boolean decidePromotion(PromotionOwner owner, PowerHolder hunter, UUID request, boolean accept) {
        if (hunter == null || !hunter.equals(owner.principal())) return false;
        var slot = owner.current(hunter);
        if (slot == null || slot.state != State.ACTIVE || !slot.hunter.equals(hunter)) return false;
        var pending = slot.pending();
        if (pending == null || !pending.request.equals(request)) return false;
        var target = slot.apostle == null ? Stage.CHOSEN : Stage.APOSTLE;
        if (!accept) return owner.replace(slot, slot.withPromotion(target, null));
        if (!pending.equals(slot.verify(owner, target, request))) return false;
        var confirmed = new Promotion(request, pending.family, pending.challenge, pending.training, pending.outcome, true);
        return owner.replace(slot, slot.withPromotion(target, confirmed));
    }

    /** Server-private child value only. Never send to a client or accept a client-supplied tag. */
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putString("patron", patron.key());
        tag.putString("hunter", hunter.key());
        tag.putString("identity", identity);
        tag.putString("skill", skill);
        tag.putString("state", state.name());
        if (chosen != null) tag.put("chosen", chosen.save());
        if (apostle != null) tag.put("apostle", apostle.save());
        return tag;
    }

    public static SovereignCovenant load(PowerHolder hunter, CompoundTag tag) {
        if (!tag.hasUUID("id")) throw new IllegalArgumentException("Missing covenant identity");
        var saved = new SovereignCovenant(tag.getUUID("id"), PowerHolder.parse(tag.getString("patron")),
                PowerHolder.parse(tag.getString("hunter")), tag.getString("identity"), tag.getString("skill"),
                State.valueOf(tag.getString("state")), Promotion.read(tag, "chosen"), Promotion.read(tag, "apostle"));
        if (!saved.hunter.equals(hunter) || !saved.save().equals(tag))
            throw new IllegalArgumentException("Mismatched covenant record");
        return saved;
    }
}
