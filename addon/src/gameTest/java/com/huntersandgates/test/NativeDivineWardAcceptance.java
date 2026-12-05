package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.society.DivineWardBudget;
import com.huntersandgates.society.NativeDivineAllyWard;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.huntersandgates.society.NativePowerStorage;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Real paid original barriers and real original hostile melee, after the earned owners reopen from disk. */
final class NativeDivineWardAcceptance implements AutoCloseable {
    private static final String ABILITY = "divine_energy_authority";
    private static final double EPSILON = .0001;
    private final GameTestHelper helper;
    private final HunterEntity actor;
    private final ServerLevel level;
    private final List<HunterEntity> allies;
    private final Vec3 origin;
    private final long started;
    private final List<Map<String, Object>> outcomes = new ArrayList<>();
    private final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
    private final Consumer<LivingDamageEvent.Pre> pre;
    private final ItemStack originalApple = new ItemStack(Items.GOLDEN_APPLE);
    private Zombie aggressor, beamTarget;
    private final HunterEntity outsider;
    private LivingEntity measured;
    private float originalPostArmor;
    private int nativePre;
    private long lastHit = Long.MIN_VALUE, castTick;
    private int phase, hits;
    private Object ward;
    private double totalBlocked;
    private boolean fullAbsorption, partialAbsorption, exhausted, friendlyDenied, zeroDenied, outsiderDenied;
    private boolean disabledRetired, restoredIdentityRetired, closed, complete;

    NativeDivineWardAcceptance(GameTestHelper helper, HunterEntity actor, List<HunterEntity> allies, HunterEntity outsider, Vec3 origin) {
        this.helper = helper; this.actor = actor; this.allies = List.copyOf(allies); this.origin = origin;
        this.outsider = outsider;
        level = (ServerLevel) actor.level(); started = level.getGameTime();
        var profile = profile();
        helper.assertTrue(allies.size() == 10 && NativeDivineEvolutionStorage.state(profile) != null
                        && NativeDivineEvolutionStorage.state(profile).ascension() != null,
                "Only the reopened genuinely earned native Ascension may enter the paid ward proof");
        pre = event -> {
            if (event.getEntity() != measured || event.getSource().getEntity() != aggressor) return;
            boolean real = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                    frame.getClassName().equals(Mob.class.getName()) && frame.getMethodName().equals("doHurtTarget")));
            helper.assertTrue(real && nativePre == 0, "One actual original hostile melee owns this post-armor observation");
            nativePre++; originalPostArmor = event.getNewDamage();
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Pre.class, pre);
        for (int i = 0; i < allies.size(); i++) place(allies.get(i), origin.add(i < 7 ? -3 + i : -10 + i, 0, i < 7 ? 2 : 10));
        place(actor, origin);
        aggressor = hostile(origin.add(0, 0, 3.5));
        aggressor.setNoAi(true); // The fixture calls original Mob.doHurtTarget once per measured attack; no background extra hits.
        place(outsider, origin.add(2, 0, 2));
        helper.assertTrue(outsider.isAlive() && !outsider.isRemoved() && level.getEntity(outsider.getUUID()) == outsider
                        && com.huntersandgates.society.NativeSocietyPowerBridge.eligible(outsider)
                        && !PowerTargets.ally(actor, outsider)
                        && com.huntersandgates.integration.NativeHunterAccess.isValidTarget(outsider, aggressor),
                "The exact other eligible original Hunter is outside native ally custody, while the original hostile source is valid");
    }

    boolean tick() {
        long now = level.getGameTime();
        helper.assertTrue(!closed && now - started < 4_000 && actor.isAlive() && !actor.isRemoved(), "The finite paid ward route respects its real cooldown and recovery budget");
        NativeDivineAuthorityTrials.holdDecisions(actor); allies.forEach(NativeDivineAuthorityTrials::holdDecisions); NativeDivineAuthorityTrials.holdDecisions(outsider);
        place(actor, origin); for (int i = 0; i < 7; i++) place(allies.get(i), origin.add(-3 + i, 0, 2));
        // Geometry and passive targets are controlled, but never damage amounts, native HP, absorption, fatigue or timers.
        aggressor.getNavigation().stop(); aggressor.setTarget(null); place(aggressor, origin.add(0, 0, 3.5));
        if (phase == 0) {
            if (!ready()) return false;
            var patient = allies.getFirst();
            helper.assertTrue(patient.getAbsorptionAmount() == 0 && originalApple.getCount() == 1, "The single ordinary original apple is an unconsumed prerequisite");
            patient.setItemInHand(InteractionHand.OFF_HAND, originalApple);
            var remainder = originalApple.finishUsingItem(level, patient); patient.setItemInHand(InteractionHand.OFF_HAND, remainder);
            helper.assertTrue(remainder.isEmpty() && patient.getAbsorptionAmount() == 4, "Original item consumption, not a health/absorption write, creates the control's four absorption points");
            ward = paidWard(); phase = 1; return false;
        }
        if (phase == 1) {
            helper.assertTrue(now - castTick < 160 && hits < 7, "One actual ward remains inside its unchanged native duration and hit bound");
            if (lastHit != Long.MIN_VALUE && now - lastHit < 21) return false;
            HunterEntity patient = hits < 2 ? allies.getFirst() : allies.get(1 + (hits - 2) % 3);
            var result = hit(patient, "conserved_native_absorption_and_ward"); hits++; lastHit = now;
            if (result.absorptionBefore >= result.postArmor && result.postArmor > 0) fullAbsorption = result.blocked == 0;
            if (result.absorptionBefore > 0 && result.absorptionBefore < result.postArmor && result.blocked > 0) partialAbsorption = true;
            if (remaining(ward) <= EPSILON) {
                exhausted = true;
                helper.assertTrue(fullAbsorption && partialAbsorption && totalBlocked <= 8 + EPSILON && totalBlocked > 7.999,
                        "One finite paid budget conserves the original absorption share and spends at most eight actual extra HP across native allies");
                phase = 2;
            }
            return false;
        }
        if (phase == 2) {
            if (now - lastHit < 21) return false;
            var result = hit(allies.get(4), "exhausted_original_payment");
            helper.assertTrue(result.blocked == 0 && result.healthLoss > 0, "Exhausting the original paid budget cannot refresh or duplicate a ward");
            phase = 3; return false;
        }
        if (phase == 3) {
            if (!ready()) return false;
            ward = paidWard(); double before = remaining(ward);
            var ally = allies.getFirst(); var friend = allies.get(1); float hp = ally.getHealth();
            place(friend, ally.position().add(1, 0, 0)); friend.doHurtTarget(ally);
            friendlyDenied = ally.isAlive() && ally.getHealth() <= hp && remaining(ward) == before && !retired(ward);
            // Zero is an explicitly negative direct attempt, never a positive gameplay source.
            hp = ally.getHealth();
            ally.hurt(aggressor.damageSources().mobAttack(aggressor), 0);
            zeroDenied = ally.getHealth() == hp && remaining(ward) == before && !retired(ward);
            var foreign = hit(outsider, "wrong_native_roster"); outsiderDenied = foreign.blocked == 0 && foreign.healthLoss > 0 && remaining(ward) == before && !retired(ward);
            helper.assertTrue(friendlyDenied && zeroDenied && outsiderDenied, "Friendly, zero and outside-roster attempts cannot consume or benefit from the native ward");
            setEnabled(false);
            var disabled = hit(allies.get(5), "observed_disabled");
            helper.assertTrue(disabled.blocked == 0 && disabled.healthLoss > 0 && retired(ward), "An observed disabled option irrevocably retires this already paid ward");
            setEnabled(true);
            var restored = hit(allies.get(6), "restored_option_without_new_payment");
            disabledRetired = restored.blocked == 0 && restored.healthLoss > 0 && retired(ward) && remaining(ward) == before;
            helper.assertTrue(disabledRetired, "Re-enabling cannot bank or restore an old paid ward"); phase = 4; return false;
        }
        if (phase == 4) {
            if (!ready()) return false;
            ward = paidWard(); double before = remaining(ward);
            var data = HunterSocietySavedData.get(level.getServer().overworld());
            var companion = allies.get(2); var original = HunterPresenceManager.profileFor(data, companion);
            helper.assertTrue(original != null && data.getHunterProfile(original.hunterId) == original, "The actual original companion is canonical before the negative replacement");
            var copy = SocietyHunterProfile.load(original.save());
            try {
                data.putHunterProfile(copy);
                var replaced = hit(allies.get(3), "observed_companion_profile_replacement");
                helper.assertTrue(replaced.blocked == 0 && replaced.healthLoss > 0 && retired(ward),
                        "One real native hostile attack observes the replaced captured companion and retires the exact paid ward");
            } finally { data.putHunterProfile(original); }
            var restored = hit(allies.get(4), "restored_same_id_without_new_payment");
            restoredIdentityRetired = restored.blocked == 0 && restored.healthLoss > 0 && retired(ward) && remaining(ward) == before;
            helper.assertTrue(restoredIdentityRetired && data.getHunterProfile(original.hunterId) == original,
                    "Restoring the exact original companion before cleanup cannot resurrect the observed-invalid capability");
            phase = 5; return false;
        }
        if (phase == 5) {
            if (now - castTick < 161) return false;
            helper.assertTrue(currentWard() == null && payments.size() == 3 && payments.stream().map(NativeCastCommits.Receipt::eventId).distinct().count() == 3,
                    "Native expiry/cleanup leaves no reusable ally ward; each new staged ward had a distinct full original payment");
            complete = true; return true;
        }
        throw new IllegalStateException("Unknown native ward acceptance phase " + phase);
    }

    private record Hit(float postArmor, float absorptionBefore, float absorptionAfter, float healthLoss, double blocked) {}
    private Hit hit(LivingEntity patient, String purpose) {
        place(aggressor, patient.position().add(1.4, 0, 0)); aggressor.setTarget(patient);
        helper.assertTrue(aggressor.isAlive() && patient.isAlive() && aggressor.distanceToSqr(patient) < 9 && aggressor.hasLineOfSight(patient),
                "Every positive measured hostile attack has its original live attacker, finite reach and loaded line of sight");
        double before = remaining(ward); float absorption = patient.getAbsorptionAmount(), health = patient.getHealth();
        measured = patient; nativePre = 0; originalPostArmor = Float.NaN;
        try { aggressor.doHurtTarget(patient); } finally { measured = null; aggressor.setTarget(null); }
        helper.assertTrue(nativePre == 1 && Float.isFinite(originalPostArmor) && originalPostArmor > 0,
                "The measured ordinary native attack reaches its one actual uncancelled post-armor pipeline: " + purpose);
        double blocked = before - remaining(ward); float hpLoss = health - patient.getHealth(), absorptionLoss = absorption - patient.getAbsorptionAmount();
        double nativeAbsorption = Math.min(absorption, originalPostArmor);
        helper.assertTrue(blocked >= -EPSILON && blocked <= Math.max(0, originalPostArmor - absorption) + EPSILON
                        && Math.abs(absorptionLoss - nativeAbsorption) < EPSILON
                        && Math.abs(hpLoss - Math.max(0, originalPostArmor - absorption - blocked)) < EPSILON,
                "Actual native absorption and HP writes exactly conserve post-armor damage plus the finite extra ward debit: " + purpose);
        if (phase == 1) totalBlocked += blocked;
        var row = new LinkedHashMap<String, Object>(); row.put("purpose", purpose); row.put("tick", level.getGameTime());
        row.put("patient", patient.getStringUUID()); row.put("original_attacker", aggressor.getStringUUID()); row.put("post_armor", originalPostArmor);
        row.put("absorption_before", absorption); row.put("absorption_after", patient.getAbsorptionAmount()); row.put("actual_hp_loss", hpLoss);
        row.put("ward_before", before); row.put("ward_after", remaining(ward)); row.put("extra_blocked", blocked); outcomes.add(Map.copyOf(row));
        return new Hit(originalPostArmor, absorption, patient.getAbsorptionAmount(), hpLoss, blocked);
    }
    private boolean ready() {
        actor.setTarget(null);
        return actor.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) == 0
                && level.getGameTime() >= actor.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                && NativePowerStorage.state(actor).orElseThrow().ready(ABILITY, level.getGameTime());
    }
    private Object paidWard() {
        if (beamTarget != null && !beamTarget.isRemoved()) beamTarget.discard();
        beamTarget = hostile(origin.add(8, 0, 0)); beamTarget.setTarget(actor); actor.setTarget(beamTarget);
        var profile = profile(); long skills = profile.combatSkillsUsed; int fatigue = actor.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
        NativeCastCommits.Receipt[] paid = {null};
        try (var watch = NativeCastCommits.observe(actor, 200, receipt -> {
            if (!receipt.abilityId().equals(ABILITY)) return;
            helper.assertTrue(paid[0] == null && receipt.paidAmount() > 0 && !receipt.borrowed()
                            && receipt.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE,
                    "An actual ordinary Complete Authority cast supplies its unique finite managed payment"); paid[0] = receipt;
        }).orElseThrow()) {
            helper.assertTrue(PowerEngine.castNpc(actor, PowerCatalog.get().abilities().get(ABILITY)), "The genuinely earned reopened native actor can use its original paid technique");
        }
        helper.assertTrue(paid[0] != null && profile.combatSkillsUsed == skills + 1
                        && actor.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) > fatigue,
                "Original fatigue, skill commit and cooldown are paid before the real ward appears");
        Object actual = currentWard(); helper.assertTrue(actual != null && remaining(actual) == 8 && !retired(actual),
                "Only the original paid barrier producer stages the actual private eight-point native ward");
        payments.add(paid[0]); castTick = level.getGameTime(); return actual;
    }
    private SocietyHunterProfile profile() {
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        var profile = HunterPresenceManager.profileFor(data, actor);
        helper.assertTrue(profile != null && data.getHunterProfile(profile.hunterId) == profile, "The current native body resolves to the reopened same original profile");
        return profile;
    }
    private Zombie hostile(Vec3 position) {
        var value = EntityType.HUSK.create(level); helper.assertTrue(value != null, "Original ordinary hostile factory exists");
        value.setPos(position); value.setPersistenceRequired(); helper.assertTrue(level.addFreshEntity(value), "Original hostile joins the actual native level"); return value;
    }
    private static void place(LivingEntity body, Vec3 point) {
        if (body instanceof Mob mob) mob.getNavigation().stop(); body.teleportTo(point.x, point.y, point.z); body.setDeltaMovement(Vec3.ZERO);
    }
    private void setEnabled(boolean value) {
        var view = EvolutionPolicyServer.snapshot(level.getServer());
        EvolutionPolicyServer.edit(level.getServer().createCommandSourceStack().withPermission(4), view.policy().revision(), EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, value);
    }
    private Object currentWard() {
        try {
            @SuppressWarnings("unchecked") var states = (Map<Object, Object>) field(NativeDivineAllyWard.class, "STATES").get(null);
            var state = states.get(level.getServer()); if (state == null) return null;
            @SuppressWarnings("unchecked") var wards = (Map<Object, Object>) field(state.getClass(), "wards").get(state);
            return wards.get(actor);
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe actual original private ward identity", failure); }
    }
    private static double remaining(Object ward) {
        try { return ward == null ? 0 : ((DivineWardBudget) field(ward.getClass(), "budget").get(ward)).remaining(); }
        catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe actual finite native ward budget", failure); }
    }
    private static boolean retired(Object ward) {
        try { return ward != null && field(ward.getClass(), "retired").getBoolean(ward); }
        catch (ReflectiveOperationException failure) { throw new AssertionError("Cannot observe actual native ward retirement", failure); }
    }
    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        var field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }
    boolean complete() { return complete; }
    Map<String, Object> facts() {
        return Map.of("actual_paid_casts", payments.stream().map(NativeDivineAuthorityTrials::receipt).toList(), "native_attacks", List.copyOf(outcomes),
                "aggregate_extra_hp_blocked", totalBlocked, "original_absorption_preserved", fullAbsorption && partialAbsorption,
                "exhausted_no_refresh", exhausted, "friendly_denied", friendlyDenied, "zero_denied", zeroDenied,
                "wrong_roster_denied", outsiderDenied, "disabled_no_bank", disabledRetired, "observed_invalid_identity_cannot_revive", restoredIdentityRetired);
    }
    @Override public void close() {
        if (closed) return; closed = true; NeoForge.EVENT_BUS.unregister(pre);
        if (aggressor != null && !aggressor.isRemoved()) aggressor.discard();
        if (beamTarget != null && !beamTarget.isRemoved()) beamTarget.discard();
        actor.setTarget(null);
    }
}
