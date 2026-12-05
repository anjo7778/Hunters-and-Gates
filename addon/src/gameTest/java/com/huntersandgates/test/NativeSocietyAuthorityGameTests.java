package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeAuthorityDiscovery;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicySavedData;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.NpcAuthorityTrials;
import com.huntersandgates.progression.PowerMasteryCatalog;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NpcAuthorityEscrow;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Native adapter component proofs. These cases disclose controlled earlier
 * mastery, source and trial receipts; they never stand in for the separate
 * genuine boss/drop/pickup acquisition journey. The final useful casts, their
 * native resource payment, escrow consumption and later certification are real.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAuthorityGameTests {
    @GameTest(template="empty", timeoutTicks=1_000, batch="huntersgates_npc_authority_trials")
    public static void nativeAuthorityRequiresOwnedFragmentAndLaterRealOutcomes(GameTestHelper helper) {
        var fixture = new Fixture(helper); closeWithTest(helper, fixture);
        try {
            helper.assertTrue(!PowerEvolution.canUse(fixture.hunter, authority())
                            && NativeNpcAuthorityBridge.activeStage(fixture.hunter, "gravity") == AuthorityLedger.Stage.NONE,
                    "Native level 100 and controlled proven Transcendent mastery alone grant no Authority");
            var first = fixture.storedControlledFragment(fixture.now());
            fixture.flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, false);
            NpcAuthorityEscrow.tick(fixture.hunter);
            helper.assertTrue(first.lot.status == LotStatus.STORED && fixture.grant() == null,
                    "Disabled adoption preserves the actual stored fragment without attunement");
            fixture.flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, true);
            UUID originalBody = fixture.profile.presenceEntityId;
            fixture.profile.presenceEntityId = UUID.randomUUID();
            NpcAuthorityEscrow.tick(fixture.hunter);
            helper.assertTrue(first.lot.status == LotStatus.STORED && fixture.grant() == null,
                    "A body with copied profile tags cannot consume the canonical hunter's fragment");
            fixture.profile.presenceEntityId = originalBody;
            NpcAuthorityEscrow.tick(fixture.hunter);
            helper.assertTrue(first.lot.status == LotStatus.CLAIMED && first.lot.stack.isEmpty()
                            && fixture.grant().stage() == AuthorityLedger.Stage.NONE
                            && !PowerEvolution.canUse(fixture.hunter, authority()),
                    "Actual original escrow consumption creates pending attunement, never a technique grant");

            int[] phase = {0}; long[] phaseTick = {fixture.now()};
            Stored[] second = {null}; boolean[] canceledDenied = {false};
            helper.onEachTick(() -> {
                if (fixture.closed) return;
                try {
                    fixture.holdNativeDecisions();
                    long now = fixture.now();
                    if (phase[0] == 0 && now - phaseTick[0] >= 241) {
                        fixture.seedAllButLastUsefulOutcome(AuthorityLedger.Stage.PARTIAL, now - 240);
                        fixture.target();
                        fixture.cast("gravity_1"); // Real native timed domain establishes the family combination.
                        phase[0] = 1; phaseTick[0] = now;
                    } else if (phase[0] == 1 && now - phaseTick[0] >= 32) {
                        var state = NativePowerStorage.state(fixture.hunter).orElseThrow();
                        int fatigue = fixture.fatigue(); long casts = fixture.profile.combatSkillsUsed;
                        Consumer<LivingIncomingDamageEvent> cancel = event -> {
                            if (event.getSource().getEntity() == fixture.hunter) event.setCanceled(true);
                        };
                        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, cancel);
                        try {
                            fixture.allowNativeDecision();
                            helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability("gravity_2")),
                                    "A canceled native hit cannot complete the final useful outcome");
                        } finally { NeoForge.EVENT_BUS.unregister(cancel); fixture.holdNativeDecisions(); }
                        canceledDenied[0] = fixture.grant().stage() == AuthorityLedger.Stage.NONE
                                && state.equals(NativePowerStorage.state(fixture.hunter).orElseThrow())
                                && fixture.fatigue() == fatigue && fixture.profile.combatSkillsUsed == casts;
                        helper.assertTrue(canceledDenied[0], "Canceled native damage grants no receipt, spend, cadence or skill count");
                        phase[0] = 2;
                    } else if (phase[0] == 2) {
                        fixture.cast("gravity_2");
                        helper.assertTrue(fixture.grant().stage() == AuthorityLedger.Stage.PARTIAL
                                        && fixture.grant().partial().certifiedAt() == now
                                        && PowerEvolution.canUse(fixture.hunter, authority()),
                                "The real paid family hit commits the last authored receipt and earns Partial Authority");
                        fixture.finishControlledEncounter();
                        phase[0] = 3; phaseTick[0] = now;
                    } else if (phase[0] == 3 && now > phaseTick[0]) {
                        second[0] = fixture.storedControlledFragment(now);
                        NpcAuthorityEscrow.tick(fixture.hunter);
                        helper.assertTrue(second[0].lot.status == LotStatus.STORED && fixture.grant().complete() == null,
                                "Partial eligibility does not silently enable the independently disabled Complete route");
                        fixture.flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true);
                        fixture.target();
                        NpcAuthorityEscrow.tick(fixture.hunter);
                        helper.assertTrue(second[0].lot.status == LotStatus.STORED && !second[0].lot.stack.isEmpty()
                                        && fixture.grant().complete() == null,
                                "Even enabled Complete attunement refuses an actual living combat target");
                        fixture.finishControlledEncounter();
                        NpcAuthorityEscrow.tick(fixture.hunter);
                        helper.assertTrue(second[0].lot.status == LotStatus.CLAIMED && second[0].lot.stack.isEmpty()
                                        && fixture.grant().stage() == AuthorityLedger.Stage.PARTIAL
                                        && fixture.grant().complete() != null && !fixture.grant().complete().certified(),
                                "A later distinct actual fragment is consumed before separate Complete trials begin; "
                                        + fixture.attunementConditions(second[0]));
                        phase[0] = 4; phaseTick[0] = now;
                    } else if (phase[0] == 4 && now - phaseTick[0] >= 301) {
                        fixture.seedAllButLastUsefulOutcome(AuthorityLedger.Stage.COMPLETE, now - 300);
                        fixture.target(); fixture.cast("gravity_authority");
                        helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 1,
                                "An earned Partial cast allocates only the original primary expression, without the Complete ward");
                        phase[0] = 5; phaseTick[0] = now;
                    } else if (phase[0] == 5 && now - phaseTick[0] >= 32) {
                        fixture.cast("gravity_2");
                        var grant = fixture.grant();
                        helper.assertTrue(canceledDenied[0] && grant.stage() == AuthorityLedger.Stage.COMPLETE
                                        && grant.complete().certifiedAt() == now
                                        && !grant.partial().fragment().equals(grant.complete().fragment())
                                        && !first.fragment.source().instance().equals(second[0].fragment.source().instance())
                                        && NativeNpcAuthorityBridge.activeStage(fixture.hunter, "gravity") == AuthorityLedger.Stage.COMPLETE,
                                "A separate real useful outcome after the second attunement earns Complete Authority once");
                        helper.assertTrue(fixture.profile.level == 100 && fixture.profile.rank.equals("S")
                                        && fixture.initialGrowth.equals(fixture.carrier.hg$getGrowth())
                                        && !NativeHunterAccess.isSystemPlayer(fixture.hunter)
                                        && fixture.carrier.hg$getPowers().earnedMastery() == PowerMastery.TRANSCENDENT,
                                "Authority leaves ordinary NPC identity, native XP/rank, growth and mastery ownership intact");
                        fixture.close(); helper.succeed();
                    }
                } catch (Throwable failure) { fixture.close(); throw unchecked(failure); }
            });
        } catch (Throwable failure) { fixture.close(); throw unchecked(failure); }
    }

    @GameTest(template="empty", timeoutTicks=60, batch="huntersgates_npc_authority_policy")
    public static void nativeAuthorityPolicyChangesRevokeOnlyConditionalSteps(GameTestHelper helper) {
        try (var fixture = new Fixture(helper)) {
            fixture.flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true);
            fixture.controlledCertifiedGrant(); // Disclosed component prerequisite, not an acquisition proof.
            fixture.target();
            int fatigue = fixture.fatigue(); long casts = fixture.profile.combatSkillsUsed;
            fixture.cast("gravity_authority");
            int spent = fixture.fatigue();
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 2 && spent > fatigue
                            && fixture.profile.combatSkillsUsed == casts + 1
                            && fixture.profile.combatMajorSkillsUsed == 1
                            && NativePowerStorage.state(fixture.hunter).orElseThrow().readyAt().containsKey("gravity_authority"),
                    "Complete allocates the native domain and ward with one original fatigue/cooldown/major-skill commit");
            fixture.flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, false);
            PowerRuntime.tick(new ServerTickEvent.Post(() -> true, fixture.server));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 1
                            && NativeNpcAuthorityBridge.activeStage(fixture.hunter, "gravity") == AuthorityLedger.Stage.PARTIAL
                            && fixture.grant().stage() == AuthorityLedger.Stage.COMPLETE && fixture.fatigue() == spent,
                    "Disabling Complete removes only its ward and preserves the earned archive and original payment");
            fixture.flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, false);
            PowerRuntime.tick(new ServerTickEvent.Post(() -> true, fixture.server));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 0
                            && !PowerEvolution.canUse(fixture.hunter, authority())
                            && fixture.grant().stage() == AuthorityLedger.Stage.COMPLETE && fixture.fatigue() == spent,
                    "Disabling Partial retires remaining effects without erasing grants or refunding native resources");
            fixture.flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, true);
            fixture.flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true);
            var policy = PowerPolicyServer.policy(fixture.server); var rules = new LinkedHashMap<>(policy.families());
            var old = rules.get("gravity");
            rules.put("gravity", new PowerPolicy.FamilyRule(old.availability(), old.rarity(), old.playerWeight(),
                    old.npcWeight(), old.npcOptIn(), old.reservePlayer(),
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.RESTRICTED, PowerMastery.MASTER)));
            helper.assertTrue(PowerPolicyServer.update(fixture.server, PowerPolicyServer.revision(fixture.server),
                    new PowerPolicy(rules, policy.playerPools(), policy.npcPools(), policy.npcMastery(), policy.playerStart())).status().equals("applied"),
                    "The independent existing family mastery selector remains authoritative");
            helper.assertTrue(!PowerEvolution.canUse(fixture.hunter, authority())
                            && fixture.grant().stage() == AuthorityLedger.Stage.COMPLETE
                            && !PowerPolicyServer.mayEarnNpcAuthority(fixture.server, fixture.owner.holder(), "sans", false),
                    "A restricted mastery cap pauses the earned technique and the NPC route never authorizes Sans");
        }
        helper.succeed();
    }

    @GameTest(template="empty", timeoutTicks=60, batch="huntersgates_npc_authority_storage")
    public static void authorityArchiveRoundTripsAndQuarantinesMalformedGrants(GameTestHelper helper) {
        try (var fixture = new Fixture(helper)) {
            fixture.flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, true); fixture.controlledCertifiedGrant();
            var original = fixture.saved().save(new CompoundTag(), fixture.server.registryAccess());
            var restored = PowerPolicySavedData.load(original, fixture.server.registryAccess());
            helper.assertTrue(original.getInt("schema") == 2 && restored.healthy()
                            && original.equals(restored.save(new CompoundTag(), fixture.server.registryAccess())),
                    "The existing world-power owner restores exact Authority provenance, custody and certification");
            var mutations = new LinkedHashMap<String, CompoundTag>();
            var future = original.copy(); future.getCompound("authorities").putInt("schema", 99); mutations.put("future schema", future);
            var downgraded = original.copy(); downgraded.putInt("schema", 1); mutations.put("downgraded archive", downgraded);
            var wrongOwner = original.copy();
            fixture.encodedGrant(wrongOwner).putString("holder", PowerHolder.player(fixture.profile.hunterId).key());
            mutations.put("foreign holder", wrongOwner);
            var missingSource = original.copy();
            fixture.removeConsumedFragment(missingSource, fixture.grant().partial().fragment());
            mutations.put("missing exact consumed source", missingSource);
            var early = original.copy();
            var attunement = fixture.encodedGrant(early).getCompound("partial");
            attunement.putLong("certified_at", attunement.getLong("attuned_at")); mutations.put("early certification", early);
            for (var mutation : mutations.entrySet()) {
                var broken = mutation.getValue();
                var preserved = PowerPolicySavedData.load(broken, fixture.server.registryAccess());
                helper.assertTrue(!preserved.healthy() && broken.equals(preserved.save(new CompoundTag(), fixture.server.registryAccess())),
                        "Malformed, foreign, future or downgraded Authority data stays preserved and quarantined: " + mutation.getKey());
            }
            helper.assertTrue(PowerPolicyServer.healthy(fixture.server) && fixture.grant().stage() == AuthorityLedger.Stage.COMPLETE,
                    "Testing rejected archives cannot replace the actual live owner");
        }
        helper.succeed();
    }

    private record Stored(AuthorityLedger.Fragment fragment, Lot lot) {}
    private static PowerCatalog.Ability ability(String id) { return PowerCatalog.get().abilities().get(id); }
    private static PowerCatalog.Ability authority() { return ability("gravity_authority"); }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper; final MinecraftServer server; final HunterSocietySavedData data;
        final SocietyHunterProfile profile; final NativeGrowthCarrier carrier; final NativeGrowthState initialGrowth;
        final HunterEntity hunter; final CommerceState commerce; final AuthorityLedger.Key owner;
        final PowerPolicy previousPolicy; final boolean previousPartial, previousComplete;
        final List<UUID> lots = new ArrayList<>(); final Vec3 origin;
        LivingEntity target; TestHunters observer; boolean closed;

        Fixture(GameTestHelper helper) {
            this.helper = helper; server = helper.getLevel().getServer();
            previousPolicy = PowerPolicyServer.policy(server);
            previousPartial = EvolutionPolicyServer.npcPartialAuthorityEnabled(server);
            previousComplete = EvolutionPolicyServer.npcCompleteAuthorityEnabled(server);
            flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, true);
            flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, false);
            data = HunterSocietySavedData.get(server.overworld()); commerce = SocietyServices.state(server).commerce();
            profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG disposable Authority hunter", "S", "Mage");
            profile.status = HunterLifeStatus.ACTIVE; profile.level = 100; profile.potential = 100;
            profile.awakeningPower = 100; profile.powerCeiling = 200; profile.power = 100;
            carrier = (NativeGrowthCarrier) (Object) profile;
            initialGrowth = NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.X, 100, 200, 100, 0, 0, 0, 0);
            carrier.hg$setGrowth(initialGrowth);
            Set<String> milestones = PowerMasteryCatalog.challenges("gravity").stream().map(c -> c.id()).collect(Collectors.toSet());
            var portfolio = PowerPortfolio.EMPTY.acquire("gravity").progress("gravity",
                    new FamilyProgress(PowerMastery.TRANSCENDENT, milestones, Map.of(), Set.of()));
            carrier.hg$setPowers(new NativePowerState(profile.hunterId, "gravity", 0, Map.of(), PowerMastery.TRANSCENDENT, portfolio));
            data.putHunterProfile(profile); owner = new AuthorityLedger.Key(PowerHolder.nativeHunter(profile.hunterId), "gravity");
            helper.assertTrue(PowerPolicyServer.tryAcquireAdditional(server, owner.holder(), owner.family()).isEmpty(),
                    "Controlled prior family still obeys the actual shared acquisition policy");
            hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            if (hunter == null) throw new AssertionError("Missing native Hunter");
            var point = helper.absolutePos(new BlockPos(2, 2, 2)); origin = new Vec3(point.getX() + .5, point.getY(), point.getZ() + .5);
            hunter.setPos(origin); hunter.setNoGravity(true); hunter.setInvulnerable(true); hunter.setPersistenceRequired();
            hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
            hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
            hunter.getPersistentData().putDouble("int", 100);
            HunterCombatAIManager.applyProfile(hunter, profile);
            hunter.getEntityData().set(HunterEntity.DATA_Rank, "S"); hunter.getEntityData().set(HunterEntity.DATA_HunterClass, "Mage");
            profile.presenceAnchored = true; profile.presenceAmbient = false;
            profile.presenceEntityId = hunter.getUUID(); profile.presenceExpiresTick = 0;
            profile.presenceX = hunter.getX(); profile.presenceY = hunter.getY(); profile.presenceZ = hunter.getZ();
            profile.presenceLastSeenTick = now();
            helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "The original trial Hunter joins the native level");
            holdNativeDecisions();
            // Like the existing native Society combat fixture, use a registered
            // nearby observer so normal presence management retains this body.
            observer = TestHunters.awakened(helper); observer.observeNativePresences();
            observer.player.connection.teleport(origin.x, origin.y, origin.z - 3, 0, 0);
            observer.player.setNoGravity(true);
            helper.assertTrue(NativeNpcAuthorityBridge.key(hunter, "gravity").equals(owner),
                    "The actual native profile, world claim and authored mastery authorize only this family's optional route");
        }
        long now() { return server.overworld().getGameTime(); }
        AuthorityLedger.Grant grant() { return PowerPolicyServer.authorityGrant(server, owner).orElse(null); }
        int fatigue() { return hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE); }
        void flag(EvolutionPolicy.Feature feature, boolean enabled) {
            var before = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4), before.policy().revision(), feature, enabled);
        }
        void holdNativeDecisions() {
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
            hunter.setPos(origin); hunter.setDeltaMovement(Vec3.ZERO);
            if (target != null && target.isAlive()) { target.setPos(origin.add(3, 0, 0)); target.setDeltaMovement(Vec3.ZERO); }
        }
        void allowNativeDecision() { hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0); }
        void finishControlledEncounter() {
            // Clearing a target pointer leaves the same living hostile available
            // for the next original AI tick to reacquire. End only our fixture's
            // completed encounter; later trials receive a distinct real target.
            PowerCombat.clear(hunter);
            if (target != null) { target.discard(); target = null; }
            hunter.setTarget(null); hunter.getNavigation().stop();
        }
        String attunementConditions(Stored stored) {
            return "target=" + hunter.getTarget() + ", alive=" + hunter.isAlive() + ", noAi=" + hunter.isNoAi()
                    + ", canonical=" + hunter.getUUID().equals(profile.presenceEntityId)
                    + ", operationallyIdle=" + profile.isOperationallyIdle() + ", injuryDays=" + profile.injuryDaysRemaining
                    + ", retirement=" + profile.retirementRequested
                    + ", completeEnabled=" + EvolutionPolicyServer.npcCompleteAuthorityEnabled(server)
                    + ", lot=" + stored.lot.status + ", grant=" + grant()
                    + ", fragment=" + PowerPolicyServer.authorityFragment(server, stored.fragment.identity()).orElse(null);
        }
        void target() {
            if (target == null) {
                target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 2)); target.setNoGravity(true);
                if (target instanceof net.minecraft.world.entity.Mob mob) mob.setPersistenceRequired();
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1_024); target.setHealth(1_024);
            }
            hunter.setTarget(target); holdNativeDecisions();
            helper.assertTrue(NativeHunterAccess.isValidTarget(hunter, target) && PowerCombat.hasLoadedLineOfSight(hunter, target),
                    "The controlled encounter retains actual native hostility and visibility: actorAlive=" + hunter.isAlive()
                            + ", actorRemoved=" + hunter.getRemovalReason() + ", targetAlive=" + target.isAlive()
                            + ", targetRemoved=" + target.getRemovalReason() + ", sameLevel=" + (hunter.level() == target.level())
                            + ", hostile=" + NativeHunterAccess.isValidTarget(hunter, target)
                            + ", lineOfSight=" + PowerCombat.hasLoadedLineOfSight(hunter, target));
        }
        void cast(String id) {
            target.invulnerableTime = 0;
            int fatigue = fatigue(); long casts = profile.combatSkillsUsed;
            allowNativeDecision();
            try {
                helper.assertTrue(PowerEngine.castNpc(hunter, ability(id)), "Actual native cast succeeds: " + id);
                helper.assertTrue(fatigue() > fatigue && profile.combatSkillsUsed == casts + 1,
                        "The original managed NPC cast owns one resource and skill-use commit: " + id);
            } finally { holdNativeDecisions(); }
        }
        Stored storedControlledFragment(long tick) {
            var source = new AuthorityLedger.Source(UUID.randomUUID(), "fixture:controlled_source", "fixture:controlled_marker", tick);
            var ground = PowerPolicyServer.discoverAuthorityFragment(server, owner, source, UUID.randomUUID()).orElseThrow();
            var stored = PowerPolicyServer.storeAuthorityFragment(server, ground).orElseThrow();
            try {
                var stackMethod = NativeAuthorityDiscovery.class.getDeclaredMethod("stack", AuthorityLedger.Fragment.class); stackMethod.setAccessible(true);
                var item = (ItemStack) stackMethod.invoke(null, stored);
                var lot = new Lot(stored.originalDrop(), Owner.hunter(profile.hunterId),
                        (CompoundTag) item.save(server.registryAccess()), item.getHoverName().getString(), data.getSimulationCycle());
                lotMap().put(lot.id, lot); lots.add(lot.id); data.setDirty(); return new Stored(stored, lot);
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Controlled fixture cannot seed authentic stored-item metadata", failure); }
        }
        /** Only controlled preceding evidence; the last distinct useful outcome is never seeded. */
        void seedAllButLastUsefulOutcome(AuthorityLedger.Stage stage, long lastTick) {
            var grant = grant(); var pending = grant.pending();
            helper.assertTrue(pending != null && lastTick >= pending.attunedAt(), "Controlled prior trial evidence follows the attunement boundary");
            var trials = NpcAuthorityTrials.challenges("gravity", stage); var finalTrial = trials.getLast();
            var old = carrier.hg$getPowers().portfolio().families().get("gravity"); var done = new HashSet<>(old.completed());
            done.add(trials.getFirst().id());
            var events = new HashSet<UUID>(); var targets = new HashSet<UUID>(); var encounters = new HashSet<UUID>(); var pairs = new HashSet<String>();
            for (int index = 0; index < finalTrial.outcomes() - 1; index++) {
                UUID encounter = UUID.randomUUID(), target = UUID.randomUUID(); events.add(UUID.randomUUID());
                if (targets.size() < 16) targets.add(target); if (encounters.size() < 16) encounters.add(encounter);
                pairs.add(encounter + ":" + target);
            }
            var evidence = new LinkedHashMap<>(old.evidence());
            evidence.put(finalTrial.id(), new ChallengeProgress(finalTrial.outcomes() - 1, lastTick, events, targets, encounters, pairs));
            var progress = new FamilyProgress(old.earned(), done, evidence, old.legacyAbilities(), Math.max(old.lastOutcomeTick(), lastTick));
            NativePowerStorage.setState(hunter, carrier.hg$getPowers().withPortfolio(carrier.hg$getPowers().portfolio().progress("gravity", progress)));
            helper.assertTrue(grant().stage() == (stage == AuthorityLedger.Stage.PARTIAL ? AuthorityLedger.Stage.NONE : AuthorityLedger.Stage.PARTIAL),
                    "Controlled preceding receipts do not certify the missing final useful outcome");
        }
        /** Synthetic mature certificates are solely prerequisites for policy/storage component tests. */
        void controlledCertifiedGrant() {
            long start = Math.max(0, now() - 10);
            var first = storedControlledFragment(start);
            var partial = PowerPolicyServer.attuneAuthorityFragment(server, first.fragment, start + 1).orElseThrow();
            PowerPolicyServer.certifyNpcAuthority(server, partial, AuthorityLedger.Stage.PARTIAL, start + 2).orElseThrow();
            first.lot.stack = new CompoundTag(); first.lot.status = LotStatus.CLAIMED;
            var second = storedControlledFragment(start + 3);
            var pending = PowerPolicyServer.attuneAuthorityFragment(server, second.fragment, start + 4).orElseThrow();
            PowerPolicyServer.certifyNpcAuthority(server, pending, AuthorityLedger.Stage.COMPLETE, start + 5).orElseThrow();
            second.lot.stack = new CompoundTag(); second.lot.status = LotStatus.CLAIMED;
        }
        PowerPolicySavedData saved() {
            return server.overworld().getDataStorage().get(new SavedData.Factory<>(
                    () -> new PowerPolicySavedData(PowerPolicy.defaults(), false), PowerPolicySavedData::load, null), PowerPolicySavedData.NAME);
        }
        CompoundTag encodedGrant(CompoundTag archive) {
            CompoundTag found = null;
            for (var raw : archive.getCompound("authorities").getList("grants", Tag.TAG_COMPOUND)) {
                var tag = (CompoundTag) raw;
                if (!tag.getString("holder").equals(owner.holder().key()) || !tag.getString("family").equals(owner.family())) continue;
                helper.assertTrue(found == null, "The exact fixture grant occurs once in the original archive");
                found = tag;
            }
            helper.assertTrue(found != null, "The exact fixture grant is present in the original archive");
            return found;
        }
        void removeConsumedFragment(CompoundTag archive, UUID identity) {
            var fragments = archive.getCompound("authorities").getList("fragments", Tag.TAG_COMPOUND);
            int found = -1;
            for (int index = 0; index < fragments.size(); index++) {
                var tag = fragments.getCompound(index);
                if (!tag.getUUID("identity").equals(identity)) continue;
                helper.assertTrue(found == -1 && tag.getString("custody").equals(AuthorityLedger.Custody.CONSUMED.name())
                                && tag.getString("holder").equals(owner.holder().key()) && tag.getString("family").equals(owner.family()),
                        "The removed source is this fixture's exact unique consumed fragment");
                found = index;
            }
            helper.assertTrue(found >= 0 && encodedGrant(archive).getCompound("partial").getUUID("fragment").equals(identity),
                    "The removed exact source is required by this fixture's retained Partial attunement");
            fragments.remove(found);
        }
        @SuppressWarnings("unchecked") Map<UUID, Lot> lotMap() {
            try { var field = CommerceState.class.getDeclaredField("lots"); field.setAccessible(true); return (Map<UUID, Lot>) field.get(commerce); }
            catch (ReflectiveOperationException failure) { throw new AssertionError("Controlled fixture cannot access original native escrow", failure); }
        }
        @Override public void close() {
            if (closed) return; closed = true;
            PowerCombat.clear(hunter); hunter.discard(); if (target != null) target.discard();
            if (observer != null) observer.close();
            lots.forEach(lotMap()::remove); data.allHunterProfiles().remove(profile); data.setDirty();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), previousPolicy);
            flag(EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY, previousPartial);
            flag(EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY, previousComplete);
        }
    }
    private static void closeWithTest(GameTestHelper helper, Fixture fixture) {
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
    }
    private static RuntimeException unchecked(Throwable failure) {
        return failure instanceof RuntimeException runtime ? runtime : new IllegalStateException("Native Authority component proof failed", failure);
    }
    private NativeSocietyAuthorityGameTests() {}
}
