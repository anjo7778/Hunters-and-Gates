package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/** Real managed NPCs with native target AI, resources and transformed decision calls. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCombatGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeDecisionCastsWithoutPlayerManaAndChargesFatigueOnce(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow())) {
            HunterEntity hunter = fixture.hunter();
            focusClassChoices(hunter,java.util.Set.of("fire_1"),Map.of());
            var capability = hunter.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            helper.assertTrue(capability == null || capability.isEmpty(),
                    "The fixture is a native NPC without manufactured player mana");
            long xp = fixture.profile().xp;
            long skills = fixture.profile().combatSkillsUsed;
            long now = helper.getLevel().getGameTime();
            var nativeSupportCooldowns = holdNativeSupportForOffensiveFixture(fixture, now + 40);
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, now - 20);

            // This invokes the real transformed native method, not our custom decision callback.
            HunterCombatAIManager.tickEntity(hunter);
            List<PowerConstructEntity> constructs = constructs(hunter);
            helper.assertTrue(constructs.size() == 1 && constructs.stream()
                            .allMatch(construct -> construct.kind() == PowerConstructEntity.SPELL
                                    &&construct.sourceAbility().equals("fire_1")),
                    "The native decision seam launches the Mage's actual Cinder Lance; constructs="+constructs.stream().map(e->e.sourceAbility()+":"+e.kind()).toList()
                            +", initialized="+hunter.getPersistentData().getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                            +", fatigue="+hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE)
                            +", nativeReady="+hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                            +", lastDecision="+hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_LAST_DECISION)
                            +", lastSkill="+hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                            +", target="+hunter.getTarget()+", desired="+fixture.target().getUUID()
                            +", eligible="+NativeSocietyPowerBridge.eligible(hunter)+", admitted="+PowerCombat.canUseAbility(hunter,"fire_1")
                            +", state="+NativePowerStorage.state(hunter));
            var state = NativePowerStorage.state(hunter).orElseThrow();
            int fatigue = hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            helper.assertTrue(fatigue > 0 && fixture.profile().combatFatigue == fatigue
                            && fixture.profile().combatSkillsUsed == skills + 1
                            && fixture.profile().xp == xp,
                    "A completed cast spends native fatigue once without granting mastery XP");
            helper.assertTrue(nativeSupportCooldowns.entrySet().stream().allMatch(entry ->
                            hunter.getPersistentData().getLong(entry.getKey()) == entry.getValue()),
                    "The offensive cast preserves every declared native support cooldown");
            helper.assertTrue(!state.ready("fire_1", now)
                            && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > now,
                    "Custom and native decisions share global pacing and the character stores the ability deadline");
            helper.assertTrue(!PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("fire_1"))
                            && state.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fixture.profile().combatFatigue == fatigue,
                    "A duplicate cast cannot repeat its effects or resource payment");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void failedClassRangeAndExhaustionChecksDoNotCharge(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow())) {
            var hunter = fixture.hunter();
            var state = NativePowerStorage.state(hunter).orElseThrow();
            var bone = PowerCatalog.get().abilities().get("fire_1");
            helper.assertTrue(!PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("poison_1")),
                    "The runtime cannot cast an Assassin technique from a Mage class");
            var location = fixture.target().position();
            fixture.target().setPos(location.add(100, 0, 0));
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "Out-of-range attacks are not useful casts");
            fixture.target().setPos(location);
            hunter.getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE, 100);
            fixture.profile().combatFatigue = 100;
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "Exhausted hunters cannot spend nonexistent fatigue capacity");
            helper.assertTrue(state.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && constructs(hunter).isEmpty() && fixture.profile().combatSkillsUsed == 0
                            && fixture.profile().combatFatigue == 100,
                    "Rejected attempts leave cast deadlines, native counters and resources unchanged");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeNeutralityProtectsPlayersHuntersAndPassiveBystanders(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow());
             var player = TestHunters.unawakened(helper)) {
            var hunter = fixture.hunter();
            var other = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            var sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(other != null && sheep != null, "Native hunter and passive fixtures exist");
            helper.assertTrue(!NativeSocietyPowerBridge.validTarget(hunter, player.player)
                            && !NativeSocietyPowerBridge.validTarget(hunter, other)
                            && !NativeSocietyPowerBridge.validTarget(hunter, sheep)
                            && NativeSocietyPowerBridge.validTarget(hunter, fixture.target()),
                    "All effect targets obey native society hostility, not only vanilla scoreboard allies");
            hunter.setLastHurtByMob(player.player);
            helper.assertTrue(NativeSocietyPowerBridge.validTarget(hunter, player.player),
                    "Native self-defense can authorize an actual player aggressor");
            hunter.getPersistentData().putUUID("hs_support_owner", player.player.getUUID());
            helper.assertTrue(!NativeSocietyPowerBridge.validTarget(hunter, player.player),
                    "The native paid-support friendly-fire rule also protects non-damage effects");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void inactiveStagingAndNoAiHuntersCannotCast(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow())) {
            var hunter = fixture.hunter();
            var bone = PowerCatalog.get().abilities().get("fire_1");
            var state = NativePowerStorage.state(hunter).orElseThrow();
            for (HunterLifeStatus status : new HunterLifeStatus[]{
                    HunterLifeStatus.INJURED, HunterLifeStatus.RETIRED, HunterLifeStatus.DEAD}) {
                fixture.profile().status = status;
                helper.assertTrue(!NativeSocietyPowerBridge.eligible(hunter) && !PowerEngine.castNpc(hunter, bone),
                        "An inactive native character cannot use a custom ability");
            }
            fixture.profile().status = HunterLifeStatus.ACTIVE;
            fixture.profile().retirementRequested = true;
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "A retiring hunter cannot cast");
            fixture.profile().retirementRequested = false;
            fixture.profile().operationalState = HunterOperationalState.RECOVERING;
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "Recovering hunters cannot cast");
            fixture.profile().operationalState = HunterOperationalState.IDLE;
            hunter.setNoAi(true);
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "NoAI is respected");
            hunter.setNoAi(false);
            hunter.getPersistentData().putBoolean("hs_gate_staging_helper", true);
            helper.assertTrue(!PowerEngine.castNpc(hunter, bone), "Gate staging previews cannot cast");
            helper.assertTrue(state.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fixture.profile().combatFatigue == 0 && constructs(hunter).isEmpty(),
                    "All excluded states preserve resources and pending deadlines");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void selectionDoesNotStarveUnusedClassProjectileBehindARecentAbility(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow())) {
            var hunter = fixture.hunter();
            long now = helper.getLevel().getServer().overworld().getGameTime();
            fixture.profile().level = 41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            // Both real Mage projectiles are ready; only Cinder Lance was used before.
            focusClassChoices(hunter,java.util.Set.of("fire_1","ice_1"),Map.of("fire_1",now));
            hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL, "native_skill");
            helper.assertTrue(NativeSocietyPowerBridge.tickCombat(hunter), "An available ranged class action is selected");
            helper.assertTrue(constructs(hunter).size() == 1
                            && constructs(hunter).getFirst().kind() == PowerConstructEntity.SPELL
                            &&constructs(hunter).getFirst().sourceAbility().equals("ice_1"),
                    "The least recently used eligible class projectile wins over the previously used ready one");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tacticalClassSelectionPrefersAnAreaAgainstARealHostileCluster(GameTestHelper helper){
        try(var f=fixture(helper,PowerFamily.fromId("fire").orElseThrow())){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.data();
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                services.autonomousTactics(true);
                var hunter=f.hunter();f.profile().level=41;NativeSocietyPowerBridge.observeMastery(f.profile());
                long now=helper.getLevel().getServer().overworld().getGameTime();
                focusClassChoices(hunter,java.util.Set.of("fire_1","fire_2"),Map.of("fire_2",now));
                hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL,"native_skill");
                var second=EntityType.HUSK.create(helper.getLevel());
                helper.assertTrue(second!=null,"A second actual hostile exists for tactical cluster observation");
                second.setPos(f.target().position().add(1,0,0));second.setNoAi(true);second.setNoGravity(true);
                helper.assertTrue(helper.getLevel().addFreshEntity(second),"The second hostile joins the same native world");
                long used=f.profile().combatSkillsUsed,xp=f.profile().xp;
                try{
                    helper.assertTrue(NativeSocietyPowerBridge.tickCombat(hunter)
                                    &&PowerRuntime.activeTechniques(hunter,PowerCatalog.Operator.DOMAIN).contains("fire_2")
                                    &&constructs(hunter).isEmpty(),
                            "Actual hostile-cluster utility selects the Mage area despite its newer last-use timestamp");
                    helper.assertTrue(f.profile().combatSkillsUsed==used+1&&f.profile().xp==xp
                                    &&f.profile().combatFatigue>0
                                    &&f.profile().combatFatigue==hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE),
                            "The original native action transaction still owns a single positive resource commit");
                }finally{second.discard();}
            }finally{owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void kineticRequiresAConfirmedNativeGuardSource(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.KINETIC)) {
            var state = NativePowerStorage.state(fixture.hunter()).orElseThrow();
            helper.assertTrue(!PowerEngine.castNpc(fixture.hunter(),
                            PowerCatalog.get().abilities().get("kinetic_release")),
                    "Generic fatigue, evasion or passive armor cannot manufacture guard energy");
            helper.assertTrue(state.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            && fixture.profile().combatFatigue == 0,
                    "A Kinetic release without earned guard charge spends no native resource");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_tracking_loss", timeoutTicks = 60)
    public static void nativeTrackingLossRevokesCombatWithoutMutatingSectionIteration(GameTestHelper helper) {
        trackingLoss(helper, false);
    }

    @GameTest(template = "empty", batch = "huntersgates_tracking_reentry", timeoutTicks = 60)
    public static void nativeTrackingCleanupCannotInvalidateANewerActorSession(GameTestHelper helper) {
        trackingLoss(helper, true);
    }

    private static void trackingLoss(GameTestHelper helper, boolean replaceSession) {
        Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow());
        var hunter = fixture.hunter();
        var chunk = new net.minecraft.world.level.ChunkPos(hunter.blockPosition());
        try {
            helper.assertTrue(PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("fire_1")),
                    "An actual paid native cast owns temporary combat bodies before tracking loss");
            var bodies = List.copyOf(constructs(hunter));
            // A lifecycle-only fixture: keep the actually paid children inside their owner's
            // native section, without simulating any hit, deadline or progression outcome.
            bodies.forEach(body -> body.setPos(hunter.position()));
            helper.assertTrue(!bodies.isEmpty() && bodies.stream().allMatch(body ->
                            net.minecraft.core.SectionPos.of(body.blockPosition()).equals(net.minecraft.core.SectionPos.of(hunter.blockPosition()))),
                    "The real cast and its children occupy the native section being hidden");
            var session = PowerCombat.castSession(hunter);
            var sections = ((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)
                    (Object) helper.getLevel()).hg$entitySections();
            helper.assertTrue(PowerCombat.isCurrentSession(hunter, session)
                            && helper.getLevel().getEntity(hunter.getUUID()) == hunter
                            && bodies.stream().allMatch(body -> helper.getLevel().getEntity(body.getUUID()) == body),
                    "The owner, paid session and child bodies are all genuinely tracked before hiding");
            RuntimeException primary = null;
            try {
                sections.updateChunkStatus(chunk, net.minecraft.world.level.entity.Visibility.HIDDEN);
                helper.assertTrue(!PowerCombat.isCurrentSession(hunter, session)
                                && !PowerCombat.eligible(hunter, PowerFamily.fromId("fire").orElseThrow()),
                        "Tracking loss invalidates the old session and admission before returning");
                helper.assertTrue(bodies.stream().noneMatch(net.minecraft.world.entity.Entity::isRemoved),
                        "World removals wait until the native section iteration has returned");
                helper.assertTrue(!fixture.target().isRemoved(),
                        "Unrelated native entities survive tracking loss");
            } catch (RuntimeException failure) {
                primary = failure;
                throw failure;
            } finally {
                try {
                    sections.updateChunkStatus(chunk, net.minecraft.world.level.entity.Visibility.TICKING);
                } catch (RuntimeException restoration) {
                    if (primary != null) primary.addSuppressed(restoration);
                    else throw restoration;
                }
            }
            var before = NativePowerStorage.state(hunter).orElseThrow();
            int fatigue = hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            helper.assertTrue(!PowerCombat.eligible(hunter, PowerFamily.fromId("fire").orElseThrow())
                            && !PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("fire_1"))
                            && before.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fatigue == hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE),
                    "Immediate native re-tracking cannot revive admission or spend resources before cleanup");
            UUID newerSession;
            if(replaceSession) {
                PowerCombat.clear(hunter);
                newerSession = PowerCombat.castSession(hunter);
            } else newerSession = null;
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertTrue(bodies.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved)
                                    && !PowerCombat.isCurrentSession(hunter, session),
                            "The next native server tick retires the exact old combat bodies and session");
                    helper.assertTrue(!hunter.isRemoved() && !fixture.target().isRemoved(),
                            "Ordinary native bodies are preserved by deferred owned-body cleanup");
                    if(newerSession != null) {
                        helper.assertTrue(PowerCombat.isCurrentSession(hunter, newerSession),
                                "An independently created newer session is not cleared by stale retirement");
                        repeatedTrackingLossBeforeDrain(helper,fixture);
                    } else {
                        fixture.close();
                        helper.succeed();
                    }
                } catch (RuntimeException | Error failure) {
                    fixture.close();
                    throw failure;
                }
            });
        } catch (Exception | Error failure) {
            fixture.close();
            throw failure;
        }
    }

    private static void repeatedTrackingLossBeforeDrain(GameTestHelper helper,Fixture fixture) {
        var hunter=fixture.hunter();
        var chunk=new net.minecraft.world.level.ChunkPos(hunter.blockPosition());
        var sections=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)
                (Object)helper.getLevel()).hg$entitySections();
        var before=NativePowerStorage.state(hunter).orElseThrow();
        int fatigue=hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
        // Both real demotions occur in this same server callback, before the
        // shared Post queue can drain its first per-actor COMBAT callback.
        try {
            sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
        } finally {
            sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);
        }
        PowerCombat.clear(hunter);
        UUID secondSession=PowerCombat.castSession(hunter);
        try {
            sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
        } finally {
            sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);
        }
        helper.assertTrue(com.huntersandgates.platform.EntityDepartureCleanup.pending(hunter)
                        &&!PowerCombat.isCurrentSession(hunter,secondSession)
                        &&!PowerCombat.eligible(hunter,PowerFamily.fromId("fire").orElseThrow())
                        &&!PowerEngine.castNpc(hunter,PowerCatalog.get().abilities().get("fire_1"))
                        &&before.equals(NativePowerStorage.state(hunter).orElseThrow())
                        &&fatigue==hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE),
                "A second real departure revokes the replacement State without admitting a cast or resource change");
        // Read the first real Post drain before another EntityTick can repair a
        // stranded retiring State through refreshNpc. The observer never clears
        // combat state, creates a session, or throws a test assertion from the bus.
        class DrainObservation implements java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post> {
            boolean observed,retired,closed;
            @Override public void accept(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
                if(closed||event.getServer()!=helper.getLevel().getServer()||observed)return;
                observed=true;
                retired=!com.huntersandgates.platform.EntityDepartureCleanup.pending(hunter)
                        &&!PowerCombat.isCurrentSession(hunter,secondSession)&&PowerCombat.eligible(hunter,PowerFamily.fromId("fire").orElseThrow());
                close();
            }
            void close(){if(!closed){closed=true;net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(this);}}
        }
        var observation=new DrainObservation();
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo test) {}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo test,net.minecraft.gametest.framework.GameTestRunner runner){observation.close();}
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo test,net.minecraft.gametest.framework.GameTestRunner runner){observation.close();}
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo oldTest,net.minecraft.gametest.framework.GameTestInfo newTest,net.minecraft.gametest.framework.GameTestRunner runner){observation.close();}
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH,false,
                net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,observation);
        helper.runAfterDelay(2,()->{
            try {
                helper.assertTrue(observation.observed&&observation.retired,
                        "The first shared Post drain itself retires the marked replacement before any later NPC tick cleanup");
                UUID admitted=PowerCombat.castSession(hunter);
                helper.assertTrue(!com.huntersandgates.platform.EntityDepartureCleanup.pending(hunter)
                                &&!admitted.equals(secondSession)&&PowerCombat.isCurrentSession(hunter,admitted)
                                &&PowerCombat.eligible(hunter,PowerFamily.fromId("fire").orElseThrow()),
                        "Coalesced real departures retire the marked replacement State instead of stranding its retirement flag");
                helper.assertTrue(!hunter.isRemoved()&&!fixture.target().isRemoved(),
                        "Repeated owned-state retirement preserves both ordinary native bodies");
            } finally {
                observation.close();
                fixture.close();
            }
            helper.succeed();
        });
    }

    static List<PowerConstructEntity> constructs(HunterEntity hunter) {
        return hunter.level().getEntitiesOfClass(PowerConstructEntity.class,
                hunter.getBoundingBox().inflate(64), construct -> construct.ownedBy(hunter));
    }

    /** Explicit native deadline setup isolates decision ordering; every selected cast still pays normally. */
    private static void focusClassChoices(HunterEntity hunter,java.util.Set<String> choices,Map<String,Long> history){
        var state=NativePowerStorage.state(hunter).orElseThrow();
        var ready=new java.util.LinkedHashMap<>(state.readyAt());ready.putAll(history);
        long heldUntil=hunter.getServer().overworld().getGameTime()+72_000;
        for(var ability:com.huntersandgates.classes.HunterClassAccess.skills(hunter))
            if(!choices.contains(ability.id()))ready.put(ability.id(),heldUntil);
        NativePowerStorage.setState(hunter,new NativePowerState(state.hunterId(),state.familyId(),state.globalReadyAt(),
                ready,state.earnedMastery(),state.portfolio()));
    }

    /** Declare an offensive/unused native window, as in the original Kinetic fixture.
     * A random native Mage specialization can legitimately choose Magical Eye (BUFF)
     * before our offense. Its original owner must retain that priority in gameplay.
     * Only this case's existing native support deadlines are held for its 40 ticks;
     * the real decision method still chooses, casts and pays for the offensive action. */
    private static Map<String, Long> holdNativeSupportForOffensiveFixture(Fixture fixture, long deadline) {
        var held = new java.util.LinkedHashMap<String, Long>();
        for (var skill : HunterSkillLibrary.skillsFor(fixture.profile())) {
            switch (skill.kind()) {
                case HEAL, GROUP_HEAL, DEFENSE, TAUNT, BUFF, STEALTH, ESCAPE -> {
                    // Pinned HunterCombatAIManager.cooldownKey; native chooseAction reads this owner.
                    String key = "hs_ai_cd_" + skill.name().toLowerCase(java.util.Locale.ROOT)
                            .replaceAll("[^a-z0-9]+", "_");
                    fixture.hunter().getPersistentData().putLong(key, deadline);
                    held.put(key, deadline);
                }
                default -> { }
            }
        }
        return Map.copyOf(held);
    }

    static Fixture fixture(GameTestHelper helper, PowerFamily family) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native initialization completes before character enrollment");
        NativeSocietyGrowthBridge.start(server);
        String nativeClass=java.util.Arrays.stream(com.huntersandgates.classes.HunterRole.values())
                .filter(role->role.skills().stream().map(id->PowerCatalog.get().abilities().get(id))
                        .anyMatch(a->a.family().equals(family.id())))
                .map(role->role==com.huntersandgates.classes.HunterRole.TANKER?"Tanker":role.displayName())
                .findFirst().orElse("Fighter");
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG combat fixture", "E", nativeClass);
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        var target = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(hunter != null && target != null, "Native combat fixture entities can be created");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + 2.5, origin.getY() + 2, origin.getZ() + 1.5);
        hunter.setNoGravity(true);
        hunter.setNoAi(false);
        profile.presenceAnchored=true;
        profile.presenceEntityId=hunter.getUUID();
        profile.presenceX=hunter.getX();profile.presenceY=hunter.getY();profile.presenceZ=hunter.getZ();
        profile.presenceLastSeenTick=helper.getLevel().getGameTime();
        HunterPresenceManager.syncIdentity(profile, hunter, helper.getLevel().getGameTime());
        helper.assertTrue(!hunter.getPersistentData().contains("huntersgates_family_v1"),
                "A fresh native class fixture does not create an independent superhero-family selection");
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "Native hunter enters the real test level");
        target.setPos(origin.getX() + 2.5, origin.getY() + 2, origin.getZ() + 5.5);
        target.setNoGravity(true);
        target.setNoAi(true);
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "Hostile target enters the real test level");
        hunter.setTarget(target);
        NativePowerStorage.ensure(hunter);
        com.huntersandgates.society.SocietyPowerAccess.portfolio(hunter);
        // Native presence maintenance requires a real nearby logged-in observer.
        // Without one, a scheduled presence sweep can remove this hunter during
        // a delayed assertion; its phase differs between fresh CI and local worlds.
        var observer=TestHunters.awakened(helper);
        observer.observeNativePresences();
        observer.player.connection.teleport(hunter.getX(),hunter.getY(),hunter.getZ()-3,0,0);
        observer.player.setNoGravity(true);
        return new Fixture(data, profile, hunter, target, observer);
    }

    record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile,
                   HunterEntity hunter, Husk target, TestHunters observer) implements AutoCloseable {
        @Override public void close() {
            // This record owns the disposable saved profile and its native claim.
            // Release before removing the exact native presence used to resolve it.
            NativeSocietyMonarchFixtures.release(hunter);
            observer.close();
            PowerCombat.clear(hunter);
            PowerRuntime.clear(hunter);
            hunter.discard();
            target.discard();
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
