package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.evolution.faction.NativeFactionRuntime;
import com.huntersandgates.evolution.faction.NativeFactionConflicts;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicCrimeState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Actual native civic transactions and loaded combat, including native permanent death. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyFactionEvolutionGameTests {
    private static final String BATCH = "huntersgates_faction_evolution";
    private static final String PHYSICAL_GUARDS = "huntersgates_faction_physical_guards";
    private static final String PHYSICAL_KILLING = "huntersgates_faction_native_killing";

    // Reuse the already audited finite capital preparation and restoration.
    @net.minecraft.gametest.framework.BeforeBatch(batch = PHYSICAL_GUARDS)
    public static void prepareGuards(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @net.minecraft.gametest.framework.AfterBatch(batch = PHYSICAL_GUARDS)
    public static void restoreGuards(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }
    @net.minecraft.gametest.framework.BeforeBatch(batch = PHYSICAL_KILLING)
    public static void prepareKilling(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @net.minecraft.gametest.framework.AfterBatch(batch = PHYSICAL_KILLING)
    public static void restoreKilling(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    private static void whenCapitalReady(GameTestHelper helper, Runnable test) {
        if (NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel())) test.run();
        else helper.runAfterDelay(1, () -> whenCapitalReady(helper, test));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void independentOptInAndExistingCrimePolicyAreBothRequired(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            f.hunter("Existing uncommitted actor", 10, true);
            f.hunter("Existing willing peer", 10, true);
            f.hunter("Existing resident", 500, false);
            f.civic.configure(f.civic.revision(), 3, f.civic.law(0));
            f.civic.beginCycle(f.cycle, f.identities());
            String before = f.civic.toJson();
            helper.assertTrue(NativeFactionRuntime.advance(f.server, f.data, f.civic, f.countries, f.cycle, 2) == 0
                            && f.civic.toJson().equals(before),
                    "Disabled expansion does not form groups or act; the original optional crime owner is unchanged");
            f.enabled(true);
            f.civic.configure(f.civic.revision(), 0, f.civic.law(0));
            before = f.civic.toJson();
            helper.assertTrue(NativeFactionRuntime.advance(f.server, f.data, f.civic, f.countries, f.cycle, 2) == 0
                            && f.civic.toJson().equals(before),
                    "Enabling faction motives does not override the existing peaceful crime setting");
            f.civic.configure(f.civic.revision(), 3, f.civic.law(0));
            helper.assertTrue(NativeFactionRuntime.advance(f.server, new HunterSocietySavedData(), f.civic,
                            f.countries, f.cycle, 2) == 0 && f.civic.underground().cells().isEmpty(),
                    "A detached native owner cannot authorize an encounter on the running world's records");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void scheduledMotiveAwareTheftPreservesNativeFundsEvidenceAndRivalryAfterSave(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var thief = f.hunter("Actual motive-driven thief", 10, true);
            var partner = f.hunter("Actual existing accomplice", 10, true);
            var victim = f.hunter("Actual native victim", 500, false);
            f.hunter("Actual encounter witness", 0, false);
            f.enabled(true); f.civic.configure(f.civic.revision(), 3, f.civic.law(0));
            UUID cell = new UUID(0x485746414354494fL, 0x4e54455354000001L);
            f.civic.underground().form(cell, 0, 0, CivicCrimeState.Purpose.ROGUE,
                    List.of(thief.hunterId, partner.hunterId), f.cycle);
            long chosen = opportunityCycle(cell, f.cycle);
            long originalXp = thief.xp;
            f.advance(chosen);
            helper.assertTrue(thief.marketGold == 35 && victim.marketGold == 475 && partner.marketGold == 10
                            && thief.xp == originalXp && f.civic.underground().transfers().size() == 1,
                    "The ordinary civic cycle executes one funded original transaction without extra XP, a new wallet or a phantom participant");
            var transfer = f.civic.underground().transfers().getFirst();
            helper.assertTrue(transfer.cell().equals(cell) && transfer.from().equals(victim.hunterId)
                            && transfer.to().equals(thief.hunterId) && transfer.amount() == 25
                            && f.civic.investigations().size() == 1 && f.civic.investigation(transfer.id()).evidence().size() == 2,
                    "Only the actually noticed native transfer creates one case with its actual victim and distinct encounter witness");
            var relation = SocietyServices.state(f.server).life().relationship(thief.hunterId, victim.hunterId);
            helper.assertTrue(relation != null && relation.rivalry() == 30 && relation.trust() == -35,
                    "The actual betrayed pair acquires the persistent rivalry used by future decisions");
            f.advance(chosen);
            helper.assertTrue(thief.marketGold == 35 && victim.marketGold == 475
                            && f.civic.underground().transfers().size() == 1,
                    "Repeating the completed native cycle cannot repeat the transfer");

            HunterSocietySavedData restored = load(f.data.save(new CompoundTag(), helper.getLevel().registryAccess()),
                    helper.getLevel().registryAccess());
            var saved = ((SocietyServicesCarrier) (Object) restored).hg$getServices();
            helper.assertTrue(restored.getHunterProfile(thief.hunterId).marketGold == 35
                            && restored.getHunterProfile(victim.hunterId).marketGold == 475
                            && saved.civic().underground().transfers().getFirst().equals(transfer)
                            && !saved.civic().underground().attempt(cell, chosen)
                            && saved.life().relationship(thief.hunterId, victim.hunterId).equals(relation),
                    "Actual native serialization retains original funds, exact receipts, replay watermarks and the same rivalry together");
            f.enabled(false);
            f.civic.beginCycle(chosen + 1, f.identities());
            helper.assertTrue(NativeFactionRuntime.advance(f.server, f.data, f.civic, f.countries, chosen + 1, 2) == 0
                            && thief.marketGold == 35 && victim.marketGold == 475,
                    "Disabling the expansion stops further evolved decisions while preserving the completed crime");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void realGuildLeaderCoordinatesOnlyWillingCurrentMembersWithoutConvictingTheGuild(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var leader = f.hunter("Actual corrupt guild leader", 10, true);
            var accomplice = f.hunter("Willing native member", 10, true);
            var dissenter = f.hunter("Honourable native member", 500, false);
            GuildData guild = f.guild(leader, List.of(leader, accomplice, dissenter));
            int rosterBefore = f.data.allHunterProfiles().size();
            f.enabled(true); f.civic.configure(f.civic.revision(), 3, f.civic.law(0));
            f.advance(f.cycle);
            helper.assertTrue(f.civic.underground().cells().size() == 1, "One existing guild can organize a bounded private group");
            var cell = f.civic.underground().cells().getFirst();
            helper.assertTrue(cell.members().equals(List.of(leader.hunterId, accomplice.hunterId))
                            && f.data.allHunterProfiles().size() == rosterBefore && guild.hunters.size() == 3,
                    "The real leader and willing existing member participate; the dissenting member and native roster are preserved");
            helper.assertTrue(dissenter.marketGold == 500 && f.civic.investigations().isEmpty()
                            && CivicService.guildSanctions(f.server, f.civic).isEmpty(),
                    "Private intent is not crime evidence or a collective conviction, and current guildmates cannot be theft victims");
            accomplice.morality = 90;
            long attempt = cell.lastAttemptCycle();
            f.advance(f.cycle + 1);
            helper.assertTrue(f.civic.underground().cell(cell.id()).lastAttemptCycle() == attempt,
                    "A reformed member is no longer conscripted; the surviving leader alone cannot execute the group's operation");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = PHYSICAL_GUARDS, timeoutTicks = 100)
    public static void exactPhysicalPairRetainsNativeProtectionAndCancelledHitsHaveNoEvidence(GameTestHelper helper) {
        whenCapitalReady(helper, () -> physicalGuards(helper));
    }
    private static void physicalGuards(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, true)) {
            var villain = f.hunter("Existing hostile Hunter", 100, true);
            var accomplice = f.hunter("Existing offscreen associate", 100, true);
            var victim = f.hunter("Existing rival Hunter", 100, false);
            var innocent = f.hunter("Actual uninvolved bystander", 100, false);
            var actor = f.body(villain, 2); var target = f.body(victim, 4); var bystander = f.body(innocent, 7);
            UUID cell = f.feud(villain, accomplice, victim);
            String beforeDeathClaim = f.civic.toJson(); boolean wasDirty = f.data.isDirty();
            f.data.setDirty(false);
            try {
                var detachedDeath = SocietyHunterProfile.load(victim.save()); detachedDeath.status = HunterLifeStatus.DEAD;
                helper.assertTrue(!CivicService.observeConfirmedNativeDeath(f.server, f.data, victim)
                                && !CivicService.observeConfirmedNativeDeath(f.server, f.data, victim)
                                && !CivicService.observeConfirmedNativeDeath(f.server, f.data, detachedDeath)
                                && !CivicService.observeConfirmedNativeDeath(f.server, new HunterSocietySavedData(), detachedDeath)
                                && beforeDeathClaim.equals(f.civic.toJson()) && !f.data.isDirty()
                                && victim.status == HunterLifeStatus.ACTIVE && target.isAlive(),
                        "Active actors, repeated invalid confirmations and detached dead copies cannot create death records or dirty the original native owner");
            } finally { f.data.setDirty(wasDirty); }
            f.civic.configure(f.civic.revision(), 3, f.civic.law(f.homeCountry));
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null && f.civic.underground().cell(cell).lastAttemptCycle() == -1,
                    "The actual native AI keeps its original neutral behavior until the world explicitly enables factions");
            f.enabled(true);
            victim.canonical = true;
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null, "Existing campaign/canonical identities cannot become faction victims");
            victim.canonical = false;
            target.getPersistentData().putBoolean("slr_story_intro_follow_owner", true);
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null, "The native story-temple follower is preserved");
            target.getPersistentData().remove("slr_story_intro_follow_owner");
            target.getPersistentData().putUUID("hs_support_owner", UUID.randomUUID());
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null, "Paid native support reservations are not stolen by a feud");
            target.getPersistentData().remove("hs_support_owner");
            f.civic.conceal(victim.hunterId, true);
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null, "A concealed assessment is not replaced with private rank knowledge");
            f.civic.conceal(victim.hunterId, false);
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == target && target.getTarget() == actor
                            && NativeFactionConflicts.opponents(actor, target)
                            && HunterThreatRules.isHostile(actor, target) && HunterThreatRules.mayTargetSocietyHunter(target, actor)
                            && !HunterThreatRules.isHostile(actor, bystander)
                            && f.civic.investigations().isEmpty(),
                    "Only the actual admitted pair enters native hostility; intentions alone create no assault, evidence or bystander permission");
            actor.baseTick(); target.baseTick();
            helper.assertTrue(actor.getTarget() == target && target.getTarget() == actor
                            && NativeFactionConflicts.opponents(actor, target)
                            && HunterPresenceManager.isManagedPresence(actor) && HunterPresenceManager.isManagedPresence(target),
                    "Both original native identity-restoration ticks retain only the live admitted pair and preserve managed identity");
            float untouched = bystander.getHealth();
            bystander.hurt(actor.damageSources().mobAttack(actor), 4);
            helper.assertTrue(bystander.getHealth() == untouched, "The complete native damage handler still protects third parties");
            actor.setTarget(target);
            Consumer<LivingIncomingDamageEvent> cancel = event -> {
                if (event.getEntity() == target && event.getSource().getEntity() == actor) event.setCanceled(true);
            };
            float before = target.getHealth();
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, cancel);
            try { target.hurt(actor.damageSources().mobAttack(actor), 4); }
            finally { NeoForge.EVENT_BUS.unregister(cancel); }
            helper.assertTrue(target.getHealth() == before && f.civic.investigations().isEmpty() && villain.morality == 10,
                    "A cancelled actual hit does not generate a crime receipt, personality penalty or fabricated injury");
            UUID sharedGroup = UUID.randomUUID(); villain.presenceGroupId = sharedGroup; victim.presenceGroupId = sharedGroup;
            helper.assertTrue(!NativeFactionConflicts.opponents(actor, target), "New native squad membership immediately withdraws hostile authority");
            actor.baseTick();
            helper.assertTrue(actor.getTarget() == null, "The next original native tick still clears a newly protected ally target");
            target.hurt(actor.damageSources().mobAttack(actor), 4);
            helper.assertTrue(target.getHealth() == before, "A previously admitted pair cannot bypass a subsequently applicable ally protection");
            villain.presenceGroupId = UUID.randomUUID(); victim.presenceGroupId = UUID.randomUUID();
            f.enabled(false);
            helper.assertTrue(!NativeFactionConflicts.opponents(actor, target), "Disabling the world policy immediately removes every pair exception");
            NativeFactionConflicts.clear(f.server); f.enabled(true);
            HunterCombatAIManager.tickEntity(actor);
            helper.assertTrue(actor.getTarget() == null && f.civic.underground().cell(cell).lastAttemptCycle() == f.cycle,
                    "Ending/restarting an encounter cannot replay its persisted native cell attempt in the same day");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = PHYSICAL_KILLING, timeoutTicks = 600)
    public static void existingCriminalGuildLeaderCanKillARealRivalThroughNativeAiAndDeath(GameTestHelper helper) {
        whenCapitalReady(helper, () -> physicalKilling(helper));
    }
    private static void physicalKilling(GameTestHelper helper) {
        Fixture f = new Fixture(helper, true);
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo test) {}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) { f.close(); }
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) { f.close(); }
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo oldTest, net.minecraft.gametest.framework.GameTestInfo newTest, net.minecraft.gametest.framework.GameTestRunner runner) { f.close(); }
        });
        try {
            var leader = f.hunter("Existing murderous guild leader", 100, true);
            var accomplice = f.hunter("Existing willing guild member", 100, true);
            var victim = f.hunter("Existing rival guild Hunter", 100, false);
            var witness = f.hunter("First actual nearby witness", 100, false);
            var otherWitness = f.hunter("Second actual nearby witness", 100, false);
            var criminalGuild = f.guild(leader, List.of(leader, accomplice));
            var victimGuild = f.guild(victim, List.of(victim, witness, otherWitness));
            // This is a close-quarters native-death fixture, not an open-field
            // pursuit benchmark. The original wounded Hunter retreats toward
            // its same-guild witnesses; a real low-ceiling corridor keeps that
            // movement inside ordinary melee reach without changing either AI.
            f.prepareMeleeCorridor();
            var actor = f.corridorBody(leader, 2.5); var target = f.corridorBody(victim, 3.5);
            f.body(witness, 7, true); f.body(otherWitness, 9, true);
            f.assertMeleeCorridor(actor, target);
            f.feud(leader, accomplice, victim);
            // Exercise a casualty after the Association has already observed
            // this native day. A confirmed native casualty must update the
            // existing license without replaying or inventing an owner cycle.
            f.completeCurrentCivicObservation();
            helper.assertTrue(f.civic.registration(victim.hunterId).status() == CivicState.LicenseStatus.ACTIVE,
                    "The original civic observer records the actual living rival before the encounter");
            f.enabled(true); f.civic.configure(f.civic.revision(), 3, f.civic.law(f.homeCountry));
            // Controlled vulnerable health bounds the casualty observation;
            // native movement, attacks, hit rolls and damage remain authoritative.
            target.setHealth(1);
            f.damageObserver = event -> {
                if (event.getEntity() == target) {
                    if (event.getSource().getEntity() == actor && event.getNewDamage() > 0) f.observedNativeDamage = true;
                    String observation = "tick=" + f.level.getGameTime() + ",newDamage=" + event.getNewDamage()
                            + ",exactActor=" + (event.getSource().getEntity() == actor)
                            + ",exactDirectActor=" + (event.getSource().getDirectEntity() == actor)
                            + ",source=" + event.getSource().getMsgId() + ",causing=" + describe(event.getSource().getEntity())
                            + ",direct=" + describe(event.getSource().getDirectEntity()) + ",health=" + target.getHealth()
                            + ",alive=" + target.isAlive() + ",profile=" + victim.status + ",morality=" + leader.morality;
                    if (f.damageObservations.size() < 16) f.damageObservations.add(observation);
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FACTION_POST_DAMAGE {}", observation);
                }
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, f.damageObserver);
            f.deathObserver = event -> {
                if (event.getEntity() == target) {
                    f.observedDeath = event;
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_NATIVE_FACTION_DEATH_EVENT tick={} canceled={} exactActor={} source={} causing={} direct={} health={} profile={} morality={}",
                            f.level.getGameTime(), event.isCanceled(), event.getSource().getEntity() == actor,
                            event.getSource().getMsgId(), describe(event.getSource().getEntity()),
                            describe(event.getSource().getDirectEntity()), target.getHealth(), victim.status, leader.morality);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDeathEvent.class, f.deathObserver);
            actor.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
            actor.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, f.level.getGameTime() - 20);
            HunterCombatAIManager.tickEntity(actor);
            logNativeEncounter(f, leader, victim, actor, target, 0);
            observeNativeDeath(helper, f, leader, victim, actor, target, criminalGuild, victimGuild, 0);
        } catch (Throwable failure) { f.close(); throw failure; }
    }

    private static void observeNativeDeath(GameTestHelper helper, Fixture f, SocietyHunterProfile killer,
                                          SocietyHunterProfile victim, HunterEntity actor, HunterEntity target,
                                          GuildData criminalGuild, GuildData victimGuild, int elapsed) {
        helper.runAfterDelay(1, () -> {
            try {
                if (victim.status != HunterLifeStatus.DEAD || target.isAlive()) {
                    f.assertMeleeCorridor(actor, target);
                    if (elapsed % 40 == 0) logNativeEncounter(f, killer, victim, actor, target, elapsed + 1);
                    helper.assertTrue(elapsed < 400, "The real native AI must produce the lethal hit within its bounded encounter; target="
                            + (actor.getTarget() == target) + ", hostile=" + HunterThreatRules.isHostile(actor, target)
                            + ", actualDamage=" + f.observedNativeDamage + ", victimHealth=" + target.getHealth());
                    observeNativeDeath(helper, f, killer, victim, actor, target, criminalGuild, victimGuild, elapsed + 1);
                    return;
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FACTION_FIRST_DEAD {}",
                        terminalObservation(f, killer, victim, actor, target, criminalGuild, victimGuild));
                // Let the post-tick observer verify the original native permanent death.
                helper.runAfterDelay(1, () -> {
                    try {
                        String terminal = terminalObservation(f, killer, victim, actor, target, criminalGuild, victimGuild);
                        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FACTION_TERMINAL {}", terminal);
                        helper.assertTrue(f.observedNativeDamage && victim.status == HunterLifeStatus.DEAD && !target.isAlive()
                                        && killer.status == HunterLifeStatus.ACTIVE && killer.morality == 9
                                        && criminalGuild.hunters.size() == 2 && victimGuild.hunters.size() == 2
                                        && victimGuild.hunters.stream().noneMatch(member -> member.id.equals(victim.hunterId)),
                                "The actual native AI dealt health damage, and the original death owner permanently removed the real victim from its actual guild; " + terminal);
                        var killings = f.civic.investigations().stream().filter(c -> c.offense() == CivicState.Offense.KILLING).toList();
                        helper.assertTrue(killings.size() == 1 && killings.getFirst().subject().equals(killer.hunterId)
                                        && killings.getFirst().evidence().size() >= 2 && killings.getFirst().evidence().stream()
                                            .noneMatch(e -> e.witness().equals(victim.hunterId)),
                                "One confirmed killing has its actual living witnesses; the dead victim is not invented as a witness");
                        var committedKilling = f.civic.investigation(killings.getFirst().id());
                        helper.assertTrue(committedKilling != null
                                        && committedKilling.subject().equals(killings.getFirst().subject())
                                        && committedKilling.country() == killings.getFirst().country()
                                        && committedKilling.offense() == killings.getFirst().offense()
                                        && committedKilling.openedCycle() == killings.getFirst().openedCycle()
                                        && committedKilling.evidence().equals(killings.getFirst().evidence())
                                        && f.civic.registration(victim.hunterId).status() == CivicState.LicenseStatus.DECEASED,
                                "The confirmed native death updates its existing license and preserves the original killing facts and witnesses without inventing a later civic cycle");
                        helper.assertTrue(f.data.getSimulationCycle() == f.cycle && f.civic.completedCycle() == f.cycle,
                                "Confirmed death does not advance or replay the original native owner cycle");
                        String beforeDuplicate = f.civic.toJson(); boolean wasDirty = f.data.isDirty();
                        f.data.setDirty(false);
                        try {
                            helper.assertTrue(!CivicService.observeConfirmedNativeDeath(f.server, f.data, victim)
                                            && !CivicService.observeConfirmedNativeDeath(f.server, f.data, victim)
                                            && beforeDuplicate.equals(f.civic.toJson()) && !f.data.isDirty(),
                                    "Repeated actual permanent-death confirmation is idempotent and cannot create another native write");
                        } finally { f.data.setDirty(wasDirty); }
                        HunterSocietySavedData restored = load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
                        var saved = ((SocietyServicesCarrier) (Object) restored).hg$getServices();
                        helper.assertTrue(restored.getHunterProfile(victim.hunterId).status == HunterLifeStatus.DEAD
                                        && restored.getHunterProfile(killer.hunterId).morality == 9
                                        && saved.civic().investigation(committedKilling.id()).equals(committedKilling)
                                        && saved.civic().registration(victim.hunterId).status() == CivicState.LicenseStatus.DECEASED,
                                "Actual native serialization preserves permanent death, the behavioral consequence and the committed civic evidence together"
                                        + "; savedDeath=" + restored.getHunterProfile(victim.hunterId).status
                                        + ", savedMorality=" + restored.getHunterProfile(killer.hunterId).morality
                                        + ", savedCase=" + saved.civic().investigation(committedKilling.id())
                                        + ", expectedCase=" + committedKilling
                                        + ", savedLicense=" + saved.civic().registration(victim.hunterId)
                                        + ", liveLicense=" + f.civic.registration(victim.hunterId)
                                        + ", completedCycle=" + f.civic.completedCycle() + ", workCycle=" + f.civic.workCycle()
                                        + ", pending=" + f.civic.pendingCount());
                        f.close(); helper.succeed();
                    } catch (RuntimeException failure) { f.close(); throw failure; }
                    catch (Exception failure) { f.close(); throw new AssertionError(failure); }
                    catch (Error failure) { f.close(); throw failure; }
                });
            } catch (Throwable failure) { f.close(); throw failure; }
        });
    }

    private static String describe(net.minecraft.world.entity.Entity entity) {
        return entity == null ? "none" : entity.getClass().getName() + "/" + entity.getUUID();
    }

    /** Read-only receipt before disposal; preserves every conjunct rather than guessing which failed. */
    private static String terminalObservation(Fixture f, SocietyHunterProfile killer, SocietyHunterProfile victim,
                                              HunterEntity actor, HunterEntity target, GuildData criminalGuild, GuildData victimGuild) {
        var nativeGuilds = GuildSavedData.get(f.server.overworld());
        var death = f.observedDeath;
        return "tick=" + f.level.getGameTime() + ",actualDamage=" + f.observedNativeDamage
                + ",damagePosts=" + f.damageObservations + ",victimStatus=" + victim.status + ",victimAlive=" + target.isAlive()
                + ",victimHealth=" + target.getHealth() + ",victimRemoved=" + target.isRemoved()
                + ",killerStatus=" + killer.status + ",killerMorality=" + killer.morality + ",killerAlive=" + actor.isAlive()
                + ",killerHealth=" + actor.getHealth() + ",criminalGuildSize=" + criminalGuild.hunters.size()
                + ",victimGuildSize=" + victimGuild.hunters.size()
                + ",victimAbsentFromGuild=" + victimGuild.hunters.stream().noneMatch(member -> member.id.equals(victim.hunterId))
                + ",criminalMembers=" + criminalGuild.hunters.stream().limit(16).map(member -> member.id).toList()
                + ",victimMembers=" + victimGuild.hunters.stream().limit(16).map(member -> member.id).toList()
                + ",currentKillerProfile=" + (f.data.getHunterProfile(killer.hunterId) == killer)
                + ",currentVictimProfile=" + (f.data.getHunterProfile(victim.hunterId) == victim)
                + ",currentCriminalGuild=" + (nativeGuilds.getGuild(criminalGuild.id) == criminalGuild)
                + ",currentVictimGuild=" + (nativeGuilds.getGuild(victimGuild.id) == victimGuild)
                + ",killerGuild=" + killer.slrGuildId + ",expectedCriminalGuild=" + criminalGuild.id
                + ",victimGuild=" + victim.slrGuildId + ",expectedVictimGuild=" + victimGuild.id
                + ",nativeDeathEvent=" + (death != null) + ",deathEventCanceled=" + (death != null && death.isCanceled())
                + ",exactDeathActor=" + (death != null && death.getSource().getEntity() == actor)
                + ",deathCause=" + victim.deathCause + ",deathKiller=" + victim.deathKiller
                + ",ownerCycle=" + f.data.getSimulationCycle() + ",fixtureCycle=" + f.cycle
                + ",civicCompleted=" + f.civic.completedCycle() + ",victimLicense=" + f.civic.registration(victim.hunterId);
    }

    private static void logNativeEncounter(Fixture f, SocietyHunterProfile actorProfile,
                                           SocietyHunterProfile victimProfile, HunterEntity actor,
                                           HunterEntity target, int elapsed) {
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_NATIVE_FACTION_ENCOUNTER elapsed={} targets={}/{} opponents={} hostile={} actorAlive={} victimAlive={} actorStatus={} victimStatus={} actorHealth={} victimHealth={} actorPos={} victimPos={} actorGround={} victimGround={} actorNoGravity={} victimNoGravity={} distance={} sight={} actorReady={} victimReady={} actualDamage={} actorPresent={} victimPresent={} actorOperation={} victimOperation={} actorTick={} victimTick={} fatigue={} skill={} actorIntent={} victimIntent={} actorJob={} victimJob={} victimFatigue={} corridorBlocks={} cells={}",
                elapsed, actor.getTarget() == target, target.getTarget() == actor,
                NativeFactionConflicts.opponents(actor, target), HunterThreatRules.isHostile(actor, target),
                actor.isAlive(), target.isAlive(), actorProfile.status, victimProfile.status,
                actor.getHealth(), target.getHealth(), actor.position(), target.position(),
                actor.onGround(), target.onGround(), actor.isNoGravity(), target.isNoGravity(),
                actor.distanceTo(target), actor.hasLineOfSight(target),
                actor.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY),
                target.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY), f.observedNativeDamage,
                actor.getUUID().equals(actorProfile.presenceEntityId), target.getUUID().equals(victimProfile.presenceEntityId),
                actorProfile.operationalState, victimProfile.operationalState, actor.tickCount, target.tickCount,
                actorProfile.combatFatigue, actor.getPersistentData().getString("hs_ai_last_skill"),
                actor.getPersistentData().getString("hs_move_intent"), target.getPersistentData().getString("hs_move_intent"),
                actorProfile.hunterClass, victimProfile.hunterClass, victimProfile.combatFatigue,
                f.originalBlocks.size(), f.civic.underground().cells());
    }

    /** Select one deterministic fixture opportunity before execution, without retrying a failed native operation. */
    private static long opportunityCycle(UUID cell, long start) {
        for (long offset = 0; offset < 10_000; offset++) {
            long candidate = Math.addExact(start, offset);
            var random = new SplittableRandom(cell.getMostSignificantBits() ^ Long.rotateLeft(candidate, 17));
            if (random.nextInt(100) < 9 && random.nextInt(100) < 35) return candidate;
        }
        throw new AssertionError("The pinned deterministic fixture opportunity was not found");
    }
    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true); return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }

    private static final class Fixture implements AutoCloseable {
        final MinecraftServer server;
        final ServerLevel level;
        final GameTestHelper helper;
        final int homeCountry;
        final BlockPos origin;
        final boolean physical;
        final HunterSocietySavedData data;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;
        final Tag quarantine;
        final CivicState civic;
        final CountryState countries;
        final long cycle;
        final List<SocietyHunterProfile> hunters = new ArrayList<>();
        final List<GuildData> guilds = new ArrayList<>();
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final CountrySavedData previousCountry;
        final Map<MinecraftServer, EvolutionPolicyData> policyCache;
        final EvolutionPolicyData previousPolicy;
        final boolean hadPolicy;
        final List<HunterEntity> bodies = new ArrayList<>();
        final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
        TestHunters observer;
        Consumer<LivingDamageEvent.Post> damageObserver;
        Consumer<LivingDeathEvent> deathObserver;
        LivingDeathEvent observedDeath;
        final List<String> damageObservations = new ArrayList<>();
        boolean observedNativeDamage, closed;

        Fixture(GameTestHelper helper) { this(helper, false); }
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper, boolean physical) {
            this.helper = helper; this.physical = physical; level = helper.getLevel();
            server = level.getServer(); data = HunterSocietySavedData.get(server.overworld());
            if (physical) {
                com.nexshey.huntersociety.guild.NpcGuildBootstrap.ensureNpcGuildsNow(server);
                for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++)
                    com.nexshey.huntersociety.simulation.HunterSocietySimulation.tick(server);
                helper.assertTrue(data.isWorldAgeInitialized(), "Native world initialization completes before a physical faction encounter");
            }
            previousCountry = CountryServer.data(server);
            try {
                var countryField = CountryServer.class.getDeclaredField("ACTIVE"); countryField.setAccessible(true);
                countryCache = (Map<MinecraftServer, CountrySavedData>) countryField.get(null);
                var policyField = EvolutionPolicyServer.class.getDeclaredField("ACTIVE"); policyField.setAccessible(true);
                policyCache = (Map<MinecraftServer, EvolutionPolicyData>) policyField.get(null);
            } catch (ReflectiveOperationException failure) { throw new AssertionError("Pinned fixture ownership seam changed", failure); }
            countries = new CountryState(56, physical ? new CountryConfig(1, 65_536, 0) : new CountryConfig(2, 4096, 1));
            var capital = countries.country(0).cities().getFirst();
            origin = physical ? new BlockPos(capital.x(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, capital.x(), capital.z()), capital.z()) : helper.absolutePos(BlockPos.ZERO);
            homeCountry = physical ? countries.countryAt(origin.getX() + 2, origin.getZ() + 2) : 0;
            if (homeCountry < 0) throw new AssertionError("The loaded fixture must be inside its actual country");
            countryCache.put(server, new CountrySavedData(countries));
            hadPolicy = policyCache.containsKey(server); previousPolicy = policyCache.get(server);
            policyCache.put(server, new EvolutionPolicyData());
            carrier = (SocietyServicesCarrier) (Object) data;
            previous = carrier.hg$getServices(); quarantine = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            civic = SocietyServices.state(server).civic(); cycle = Math.max(0, data.getSimulationCycle());
            civic.ensureCountry(0); if (!physical) civic.ensureCountry(1);
            SocietyServices.state(server).life().settings(false, true);
            if (physical) {
                observer = TestHunters.awakened(helper); observer.observeNativePresences();
                observer.player.connection.teleport(origin.getX() + 2, origin.getY() + 2, origin.getZ() - 3, 0, 0);
                observer.player.setNoGravity(true);
            }
        }
        void enabled(boolean enabled) {
            var before = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(server.createCommandSourceStack(), before.policy().revision(), EvolutionPolicy.Feature.FACTIONS, enabled);
        }
        SocietyHunterProfile hunter(String name, long gold, boolean criminal) {
            UUID id = new UUID(0x484746414354494fL, hunters.size() + 1L);
            if (data.getHunterProfile(id) != null) throw new AssertionError("Fixture identity already belongs to an existing actor");
            var profile = new SocietyHunterProfile(id, null, name, "E", "Fighter");
            profile.level = 1; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 500;
            // The native reputation owner initializes a new dossier on its next
            // 200-tick pass. Complete that real one-time prerequisite before
            // applying these disclosed fixture motives; never spoof its flag.
            helper.assertTrue(com.nexshey.huntersociety.reputation.HunterReputationManager.ensureNpcDossier(profile)
                            && profile.societyDossierAssigned,
                    "The original native owner initializes this new fixture Hunter's dossier before controlled motives");
            profile.marketGold = gold; profile.combatFatigue = 0; profile.morality = criminal ? 10 : 90;
            profile.greed = criminal ? 90 : 20; profile.ambition = criminal ? 85 : 40;
            profile.discipline = 30; profile.bravery = 65; profile.loyalty = 50; profile.markIndependent();
            helper.assertTrue(!com.nexshey.huntersociety.reputation.HunterReputationManager.ensureNpcDossier(profile)
                            && profile.morality == (criminal ? 10 : 90) && profile.greed == (criminal ? 90 : 20)
                            && profile.ambition == (criminal ? 85 : 40) && profile.discipline == 30
                            && profile.bravery == 65 && profile.loyalty == 50,
                    "Later original dossier checks preserve the same established personality prerequisites");
            HunterProgressionRules.recalculatePower(profile); data.putHunterProfile(profile); hunters.add(profile);
            var city = countries.country(homeCountry).cities().getFirst();
            countries.enroll(id, false, "", physical ? origin.getX() + 2 : city.x(), physical ? origin.getZ() + 2 : city.z(), true, null, cycle);
            civic.observe(id, false, name, homeCountry, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            var life = SocietyServices.state(server).life();
            life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Existing ambition", false, 25, false, cycle, 0, 0);
            life.observe(id, cycle, 0, 0, true, false, homeCountry, LifeState.Routine.AVAILABLE);
            return profile;
        }
        HunterEntity body(SocietyHunterProfile profile, double x) {
            return body(profile, x, false);
        }
        HunterEntity body(SocietyHunterProfile profile, double x, boolean grounded) {
            double px = origin.getX() + x, pz = origin.getZ() + 2;
            int y = grounded ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.util.Mth.floor(px), net.minecraft.util.Mth.floor(pz)) : origin.getY() + 2;
            return bodyAt(profile, px, y, pz, grounded);
        }
        private HunterEntity bodyAt(SocietyHunterProfile profile, double px, double y, double pz, boolean grounded) {
            var entity = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            if (entity == null) throw new AssertionError("Pinned native Hunter entity is absent");
            entity.setPos(px, y, pz);
            entity.setNoGravity(!grounded); entity.setNoAi(false); entity.setPersistenceRequired();
            if (grounded) {
                BlockPos floor = entity.blockPosition().below();
                helper.assertTrue(!level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
                                && level.noCollision(entity, entity.getBoundingBox()),
                        "Moving native faction combat starts on real collision-supported ground with clear body space: " + entity.position());
            }
            profile.presenceAnchored = true; profile.presenceAmbient = false; profile.presenceGroupId = UUID.randomUUID();
            profile.presenceEntityId = entity.getUUID(); profile.presenceExpiresTick = 0;
            profile.presenceX = entity.getX(); profile.presenceY = entity.getY(); profile.presenceZ = entity.getZ();
            profile.presenceLastSeenTick = level.getGameTime();
            HunterPresenceManager.syncIdentity(profile, entity, level.getGameTime());
            entity.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
            if (!level.addFreshEntity(entity)) throw new AssertionError("Actual native body was not added");
            bodies.add(entity); return entity;
        }
        void prepareMeleeCorridor() {
            helper.assertTrue(physical && originalBlocks.isEmpty(), "Close-quarters preparation occurs once before native combat");
            // Two real floor blocks, one block wide, with ordinary collision
            // walls and a two-block-high ceiling. Eye-level windows retain the
            // external witnesses' actual line of sight. Nothing moves a body
            // or changes this geometry once the original encounter begins.
            for (int x = 1; x <= 4; x++) for (int z = 1; z <= 3; z++) for (int y = -1; y <= 2; y++) {
                BlockPos pos = origin.offset(x, y, z);
                helper.assertTrue(level.getBlockEntity(pos) == null, "Disposable corridor cannot replace an original block entity");
                originalBlocks.put(pos, level.getBlockState(pos));
                boolean interior = (x == 2 || x == 3) && z == 2;
                boolean solid = y == -1 || y == 2 || y == 0 && !interior;
                level.setBlockAndUpdate(pos, (solid ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState());
            }
        }
        HunterEntity corridorBody(SocietyHunterProfile profile, double x) {
            return bodyAt(profile, origin.getX() + x, origin.getY(), origin.getZ() + 2.5, true);
        }
        void assertMeleeCorridor(HunterEntity actor, HunterEntity target) {
            for (HunterEntity body : List.of(actor, target)) {
                var box = body.getBoundingBox();
                helper.assertTrue(!body.isNoAi() && !body.isNoGravity()
                                && box.minX >= origin.getX() + 2 - .00001 && box.maxX <= origin.getX() + 4 + .00001
                                && box.minY >= origin.getY() - .00001 && box.maxY <= origin.getY() + 2 + .00001
                                && box.minZ >= origin.getZ() + 2 - .00001 && box.maxZ <= origin.getZ() + 3 + .00001,
                        "Actual native body stays inside the supported close-quarters fixture without repositioning: " + body.position());
            }
            double nativeReach = 1.25 + actor.getBbWidth() * .5 + target.getBbWidth() * .5;
            helper.assertTrue(actor.distanceToSqr(target) <= nativeReach * nativeReach && actor.hasLineOfSight(target),
                    "Physical corridor retains ordinary native melee reach and sight: distance=" + actor.distanceTo(target));
        }
        UUID feud(SocietyHunterProfile actor, SocietyHunterProfile partner, SocietyHunterProfile target) {
            UUID cell = CivicState.derived(actor.hunterId, "fixture_existing_cell", cycle);
            var resident = countries.citizen(actor.hunterId);
            civic.underground().form(cell, resident.residence(), resident.city(), CivicCrimeState.Purpose.ROGUE,
                    List.of(actor.hunterId, partner.hunterId), cycle);
            SocietyServices.state(server).life().relationshipEvent(actor.hunterId, target.hunterId,
                    LifeState.Activity.BETRAYAL, cycle, "fixture_prior_betrayal", cycle);
            return cell;
        }
        GuildData guild(SocietyHunterProfile leader, List<SocietyHunterProfile> members) {
            var nativeGuilds = GuildSavedData.get(server.overworld());
            // Native guild creation rejects duplicate names. Both competing guilds
            // must be genuine and independently named, even in the same fixture.
            String name = "HG FE " + UUID.randomUUID().toString().substring(0, 8);
            var guild = nativeGuilds.createGuild(name, UUID.randomUUID(), leader.name);
            if (guild == null) throw new AssertionError("Native guild creation rejected fixture " + name + " for " + leader.name);
            guilds.add(guild);
            data.putProfile(new SocietyGuildProfile(guild.id, "hg_faction_test_" + guild.id, GuildStrategy.BALANCED, 1000, 90));
            countries.registerGuild(guild.id, homeCountry);
            for (var member : members) {
                member.joinGuild(guild.id, 0);
                guild.hunters.add(new GuildHunter(member.hunterId, member.name, member.rank, member.hunterClass));
            }
            return guild;
        }
        List<UUID> identities() { return hunters.stream().map(p -> p.hunterId).toList(); }
        void advance(long current) {
            civic.beginCycle(current, identities());
            CivicService.advance(server, data, civic, current, 64);
        }
        void completeCurrentCivicObservation() {
            finishCivicPass();
            long currentCycle = data.getSimulationCycle();
            if (civic.completedCycle() < currentCycle) {
                helper.assertTrue(civic.beginCycle(currentCycle, identities()),
                        "The fixture starts the actual current native civic observation");
                finishCivicPass();
            }
            helper.assertTrue(currentCycle == cycle && civic.completedCycle() == currentCycle && civic.pendingCount() == 0,
                    "The original bounded civic observer completes only the actual native cycle before the encounter");
        }
        private void finishCivicPass() {
            for (int windows = 0; civic.workCycle() >= 0 && windows <= CivicState.MAX_PEOPLE / 64; windows++) {
                int pending = civic.pendingCount();
                CivicService.advance(server, data, civic, civic.workCycle(), 64);
                helper.assertTrue(civic.workCycle() < 0 || civic.pendingCount() < pending,
                        "Every native civic observation window must make actual progress");
            }
            helper.assertTrue(civic.workCycle() < 0,
                    "The existing bounded native civic pass finishes within its original population limit");
        }
        @Override public void close() {
            if (closed) return; closed = true;
            NativeFactionConflicts.clear(server);
            if (damageObserver != null) NeoForge.EVENT_BUS.unregister(damageObserver);
            if (deathObserver != null) NeoForge.EVENT_BUS.unregister(deathObserver);
            for (var body : bodies) {
                com.huntersandgates.power.PowerCombat.clear(body);
                com.huntersandgates.platform.PowerRuntime.clear(body); body.discard();
            }
            originalBlocks.forEach((pos, state) -> level.setBlockAndUpdate(pos, state));
            originalBlocks.clear();
            if (observer != null) observer.close();
            for (var profile : hunters) data.allHunterProfiles().remove(profile);
            var nativeGuilds = GuildSavedData.get(server.overworld());
            for (var guild : guilds) { data.removeProfile(guild.id); nativeGuilds.deleteGuild(guild.id); }
            nativeGuilds.markDirty();
            carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(quarantine); data.setDirty();
            countryCache.put(server, previousCountry);
            if (hadPolicy) policyCache.put(server, previousPolicy); else policyCache.remove(server);
        }
    }
}
