package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Finite retaliation from actual damage to the owner or native allies. No verdict is fabricated from mere proximity. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonarchJudgmentDomain extends LeasedFamilyController {
    private static final Map<LivingEntity, MonarchJudgmentDomain> ACTIVE = new WeakHashMap<>();
    private FamilyExecution source;
    private MonarchJudgmentRules receipts;
    private final MonarchJudgmentAid aid = new MonarchJudgmentAid();
    private boolean nativePaid, aidLearned, nativePartialAuthority, nativeCompleteAuthority;
    private MonarchJudgmentAuthorityRules authority;
    private PowerEffectEntity field;
    private int discharges;
    private double returned;

    public MonarchJudgmentDomain(EntityType<? extends MonarchJudgmentDomain> type, Level level) { super(type, level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {}
    @Override protected boolean followsOwner() { return true; }
    @Override protected boolean initialize(FamilyExecution execution) {
        if (execution.hostiles(7, 1).isEmpty() || ACTIVE.size() >= 64 || ACTIVE.containsKey(execution.actor())) return false;
        source = execution;
        receipts = new MonarchJudgmentRules(MonarchLineages.has(execution.actor(), MonarchLineages.VERDICT));
        authority = new MonarchJudgmentAuthorityRules(receipts);
        // Player Judgment retains its separate Hall progression and paid combat stances.
        nativePartialAuthority = execution.actor() instanceof net.solocraft.entity.HunterEntity
                && com.huntersandgates.monarch.MonarchAuthorityTrials.partialQualified(execution.actor());
        nativeCompleteAuthority = execution.actor() instanceof net.solocraft.entity.HunterEntity
                && com.huntersandgates.monarch.MonarchAuthorityTrials.completeQualified(execution.actor());
        aidLearned = com.huntersandgates.monarch.MonarchResearch.has(execution.actor(),
                com.huntersandgates.monarch.MonarchResearch.JUDGMENT_AID);
        ACTIVE.put(execution.actor(), this);
        return true;
    }
    /** Called only by the canonical native afterCommit callback installed by the handler. */
    void admitPayment(FamilyExecution original, com.huntersandgates.power.NativeCastCommits.Receipt receipt) {
        if (nativePaid || source == null || original == null || receipt == null || !isAddedToLevel() || !leaseValid()
                || original.actor() != source.actor() || original.step() != source.step()
                || ACTIVE.get(source.actor()) != this || !receipt.actorId().equals(source.actor().getUUID())
                || receipt.level() != level() || !receipt.abilityId().equals(source.abilityId())
                || !receipt.eventId().equals(source.lease().nativeCastIdentity()) || receipt.paidAmount() <= 0
                || receipt.borrowed() || receipt.tick() != level().getGameTime()) return;
        nativePaid = true;
    }

    public static boolean ownsPaidSource(LivingEntity actor, com.huntersandgates.platform.PowerEngine.StepLease lease) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()) return false;
        var field = ACTIVE.get(actor);
        return field != null && field.nativePaid && field.isAddedToLevel() && field.leaseValid()
                && (lease == null || field.source.lease() == lease);
    }

    private boolean aidAllowed() {
        return nativePaid && aidLearned && source != null && ownsPaidSource(source.actor(), source.lease())
                && com.huntersandgates.monarch.MonarchResearch.has(source.actor(),
                    com.huntersandgates.monarch.MonarchResearch.JUDGMENT_AID);
    }

    private boolean eligiblePatient(LivingEntity patient) {
        return source != null && patient != null
                && (patient != source.actor() || com.huntersandgates.monarch.MonarchSoloTrials.active(source.actor()))
                && patient.isAlive() && !patient.isRemoved()
                && patient.level() == level() && patient.distanceToSqr(source.actor()) <= 49
                && !(patient instanceof com.huntersandgates.entity.PowerDecoyEntity)
                && !patient.getPersistentData().contains("huntersgates_summoner")
                && !patient.getPersistentData().getBoolean("huntersgates_mastery_farm")
                && PowerTargets.ally(source.actor(), patient)
                && PowerCombat.hasLoadedLineOfSight(source.actor(), patient)
                && !com.huntersandgates.tournament.TournamentSuppression.limited(source.actor())
                && !com.huntersandgates.tournament.TournamentSuppression.limited(patient);
    }

    private boolean visibleHostile(LivingEntity target) {
        return source != null && source.valid() && target != null && target.isAlive() && !target.isRemoved()
                && target.level() == level() && target.distanceToSqr(source.actor()) <= 49
                && NativeHunterAccess.isValidTarget(source.actor(), target)
                && PowerCombat.hasLoadedLineOfSight(source.actor(), target);
    }
    @SubscribeEvent public static void confirmedHarm(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        for (var domain : java.util.List.copyOf(ACTIVE.values())) {
            if (domain.isRemoved() || !domain.isAddedToLevel() || !domain.leaseValid() || !domain.visibleHostile(attacker)) continue;
            var actor = domain.source.actor();
            var victim = event.getEntity();
            if (victim.level() == actor.level() && victim.distanceToSqr(actor) <= 49
                    && PowerTargets.ally(actor, victim) && PowerCombat.hasLoadedLineOfSight(actor, victim)) {
                domain.receipts.observe(attacker.getUUID(), event.getNewDamage());
                if (domain.aidAllowed() && domain.eligiblePatient(victim))
                    domain.aid.observe(attacker.getUUID(), victim.getUUID(), event.getNewDamage(), domain.level().getGameTime());
            }
        }
    }
    @Override protected void serverTick(FamilyExecution execution, int age) {
        if (age == 1) {
            field = execution.effect(PowerEffectEntity.DOME, execution.actor().position(), execution.actor().position().add(0, 1, 0), 7, 180);
            if (field != null) field.follow().mode("monarch_judgment");
        }
        // Only the at-most-eight already-recorded attackers are checked between pulses.
        var visible = new HashSet<UUID>();
        for (var id : receipts.targets()) {
            var entity = execution.level().getEntity(id);
            if (entity instanceof LivingEntity target && visibleHostile(target)) visible.add(id);
            else if (entity instanceof LivingEntity target) PowerOperations.releaseControl(execution.actor(), target, execution.lease());
        }
        receipts.retain(visible);
        for (var id : aid.attackers()) {
            var wound = aid.wound(id);
            var patient = execution.level().getEntity(wound.patient());
            if (!visible.contains(id) || !(patient instanceof LivingEntity living) || !eligiblePatient(living)
                    || execution.level().getGameTime() < wound.tick()
                    || execution.level().getGameTime() - wound.tick() > MonarchJudgmentAid.WOUND_TICKS) aid.forget(id);
        }
        if (age % 20 != 0) return;
        for (var id : receipts.targets()) {
            if (!execution.valid()) break;
            var entity = execution.level().getEntity(id);
            if (!(entity instanceof LivingEntity target) || !visibleHostile(target)) continue;
            double quote = receipts.quote(id);
            if (quote <= 0) continue;
            float before = target.getHealth() + target.getAbsorptionAmount();
            if (execution.hit(target, quote) && target.getHealth() + target.getAbsorptionAmount() < before && receipts.commit(id, quote)) {
                discharges++;
                returned += quote;
                aidAfterVerdict(execution, id);
                execution.effect(PowerEffectEntity.TETHER, execution.actor().getEyePosition(), target.getEyePosition(), .16f, 12);
                if (quote >= 2) execution.controlNew(target, "blue_soul", MonarchLineages.has(execution.actor(), MonarchLineages.DISCIPLINE) ? 30 : 20);
            }
        }
    }
    private void aidAfterVerdict(FamilyExecution execution, UUID attacker) {
        if (!aidAllowed()) return;
        var wound = aid.wound(attacker);
        if (wound == null) return;
        var body = execution.level().getEntity(wound.patient());
        if (!(body instanceof LivingEntity patient) || !eligiblePatient(patient)) { aid.forget(attacker); return; }
        long now = execution.level().getGameTime();
        double missing = patient.getMaxHealth() - patient.getHealth(), reserve = receipts.remainingReturn();
        double amount = aid.quote(attacker, patient.getUUID(), now, missing, reserve);
        // Both receipts are consumed before a native healing callback can reenter the domain.
        if (amount <= 0 || !aid.commit(attacker, patient.getUUID(), now, missing, reserve, amount)
                || !receipts.spendAid(amount)) return;
        float before = patient.getHealth();
        patient.heal((float) amount);
        float restored = Math.max(0, patient.getHealth() - before);
        com.huntersandgates.progression.PowerMasteryEvents.healed(execution.actor(), patient, execution.lease(), restored);
        authorityAfterRestitution(execution, attacker, patient, restored);
        execution.effect(PowerEffectEntity.TETHER, execution.actor().getEyePosition(), patient.getEyePosition(), .1f, 12);
    }

    private boolean nativeAuthorityContext(FamilyExecution execution, LivingEntity patient) {
        return execution != null && execution.actor() instanceof net.solocraft.entity.HunterEntity && aidAllowed()
                && source != null && execution.actor() == source.actor() && execution.lease() == source.lease()
                && execution.valid() && ownsPaidSource(execution.actor(), execution.lease()) && eligiblePatient(patient);
    }

    /** Real ally restitution can clear one poison and sentence its actual aggressor, using this original paid return budget. */
    private void authorityAfterRestitution(FamilyExecution execution, UUID aggressor, LivingEntity patient, float restored) {
        if (!Float.isFinite(restored) || restored <= 0 || !nativeAuthorityContext(execution, patient)) return;
        if (nativePartialAuthority && com.huntersandgates.monarch.MonarchAuthorityTrials.partialQualified(execution.actor())
                && patient.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                && authority.reserve(MonarchJudgmentAuthorityRules.Action.REPRIEVE, restored)) {
            // Native effect-removal cancellation is authoritative; a refused attempt never restores this reserve.
            patient.removeEffect(net.minecraft.world.effect.MobEffects.POISON);
        }
        // The native removal callback may retire the field, revoke its holder, move the patient or change control policy.
        if (!nativeAuthorityContext(execution, patient) || !nativeCompleteAuthority
                || !com.huntersandgates.monarch.MonarchAuthorityTrials.completeQualified(execution.actor())) return;
        var entity = execution.level().getEntity(aggressor);
        if (!(entity instanceof LivingEntity attacker) || !visibleHostile(attacker)
                || com.huntersandgates.platform.extensions.NewControlAdmission.quote(execution, attacker,
                        MonarchJudgmentAuthorityRules.SENTENCE_TICKS) <= 0
                || !authority.reserve(MonarchJudgmentAuthorityRules.Action.SENTENCE, restored)) return;
        execution.controlNew(attacker, "root", MonarchJudgmentAuthorityRules.SENTENCE_TICKS);
    }

    public boolean authorityReserved(MonarchJudgmentAuthorityRules.Action action) { return authority != null && authority.reserved(action); }
    public double remainingReturn() { return receipts == null ? 0 : receipts.remainingReturn(); }
    public int discharges() { return discharges; }
    public double returned() { return returned; }
    @Override protected void cleanup(FamilyExecution execution) {
        ACTIVE.remove(execution.actor(), this);
        PowerOperations.releaseControls(execution.actor(), execution.lease());
        if (field != null) field.discard();
        if (receipts != null) receipts.clear();
        aid.clear();
        if (authority != null) authority.close();
        nativePaid = false;
        source = null;
    }
}
