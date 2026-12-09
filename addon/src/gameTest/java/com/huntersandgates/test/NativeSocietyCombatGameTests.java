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
    @GameTest(template="formation_arena",timeoutTicks=40)
    public static void redundantTauntReservationPreservesThreatAndWoundedTankSupport(GameTestHelper helper){
        try(var fixture=fixture(helper,PowerFamily.SANS)){
            var hunter=fixture.hunter();var enemy=fixture.target();hunter.setHealth(hunter.getMaxHealth());
            enemy.setTarget(hunter);
            hunter.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
            helper.assertTrue(NativeSocietyPowerBridge.nativeTauntProtectsParty(hunter),
                    "A tank without the native protective effect keeps its taunt support priority");
            hunter.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,200,0));
            helper.assertTrue(!NativeSocietyPowerBridge.nativeTauntProtectsParty(hunter),
                    "A healthy tank already holding its only active threat may reserve its next paid action");
            enemy.setTarget(fixture.observer().player);
            helper.assertTrue(NativeSocietyPowerBridge.nativeTauntProtectsParty(hunter),
                    "A native threat aimed away from the tank retains taunt priority");
            enemy.setTarget(hunter);hunter.setHealth(hunter.getMaxHealth()*.5f);
            helper.assertTrue(NativeSocietyPowerBridge.nativeTauntProtectsParty(hunter),
                    "A wounded tank retains its native support priority");
            hunter.setHealth(hunter.getMaxHealth());enemy.setTarget(null);
            helper.assertTrue(NativeSocietyPowerBridge.nativeTauntProtectsParty(hunter),
                    "Unknown native threat intent keeps the original taunt decision");
        }
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeDecisionCastsWithoutPlayerManaAndChargesFatigueOnce(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            HunterEntity hunter = fixture.hunter();
            var capability = hunter.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            helper.assertTrue(capability == null || capability.isEmpty(),
                    "The fixture is a native NPC without manufactured player mana");
            long xp = fixture.profile().xp;
            long skills = fixture.profile().combatSkillsUsed;
            long now = helper.getLevel().getGameTime();
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, now - 20);

            // This invokes the real transformed native method, not our custom decision callback.
            HunterCombatAIManager.tickEntity(hunter);
            List<PowerConstructEntity> constructs = constructs(hunter);
            helper.assertTrue(constructs.size() == 3 && constructs.stream()
                            .allMatch(construct -> construct.kind() == PowerConstructEntity.BONE),
                    "The native decision seam launches the assigned family's Bone Barrage");
            var state = NativePowerStorage.state(hunter).orElseThrow();
            int fatigue = hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            helper.assertTrue(fatigue > 0 && fixture.profile().combatFatigue == fatigue
                            && fixture.profile().combatSkillsUsed == skills + 1
                            && fixture.profile().xp == xp,
                    "A completed cast spends native fatigue once without granting mastery XP");
            helper.assertTrue(!state.ready("bone_barrage", now)
                            && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > now,
                    "Custom and native decisions share global pacing and the character stores the ability deadline");
            helper.assertTrue(!PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("bone_barrage"))
                            && state.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fixture.profile().combatFatigue == fatigue,
                    "A duplicate cast cannot repeat its effects or resource payment");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void failedFamilyRangeAndExhaustionChecksDoNotCharge(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            var hunter = fixture.hunter();
            var state = NativePowerStorage.state(hunter).orElseThrow();
            var bone = PowerCatalog.get().abilities().get("bone_barrage");
            helper.assertTrue(!PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("arc_lightning")),
                    "The runtime cannot cast an ability from another family");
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
        try (Fixture fixture = fixture(helper, PowerFamily.SANS);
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
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            var hunter = fixture.hunter();
            var bone = PowerCatalog.get().abilities().get("bone_barrage");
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
    public static void nativeSkillsRespectAuthenticatedAlliedSummons(GameTestHelper helper) throws Exception {
        try (var owner = new ManagedFamilyFixture(helper, PowerFamily.fromId("poison").orElseThrow());
             var ally = fixture(helper, PowerFamily.SANS);
             var enemy = fixture(helper, PowerFamily.SANS)) {
            var ability = PowerCatalog.get().abilities().get(com.huntersandgates.monarch.MonarchTechniques.PLAGUE_BROOD);
            helper.assertTrue(owner.prepareForAbility(ability) && PowerEngine.castNpc(owner.hunter, ability),
                    "A genuine native payment admits the original managed Brood bodies");
            var bodies = PowerRuntime.liveOwnedSummons(owner.hunter);
            helper.assertTrue(!bodies.isEmpty(), "The paid Brood has a live authenticated runtime body");
            var body = bodies.getFirst();
            UUID group = UUID.randomUUID();
            ((SocietyHunterProfile) owner.profile).presenceGroupId = group;
            ally.profile().presenceGroupId = group;
            enemy.profile().presenceGroupId = UUID.randomUUID();
            helper.assertTrue(NativeSocietyPowerBridge.allied(ally.hunter(), owner.hunter)
                            && !NativeSocietyPowerBridge.allied(enemy.hunter(), owner.hunter),
                    "Native group membership distinguishes a real ally from an unrelated Hunter");
            var damage = HunterCombatAIManager.class.getDeclaredMethod("dealDamage", HunterEntity.class,
                    net.minecraft.world.entity.LivingEntity.class, SocietyHunterProfile.class,
                    com.nexshey.huntersociety.combat.HunterSkillLibrary.Skill.class, double.class);
            damage.setAccessible(true);
            var skill = com.nexshey.huntersociety.combat.HunterSkillLibrary.skillsFor(ally.profile()).stream()
                    .filter(s -> switch (s.kind()) {
                        case STRIKE, HEAVY_STRIKE, DASH_STRIKE, RANGED, AOE, CONTROL, ULTIMATE -> true;
                        default -> false;
                    }).findFirst().orElseThrow();
            float health = body.getHealth();
            var purity = Class.forName("fr.saruki.slrdungeons.dungeon.DungeonPurityHandler")
                    .getDeclaredMethod("trespasser", net.minecraft.world.entity.monster.Monster.class);
            purity.setAccessible(true);
            helper.assertTrue(PowerRuntime.isLiveOwnedSummon(body) && Boolean.FALSE.equals(purity.invoke(null,body)),
                    "The real dungeon purity predicate retains the authenticated paid Brood body");
            helper.assertTrue(!com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(ally.hunter(), body),
                    "Native targeting excludes a real allied paid summon");
            damage.invoke(null, ally.hunter(), body, ally.profile(), skill, 1.0);
            helper.assertTrue(body.isAlive() && body.getHealth() == health,
                    "The original transformed native damage boundary preserves its ally's summon");
            var forged = helper.spawnWithNoFreeWill(EntityType.CAVE_SPIDER, new BlockPos(5, 2, 5));
            try {
                forged.getPersistentData().merge(body.getPersistentData().copy());
                helper.assertTrue(!PowerRuntime.isLiveOwnedSummon(forged) && Boolean.TRUE.equals(purity.invoke(null,forged)),
                        "The original purity policy still removes a vanilla intruder with copied summon tags");
                helper.assertTrue(!NativeSocietyPowerBridge.alliedOwnedSummon(ally.hunter(), forged)
                                && com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(ally.hunter(), forged),
                        "Copied tags cannot manufacture ownership or native friendly-fire protection");
                float before = forged.getHealth();
                damage.invoke(null, ally.hunter(), forged, ally.profile(), skill, 1.0);
                helper.assertTrue(forged.isRemoved() || forged.getHealth() < before,
                        "The same real native damage method still harms the unauthenticated hostile control");
            } finally { forged.discard(); }
            helper.assertTrue(com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(enemy.hunter(), body),
                    "An enemy Hunter retains native hostility to the paid summon");
            damage.invoke(null, enemy.hunter(), body, enemy.profile(), skill, 1.0);
            helper.assertTrue(body.isRemoved() || body.getHealth() < health,
                    "Authenticated ownership does not prevent enemy damage");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void ordinaryCustomActionsStillYieldToNativeSkills(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            var hunter = fixture.hunter();
            long now = helper.getLevel().getServer().overworld().getGameTime();
            var original = NativePowerStorage.state(hunter).orElseThrow();
            // Isolate the extra alternation turn after the real global gate
            // has opened. This actor has no Authority trial or trial preference.
            var ready = new NativePowerState(original.hunterId(), original.familyId(), now,
                    Map.of(), original.earnedMastery(), original.portfolio());
            NativePowerStorage.setState(hunter, ready);
            hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
            hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL, "huntersgates:bone_barrage");
            long used = fixture.profile().combatSkillsUsed;
            int fatigue = fixture.profile().combatFatigue;
            helper.assertTrue(ready.ready("bone_barrage", now)
                            && com.huntersandgates.monarch.MonarchAuthorityTrials.npcCastPlan(hunter).preferredAbility().isEmpty(),
                    "The ordinary fixture is otherwise ready and has no active paid trial objective");
            helper.assertTrue(!NativeSocietyPowerBridge.tickCombat(hunter)
                            && ready.equals(NativePowerStorage.state(hunter).orElseThrow())
                            && fixture.profile().combatFatigue == fatigue
                            && fixture.profile().combatSkillsUsed == used && constructs(hunter).isEmpty(),
                    "Ordinary ready custom abilities still yield without effects or resource changes");
            hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL, "native_skill");
            helper.assertTrue(NativeSocietyPowerBridge.tickCombat(hunter)
                            && fixture.profile().combatSkillsUsed == used + 1
                            && fixture.profile().combatFatigue > fatigue && constructs(hunter).size() == 3,
                    "After a native turn, the same ordinary planner pays and executes its available custom action");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void selectionDoesNotStarveBeamBehindTheFirstCheapAbility(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            var hunter = fixture.hunter();
            long now = helper.getLevel().getServer().overworld().getGameTime();
            fixture.profile().level = 41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            // A previous, now-ready barrage has been used; the beam has not.
            NativePowerStorage.setState(hunter, new NativePowerState(
                    fixture.profile().hunterId, "sans", 0, Map.of("bone_barrage", now),
                    NativePowerStorage.state(hunter).orElseThrow().earnedMastery(),
                    NativePowerStorage.state(hunter).orElseThrow().portfolio()));
            hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL, "native_skill");
            helper.assertTrue(NativeSocietyPowerBridge.tickCombat(hunter), "An available ranged family action is selected");
            helper.assertTrue(constructs(hunter).size() == 1
                            && constructs(hunter).getFirst().kind() == PowerConstructEntity.BLASTER,
                    "The least recently used eligible ability can select the beam ahead of another cheap barrage");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tacticalPowerSelectionConservesNativeFatigueAgainstWoundedEnemy(GameTestHelper helper){
        try(var f=fixture(helper,PowerFamily.SANS)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.data();
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                services.autonomousTactics(true);
                var hunter=f.hunter();f.profile().level=41;NativeSocietyPowerBridge.observeMastery(f.profile());
                long now=helper.getLevel().getServer().overworld().getGameTime();
                NativePowerStorage.setState(hunter,new NativePowerState(f.profile().hunterId,"sans",0,Map.of("bone_barrage",now),
                        NativePowerStorage.state(hunter).orElseThrow().earnedMastery(),
                        NativePowerStorage.state(hunter).orElseThrow().portfolio()));
                hunter.getPersistentData().putString(HunterCombatAIManager.TAG_LAST_SKILL,"native_skill");
                f.target().setHealth(1);
                long used=f.profile().combatSkillsUsed,xp=f.profile().xp;
                helper.assertTrue(NativeSocietyPowerBridge.tickCombat(hunter)
                                &&constructs(hunter).size()==3
                                &&constructs(hunter).stream().allMatch(c->c.kind()==PowerConstructEntity.BONE),
                        "Actual contextual choice conserves fatigue on a nearly defeated enemy instead of preferring a major beam");
                helper.assertTrue(f.profile().combatSkillsUsed==used+1&&f.profile().xp==xp
                                &&f.profile().combatFatigue==hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE),
                        "The original native action transaction still owns a single resource commit");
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
        Fixture fixture = fixture(helper, PowerFamily.SANS);
        var hunter = fixture.hunter();
        var chunk = new net.minecraft.world.level.ChunkPos(hunter.blockPosition());
        try {
            helper.assertTrue(PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("bone_barrage")),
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
                                && !PowerCombat.eligible(hunter, PowerFamily.SANS),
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
            helper.assertTrue(!PowerCombat.eligible(hunter, PowerFamily.SANS)
                            && !PowerEngine.castNpc(hunter, PowerCatalog.get().abilities().get("bone_barrage"))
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
                        &&!PowerCombat.eligible(hunter,PowerFamily.SANS)
                        &&!PowerEngine.castNpc(hunter,PowerCatalog.get().abilities().get("bone_barrage"))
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
                        &&!PowerCombat.isCurrentSession(hunter,secondSession)&&PowerCombat.eligible(hunter,PowerFamily.SANS);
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
                                &&PowerCombat.eligible(hunter,PowerFamily.SANS),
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

    static Fixture fixture(GameTestHelper helper, PowerFamily family) {
        return fixture(helper,family,"E");
    }
    static Fixture fixture(GameTestHelper helper, PowerFamily family,String nativeRank) {
        return fixture(helper,family,nativeRank,"Fighter");
    }
    static Fixture fixture(GameTestHelper helper, PowerFamily family,String nativeRank,String nativeRole) {
        return fixture(helper,family,nativeRank,nativeRole,UUID.randomUUID());
    }
    static Fixture fixture(GameTestHelper helper, PowerFamily family,String nativeRank,String nativeRole,UUID characterId) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native initialization completes before character enrollment");
        NativeSocietyGrowthBridge.start(server);
        var profile = new SocietyHunterProfile(characterId, null, "HG combat fixture", nativeRank, nativeRole);
        profile.level = 1;
        profile.potential = 50;
        if(nativeRank.equals("E")){profile.awakeningPower = 100;profile.powerCeiling = 200;}
        else HunterProgressionRules.ensureAwakeningPowerModel(profile);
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
        hunter.getPersistentData().putString("huntersgates_family_v1", family.id());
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
