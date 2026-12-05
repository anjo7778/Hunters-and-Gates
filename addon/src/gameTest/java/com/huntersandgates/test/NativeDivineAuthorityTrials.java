package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.NpcAuthorityTrials;
import com.huntersandgates.society.NativePowerStorage;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;

/**
 * Controlled ordinary encounter prerequisites, followed solely by real paid native outcomes.
 * This helper never constructs MasteryEvidence, ChallengeProgress, attunements or certificates,
 * never clears a farming marker, and never writes a health, fatigue or cooldown value.
 */
final class NativeDivineAuthorityTrials implements AutoCloseable {
    private static final String FAMILY = "divine_energy", HEAL = "divine_energy_2";
    // The last real Grace pulse may occur160 ticks after its payment. Leave more than
    // the original600-tick encounter gap after even that final possible useful outcome.
    private static final int IDLE_GAP = 850, MAX_PAIR_TICKS = 260, MAX_ROUNDS = 24;
    private final GameTestHelper helper;
    private final ServerLevel level;
    private final HunterEntity actor;
    private final SocietyHunterProfile profile;
    private final List<HunterEntity> patients;
    private final Vec3 origin;
    private final AuthorityLedger.Stage stage;
    private final AuthorityLedger.Key key;
    private final String beam, control, balance;
    private final long attunedAt, started;
    private final int required;
    private final Map<UUID, NativeCastCommits.Receipt> payments = new LinkedHashMap<>();
    private final Map<PowerConstructEntity, PowerEngine.StepLease> beams = new IdentityHashMap<>();
    private final List<Map<String, Object>> facts = new ArrayList<>();
    private final Consumer<EntityJoinLevelEvent> spawned;
    private final Consumer<LivingDamageEvent.Post> damaged;
    private final Consumer<LivingIncomingDamageEvent> incoming;
    private Zombie wounder, target;
    private HunterEntity patient;
    private UUID paidBeam, paidHeal;
    private long phaseAt, woundAt = -1, lastUseful;
    private float patientBefore, woundHealth, beamHealth;
    private double nativeWound, nativeBeam;
    private int phase, round, previousControl, previousBalance;
    private boolean closed;

    NativeDivineAuthorityTrials(GameTestHelper helper, HunterEntity actor, SocietyHunterProfile profile,
                               List<HunterEntity> patients, Vec3 origin, AuthorityLedger.Stage stage) {
        this.helper = helper; this.actor = actor; this.profile = profile;
        level = (ServerLevel) actor.level(); this.patients = List.copyOf(patients); this.origin = origin; this.stage = stage;
        key = new AuthorityLedger.Key(PowerHolder.nativeHunter(profile.hunterId), FAMILY);
        var grant = PowerPolicyServer.authorityGrant(level.getServer(), key).orElseThrow();
        helper.assertTrue(grant.pending() != null && (stage == AuthorityLedger.Stage.PARTIAL
                        ? grant.stage() == AuthorityLedger.Stage.NONE : grant.stage() == AuthorityLedger.Stage.PARTIAL),
                "Real consumed original fragment precedes these entirely unseeded native trials");
        attunedAt = grant.pending().attunedAt(); started = level.getGameTime(); lastUseful = started;
        required = stage == AuthorityLedger.Stage.PARTIAL ? 12 : 24;
        beam = stage == AuthorityLedger.Stage.PARTIAL ? "divine_energy_1" : "divine_energy_authority";
        String prefix = "authority_divine_energy_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_";
        control = prefix + "control"; balance = prefix + "balance";
        helper.assertTrue(patients.size() == 10 && progress().evidence().keySet().stream().noneMatch(id -> id.startsWith(prefix))
                        && progress().completed().stream().noneMatch(id -> id.startsWith(prefix)),
                "Every selected Authority trial starts with no copied or pre-existing outcome receipt");
        spawned = event -> {
            if (event.getLevel() != level || !(event.getEntity() instanceof PowerConstructEntity construct) || !construct.beam()) return;
            var lease = lease(construct);
            if (lease != null && lease.valid(actor) && lease.abilityId().equals(beam)) {
                helper.assertTrue(beams.size() < 64, "Native trial beam witnesses have a finite bound"); beams.put(construct, lease);
            }
        };
        incoming = event -> {
            if (event.getEntity() == patient && event.getSource().getEntity() == wounder && woundAt < 0)
                patientBefore = patient.getHealth();
            if (event.getEntity() == target && event.getSource().getEntity() == actor)
                beamHealth = target.getHealth();
        };
        damaged = event -> {
            if (event.getNewDamage() <= 0 || event.getEntity().level() != level) return;
            if (event.getEntity() == patient && event.getSource().getEntity() == wounder
                    && event.getSource().getDirectEntity() == wounder && woundAt < 0) {
                boolean nativeAttack = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(Mob.class.getName()) && frame.getMethodName().equals("doHurtTarget")));
                helper.assertTrue(nativeAttack && patient.isAlive() && patient.getHealth() < patientBefore,
                        "Only actual uncancelled original hostile melee establishes this patient's useful wound");
                nativeWound = patientBefore - patient.getHealth(); woundHealth = patient.getHealth(); woundAt = level.getGameTime();
            }
            if (event.getEntity() == target && event.getSource().getEntity() == actor) {
                boolean nativeTick = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(PowerConstructEntity.class.getName()) && frame.getMethodName().equals("tick")));
                if (!nativeTick) return;
                var actual = beams.entrySet().stream().filter(entry -> !entry.getKey().isRemoved()
                        && entry.getValue().valid(actor) && payments.containsKey(entry.getValue().nativeCastIdentity())).toList();
                helper.assertTrue(actual.size() == 1 && actual.getFirst().getValue().nativeCastIdentity().equals(paidBeam)
                                && target.getHealth() < beamHealth,
                        "Native trial damage belongs to the single actual paid beam and reduces original target HP");
                nativeBeam += Math.max(0, beamHealth - target.getHealth()); beamHealth = target.getHealth();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, spawned);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, incoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, damaged);
    }

    boolean tick() {
        helper.assertTrue(!closed && actor.isAlive() && !actor.isRemoved() && level.getEntity(actor.getUUID()) == actor
                        && NativePowerStorage.state(actor).orElseThrow().hunterId().equals(profile.hunterId),
                "Unseeded trials retain the exact original canonical body and stable native owner");
        helper.assertTrue(level.getGameTime() - started <= 36_000 && round <= MAX_ROUNDS,
                "Both finite paid trial requirements complete within their original cadence and real recovery budget: " + status());
        holdDecisions(actor);
        for (var body : patients) holdDecisions(body);
        long now = level.getGameTime();
        if (round == required) {
            var grant = PowerPolicyServer.authorityGrant(level.getServer(), key).orElseThrow();
            helper.assertTrue(grant.stage() == stage && grant.pending() == null
                            && NpcAuthorityTrials.complete(FAMILY, stage, progress(), attunedAt),
                    "Every Authority certificate is issued by the original owner after all real later outcomes");
            return true;
        }
        if (phase == 0) {
            actor.setTarget(null);
            if (now - lastUseful <= IDLE_GAP || fatigue() != 0 || !NativePowerStorage.state(actor).orElseThrow().ready(beam, now)) return false;
            patient = patients.get(round % patients.size());
            helper.assertTrue(patient.isAlive() && !patient.isRemoved() && PowerTargets.ally(actor, patient),
                    "A current original allied native patient can face an ordinary real hostile encounter");
            // Disclosed geometry only. Native factories/AI retain their ordinary health and damage.
            for (int i = 0; i < patients.size(); i++) if (patients.get(i) != patient)
                place(patients.get(i), origin.add(-10 + 2 * i, 0, 10));
            place(actor, origin); place(patient, origin.add(0, 0, 3));
            patientBefore = patient.getHealth(); woundAt = -1; nativeWound = nativeBeam = 0;
            previousControl = outcomes(control); previousBalance = outcomes(balance);
            wounder = hostile(origin.add(0, 0, 4.4)); wounder.setTarget(patient);
            target = hostile(origin.add(8, 0, 0)); target.setTarget(actor); beamHealth = target.getHealth();
            helper.assertTrue(NativeHunterAccess.isValidTarget(actor, target) && NativeHunterAccess.isValidTarget(patient, wounder)
                            && !target.getPersistentData().getBoolean("huntersgates_mastery_farm")
                            && !wounder.getPersistentData().getBoolean("huntersgates_mastery_farm"),
                    "Unmodified original hostile bodies enter the authored encounter; no farming tag is removed");
            phase = 1; phaseAt = now; return false;
        }
        helper.assertTrue(now - phaseAt < MAX_PAIR_TICKS && patient.isAlive() && actor.isAlive(),
                "Each real hostile wound, paid beam and later paid healing combination remains finite: " + status());
        place(actor, origin); place(patient, origin.add(0, 0, 3));
        if (phase == 1) {
            if (woundAt < 0) { if (wounder.isAlive()) wounder.setTarget(patient); return false; }
            helper.assertTrue(nativeWound > 0 && wounder.isAlive() && target.isAlive(), "The native wound precedes both measured paid casts");
            // Controlled encounter geometry prevents another hit on the patient while the
            // same live hostile now genuinely pursues the actor during the paid combination.
            place(wounder, origin.add(-7, 0, 0)); wounder.setTarget(actor);
            actor.setTarget(target); paidBeam = cast(beam); phase = 2; return false;
        }
        if (phase == 2) {
            if (nativeBeam <= 0 || outcomes(control) != previousControl + 1) return false;
            helper.assertTrue(now - woundAt < 220 && wounder.isAlive(), "Fresh original hostile wound remains available for the distinct support payment");
            actor.setTarget(wounder);
            if (now < actor.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)) return false;
            paidHeal = cast(HEAL); phase = 3; return false;
        }
        if (phase == 3) {
            actor.setTarget(wounder);
            if (outcomes(balance) != previousBalance + 1) return false;
            helper.assertTrue(patient.getHealth() > woundHealth && !paidBeam.equals(paidHeal)
                            && payments.get(paidBeam).tick() > attunedAt && payments.get(paidHeal).tick() > payments.get(paidBeam).tick(),
                    "The separate paid original Aura genuinely heals the real wound and commits exactly one new combination outcome");
            var row = new LinkedHashMap<String, Object>();
            row.put("round", round); row.put("stage", stage.name()); row.put("body", actor.getStringUUID());
            row.put("patient", patient.getStringUUID()); row.put("wounder", wounder.getStringUUID()); row.put("target", target.getStringUUID());
            row.put("native_wound", nativeWound); row.put("wound_tick", woundAt); row.put("native_beam_hp_loss", nativeBeam);
            row.put("paid_beam", receipt(payments.get(paidBeam))); row.put("paid_heal", receipt(payments.get(paidHeal)));
            row.put("control_outcomes", outcomes(control)); row.put("balance_outcomes", outcomes(balance));
            row.put("authority_attuned_at", attunedAt); row.put("native_mastery_encounter", originalEncounter());
            row.put("native_outcome_tick", progress().lastOutcomeTick()); facts.add(Map.copyOf(row));
            lastUseful = now; round++; phase = 0; actor.setTarget(null); patient.setTarget(null);
            // Dispose only this finished test encounter. No kill reward is claimed from cleanup.
            if (!wounder.isRemoved()) wounder.discard(); if (!target.isRemoved()) target.discard();
            wounder = null; target = null; beams.entrySet().removeIf(entry -> entry.getKey().isRemoved());
        }
        return false;
    }

    private Zombie hostile(Vec3 point) {
        Zombie zombie = EntityType.HUSK.create(level);
        helper.assertTrue(zombie != null, "Original ordinary hostile factory is present");
        zombie.setPos(point); zombie.setPersistenceRequired();
        helper.assertTrue(level.addFreshEntity(zombie), "Original ordinary hostile joins its actual native level");
        return zombie;
    }
    private void place(LivingEntity body, Vec3 point) {
        if (body instanceof Mob mob) mob.getNavigation().stop();
        body.teleportTo(point.x, point.y, point.z); body.setDeltaMovement(Vec3.ZERO);
    }
    private UUID cast(String id) {
        long before = profile.combatSkillsUsed; int prior = fatigue(); UUID[] observed = {null};
        try (var subscription = NativeCastCommits.observe(actor, 200, receipt -> {
            if (!receipt.abilityId().equals(id)) return;
            helper.assertTrue(observed[0] == null && receipt.paidAmount() > 0 && !receipt.borrowed()
                            && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                            && receipt.actorId().equals(actor.getUUID()) && receipt.holder().equals(key.holder())
                            && !payments.containsKey(receipt.eventId()), "Only one original canonical payment owns this useful cast");
            observed[0] = receipt.eventId(); payments.put(receipt.eventId(), receipt);
        }).orElseThrow()) {
            helper.assertTrue(PowerEngine.castNpc(actor, PowerCatalog.get().abilities().get(id)), "Original paid Authority trial cast is eligible: " + id + " " + status());
        }
        helper.assertTrue(observed[0] != null && fatigue() > prior && profile.combatSkillsUsed == before + 1,
                "The actual native fatigue, cooldown and skill commit pays for every recorded trial cast");
        return observed[0];
    }
    private FamilyProgress progress() { return NativePowerStorage.state(actor).orElseThrow().portfolio().families().get(FAMILY); }
    private int outcomes(String id) {
        var progress = progress();
        return progress.completed().contains(id) ? required : progress.evidence().getOrDefault(id, ChallengeProgress.EMPTY).outcomes();
    }
    private int fatigue() { return actor.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE); }
    private String originalEncounter() {
        try {
            var field = com.huntersandgates.progression.PowerMasteryEvents.class.getDeclaredField("ENCOUNTERS"); field.setAccessible(true);
            @SuppressWarnings("unchecked") var encounters = (Map<Object, Object>) field.get(null);
            var encounter = encounters.get(actor); helper.assertTrue(encounter != null, "The original useful-outcome owner created this encounter");
            var id = encounter.getClass().getDeclaredField("id"); id.setAccessible(true);
            return ((UUID) id.get(encounter)).toString();
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe original useful-outcome encounter identity", failure); }
    }
    static void holdDecisions(HunterEntity body) {
        if (body != null && body.isAlive()) body.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, body.level().getGameTime());
    }
    static PowerEngine.StepLease lease(PowerConstructEntity beam) {
        try { var field = PowerConstructEntity.class.getDeclaredField("lease"); field.setAccessible(true); return (PowerEngine.StepLease) field.get(beam); }
        catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe original typed native beam lease", failure); }
    }
    static Map<String, Object> receipt(NativeCastCommits.Receipt receipt) {
        return Map.of("id", receipt.eventId().toString(), "ability", receipt.abilityId(), "tick", receipt.tick(),
                "body", receipt.actorId().toString(), "holder", receipt.holder().key(), "paid", receipt.paidAmount(), "kind", receipt.paymentKind().name(),
                "policy_revision", receipt.policyRevision());
    }
    List<Map<String, Object>> facts() { return List.copyOf(facts); }
    String status() { return stage + " round=" + round + " phase=" + phase + " fatigue=" + fatigue() + " control=" + outcomes(control) + " balance=" + outcomes(balance); }
    @Override public void close() {
        if (closed) return; closed = true; NeoForge.EVENT_BUS.unregister(spawned); NeoForge.EVENT_BUS.unregister(damaged); NeoForge.EVENT_BUS.unregister(incoming);
        if (wounder != null && !wounder.isRemoved()) wounder.discard(); if (target != null && !target.isRemoved()) target.discard();
        actor.setTarget(null);
    }
}
