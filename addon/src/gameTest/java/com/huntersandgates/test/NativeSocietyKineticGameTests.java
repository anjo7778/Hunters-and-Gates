package com.huntersandgates.test;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.HunterHurtProcedure;

import static com.huntersandgates.test.NativeSocietyCombatGameTests.fixture;

/** Physical native incoming hits, native decisions, and callback/lifecycle boundaries. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyKineticGameTests {
    private static final String DEFENSE = "slr_hunter_defense_cd";
    private static final String SKILL = "slr_hunter_skill_cd";
    private static final String BACKLINE = "slr_hunter_backline_dodge_cd";
    private static final long BLOCK_SEED = 4096;
    private static final long DODGE_SEED = 1536;
    private static final long MISS_SEED = 2048;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void realNativeBlockFeedsOneNativeDecisionAndOneFatiguePayment(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            var hunter = fixture.hunter();
            forceClass(fixture, "Tanker");
            float health = hunter.getHealth();
            long xp = fixture.profile().xp;
            long uses = fixture.profile().combatSkillsUsed;
            var incoming = hit(hunter, fixture.target(), 12, BLOCK_SEED, false);
            helper.assertTrue(incoming != null && incoming.isCanceled() && hunter.getHealth() == health
                            && hunter.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                            && hunter.getPersistentData().getInt(DEFENSE) == 24,
                    "A real incoming hit executes SLR's E-rank Tanker block, including its native effects and cooldown");
            near(helper, PowerCombat.kineticEnergy(hunter), 6,
                    "The confirmed canceled twelve-damage hit earns six Kinetic energy");
            helper.assertTrue(fixture.profile().combatFatigue == 0 && fixture.profile().xp == xp
                            && fixture.profile().combatSkillsUsed == uses,
                    "Guard credit creates neither native fatigue expenditure nor another progression reward");
            var mana = hunter.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            helper.assertTrue(mana == null || mana.isEmpty(), "A real native hunter needs no manufactured player mana");

            // Replay the already-confirmed hit as a duplicate integration observer, without
            // altering the native defense timer or manufacturing another defensive action.
            PowerCombat.recordGuard(hunter, incoming.getAmount());
            near(helper, PowerCombat.kineticEnergy(hunter), 6, "The second same-tick observation cannot duplicate credit");

            hunter.setYRot(180);
            hunter.setYHeadRot(180);
            float targetHealth = fixture.target().getHealth();
            readyDecision(hunter);
            HunterCombatAIManager.tickEntity(hunter);
            var state = NativePowerStorage.state(hunter).orElseThrow();
            int fatigue = hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            helper.assertTrue(fixture.target().getHealth() < targetHealth
                            && fixture.target().getLastHurtByMob() == hunter,
                    "The normal native decision releases toward its hostile target and attributes damage to the hunter");
            near(helper, PowerCombat.kineticEnergy(hunter), 0, "The completed release drains its earned energy once");
            helper.assertTrue(fatigue > 0 && fixture.profile().combatFatigue == fatigue
                            && fixture.profile().combatSkillsUsed == uses + 1 && fixture.profile().xp == xp
                            && !state.ready("kinetic_release", helper.getLevel().getGameTime())
                            && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                                    > helper.getLevel().getGameTime(),
                    "Release pays native fatigue once and shares native action pacing without adding XP");
            helper.assertTrue(!PowerEngine.castNpc(hunter, release())
                            && fatigue == fixture.profile().combatFatigue
                            && state.equals(NativePowerStorage.state(hunter).orElseThrow()),
                    "A duplicate release cannot spend resources or advance deadlines again");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void dodgeWardAndPassiveResistanceDoNotCreateGuardEnergy(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Fighter");
            var event = hit(fixture.hunter(), fixture.target(), 12, DODGE_SEED, false);
            helper.assertTrue(event != null && event.isCanceled()
                            && fixture.hunter().hasEffect(MobEffects.MOVEMENT_SPEED),
                    "The actual native Fighter dodge branch cancels the incoming hit");
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0, "Dodging does not count as blocking");
        }
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Mage");
            var event = hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
            helper.assertTrue(event != null && event.isCanceled()
                            && fixture.hunter().hasEffect(MobEffects.ABSORPTION),
                    "The same low native roll executes Mage ward, not a physical block");
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0, "A native ward grants no Kinetic credit");
        }
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Fighter");
            fixture.hunter().addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4));
            var event = hit(fixture.hunter(), fixture.target(), 12, MISS_SEED, false);
            helper.assertTrue(event != null && !event.isCanceled()
                            && fixture.hunter().getPersistentData().getInt(DEFENSE) == 0,
                    "Passive damage resistance applies without a native defensive reaction");
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                    "Armor or potion mitigation cannot manufacture confirmed guard energy");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void protectedSourcesEarlierCancellationAndMissingEventsEarnNothing(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            var other = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(other != null, "A protected native hunter attacker exists");
            other.setPos(fixture.target().position());
            other.setTarget(fixture.hunter());
            other.setNoAi(true);
            other.setNoGravity(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(other), "The other hunter enters the real level");
            try {
                helper.assertTrue(!NativeSocietyPowerBridge.validTarget(fixture.hunter(), other),
                        "Society protects other hunter entities even when SLR performs a defensive reaction");
                var event = hit(fixture.hunter(), other, 12, BLOCK_SEED, false);
                helper.assertTrue(event != null && event.isCanceled()
                                && fixture.hunter().getPersistentData().getInt(DEFENSE) == 24,
                        "The real native block branch executes for the protected source");
                near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                        "A nonhostile protected source cannot be used to farm Kinetic energy");
            } finally { other.discard(); }
        }
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            var event = hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, true);
            helper.assertTrue(event != null && event.isCanceled(), "An earlier incoming listener cancels the real hit");
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                    "Cancellation by another listener is not evidence of a native block");
            helper.assertTrue(fixture.hunter().getPersistentData().getInt(DEFENSE) == 0,
                    "Earlier cancellation does not start a native defensive cooldown");
            helper.getLevel().random.setSeed(BLOCK_SEED);
            HunterHurtProcedure.execute(fixture.hunter(), fixture.target());
            helper.assertTrue(fixture.hunter().getPersistentData().getInt(DEFENSE) == 24,
                    "The public procedural entry point still performs its native defensive behavior");
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                    "A procedural call without an actual incoming damage event earns nothing");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeBlockRechecksLifecycleAfterItsOwnEffectCallbacks(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            boolean[] changed = {false};
            Consumer<MobEffectEvent.Added> retire = event -> {
                if (event.getEntity() == fixture.hunter()
                        && event.getEffectInstance().getEffect().equals(MobEffects.DAMAGE_RESISTANCE)) {
                    changed[0] = true;
                    fixture.profile().status = HunterLifeStatus.RETIRED;
                }
            };
            NeoForge.EVENT_BUS.addListener(MobEffectEvent.Added.class, retire);
            try {
                var event = hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
                helper.assertTrue(changed[0] && event != null && event.isCanceled(),
                        "The original native block completes after a synchronous retirement callback");
                fixture.profile().status = HunterLifeStatus.ACTIVE;
                near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                        "Eligibility is checked after the native operation before any charge is credited");
            } finally { NeoForge.EVENT_BUS.unregister(retire); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_kinetic_presence", timeoutTicks = 80)
    public static void nativeDefenseRecursOncePerTickAndChargeDecaysWithoutPersistence(GameTestHelper helper) {
        var presence = new AnchoredPresence(helper);
        var fixture = presence.fixture;
        try {
            forceClass(fixture, "Tanker");
            freezeDecisions(fixture.hunter());
            hit(fixture.hunter(), fixture.target(), 200, BLOCK_SEED, false);
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 40, "A real large block respects the forty-energy cap");
            presence.reconcile(helper);
            long creditedAt = helper.getLevel().getGameTime();
            var tag = fixture.hunter().getPersistentData();
            tag.putInt(SKILL, 77);
            tag.putInt(BACKLINE, 91);
            SocietyPowerAccess.tickNativeDefense(fixture.hunter());
            int first = tag.getInt(DEFENSE);
            int tick = helper.getLevel().getServer().getTickCount();
            SocietyPowerAccess.tickNativeDefense(fixture.hunter());
            HunterCombatAIManager.tickEntity(fixture.hunter());
            helper.assertTrue(first >= 23 && first <= 24 && tag.getInt(DEFENSE) == first,
                    "Repeated native entry points in one server tick decrement defense at most once");
            helper.runAfterDelay(1, () -> {
                try {
                    SocietyPowerAccess.tickNativeDefense(fixture.hunter());
                    int elapsed = helper.getLevel().getServer().getTickCount() - tick;
                    int current = tag.getInt(DEFENSE);
                    helper.assertTrue(elapsed > 0 && current == Math.max(0, first - elapsed),
                            "The next server tick advances exactly the original defensive countdown");
                    SocietyPowerAccess.tickNativeDefense(fixture.hunter());
                    helper.assertTrue(current == tag.getInt(DEFENSE), "A second observation cannot shorten that tick again");
                } catch (Throwable failure) { presence.close(); throw failure; }
            });
            helper.runAfterDelay(27, () -> {
                try (presence) {
                    helper.assertTrue(tag.getInt(DEFENSE) == 0 && tag.getInt(SKILL) == 77
                                    && tag.getInt(BACKLINE) == 91,
                            "Normal native ticks restore recurring defense while unrelated SLR timers remain untouched: defense="
                                    + tag.getInt(DEFENSE) + ", skill=" + tag.getInt(SKILL) + ", backline=" + tag.getInt(BACKLINE)
                                    + ", removed=" + fixture.hunter().isRemoved() + ", alive=" + fixture.hunter().isAlive()
                                    + ", entityTicks=" + fixture.hunter().tickCount);
                    double expected = Math.max(0, 40 - (helper.getLevel().getGameTime() - creditedAt) * .05);
                    near(helper, PowerCombat.kineticEnergy(fixture.hunter()), expected,
                            "Stored charge decays by elapsed game ticks while the hunter remains active");
                    restorePositions(fixture);
                    var second = hit(fixture.hunter(), fixture.target(), 2, BLOCK_SEED, false);
                    helper.assertTrue(second != null && second.isCanceled() && tag.getInt(DEFENSE) == 24,
                            "A later physical hit can naturally block again after the real countdown expires");
                    near(helper, PowerCombat.kineticEnergy(fixture.hunter()), Math.min(40, expected + 1),
                            "The later confirmed block adds only its newly earned energy");
                    helper.succeed();
                }
            });
        } catch (Throwable failure) { presence.close(); throw failure; }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void noTargetExhaustionAndUntrustedStepsPreserveChargeAndDeadlines(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            var hunter = fixture.hunter();
            forceClass(fixture, "Tanker");
            hit(hunter, fixture.target(), 12, BLOCK_SEED, false);
            var state = NativePowerStorage.state(hunter).orElseThrow();
            var step = release().steps().getFirst();
            helper.assertTrue(NativeSocietyPowerBridge.canUseAbility(hunter, release()),
                    "The legitimate Beginner ability is available at the native initial mastery stage");
            hunter.setTarget(null);
            helper.assertTrue(!PowerEngine.castNpc(hunter, release()), "A release without a native hostile target fails");
            hunter.setTarget(fixture.target());
            helper.assertTrue(!PowerCombat.releaseKinetic(hunter, "kinetic_release",
                            new PowerCatalog.Step(step.type(), step.parameters()))
                            && !PowerCombat.releaseKinetic(hunter, "bone_barrage", step),
                    "Copied operation parameters and an unrelated ability ID cannot bypass catalog authorization");
            hunter.getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE, 100);
            fixture.profile().combatFatigue = 100;
            helper.assertTrue(!PowerEngine.castNpc(hunter, release()), "Native exhaustion prevents a charged release");
            near(helper, PowerCombat.kineticEnergy(hunter), 6, "All failed attempts preserve earned energy");
            helper.assertTrue(state.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fixture.profile().combatSkillsUsed == 0 && fixture.profile().combatFatigue == 100,
                    "Rejected operations do not mutate deadlines, counters, or the native resource balance");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chargeCannotSurviveInactiveFamilyOrPhysicalEntityBoundaries(GameTestHelper helper) {
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
            fixture.hunter().setNoAi(true);
            PowerCombat.npcTick(new EntityTickEvent.Post(fixture.hunter()));
            fixture.hunter().setNoAi(false);
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                    "Temporarily ineligible native actors cannot preserve charge across a lifecycle reset");
        }
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
            var carrier = (NativeGrowthCarrier) (Object) fixture.profile();
            var original = carrier.hg$getPowers();
            carrier.hg$setPowers(new NativePowerState(original.hunterId(), "sans", original.globalReadyAt(),
                    original.readyAt(), original.earnedMastery()));
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0, "A changed family invalidates Kinetic charge");
            carrier.hg$setPowers(original);
            near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                    "Returning to the old family cannot resurrect an earlier actor session");
        }
        try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
            forceClass(fixture, "Tanker");
            hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
            var state = NativePowerStorage.state(fixture.hunter()).orElseThrow();
            var position = fixture.hunter().position();
            fixture.hunter().discard();
            var replacement = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(replacement != null, "A fresh physical entity can represent the same native character");
            try {
                replacement.setPos(position);
                replacement.setNoGravity(true);
                HunterPresenceManager.syncIdentity(fixture.profile(), replacement, helper.getLevel().getGameTime());
                helper.assertTrue(helper.getLevel().addFreshEntity(replacement), "The replacement enters the native world");
                replacement.setTarget(fixture.target());
                NativePowerStorage.ensure(replacement);
                helper.assertTrue(state.equals(NativePowerStorage.state(replacement).orElseThrow()),
                        "Native family and persisted deadlines follow the same character identity");
                near(helper, PowerCombat.kineticEnergy(replacement), 0,
                        "Transient guard energy does not follow an unloaded or replaced physical entity");
            } finally { replacement.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_kinetic_presence", timeoutTicks = 80)
    public static void reentrantCounterGuardKeepsNewEnergyAndCurrentNativeCosts(GameTestHelper helper) {
        var presence = new AnchoredPresence(helper);
        var fixture = presence.fixture;
        try {
            forceClass(fixture, "Tanker");
            freezeDecisions(fixture.hunter());
            hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
            presence.reconcile(helper);
            helper.runAfterDelay(27, () -> {
                try (presence) {
                    var hunter = fixture.hunter();
                    restorePositions(fixture);
                    readyDecision(hunter);
                    helper.assertTrue(hunter.getPersistentData().getInt(DEFENSE) == 0
                                    && PowerCombat.kineticEnergy(hunter) >= 1,
                            "The native defense cooldown naturally expires while enough earlier charge remains to release: defense="
                                    + hunter.getPersistentData().getInt(DEFENSE) + ", energy=" + PowerCombat.kineticEnergy(hunter)
                                    + ", removed=" + hunter.isRemoved() + ", alive=" + hunter.isAlive() + ", entityTicks=" + hunter.tickCount);
                    long laterDeadline = helper.getLevel().getGameTime() + 500;
                    boolean[] observed = {false};
                    boolean[] nested = {true};
                    boolean[] directNested = {true};
                    Consumer<LivingIncomingDamageEvent> counterattack = event -> {
                        if (event.getEntity() != fixture.target() || event.getSource().getEntity() != hunter
                                || observed[0]) return;
                        observed[0] = true;
                        var guard = hit(hunter, fixture.target(), 8, BLOCK_SEED, false);
                        helper.assertTrue(guard != null && guard.isCanceled(),
                                "Outgoing damage synchronously causes a real native counterattack block");
                        near(helper, PowerCombat.kineticEnergy(hunter), 4,
                                "Old energy was drained before callbacks, leaving exactly the newly earned counterguard charge");
                        nested[0] = PowerEngine.castNpc(hunter, release());
                        directNested[0] = PowerCombat.releaseKinetic(hunter, "kinetic_release", release().steps().getFirst());
                        hunter.getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE, 95);
                        fixture.profile().combatFatigue = 95;
                        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, laterDeadline);
                        fixture.profile().combatSkillsUsed += 7;
                        fixture.profile().combatMajorSkillsUsed += 3;
                    };
                    NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, counterattack);
                    try {
                        helper.assertTrue(PowerEngine.castNpc(hunter, release()), "The outer charged native cast completes");
                    } finally { NeoForge.EVENT_BUS.unregister(counterattack); }
                    helper.assertTrue(observed[0] && !nested[0] && !directNested[0],
                            "Neither the native cast entry nor the shared operation can recursively release fresh charge");
                    near(helper, PowerCombat.kineticEnergy(hunter), 4,
                            "A legitimate synchronous counterguard is preserved after the outer action commits");
                    helper.assertTrue(fixture.profile().combatFatigue == 100
                                    && hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) == 100
                                    && fixture.profile().combatSkillsUsed == 8
                                    && fixture.profile().combatMajorSkillsUsed == 3
                                    && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) == laterDeadline,
                            "The outer cost adds to current native fatigue, preserves later native pacing, and retains counter increments");
                    helper.assertTrue(!NativePowerStorage.state(hunter).orElseThrow()
                                    .ready("kinetic_release", helper.getLevel().getGameTime()),
                            "Its own completed ability deadline is still recorded");
                    helper.succeed();
                }
            });
        } catch (Throwable failure) { presence.close(); throw failure; }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void completedReleaseHandlesRetiredAndRemovedProfilesWithoutRecreation(GameTestHelper helper) {
        for (boolean remove : new boolean[]{false, true}) {
            try (var fixture = fixture(helper, PowerFamily.KINETIC)) {
                forceClass(fixture, "Tanker");
                hit(fixture.hunter(), fixture.target(), 12, BLOCK_SEED, false);
                boolean[] observed = {false};
                Consumer<LivingIncomingDamageEvent> leave = event -> {
                    if (event.getEntity() != fixture.target() || event.getSource().getEntity() != fixture.hunter()) return;
                    observed[0] = true;
                    if (remove) fixture.data().allHunterProfiles().remove(fixture.profile());
                    else fixture.profile().status = HunterLifeStatus.RETIRED;
                };
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, leave);
                try {
                    helper.assertTrue(PowerEngine.castNpc(fixture.hunter(), release()) && observed[0],
                            "A performed world operation reports completion when its callback removes or retires the caster");
                } finally { NeoForge.EVENT_BUS.unregister(leave); }
                near(helper, PowerCombat.kineticEnergy(fixture.hunter()), 0,
                        "Ineligible or missing characters retain no transient guard energy");
                if (remove) {
                    helper.assertTrue(fixture.data().getHunterProfile(fixture.profile().hunterId) == null
                                    && fixture.profile().combatSkillsUsed == 0,
                            "A removed native profile is never recreated or charged through a fallback identity");
                } else {
                    var state = ((NativeGrowthCarrier) (Object) fixture.profile()).hg$getPowers();
                    helper.assertTrue(fixture.profile().combatSkillsUsed == 1 && fixture.profile().combatFatigue > 0
                                    && !state.ready("kinetic_release", helper.getLevel().getGameTime()),
                            "The same retired character still pays exactly for its already completed action");
                }
            }
        }
        helper.succeed();
    }

    /** Timed combat uses a real native anchor; unrelated player fixtures cannot cause orphan cleanup. */
    private static final class AnchoredPresence implements AutoCloseable {
        private final NativeSocietyCombatGameTests.Fixture fixture;
        private final TestHunters observer;
        private boolean closed;

        private AnchoredPresence(GameTestHelper helper) {
            fixture = fixture(helper, PowerFamily.KINETIC);
            TestHunters created = null;
            try {
                created = TestHunters.unawakened(helper);
                created.player.setNoGravity(true);
                created.player.setPos(fixture.hunter().position().add(4, 0, 0));
                helper.getLevel().addNewPlayer(created.player);
                var profile = fixture.profile();
                profile.presenceAnchored = true;
                profile.presenceAmbient = false;
                profile.presenceGroupId = UUID.randomUUID();
                profile.presenceEntityId = fixture.hunter().getUUID();
                profile.presenceExpiresTick = 0;
                profile.presenceX = fixture.hunter().getX();
                profile.presenceY = fixture.hunter().getY();
                profile.presenceZ = fixture.hunter().getZ();
                profile.presenceLastSeenTick = helper.getLevel().getGameTime();
            } catch (Throwable failure) {
                fixture.close();
                if (created != null) {
                    helper.getLevel().removePlayerImmediately(created.player, Entity.RemovalReason.DISCARDED);
                    created.close();
                }
                throw failure;
            }
            observer = created;
        }

        private void reconcile(GameTestHelper helper) {
            // This batch contains only anchored fixtures: exercise the real global cleanup
            // without using another test's unanchored combat actors as incidental input.
            HunterPresenceManager.reconcile(helper.getLevel().getServer(), false);
            helper.assertTrue(fixture.hunter().isAlive() && !fixture.hunter().isRemoved()
                            && helper.getLevel().getEntity(fixture.hunter().getUUID()) == fixture.hunter()
                            && fixture.hunter().getUUID().equals(fixture.profile().presenceEntityId),
                    "Native reconciliation retains the same anchored hunter for the entire timed combat test");
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            try { fixture.close(); }
            finally {
                observer.player.serverLevel().removePlayerImmediately(observer.player, Entity.RemovalReason.DISCARDED);
                observer.close();
            }
        }
    }

    private static PowerCatalog.Ability release() { return PowerCatalog.get().abilities().get("kinetic_release"); }

    private static void forceClass(NativeSocietyCombatGameTests.Fixture fixture, String nativeClass) {
        fixture.profile().hunterClass = nativeClass;
        fixture.hunter().getPersistentData().putString(HunterPresenceManager.TAG_CLASS, nativeClass);
        fixture.hunter().getEntityData().set(HunterEntity.DATA_HunterClass, nativeClass);
        fixture.hunter().getEntityData().set(HunterEntity.DATA_Rank, "E");
        // Set up an offensive/unused native slot before the actual incoming hit.
        // Native support priority is covered separately; never reset guard timers,
        // charge or fatigue to force this release demonstration.
        for (var skill : HunterSkillLibrary.skillsFor(fixture.profile())) {
            switch (skill.kind()) {
                case HEAL, GROUP_HEAL, DEFENSE, TAUNT, BUFF, STEALTH, ESCAPE ->
                        fixture.hunter().getPersistentData().putLong("hs_ai_cd_" + skill.name()
                                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), Long.MAX_VALUE);
                default -> { }
            }
        }
    }

    /** Seed at the actual incoming-event boundary, immediately before SLR's normal-priority reaction. */
    private static LivingIncomingDamageEvent hit(HunterEntity defender, LivingEntity attacker,
                                                 float amount, long seed, boolean cancelEarly) {
        LivingIncomingDamageEvent[] observed = {null};
        Consumer<LivingIncomingDamageEvent> seedReaction = event -> {
            if (event.getEntity() != defender || event.getSource().getEntity() != attacker) return;
            observed[0] = event;
            defender.level().random.setSeed(seed);
            if (cancelEarly) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, seedReaction);
        try {
            defender.invulnerableTime = 0;
            defender.hurt(defender.damageSources().mobAttack(attacker), amount);
            return observed[0];
        } finally { NeoForge.EVENT_BUS.unregister(seedReaction); }
    }

    private static void readyDecision(HunterEntity hunter) {
        var tag = hunter.getPersistentData();
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        tag.putLong(HunterCombatAIManager.TAG_LAST_DECISION, hunter.level().getGameTime() - 20);
        tag.putString(HunterCombatAIManager.TAG_LAST_SKILL, "native_skill");
    }

    private static void freezeDecisions(HunterEntity hunter) {
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
        hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        hunter.getNavigation().stop();
        hunter.setDeltaMovement(Vec3.ZERO);
    }

    private static void restorePositions(NativeSocietyCombatGameTests.Fixture fixture) {
        fixture.target().setPos(fixture.hunter().position().add(0, 0, 4));
        fixture.target().setDeltaMovement(Vec3.ZERO);
        fixture.hunter().setDeltaMovement(Vec3.ZERO);
        fixture.hunter().setTarget(fixture.target());
    }

    private static void near(GameTestHelper helper, double actual, double expected, String reason) {
        helper.assertTrue(Math.abs(actual - expected) < .0001, reason + " (expected " + expected + ", got " + actual + ")");
    }
}
