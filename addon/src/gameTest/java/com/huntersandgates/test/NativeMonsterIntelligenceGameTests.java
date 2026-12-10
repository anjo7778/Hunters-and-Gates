package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterGuardRuntime;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceSavedData;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.UUID;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.entity.ai.goal.TargetChasingGoal;

/** Native geometry, entity, damage and save contracts for the intelligence adapter. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMonsterIntelligenceGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String BATCH = "monster_intelligence_native";
    private static final TicketType<UUID> FIXTURE_TICKET =
            TicketType.create("hg_monster_intelligence_fixture", UUID::compareTo);

    private NativeMonsterIntelligenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceSightHonorsWallAndBlindSpot(GameTestHelper helper) {
        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        var target = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 6));
        lookForward(observer);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, target),
                "An unobstructed native entity in the forward view is perceived");

        wall(helper, true);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, target),
                "A real opaque wall blocks intelligence sight, even when the target is nearby");
        wall(helper, false);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, target),
                "Removing actual cover restores sight; a stale sensing cache cannot preserve the wall");

        observer.setYRot(180); observer.setYHeadRot(180);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, target),
                "An unobserved rear target does not become visible through rank or proximity");
        helper.assertTrue(MonsterIntelligenceRuntime.canHear(observer, target.position(), 12),
                "A legitimate nearby sound can be audible without granting rear vision");
        helper.assertTrue(!MonsterIntelligenceRuntime.canHear(observer, target.position().add(200, 0, 0), 12),
                "Hearing remains bounded by the actual sound range");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligencePerceivesPlayerAndNativeHunterBySameGeometry(GameTestHelper helper) {
        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        lookForward(observer);
        var player = TestHunters.unawakened(helper);
        cleanup(helper, player::close);
        player.player.setNoGravity(true);
        player.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 6))));
        helper.getLevel().addNewPlayer(player.player);

        var hunter = (HunterEntity) BuiltInRegistries.ENTITY_TYPE
                .get(ResourceLocation.parse("sololeveling:hunter")).create(helper.getLevel());
        helper.assertTrue(hunter != null, "The pinned native Hunter entity is registered");
        hunter.setNoAi(true); hunter.setNoGravity(true);
        hunter.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 6))));
        cleanup(helper, hunter::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "Actual native Hunter joins the fixture");
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, player.player)
                        && MonsterIntelligenceRuntime.canSee(observer, hunter),
                "A visible survival player and an equally visible native Hunter are both perceived");
        wall(helper, true);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, player.player)
                        && !MonsterIntelligenceRuntime.canSee(observer, hunter),
                "Neither players nor NPC Hunters are secretly revealed through the wall");
        wall(helper, false);
        observer.setYRot(180); observer.setYHeadRot(180);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, player.player)
                        && !MonsterIntelligenceRuntime.canSee(observer, hunter),
                "The same blind spot applies to both opponent kinds");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void monsterIntelligenceAdmissionPreservesNativeStatsAndPassiveFallback(GameTestHelper helper) {
        var zombie = stationary(helper, EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        var cow = stationary(helper, EntityType.COW, new BlockPos(5, 2, 5));
        double health = zombie.getMaxHealth();
        double damage = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double speed = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(MonsterIntelligenceRuntime.supported(zombie),
                "The reviewed native zombie adapter is enabled");
        helper.assertTrue(!MonsterIntelligenceRuntime.supported(cow)
                        && MonsterIntelligenceRuntime.mind(cow).isEmpty(),
                "A passive creature outside the reviewed roster keeps its existing owner and AI");
        helper.assertTrue(MonsterIntelligenceRuntime.mind(zombie).isPresent(),
                "A reviewed creature can acquire persistent cognition without a rank promotion");
        helper.assertTrue(zombie.getMaxHealth() == health
                        && zombie.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage
                        && zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed,
                "Intelligence admission must not add health, damage or movement statistics");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceUsesSurvivorIdentityAcrossNativeLeaseReload(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos position = helper.absolutePos(new BlockPos(3, 2, 3));
        var home = MonsterSocietyState.Region.atBlock(position.getX(), position.getZ());
        var society = new MonsterSocietyState(level.getSeed(), 0);
        society.found(home, MonsterSocietyState.Species.GOBLIN, 0);
        var firstLease = society.reservePresence(home).orElseThrow();
        UUID individual = society.presenceVitals(home).orElseThrow().individualId();
        var original = MonsterGuardEntity.create(level, firstLease, society.presenceHealth(home));
        original.individualId(individual);
        original.setNoAi(true); original.setNoGravity(true);
        original.setPos(Vec3.atBottomCenterOf(position));
        cleanup(helper, original::discard);
        helper.assertTrue(level.addFreshEntity(original), "The original physical guard is admitted");
        helper.assertTrue(MonsterIntelligenceRuntime.identity(original).equals(individual),
                "Cognition belongs to the survivor rather than its temporary physical lease");

        helper.assertTrue(MonsterGuardRuntime.finish(society, original),
                "The live guard is conserved through its real release path");
        original.discard();
        var encoded = new MonsterSocietySavedData(society).save(new CompoundTag(), level.registryAccess());
        var restored = MonsterSocietySavedData.load(encoded, level.registryAccess());
        var nextLease = restored.state().reservePresence(home).orElseThrow();
        var returned = MonsterGuardEntity.create(level, nextLease, restored.state().presenceHealth(home));
        returned.individualId(restored.state().presenceVitals(home).orElseThrow().individualId());
        cleanup(helper, returned::discard);
        helper.assertTrue(!nextLease.id().equals(firstLease.id())
                        && MonsterIntelligenceRuntime.identity(returned).equals(individual),
                "Native NBT and a new physical lease retain the same cognition identity");
        helper.assertTrue(!restored.state().settlePresence(home, firstLease.id(), false),
                "An obsolete physical callback cannot kill the returning survivor");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceNbtKeepsObservedMemoryAndRejectsExposureReplay(GameTestHelper helper) {
        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        var target = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 6));
        lookForward(observer);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, target),
                "The fixture observation uses a real currently visible native target");
        var level = helper.getLevel();
        long now = level.getGameTime();
        UUID identity = MonsterIntelligenceRuntime.identity(observer);
        var data = new MonsterIntelligenceSavedData(level.getSeed());
        var settings = IntelligenceSettings.defaults().withRetention(IntelligenceSettings.Retention.LIFETIME);
        data.settings(settings);
        helper.assertTrue(data.getOrCreate(identity, "zombie", false, now).isPresent(),
                "The bounded native save owner admits the real observer identity");
        var point = new Observation.Point(target.getX(), target.getY(), target.getZ());
        var observation = new Observation(UUID.randomUUID(), target.getUUID(), identity,
                "sighting", Observation.Sense.VISUAL, Observation.Outcome.SEEN, now, point, 1);
        helper.assertTrue(data.observe(identity, observation, now), "A valid witnessed sighting is recorded once");

        var encoded = data.save(new CompoundTag(), level.registryAccess());
        var reopened = MonsterIntelligenceSavedData.load(encoded, level.registryAccess());
        helper.assertTrue(reopened.healthy(level.getSeed()) && !reopened.healthy(level.getSeed() ^ 1L),
                "The native NBT adapter restores only the matching world's intelligence");
        helper.assertTrue(reopened.settings().equals(settings),
                "The actual persisted retention and work settings survive the native adapter");
        var restoredMind = reopened.find(identity).orElseThrow();
        var learned = restoredMind.knowledge(target.getUUID(), "sighting", now, settings).orElseThrow();
        helper.assertTrue(learned.exposures() == 1 && learned.directExposures() == 1
                        && learned.sourceId().equals(identity),
                "Observed knowledge retains exact exposure and provenance through native NBT");
        helper.assertTrue(!reopened.observe(identity, observation, now)
                        && restoredMind.learnedExposures() == 1,
                "Replaying the same callback after reload cannot manufacture another learning exposure");
        helper.assertTrue(reopened.find(target.getUUID()).isEmpty(),
                "The opponent does not receive the observer's private knowledge automatically");

        wall(helper, true);
        target.setPos(target.getX() + 1, target.getY(), target.getZ() + 1);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, target),
                "The moved target is actually occluded in the native world");
        helper.assertTrue(restoredMind.target(target.getUUID(), now, settings).orElseThrow().position().equals(point),
                "Stored target memory remains at its last observed position instead of tracking unseen motion");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void monsterIntelligenceCapacityAndExpiryRemainBoundedAndFair(GameTestHelper helper) {
        var level = helper.getLevel();
        long now = level.getGameTime();
        var data = new MonsterIntelligenceSavedData(level.getSeed());
        data.settings(new IntelligenceSettings(IntelligenceSettings.Sophistication.ADVANCED,
                IntelligenceSettings.Retention.ENCOUNTER, 2, 2, 16, 1, 10, 16, 2));
        var identities = new ArrayList<UUID>();
        for (int i = 0; i < 16; i++) {
            UUID id = UUID.randomUUID(); identities.add(id);
            helper.assertTrue(data.getOrCreate(id, "goblin", false, now).isPresent(),
                    "Each admitted existing identity fits the configured finite save budget");
        }
        helper.assertTrue(data.getOrCreate(UUID.randomUUID(), "goblin", false, now).isEmpty()
                        && data.size() == 16 && data.rejectedAdmissions() > 0,
                "Saturation declines a new identity instead of deleting an earlier survivor");
        var reopened = MonsterIntelligenceSavedData.load(
                data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(reopened.healthy(level.getSeed()) && reopened.size() == 16,
                "A saturated but valid native checkpoint preserves every admitted identity");

        long expiredAt = now + IntelligenceSettings.Retention.ENCOUNTER.ticks() + 1;
        Set<UUID> loaded = Set.of(identities.getFirst());
        for (int pass = 0; pass < 32; pass++) {
            reopened.expire(expiredAt, loaded, 1);
            reopened = MonsterIntelligenceSavedData.load(
                    reopened.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertTrue(reopened.healthy(level.getSeed()), "Interrupted bounded expiry remains a valid save");
        }
        helper.assertTrue(reopened.size() == 1 && reopened.find(identities.getFirst()).isPresent(),
                "One active first entry and repeated reloads cannot starve bounded expiry of later inactive minds");
        for (UUID retired : identities.subList(1, identities.size())) {
            helper.assertTrue(reopened.find(retired).isEmpty(), "Expired inactive cognition is actually retired");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void monsterIntelligencePreservesUnknownNativeCheckpointReadOnly(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = new MonsterIntelligenceSavedData(level.getSeed());
        data.getOrCreate(UUID.randomUUID(), "goblin", false, level.getGameTime()).orElseThrow();
        var unknown = data.save(new CompoundTag(), level.registryAccess());
        unknown.putInt("schema", 999);
        var quarantined = MonsterIntelligenceSavedData.load(unknown, level.registryAccess());
        helper.assertTrue(!quarantined.healthy(level.getSeed()) && !quarantined.enabled(),
                "A future checkpoint cannot be treated as fresh empty intelligence");
        helper.assertTrue(quarantined.save(new CompoundTag(), level.registryAccess()).equals(unknown),
                "The original unknown NBT is preserved for recovery rather than overwritten");
        boolean rejected = false;
        try {
            quarantined.getOrCreate(UUID.randomUUID(), "goblin", false, level.getGameTime());
        } catch (IllegalStateException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected, "A read-only checkpoint cannot receive new cognition writes");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceColonyReportsRequireCurrentLeaseAndSurviveNativeNbt(GameTestHelper helper) {
        var level = helper.getLevel();
        long now = level.getGameTime(), day = now / 24_000L;
        BlockPos position = helper.absolutePos(new BlockPos(3, 2, 1));
        var home = MonsterSocietyState.Region.atBlock(position.getX(), position.getZ());
        var state = new MonsterSocietyState(level.getSeed(), day);
        state.found(home, MonsterSocietyState.Species.GOBLIN, day);
        var lease = state.reservePresence(home).orElseThrow();
        UUID witness = state.presenceVitals(home).orElseThrow().individualId();
        var report = new ColonyIntelligence.Report(UUID.randomUUID(), witness, UUID.randomUUID(),
                "observed:beam", now, 80, true);
        state.configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(now, state.completedDay())));
        helper.assertTrue(!state.reportPresenceKnowledge(home, UUID.randomUUID(), witness, report, now),
                "A stale or foreign physical lease cannot inject colony knowledge");
        helper.assertTrue(state.groupKnowledge(home, now).isEmpty(),
                "Rejected knowledge does not leave a hidden strategic record");
        helper.assertTrue(state.reportPresenceKnowledge(home, lease.id(), witness, report, now),
                "The real currently reserved representative can report its own observation");

        var encoded = new MonsterSocietySavedData(state).save(new CompoundTag(), level.registryAccess());
        var reopened = MonsterSocietySavedData.load(encoded, level.registryAccess());
        helper.assertTrue(reopened.healthy(level.getSeed())
                        && reopened.state().groupKnowledge(home, now).equals(state.groupKnowledge(home, now)),
                "The existing society NBT record preserves the actual authenticated group knowledge");
        reopened.state().configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(now, state.completedDay())));
        helper.assertTrue(!reopened.state().reportPresenceKnowledge(home, lease.id(), witness, report, now)
                        && reopened.state().groupKnowledge(home, now).getFirst().exposures() == 1,
                "A repeated physical report after reload cannot teach the colony a second time");
        helper.assertTrue(reopened.state().summary().population() == state.summary().population(),
                "Knowledge persistence does not create another guard or alter the conserved population");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "monster_intelligence_perception")
    public static void monsterIntelligenceLearnsActualPaidBlasterCueOnceAndKeepsOcclusion(GameTestHelper helper) {
        var level = helper.getLevel();
        var caster = TestHunters.awakened(helper);
        cleanup(helper, () -> { PowerCombat.clear(caster.player); caster.close(); });
        caster.player.setNoGravity(true);
        caster.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 1))));
        caster.player.setYRot(0); caster.player.setYHeadRot(0); caster.player.setXRot(0);
        level.addNewPlayer(caster.player);
        prepareEarnedSoulWarden(helper,caster);
        caster.state().MP = HunterMana.maximum(caster.player);

        var visible = stationary(helper, EntityType.ZOMBIE, new BlockPos(2, 2, 6));
        var hidden = stationary(helper, EntityType.ZOMBIE, new BlockPos(6, 2, 6));
        visible.setYRot(180); visible.setYHeadRot(180); visible.setYBodyRot(180);
        hidden.setYRot(180); hidden.setYHeadRot(180); hidden.setYBodyRot(180);
        // This fixture keeps both native brains active; actual terrain stabilizes
        // the hidden observer instead of asking a NoAI entity to run decisions.
        helper.setBlock(new BlockPos(2, 1, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.STONE);
        for (int x = 1; x <= 3; x++) for (int z = 5; z <= 7; z++) {
            if (x != 2 || z != 6) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(2, 4, 6), Blocks.STONE);
        for (int x = 5; x <= 7; x++) for (int z = 5; z <= 7; z++) {
            for (int y = 2; y <= 6; y++) {
                if (x != 6 || z != 6 || y == 6) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
        visible.setNoAi(false); hidden.setNoAi(false);
        visible.setNoGravity(false); hidden.setNoGravity(false);
        visible.setTarget(caster.player);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(visible, caster.player)
                        && !MonsterIntelligenceRuntime.canSee(hidden, caster.player),
                "Only the exposed observer can actually see the native caster");
        long[] nativeVisibleSince = {-1};
        var readinessObservation = new BeamReadinessObservation("monster_intelligence_paid_cue_precast");
        cleanup(helper, readinessObservation::emit);
        // Wait for sustained native perception and a fresh decision before
        // spending this one finite charge; existing goals keep owning attention.
        helper.startSequence().thenWaitUntil(() -> {
            long now = level.getServer().overworld().getGameTime();
            var look = visible.getLookControl();
            double facing = Vec3.directionFromRotation(visible.getXRot(), visible.getYHeadRot())
                    .dot(caster.player.getEyePosition().subtract(visible.getEyePosition()).normalize());
            boolean wantsCaster = new Vec3(look.getWantedX(), look.getWantedY(), look.getWantedZ())
                    .distanceToSqr(caster.player.getEyePosition()) < .01;
            boolean trackingCaster = look.isLookingAtTarget() && wantsCaster;
            boolean nativePursuit = visible.goalSelector.getAvailableGoals().stream()
                    .anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof TargetChasingGoal);
            // Cue sensing uses canSee's actual FOV, range and loaded terrain ray.
            // Tight alignment and LookControl's request cadence remain diagnostic.
            boolean engaged = !visible.isNoAi() && visible.onGround() && visible.getTarget() == caster.player
                    && !PowerOperations.movementControlled(visible)
                    && MonsterIntelligenceRuntime.canSee(visible, caster.player)
                    && !MonsterIntelligenceRuntime.canSee(hidden, caster.player);
            if (!engaged) nativeVisibleSince[0] = -1;
            else if (nativeVisibleSince[0] < 0) nativeVisibleSince[0] = now;
            var decision = MonsterIntelligenceRuntime.lastDecision(visible);
            long decisionTick = MonsterIntelligenceRuntime.lastDecisionTick(visible);
            boolean observedWhileVisible = nativeVisibleSince[0] >= 0 && now > nativeVisibleSince[0]
                    && decisionTick >= nativeVisibleSince[0]
                    && decision.filter(chosen -> caster.player.getUUID().equals(chosen.targetId())).isPresent();
            // Plan the same native beam entry point without creating an entity,
            // spending mana or changing native LOOK/RNG. Seeing its caster alone
            // does not put the offset paid source inside the same field of view.
            Vec3 aim = PowerCombat.aim(caster.player);
            Vec3 sourceOrigin = caster.player.getEyePosition()
                    .add(new Vec3(-aim.z, 0, aim.x).normalize().scale(.7)).add(0, .35, 0);
            if (PowerCombat.blockedEnd(level, caster.player, caster.player.getEyePosition(), sourceOrigin)
                    .distanceToSqr(sourceOrigin) > .001) sourceOrigin = caster.player.getEyePosition();
            Vec3 sourceCenter = com.huntersandgates.entity.PowerEntities.CONSTRUCT.get().getDimensions()
                    .makeBoundingBox(sourceOrigin).getCenter();
            boolean sourceVisible = nativePointVisible(visible, sourceCenter)
                    && !nativePointVisible(hidden, sourceCenter);
            // Reserve the unchanged 22 + 12 observation ticks inside the
            // original eighty-tick test, including one tick for completion.
            boolean ready = helper.getTick() <= 45 && engaged && observedWhileVisible && sourceVisible;
            readinessObservation.sample(now, ready, () -> {
                var facts = new java.util.LinkedHashMap<String, Object>();
                facts.put("clock", "gameTick=" + now + " fixtureTick=" + helper.getTick()
                        + " decisionTick=" + decisionTick + " visibleSince=" + nativeVisibleSince[0]
                        + " latestCastTick=45");
                facts.put("readiness", "engaged=" + engaged + " observedWhileVisible=" + observedWhileVisible
                        + " facing=" + facing + " wantsCaster=" + wantsCaster
                        + " tracking=" + trackingCaster + " pursuit=" + nativePursuit + " plannedSourceVisible=" + sourceVisible);
                facts.put("planned_source_center", sourceCenter.toString());
                facts.put("observer", "uuid=" + visible.getUUID() + " entityTick=" + visible.tickCount
                        + " alive=" + visible.isAlive() + " removed=" + visible.isRemoved()
                        + " noAi=" + visible.isNoAi() + " ground=" + visible.onGround()
                        + " position=" + visible.position() + " controlled=" + PowerOperations.movementControlled(visible));
                facts.put("look", "active=" + look.isLookingAtTarget() + " wanted=" + look.getWantedX()
                        + "," + look.getWantedY() + "," + look.getWantedZ() + " casterEye=" + caster.player.getEyePosition()
                        + " head=" + visible.getYHeadRot() + " body=" + visible.yBodyRot + " pitch=" + visible.getXRot());
                facts.put("visibility", "caster=" + MonsterIntelligenceRuntime.canSee(visible, caster.player)
                        + " hiddenCaster=" + MonsterIntelligenceRuntime.canSee(hidden, caster.player)
                        + " targetIsCaster=" + (visible.getTarget() == caster.player));
                facts.put("decision", decision.toString());
                facts.put("navigation", movementSnapshot(visible));
                facts.put("runtime", MonsterIntelligenceRuntime.diagnostics(level));
                BeamReadinessObservation.goals(facts, "goal", visible.goalSelector);
                BeamReadinessObservation.goals(facts, "target_goal", visible.targetSelector);
                return facts;
            });
            helper.assertTrue(ready,
                    "Native attention and a fresh visible-caster decision must precede the paid charge within the original bound"
                            + "; fixtureTick=" + helper.getTick() + " facing=" + facing + " tracking=" + trackingCaster
                            + " pursuit=" + nativePursuit + " decision=" + decision);
        }).thenExecute(() -> {
            double manaBefore = caster.state().MP;
            HunterAbilityRegistry.cast(caster.player, PowerAbilities.byId("gaster_blaster").name());
            var constructs = level.getEntitiesOfClass(PowerConstructEntity.class,
                    caster.player.getBoundingBox().inflate(8), entity -> entity.ownedBy(caster.player)
                            && entity.kind() == PowerConstructEntity.BLASTER);
            helper.assertTrue(constructs.size() == 1 && caster.state().MP < manaBefore,
                    "The real learned native cast creates one blaster and spends native mana");
            helper.assertTrue(MonsterIntelligenceRuntime.canSee(visible, caster.player)
                            && MonsterIntelligenceRuntime.canSee(visible, constructs.getFirst())
                            && !MonsterIntelligenceRuntime.canSee(hidden, caster.player)
                            && !MonsterIntelligenceRuntime.canSee(hidden, constructs.getFirst()),
                    "The actual paid source begins inside native attention while opaque terrain hides it from the other observer");

            helper.runAfterDelay(22, () -> {
                long now = level.getServer().overworld().getGameTime();
                var settings = MonsterIntelligenceRuntime.settings(level);
                var visibleMind = MonsterIntelligenceRuntime.mind(visible).orElseThrow();
                var knowledge = visibleMind.knowledge(caster.player.getUUID(), "gaster_blaster", now, settings);
                helper.assertTrue(knowledge.isPresent() && knowledge.orElseThrow().directExposures() == 1,
                        "Ordinary native ticks sense the committed charge once, not once per scanned frame; learned="
                                + knowledge + " exposures=" + visibleMind.learnedExposures()
                                + " decision=" + MonsterIntelligenceRuntime.lastDecision(visible)
                                + " canSeeCaster=" + MonsterIntelligenceRuntime.canSee(visible, caster.player)
                                + " mob=" + visible.position() + "/" + visible.getYHeadRot() + "/" + visible.getXRot()
                                + " noAI=" + visible.isNoAi() + " controlled=" + PowerOperations.movementControlled(visible)
                                + " beamRemoved=" + constructs.getFirst().isRemoved() + " beamAge="
                                + constructs.getFirst().visualAge() + " caster=" + casterDetails(caster));
                var hiddenMind = MonsterIntelligenceRuntime.mind(hidden).orElseThrow();
                helper.assertTrue(hiddenMind.knowledge(caster.player.getUUID(), "gaster_blaster", now, settings).isEmpty(),
                        "Opaque terrain prevents direct identification of the caster and hidden blaster");
                helper.assertTrue(constructs.getFirst().visualAge() < constructs.getFirst().chargeTicks(),
                        "The real charge has not reached its native firing point");
                constructs.getFirst().discard();
                helper.startSequence().thenExecuteAfter(12, () -> {
                    long later = level.getServer().overworld().getGameTime();
                    var retained = MonsterIntelligenceRuntime.mind(visible).orElseThrow()
                            .knowledge(caster.player.getUUID(), "gaster_blaster", later, settings).orElseThrow();
                    helper.assertTrue(retained.directExposures() == 1 && retained.dodges() == 0 && retained.blocks() == 0
                                    && retained.hits() == 0 && retained.failedCounters() == 0,
                            "A canceled real charge remains an observation; removal alone cannot teach a successful defense or an impact");
                }).thenSucceed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceLearnsAcceptedNativeDamageWithoutInventingSecondHit(GameTestHelper helper) {
        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        var attacker = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 3));
        lookForward(observer);
        var level = helper.getLevel();
        var damage = level.damageSources().mobAttack(attacker);
        float healthBefore = observer.getHealth();
        double speedBefore = observer.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(observer.hurt(damage, 2) && observer.getHealth() < healthBefore,
                "The fixture applies an actual accepted native hit, not a fabricated learning callback");
        long now = level.getServer().overworld().getGameTime();
        var mind = MonsterIntelligenceRuntime.mind(observer).orElseThrow();
        var settings = MonsterIntelligenceRuntime.settings(level);
        var learned = mind.knowledge(attacker.getUUID(), damage.getMsgId(), now, settings).orElseThrow();
        helper.assertTrue(learned.hits() == 1 && learned.directExposures() == 1,
                "The actual native post-damage event supplies one observed defensive outcome");
        helper.assertTrue(!observer.hurt(damage, 2), "Native hurt immunity rejects an immediate duplicate equal hit");
        helper.assertTrue(mind.knowledge(attacker.getUUID(), damage.getMsgId(), now, settings).orElseThrow().hits() == 1
                        && observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == speedBefore,
                "A rejected hit cannot teach another exposure or grant a free movement attribute");
        var saved = MonsterIntelligenceRuntime.data(level).save(new CompoundTag(), level.registryAccess());
        var reopened = MonsterIntelligenceSavedData.load(saved, level.registryAccess());
        helper.assertTrue(reopened.find(MonsterIntelligenceRuntime.identity(observer)).orElseThrow()
                        .knowledge(attacker.getUUID(), damage.getMsgId(), now, settings).orElseThrow().hits() == 1,
                "The observed native damage outcome survives the actual intelligence NBT adapter");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceHiddenShooterHitDoesNotRevealPrivateIdentity(GameTestHelper helper) {
        var level = helper.getLevel();
        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        var shooter = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 6));
        lookForward(observer);
        shooter.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0, false, false));
        shooter.setInvisible(true);
        helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, shooter),
                "The source is genuinely hidden from the observer's native senses");
        var arrow = new Arrow(level, shooter, new ItemStack(Items.ARROW), null);
        arrow.setPos(shooter.getEyePosition().add(0, 0, -.6));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, -1);
        cleanup(helper, arrow::discard);
        float healthBefore = observer.getHealth();
        helper.assertTrue(level.addFreshEntity(arrow), "The actual owned native projectile enters ordinary ticking");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(observer.getHealth() < healthBefore && observer.getLastHurtByMob() == shooter,
                    "Native projectile collision actually applies the attributed hit; health="+healthBefore+"->"+observer.getHealth()
                            +", observerTicks="+observer.tickCount+", observer="+observer.position()+", arrow="+arrow.position()+", motion="+arrow.getDeltaMovement()
                            +", arrowTicks="+arrow.tickCount+", removed="+arrow.isRemoved()+", ticking="+level.isPositionEntityTicking(observer.blockPosition()));
            helper.assertTrue(!MonsterIntelligenceRuntime.canSee(observer, shooter),
                    "The shooter's actual native invisibility remains active through impact");
            long now = level.getServer().overworld().getGameTime();
            var saved = MonsterIntelligenceRuntime.data(level);
            var mind = saved.find(MonsterIntelligenceRuntime.identity(observer)).orElseThrow();
            helper.assertTrue(mind.learnedExposures() == 1 && mind.opponentCount() == 0
                            && mind.target(shooter.getUUID(), now, saved.settings()).isEmpty()
                            && mind.knowledge(shooter.getUUID(), "arrow", now, saved.settings()).isEmpty(),
                    "Feeling a real hit teaches personal danger without exposing the hidden source identity or location");
            var reopened = MonsterIntelligenceSavedData.load(
                    saved.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var restored = reopened.find(MonsterIntelligenceRuntime.identity(observer)).orElseThrow();
            helper.assertTrue(restored.learnedExposures() == 1 && restored.opponentCount() == 0,
                    "Native persistence retains the anonymous accepted experience without manufacturing a target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void monsterIntelligenceLearnsAnActualNativeShieldBlock(GameTestHelper helper) {
        // A husk keeps ordinary native shield resolution without a random
        // daylight burn opening hurt immunity during the activation delay.
        var observer = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 1));
        var attacker = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 3));
        lookForward(observer);
        observer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        observer.startUsingItem(InteractionHand.OFF_HAND);
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(observer.isBlocking(), "The real native equipped shield has completed its activation delay; ticks="+observer.tickCount+", using="+observer.isUsingItem()
                            +", remaining="+observer.getUseItemRemainingTicks()+", offhand="+observer.getOffhandItem()+", ticking="+helper.getLevel().isPositionEntityTicking(observer.blockPosition()));
            helper.assertTrue(observer.invulnerableTime <= 10 && MonsterIntelligenceRuntime.canSee(observer, attacker),
                    "The actual visible shield source reaches a defender ready for a new native impact; immunity="
                            + observer.invulnerableTime + " fire=" + observer.getRemainingFireTicks()
                            + " head=" + observer.getYHeadRot());
            float health = observer.getHealth();
            var damage = helper.getLevel().damageSources().mobAttack(attacker);
            observer.hurt(damage, 4);
            helper.assertTrue(observer.getHealth() == health && observer.isBlocking(),
                    "Native shield resolution actually blocks the hit without removing the existing guard");
            var saved = MonsterIntelligenceRuntime.data(helper.getLevel());
            long now = helper.getLevel().getServer().overworld().getGameTime();
            var recorded = saved.find(MonsterIntelligenceRuntime.identity(observer))
                    .flatMap(mind -> mind.knowledge(attacker.getUUID(), damage.getMsgId(), now, saved.settings()));
            helper.assertTrue(recorded.isPresent(),
                    "The final actual block must record a factual known-source outcome; enabled=" + saved.enabled()
                            + " sourceVisible=" + MonsterIntelligenceRuntime.canSee(observer, attacker)
                            + " mind=" + saved.find(MonsterIntelligenceRuntime.identity(observer)));
            var knowledge = recorded.orElseThrow();
            helper.assertTrue(knowledge.blocks() == 1 && knowledge.hits() == 0 && knowledge.failedCounters() == 0,
                    "The immutable final native block event teaches a real defense, not armor absorption or a guessed cancellation");
            var reopened = MonsterIntelligenceSavedData.load(saved.save(new CompoundTag(), helper.getLevel().registryAccess()),
                    helper.getLevel().registryAccess());
            helper.assertTrue(reopened.find(MonsterIntelligenceRuntime.identity(observer)).orElseThrow()
                            .knowledge(attacker.getUUID(), damage.getMsgId(), now, reopened.settings()).orElseThrow().blocks() == 1,
                    "The actual blocked outcome survives the native save adapter");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "monster_intelligence_earned_native_control")
    public static void monsterIntelligenceRespectsActualPaidControlAndNativeCooldown(GameTestHelper helper) {
        var level = helper.getLevel();
        var controller = TestHunters.awakened(helper);
        var attacker = TestHunters.awakened(helper);
        cleanup(helper, () -> {
            PowerCombat.clear(controller.player); PowerOperations.clear(controller.player); controller.close();
            PowerCombat.clear(attacker.player); attacker.close();
        });
        controller.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 1))));
        controller.player.setYRot(0); controller.player.setYHeadRot(0); controller.player.setXRot(0);
        controller.player.setNoGravity(true);
        attacker.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        attacker.player.setNoGravity(true);
        level.addNewPlayer(controller.player); level.addNewPlayer(attacker.player);
        controller.qualifyJobIdentity(helper,"shadow");
        PowerProfiles.ensureAwakening(controller.player);
        helper.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(controller.player)
                        .filter(job->job.id().equals("shadow")).isPresent()&&!controller.player.hasData(PowerProfiles.FAMILY),
                "Native cognition control fixture owns its actual earned Shadow job and claim without family selection");
        prepareEarnedSoulWarden(helper,attacker);
        controller.state().MP = HunterMana.maximum(controller.player);
        attacker.state().MP = HunterMana.maximum(attacker.player);

        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(2, 2, 6));
        observer.setNoAi(false); observer.setYRot(180); observer.setYHeadRot(180);
        observer.setTarget(controller.player);
        double originalBaseSpeed = observer.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        double controlMana = controller.state().MP;
        HunterAbilityRegistry.cast(controller.player, PowerAbilities.byId("darkness_1").name());
        helper.assertTrue(PowerOperations.movementControlled(observer)
                        && controller.state().MP < controlMana
                        && AbilityCooldowns.isOnCooldown(controller.player, "huntersgates", "darkness_1"),
                "An actual learned paid control holds the native creature and owns its native cooldown");
        double controlledSpeed=observer.getAttributeValue(Attributes.MOVEMENT_SPEED);

        Vec3 aim = observer.getEyePosition().subtract(attacker.player.getEyePosition()).normalize();
        attacker.player.setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
        attacker.player.setYHeadRot(attacker.player.getYRot());
        attacker.player.setXRot((float) -Math.toDegrees(Math.atan2(aim.y, Math.hypot(aim.x, aim.z))));
        HunterAbilityRegistry.cast(attacker.player, PowerAbilities.byId("gaster_blaster").name());
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(PowerOperations.movementControlled(observer),
                    "Learning about an attack cannot silently cleanse the legitimate live control lease");
            var decision = MonsterIntelligenceRuntime.lastDecision(observer).orElseThrow();
            helper.assertTrue(decision.action() == Action.CONTINUE_NATIVE
                            && decision.reason().equals("native_action_committed"),
                    "Ordinary native decisions defer to the actual movement owner while held; decision=" + decision);
            double beforeRetry = controller.state().MP;
            HunterAbilityRegistry.cast(controller.player, PowerAbilities.byId("darkness_1").name());
            helper.assertTrue(controller.state().MP == beforeRetry
                            && AbilityCooldowns.isOnCooldown(controller.player, "huntersgates", "darkness_1")
                            && observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == controlledSpeed
                            && observer.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == originalBaseSpeed,
                    "Cognition preserves the legitimate native class control modifier, original base speed, cooldown and paid resources");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "monster_intelligence_commitments")
    public static void monsterIntelligenceYieldsToActualNativeConsumableSpellFuseAndRavagerSequence(GameTestHelper helper) {
        var level = helper.getLevel();
        var saved = MonsterIntelligenceRuntime.data(level);
        var original = saved.settings();
        cleanup(helper, () -> saved.settings(original));
        saved.settings(new IntelligenceSettings(original.sophistication(), original.retention(),
                original.maxOpponents(), original.maxCuesPerOpponent(), original.maxReceipts(),
                16, 1, original.maxMinds(), original.maxReports()));
        for (int x = -2; x <= 8; x++) for (int z = -2; z <= 9; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
        var defender = stationary(helper, EntityType.HUSK, new BlockPos(3, 2, 1));
        defender.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        defender.setHealth(100); // Disposable target survival pool, not an intelligence promotion.
        lookForward(defender);

        var witch = activeNative(helper, EntityType.WITCH, new BlockPos(3, 2, 5), defender);
        double witchSpeed = witch.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(witch.hurt(level.damageSources().mobAttack(defender), 8),
                "A real accepted wound gives the native witch a reason to drink its own healing potion");
        float woundedHealth = witch.getHealth();
        var evoker = new net.minecraft.world.entity.monster.Evoker[1];
        var creeper = new net.minecraft.world.entity.monster.Creeper[1];
        var ravager = new net.minecraft.world.entity.monster.Ravager[1];
        long[] phaseStarted = {level.getGameTime()};
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(witch.isDrinkingPotion() && witch.hurtTime == 0,
                        "Ordinary native AI selects and starts a real potion after the wound"))
                .thenExecute(() -> phaseStarted[0] = level.getGameTime()).thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(witch.isDrinkingPotion() && witch.getMainHandItem().is(Items.POTION),
                            "The potion remains with its native drinking owner while cognition runs");
                    assertNativeCommitment(helper, witch, phaseStarted[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(!witch.isDrinkingPotion() && witch.getHealth() > woundedHealth,
                        "The actual native potion completes and applies healing"))
                .thenExecute(() -> {
                    helper.assertTrue(witch.getMainHandItem().isEmpty()
                                    && witch.getAttributeValue(Attributes.MOVEMENT_SPEED) == witchSpeed,
                            "Native consumption removes its own item and temporary movement modifier");
                    witch.discard();
                    evoker[0] = activeNative(helper, EntityType.EVOKER, new BlockPos(3, 2, 5), defender);
                })
                .thenWaitUntil(() -> helper.assertTrue(evoker[0].isCastingSpell(),
                        "The actual native spell goal owns a live server casting timer"))
                .thenExecute(() -> phaseStarted[0] = level.getGameTime()).thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(evoker[0].isCastingSpell(), "Cognition does not cancel the native spell windup");
                    assertNativeCommitment(helper, evoker[0], phaseStarted[0]);
                    evoker[0].discard(); // Dispose before the native summon spell produces unrelated fixture bodies.
                    creeper[0] = activeNative(helper, EntityType.CREEPER, new BlockPos(3, 2, 5), defender);
                    creeper[0].ignite(); // The same real ignition owner used by a native ignition interaction.
                    phaseStarted[0] = level.getGameTime();
                }).thenIdle(4)
                .thenExecute(() -> {
                    helper.assertTrue(creeper[0].isIgnited() && creeper[0].getSwelling(1) > 0,
                            "The native fuse actually advances while intelligence yields");
                    assertNativeCommitment(helper, creeper[0], phaseStarted[0]);
                    creeper[0].discard();
                    defender.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 1))));
                    lookForward(defender);
                    defender.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    defender.startUsingItem(InteractionHand.OFF_HAND);
                }).thenIdle(6)
                .thenWaitUntil(() -> helper.assertTrue(defender.isBlocking() && defender.invulnerableTime <= 10,
                        "The real native shield is active and a new attack can resolve"))
                .thenExecute(() -> {
                    ravager[0] = activeNative(helper, EntityType.RAVAGER, new BlockPos(3, 2, 4), defender);
                    // Stabilize the native random shield-reaction branch; no timer or outcome is assigned.
                    ravager[0].getRandom().setSeed(4096);
                    float health = defender.getHealth();
                    ravager[0].doHurtTarget(defender);
                    helper.assertTrue(defender.getHealth() == health && ravager[0].getAttackTick() > 0
                                    && ravager[0].getStunnedTick() > 0,
                            "An actual native attack and real shield block start the ravager attack/stun owners");
                    phaseStarted[0] = level.getGameTime();
                }).thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(ravager[0].getAttackTick() > 0 && ravager[0].getStunnedTick() > 0,
                            "Cognition preserves both real native attack and stun timers");
                    assertNativeCommitment(helper, ravager[0], phaseStarted[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(ravager[0].getStunnedTick() == 0 && ravager[0].getRoarTick() > 0,
                        "The native stun expires into its own actual recovery roar"))
                .thenExecute(() -> phaseStarted[0] = level.getGameTime()).thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(ravager[0].getRoarTick() > 0, "The native recovery roar remains active");
                    assertNativeCommitment(helper, ravager[0], phaseStarted[0]);
                }).thenSucceed();
    }

    private static <T extends Mob> T activeNative(GameTestHelper helper, EntityType<T> type,
                                                 BlockPos position, Mob target) {
        T mob = type.create(helper.getLevel());
        helper.assertTrue(mob != null, "The actual native commitment actor is registered");
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(position)));
        mob.setYRot(180); mob.setYHeadRot(180); mob.setYBodyRot(180);
        cleanup(helper, mob::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "The native action owner joins ordinary ticking");
        mob.setTarget(target);
        return mob;
    }

    private static void assertNativeCommitment(GameTestHelper helper, Mob mob, long since) {
        var decision = MonsterIntelligenceRuntime.lastDecision(mob);
        helper.assertTrue(!mob.isNoAi() && MonsterIntelligenceRuntime.lastDecisionTick(mob) >= since
                        && decision.isPresent() && decision.orElseThrow().action() == Action.CONTINUE_NATIVE
                        && decision.orElseThrow().reason().equals("native_action_committed"),
                "A fresh actual cognition decision yields to the current native action; type=" + mob.getType()
                        + " decision=" + decision + " movement=" + MonsterIntelligenceRuntime.movementDiagnostics(mob));
    }

    @GameTest(template = "empty", timeoutTicks = 12_000, batch = "monster_intelligence_movement")
    public static void monsterIntelligenceDodgesPaidBeamThroughOrdinaryNavigation(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(4, 40, 4));
        var requested = new ArrayList<net.minecraft.world.level.ChunkPos>();
        UUID ticketOwner = UUID.randomUUID();
        for (int x = Math.floorDiv(center.getX() - 48, 16); x <= Math.floorDiv(center.getX() + 48, 16); x++) {
            for (int z = Math.floorDiv(center.getZ() - 48, 16); z <= Math.floorDiv(center.getZ() + 48, 16); z++) {
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET, chunk, 2, ticketOwner, true);
                requested.add(chunk);
            }
        }
        cleanup(helper, () -> requested.forEach(chunk -> level.getChunkSource()
                .removeRegionTicket(FIXTURE_TICKET, chunk, 2, ticketOwner, true)));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                        MonsterTerrain.loadedArea(level, center, 48), "The disposable movement arena is actually loaded"))
                .thenExecute(() -> {
                    try{startNavigationFixture(helper,center);}
                    catch(RuntimeException|AssertionError failure){helper.testInfo.fail(failure);}
                });
    }

    private static void startNavigationFixture(GameTestHelper helper, BlockPos center) {
        var level = helper.getLevel();
        // Test-only terrain prepares genuine support, collision and native paths.
        // Production intelligence neither places these blocks nor requests tickets.
        for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
            level.setBlock(center.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
            for (int y = 0; y < 4; y++) level.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        var caster = TestHunters.awakened(helper);
        cleanup(helper, () -> { PowerCombat.clear(caster.player); caster.close(); });
        caster.player.setPos(Vec3.atBottomCenterOf(center));
        caster.player.setNoGravity(true);
        level.addNewPlayer(caster.player);
        prepareEarnedSoulWarden(helper,caster);
        caster.state().MP = HunterMana.maximum(caster.player);

        var observer = EntityType.CAVE_SPIDER.create(level);
        helper.assertTrue(observer != null, "The reviewed native insectoid is registered");
        // Preserve an actual ranged encounter while ordinary native chase keeps
        // running during the 10-tick decision interval and finite reaction delay.
        // At ten blocks, approach and a 2.5-block native attack can consume the
        // short paid beam warning before the next eligible defense decision.
        // Stay inside the unchanged native 16-block follow range. At its exact
        // boundary, an ordinary initial sideways step lets SpiderTargetGoal
        // clear the real target before TargetChasingGoal first admits a path.
        observer.setPos(Vec3.atBottomCenterOf(center.offset(0, 0, 15)));
        observer.setYRot(180); observer.setYHeadRot(180); observer.setYBodyRot(180);
        // A larger fixture health pool permits checking movement even if the real
        // attack still lands; the intelligence layer must preserve this baseline.
        observer.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        observer.setHealth(100);
        cleanup(helper, observer::discard);
        helper.assertTrue(level.addFreshEntity(observer), "The live movement observer joined the native level");
        observer.setTarget(caster.player);
        double nativeFollowRange = observer.getAttributeValue(Attributes.FOLLOW_RANGE);
        helper.assertTrue(observer.distanceToSqr(caster.player) < nativeFollowRange * nativeFollowRange,
                "The ranged fixture starts inside the observer's unchanged native follow range");
        var nativePatch = EpicFightCapabilities.getEntityPatch(observer, LivingEntityPatch.class);
        helper.assertTrue(nativePatch != null && nativePatch.getOriginal() == observer,
                "The actual cave spider retains its existing native Epic Fight action owner");
        double nativeSpeed = observer.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double nativeDamage = observer.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Vec3[] start = {null}, side = {null};
        boolean[] reacted = {false}, pending = {false};
        double[] largestLateralMotion = {0}, distanceAtCast = {0};
        long[] castAt = {0};
        long[] nativeFacingSince = {-1};
        var readinessObservation = new BeamReadinessObservation();
        cleanup(helper, readinessObservation::emit);
        var flightObservation = new BeamFlightObservation(helper, caster.player, observer);
        cleanup(helper, flightObservation::emit);
        var observations = new ArrayList<String>();
        var navigationSnapshots = new ArrayList<String>();
        // Sequence polling does not add thousands of scheduled tasks while the
        // GameTest callback map is itself being iterated.
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> {
            long now = level.getServer().overworld().getGameTime();
            var nativeState = nativePatch.getEntityState();
            double distance = observer.distanceTo(caster.player);
            double facing = Vec3.directionFromRotation(observer.getXRot(), observer.getYHeadRot())
                    .dot(caster.player.getEyePosition().subtract(observer.getEyePosition()).normalize());
            var look = observer.getLookControl();
            boolean trackingCaster = look.isLookingAtTarget()
                    && new Vec3(look.getWantedX(), look.getWantedY(), look.getWantedZ())
                            .distanceToSqr(caster.player.getEyePosition()) < .01;
            boolean nativePursuit = observer.goalSelector.getAvailableGoals().stream()
                    .anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof TargetChasingGoal);
            boolean engaged = !observer.isNoAi() && observer.onGround() && observer.getTarget() == caster.player
                    && distance > 12 && distance < 24 && facing > .98 && trackingCaster && nativePursuit
                    && MonsterIntelligenceRuntime.canSee(observer, caster.player)
                    && !observer.swinging && observer.hurtTime == 0 && !nativePatch.isStunned()
                    && !nativeState.attacking() && !nativeState.inaction()
                    && !nativeState.hurt() && !nativeState.knockDown();
            // Visual engagement can precede the native chase goal's next
            // scheduling turn. Timestamp actual sight/facing independently;
            // the cast still requires every current pursuit/body gate above.
            boolean visuallyFacing = observer.getTarget() == caster.player && facing > .98
                    && MonsterIntelligenceRuntime.canSee(observer, caster.player);
            if (!visuallyFacing) nativeFacingSince[0] = -1;
            else if (nativeFacingSince[0] < 0) nativeFacingSince[0] = now;
            // Initial spawn orientation is not native visual engagement: an
            // ordinary look goal may still turn away before pursuit starts.
            // Wait for sustained native pursuit/facing and a fresh observation,
            // so the one finite paid warning can test reaction and navigation.
            // No goal, orientation, clock, decision or attack deadline is reset.
            var decision = MonsterIntelligenceRuntime.lastDecision(observer);
            boolean observedWhileFacing = nativeFacingSince[0] >= 0 && now > nativeFacingSince[0]
                    && MonsterIntelligenceRuntime.lastDecisionTick(observer) >= nativeFacingSince[0]
                    && decision.filter(chosen -> chosen.action() == Action.CONTINUE_NATIVE
                            && caster.player.getUUID().equals(chosen.targetId())
                            && chosen.reason().equals("native_attack_opportunity")).isPresent();
            readinessObservation.sample(now, engaged && observedWhileFacing, () -> {
                var facts = new java.util.LinkedHashMap<String, Object>();
                long decisionTick = MonsterIntelligenceRuntime.lastDecisionTick(observer);
                facts.put("clock", "gameTick=" + now + " fixtureTick=" + helper.getTick()
                        + " decisionTick=" + decisionTick + " decisionAge="
                        + (decisionTick < 0 ? "unavailable" : Long.toString(now - decisionTick))
                        + " facingSince=" + nativeFacingSince[0]);
                facts.put("readiness", "engaged=" + engaged + " observedWhileFacing=" + observedWhileFacing
                        + " distance=" + distance + " facing=" + facing
                        + " tracking=" + trackingCaster + " pursuit=" + nativePursuit);
                facts.put("vision", "canSee=" + MonsterIntelligenceRuntime.canSee(observer, caster.player)
                        + " invisible=" + caster.player.isInvisible() + " glowing=" + caster.player.isCurrentlyGlowing()
                        + " rayEnd=" + PowerCombat.blockedEnd(level, observer, observer.getEyePosition(), caster.player.getEyePosition())
                        + " targetEye=" + caster.player.getEyePosition());
                facts.put("intelligence_movement", MonsterIntelligenceRuntime.movementDiagnostics(observer));
                facts.put("native_range", "followRange=" + observer.getAttributeValue(Attributes.FOLLOW_RANGE)
                        + " distanceSquared=" + observer.distanceToSqr(caster.player));
                facts.put("observer", "uuid=" + observer.getUUID() + " alive=" + observer.isAlive()
                        + " removed=" + observer.isRemoved() + " noAi=" + observer.isNoAi()
                        + " ground=" + observer.onGround() + " entityTick=" + observer.tickCount + " health=" + observer.getHealth()
                        + " swinging=" + observer.swinging + " hurtTime=" + observer.hurtTime);
                facts.put("caster", "uuid=" + caster.player.getUUID() + " alive=" + caster.player.isAlive()
                        + " removed=" + caster.player.isRemoved() + " entityTick=" + caster.player.tickCount
                        + " health=" + caster.player.getHealth()
                        + " creative=" + caster.player.isCreative() + " spectator=" + caster.player.isSpectator());
                var target = observer.getTarget();
                facts.put("target", target == null ? "none" : "uuid=" + target.getUUID()
                        + " type=" + target.getType() + " alive=" + target.isAlive()
                        + " sameCaster=" + (target == caster.player));
                facts.put("look", "active=" + look.isLookingAtTarget() + " wanted=" + look.getWantedX()
                        + "," + look.getWantedY() + "," + look.getWantedZ()
                        + " casterEye=" + caster.player.getEyePosition() + " head=" + observer.getYHeadRot()
                        + " body=" + observer.yBodyRot + " pitch=" + observer.getXRot());
                facts.put("native", "patch=" + nativePatch.getClass().getName() + " stunned=" + nativePatch.isStunned()
                        + " attacking=" + nativeState.attacking() + " inaction=" + nativeState.inaction()
                        + " hurt=" + nativeState.hurt() + " knockDown=" + nativeState.knockDown());
                facts.put("decision", decision.toString());
                facts.put("navigation", "position=" + observer.position() + " velocity=" + observer.getDeltaMovement()
                        + " done=" + observer.getNavigation().isDone() + " moveWanted=" + observer.getMoveControl().hasWanted());
                BeamReadinessObservation.goals(facts, "goal", observer.goalSelector);
                BeamReadinessObservation.goals(facts, "target_goal", observer.targetSelector);
                return facts;
            });
            helper.assertTrue(engaged && observedWhileFacing,
                    "The ordinary native look and cognition owners must engage the visible ranged opponent before casting"
                            + "; distance=" + distance + " facing=" + facing + " tracking=" + trackingCaster
                            + " pursuit=" + nativePursuit + " decision=" + decision);
        }).thenExecute(() -> {
            distanceAtCast[0] = observer.distanceTo(caster.player);
            castAt[0] = level.getGameTime();
            var nativeState = nativePatch.getEntityState();
            helper.assertTrue(!observer.isNoAi() && observer.onGround() && observer.getTarget() == caster.player
                            && distanceAtCast[0] > 12 && distanceAtCast[0] < 24
                            && !observer.swinging && observer.hurtTime == 0 && !nativePatch.isStunned()
                            && !nativeState.attacking() && !nativeState.inaction()
                            && !nativeState.hurt() && !nativeState.knockDown(),
                    "The paid ranged observation starts with ordinary AI, its real target and an uncommitted native body"
                            + "; distance=" + distanceAtCast[0] + " native=" + nativeActionSnapshot(nativePatch)
                            + " movement=" + movementSnapshot(observer));
            // The native BEAM muzzle is sideways and above the eye. Aim that
            // actual ray at the body, not only its wider warning envelope.
            Vec3 aim = aimFromNativeBeamMuzzle(caster.player, observer.getBoundingBox().getCenter());
            caster.player.setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
            caster.player.setYHeadRot(caster.player.getYRot());
            caster.player.setXRot((float) -Math.toDegrees(Math.atan2(aim.y, Math.hypot(aim.x, aim.z))));
            helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, caster.player),
                    "The live observer has legitimate sight of the charging opponent");
            double manaBefore = caster.state().MP;
            int expectedCost = HunterMana.cost(caster.player, PowerAbilities.byId("gaster_blaster").cost());
            helper.assertTrue(!HunterMana.isFree(caster.player) && expectedCost > 0,
                    "The live fixture remains a genuine paid survival caster; cost=" + expectedCost
                            + " caster=" + casterDetails(caster));
            HunterAbilityRegistry.cast(caster.player, PowerAbilities.byId("gaster_blaster").name());
            var beams = level.getEntitiesOfClass(PowerConstructEntity.class,
                    caster.player.getBoundingBox().inflate(8), beam -> beam.ownedBy(caster.player)
                            && beam.kind() == PowerConstructEntity.BLASTER);
            helper.assertTrue(beams.size() == 1 && caster.state().MP < manaBefore,
                    "The ordinary native paid cast is the only source of the live threat; beams=" + beams.size()
                            + " beforeMana=" + manaBefore + " quotedCost=" + expectedCost
                            + " afterCost=" + HunterMana.cost(caster.player, PowerAbilities.byId("gaster_blaster").cost())
                            + " caster=" + casterDetails(caster));
            var beam = beams.getFirst();
            flightObservation.arm(beam);
            Vec3 muzzle = beam.muzzlePosition();
            Vec3 beamEnd = PowerCombat.blockedEnd(level, beam, muzzle,
                    muzzle.add(beam.visualDirection().scale(24)));
            helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, beam)
                            && observer.getBoundingBox().clip(muzzle, beamEnd).isPresent(),
                    "The visible paid construct crosses the actual uninflated body, inside its native 0.45 hit radius"
                            + "; distance=" + distanceAtCast[0] + " observer=" + observer.position()
                            + " origin=" + muzzle + " end=" + beamEnd
                            + " native=" + nativeActionSnapshot(nativePatch));
            start[0] = observer.position();
            side[0] = new Vec3(-beam.visualDirection().z, 0, beam.visualDirection().x).normalize();
        }).thenExecuteFor(45, () -> {
                flightObservation.sample();
                var decision = MonsterIntelligenceRuntime.lastDecision(observer);
                if (decision.isPresent()) {
                    var chosen = decision.orElseThrow();
                    String observed = chosen.action() + "/" + chosen.reason();
                    if (observations.size() < 12 && (observations.isEmpty() || !observations.getLast().startsWith(observed + " ")))
                        observations.add(observed + " t=" + (level.getGameTime() - castAt[0])
                                + " distance=" + observer.distanceTo(caster.player)
                                + " head=" + observer.getYHeadRot() + " body=" + observer.yBodyRot
                                + " canSee=" + MonsterIntelligenceRuntime.canSee(observer, caster.player)
                                + " swinging=" + observer.swinging + " hurtTime=" + observer.hurtTime
                                + " native=" + nativeActionSnapshot(nativePatch));
                    if (chosen.reason().equals("reaction_pending")) pending[0] = true;
                    if (chosen.action() == Action.DODGE) {
                        var now = level.getServer().overworld().getGameTime();
                        var knowledge = MonsterIntelligenceRuntime.mind(observer).orElseThrow()
                                .knowledge(caster.player.getUUID(), "gaster_blaster", now,
                                        MonsterIntelligenceRuntime.settings(level)).orElseThrow();
                        helper.assertTrue(now - knowledge.firstObservedTick() >= chosen.reactionTicks(),
                                "An actual dodge intent cannot predate the observer's finite reaction delay");
                        reacted[0] = true;
                    }
                }
                if (reacted[0]) largestLateralMotion[0] = Math.max(largestLateralMotion[0],
                        Math.abs(observer.position().subtract(start[0]).dot(side[0])));
                if (reacted[0] && navigationSnapshots.size() < 16) {
                    String snapshot = movementSnapshot(observer);
                    if (navigationSnapshots.isEmpty() || !navigationSnapshots.getLast().equals(snapshot))
                        navigationSnapshots.add(snapshot);
                }
        }).thenExecute(() -> {
                helper.assertTrue(pending[0] && reacted[0],
                        "Normal native ticks must pass through noticed reaction delay and then an actual dodge intent; last="
                                + MonsterIntelligenceRuntime.lastDecision(observer) + " pending=" + pending[0]
                                + " reacted=" + reacted[0] + " castDistance=" + distanceAtCast[0]
                                + " finalDistance=" + observer.distanceTo(caster.player) + " observed=" + observations
                                + " final=" + movementSnapshot(observer));
                helper.assertTrue(largestLateralMotion[0] > .25,
                        "Native navigation physically moves across the observed beam lane; lateral="
                                + largestLateralMotion[0] + " start=" + start[0] + " end=" + observer.position()
                                + " navigation=" + navigationSnapshots + " final=" + movementSnapshot(observer));
                long now = level.getServer().overworld().getGameTime();
                var outcome = MonsterIntelligenceRuntime.mind(observer).orElseThrow()
                        .knowledge(caster.player.getUUID(), "gaster_blaster", now,
                                MonsterIntelligenceRuntime.settings(level)).orElseThrow();
                helper.assertTrue(outcome.dodges() + outcome.failedCounters() == 1,
                        "The fired native beam supplies one real evasion or failed-defense outcome, not a guessed success; outcome="
                                + outcome + " health=" + observer.getHealth() + " navigation=" + navigationSnapshots);
                helper.assertTrue(observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == nativeSpeed
                                && observer.getAttributeValue(Attributes.ATTACK_DAMAGE) == nativeDamage
                                && observer.getMaxHealth() == 100,
                        "The decision uses native locomotion without speed, damage or health promotion");
        }).thenSucceed();
    }

    /** Test input only: invert the existing PowerEngine BEAM muzzle placement. */
    private static Vec3 aimFromNativeBeamMuzzle(net.minecraft.server.level.ServerPlayer caster, Vec3 target) {
        Vec3 eye = caster.getEyePosition(), aim = target.subtract(eye).normalize();
        for (int iteration = 0; iteration < 6; iteration++) {
            Vec3 side = new Vec3(-aim.z, 0, aim.x).normalize().scale(.7);
            Vec3 muzzle = eye.add(side).add(0, .35, 0);
            if (PowerCombat.blockedEnd(caster.serverLevel(), caster, eye, muzzle).distanceToSqr(muzzle) > .001)
                muzzle = eye;
            aim = target.subtract(muzzle).normalize();
        }
        return aim;
    }

    /** Retains ordinary-tick source geometry; never calls a combat or learning callback. */
    private static final class BeamFlightObservation {
        private final GameTestHelper helper;
        private final net.minecraft.server.level.ServerPlayer caster;
        private final Mob observer;
        private final BeamReadinessObservation samples = new BeamReadinessObservation(
                "monster_intelligence_beam_flight", "firing_phase_observed",
                "Stored ordinary-tick synchronized geometry only; no cleanup world reads or acceptance");
        private PowerConstructEntity beam;
        private MonsterIntelligenceSavedData saved;
        private net.minecraft.world.phys.AABB castBody, firstKnowledgeBody;
        private long castTick, firstKnowledgeReadTick = -1;
        private int readErrors;
        private boolean emitted;

        BeamFlightObservation(GameTestHelper helper, net.minecraft.server.level.ServerPlayer caster, Mob observer) {
            this.helper = helper; this.caster = caster; this.observer = observer;
        }

        void arm(PowerConstructEntity source) {
            try {
                beam = source; castBody = observer.getBoundingBox(); castTick = helper.getLevel().getGameTime();
                // Readiness already required a real cognition decision. Find its
                // existing mind below; diagnostics never admit or create one.
                saved = MonsterIntelligenceRuntime.data(helper.getLevel());
                sample();
            } catch (RuntimeException | LinkageError failure) { readErrors++; }
        }

        void sample() {
            if (beam == null || saved == null) return;
            try {
                long now = helper.getLevel().getGameTime();
                boolean firing = !beam.isRemoved() && beam.visualAge() >= beam.chargeTicks() && beam.beamLength() > 0;
                samples.sample(now, firing, () -> {
                    var knowledge = saved.find(MonsterIntelligenceRuntime.identity(observer))
                            .flatMap(mind -> mind.knowledge(caster.getUUID(), "gaster_blaster", now, saved.settings()));
                    if (firstKnowledgeBody == null && knowledge.isPresent()) {
                        firstKnowledgeBody = observer.getBoundingBox(); firstKnowledgeReadTick = now;
                    }
                    Vec3 muzzle = beam.muzzlePosition(), direction = beam.visualDirection();
                    Vec3 previewEnd = PowerCombat.blockedEnd(helper.getLevel(), beam, muzzle, muzzle.add(direction.scale(24)));
                    Vec3 synchronizedEnd = muzzle.add(direction.scale(beam.beamLength()));
                    double radius = .45 * beam.blasterWidth();
                    var facts = new java.util.LinkedHashMap<String, Object>();
                    facts.put("clock", "gameTick=" + now + " sinceCast=" + (now - castTick) + " fixtureTick=" + helper.getTick());
                    facts.put("source", "uuid=" + beam.getUUID() + " ability=" + beam.sourceAbility()
                            + " age=" + beam.visualAge() + " charge=" + beam.chargeTicks()
                            + " alive=" + beam.isAlive() + " removed=" + beam.isRemoved() + " firing=" + firing);
                    facts.put("geometry", "muzzle=" + muzzle + " direction=" + direction + " previewEnd=" + previewEnd
                            + " synchronizedEnd=" + synchronizedEnd + " length=" + beam.beamLength() + " hitRadius=" + radius);
                    facts.put("bodies", "atCast=" + castBody + " current=" + observer.getBoundingBox());
                    facts.put("first_knowledge_sample", "readTick=" + firstKnowledgeReadTick + " body=" + firstKnowledgeBody
                            + "; ordinary fixture sample, not the private native outcome watch");
                    facts.put("preview_intersections", "cast=" + castBody.inflate(radius).clip(muzzle, previewEnd).isPresent()
                            + " current=" + observer.getBoundingBox().inflate(radius).clip(muzzle, previewEnd).isPresent()
                            + " firstKnowledge=" + (firstKnowledgeBody != null && firstKnowledgeBody.inflate(radius).clip(muzzle, previewEnd).isPresent()));
                    facts.put("observer", "health=" + observer.getHealth() + " alive=" + observer.isAlive()
                            + " removed=" + observer.isRemoved() + " position=" + observer.position()
                            + " velocity=" + observer.getDeltaMovement() + " controlled=" + PowerOperations.movementControlled(observer));
                    var damage=observer.getLastDamageSource();
                    var attacker=damage==null?null:damage.getEntity();
                    var direct=damage==null?null:damage.getDirectEntity();
                    facts.put("last_damage",damage==null?"none":"kind="+damage.getMsgId()
                            +" attacker="+(attacker==null?"none":attacker.getType()+"/"+attacker.getUUID()+"/"+attacker.position())
                            +" direct="+(direct==null?"none":direct.getType()+"/"+direct.getUUID()+"/"+direct.position()));
                    facts.put("navigation", MonsterIntelligenceRuntime.movementDiagnostics(observer));
                    facts.put("decision", "tick=" + MonsterIntelligenceRuntime.lastDecisionTick(observer)
                            + " value=" + MonsterIntelligenceRuntime.lastDecision(observer));
                    facts.put("knowledge", knowledge.toString());
                    return facts;
                });
            } catch (RuntimeException | LinkageError failure) { readErrors++; }
        }

        void emit() {
            if (emitted) return;
            emitted = true;
            samples.emit();
            new NativeFailureObservation("monster_intelligence_beam_flight/read_errors", LOGGER::info)
                    .capture(() -> java.util.Map.of("count", readErrors));
        }
    }

    /** Passive first/tail samples; cleanup emits only stored facts after the original test ends. */
    private static final class BeamReadinessObservation {
        private static final int FIRST = 32, TAIL = 8, TAIL_INTERVAL = 10, GOALS = 12, VALUE_CHARS = 512;
        private final String scope, milestoneField, description;
        private final java.util.List<java.util.Map<String, ?>> first = new ArrayList<>();
        private final java.util.ArrayDeque<java.util.Map<String, ?>> tail = new java.util.ArrayDeque<>();
        private long polls, lastTick = Long.MIN_VALUE;
        private boolean readinessReached, emitted;

        BeamReadinessObservation() { this("monster_intelligence_beam_precast"); }
        BeamReadinessObservation(String scope) {
            this(scope, "readiness_reached", "Stored pre-cast observations only; no cleanup world reads or acceptance");
        }
        BeamReadinessObservation(String scope, String milestoneField, String description) {
            this.scope = scope; this.milestoneField = milestoneField; this.description = description;
        }

        void sample(long tick, boolean ready, java.util.function.Supplier<java.util.Map<String, Object>> read) {
            polls++;
            readinessReached |= ready;
            if (tick == lastTick || first.size() == FIRST && !ready && tick > lastTick
                    && tick - lastTick < TAIL_INTERVAL) return;
            lastTick = tick;
            java.util.Map<String, Object> facts = new java.util.LinkedHashMap<>();
            try {
                for (var fact : read.get().entrySet()) {
                    String value = String.valueOf(fact.getValue());
                    facts.put(fact.getKey(), value.length() <= VALUE_CHARS ? value
                            : value.substring(0, VALUE_CHARS - 14) + "...[truncated]");
                }
            } catch (RuntimeException failure) {
                facts.put("observation_read_failure", failure.getClass().getName());
            }
            facts.put("poll", polls);
            var snapshot = java.util.Collections.unmodifiableMap(facts);
            if (first.size() < FIRST) first.add(snapshot);
            else {
                if (tail.size() == TAIL) tail.removeFirst();
                tail.addLast(snapshot);
            }
        }

        static void goals(java.util.Map<String, Object> facts, String prefix,
                          net.minecraft.world.entity.ai.goal.GoalSelector selector) {
            var goals = selector.getAvailableGoals().stream()
                    .map(goal -> goal.getPriority() + ":" + goal.isRunning() + ":" + goal.getGoal().getClass().getName())
                    .sorted().toList();
            facts.put(prefix + "_count", goals.size());
            for (int i = 0; i < Math.min(GOALS, goals.size()); i++) facts.put(prefix + "_" + i, goals.get(i));
        }

        void emit() {
            if (emitted) return;
            emitted = true;
            new NativeFailureObservation(scope + "/summary", LOGGER::info).capture(() ->
                    java.util.Map.of("polls", polls, milestoneField, readinessReached,
                            "first_limit", FIRST, "tail_limit", TAIL, "tail_interval_ticks", TAIL_INTERVAL,
                            "goal_limit_per_selector", GOALS, "value_char_limit", VALUE_CHARS,
                            "retained_samples", first.size() + tail.size(),
                            "scope", description));
            int index = 0;
            for (var snapshot : first)
                new NativeFailureObservation(scope + "/first/" + index++, LOGGER::info)
                        .capture(() -> snapshot);
            index = 0;
            for (var snapshot : tail)
                new NativeFailureObservation(scope + "/tail/" + index++, LOGGER::info)
                        .capture(() -> snapshot);
        }
    }

    private static String nativeActionSnapshot(LivingEntityPatch<?> patch) {
        var state = patch.getEntityState();
        return patch.getClass().getSimpleName() + "[stunned=" + patch.isStunned()
                + ", attacking=" + state.attacking() + ", inaction=" + state.inaction()
                + ", hurt=" + state.hurt() + ", knockDown=" + state.knockDown() + "]";
    }

    private static String movementSnapshot(Mob mob) {
        var path = mob.getNavigation().getPath();
        var move = mob.getMoveControl();
        var goals = mob.goalSelector.getAvailableGoals().stream()
                .map(goal -> goal.getPriority() + ":" + goal.isRunning() + ":" + goal.getGoal().getClass().getSimpleName())
                .sorted().toList();
        return "pos=" + mob.position() + " goals=" + goals + " path="
                + (path == null ? "null" : path.getTarget() + "/nodes=" + path.getNodeCount()
                    + "/next=" + path.getNextNodeIndex() + "/reaches=" + path.canReach() + "/done=" + path.isDone())
                + " move=" + move.hasWanted() + "/" + move.getWantedX() + "," + move.getWantedY() + "," + move.getWantedZ()
                + " ground=" + mob.onGround() + " pose=" + mob.getPose()
                + " controlled=" + PowerOperations.movementControlled(mob)
                + " intelligence=" + MonsterIntelligenceRuntime.movementDiagnostics(mob);
    }

    private static <T extends Mob> T stationary(GameTestHelper helper, EntityType<T> type, BlockPos position) {
        T mob = type.create(helper.getLevel());
        helper.assertTrue(mob != null, "Native fixture entity is registered");
        mob.setNoAi(true); mob.setNoGravity(true);
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(position)));
        cleanup(helper, mob::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "Native fixture entity joins the level");
        return mob;
    }

    /** Read-only prepayment planning; the real paid source still has to pass
     * the original native canSee assertions immediately after its one cast. */
    private static boolean nativePointVisible(Mob observer, Vec3 point) {
        var profile = com.huntersandgates.monster.intelligence.MonsterIntelligenceAdapters.profile(observer).orElseThrow();
        var level = observer.level();
        if (!level.hasChunkAt(BlockPos.containing(point))) return false;
        Vec3 eye = observer.getEyePosition(), delta = point.subtract(eye);
        double distance = delta.length(), range = profile.sightRange();
        if (!profile.nightVision() && level.getMaxLocalRawBrightness(BlockPos.containing(point)) < 4) range *= .6;
        if (distance > range) return false;
        if (distance > .5 && Vec3.directionFromRotation(observer.getXRot(), observer.getYHeadRot())
                .dot(delta.normalize()) < Math.cos(Math.toRadians(profile.fieldOfView() / 2))) return false;
        return PowerCombat.blockedEnd((net.minecraft.server.level.ServerLevel)level, observer, eye, point)
                .distanceToSqr(point) < .0001;
    }

    private static String casterDetails(TestHunters fixture) {
        return "alive=" + fixture.player.isAlive() + ", health=" + fixture.player.getHealth()
                + ", mana=" + fixture.state().MP + ", family=" + PowerProfiles.family(fixture.player)
                + ", creative=" + fixture.player.isCreative() + ", spectator=" + fixture.player.isSpectator()
                + ", invisible=" + fixture.player.isInvisible()
                + ", awakened=" + NativeHunterAccess.isAwakened(fixture.player)
                + ", learned=" + NativeHunterAccess.hasLearned(fixture.player, PowerAbilities.byId("gaster_blaster").name())
                + ", action=" + NativeActionCastGate.reason(fixture.player)
                + ", eligible=" + PowerCombat.eligible(fixture.player, PowerFamily.SANS)
                + ", cooldown=" + AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", "gaster_blaster");
    }

    private static void lookForward(Mob mob) {
        mob.setYRot(0); mob.setYHeadRot(0); mob.setYBodyRot(0); mob.setXRot(0);
    }

    private static void wall(GameTestHelper helper, boolean present) {
        for (int x = 0; x <= 7; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(x, y, 4),
                        (present ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
        }
    }

    private static void prepareEarnedSoulWarden(GameTestHelper helper,TestHunters fixture){
        fixture.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
        PowerProfiles.ensureAwakening(fixture.player);
        helper.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(fixture.player)
                        .filter(job->job.id().equals("judgment")).isPresent()&&!fixture.player.hasData(PowerProfiles.FAMILY),
                "Actual native job/claim owns the paid cognitive beam fixture, without a separate power-family grant");
    }

    private static void cleanup(GameTestHelper helper, Runnable action) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close() { if (!closed) { closed = true; action.run(); } }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
        });
    }
}
