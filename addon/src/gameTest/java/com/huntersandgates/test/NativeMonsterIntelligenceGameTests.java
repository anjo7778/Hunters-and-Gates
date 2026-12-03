package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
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

/** Native geometry, entity, damage and save contracts for the intelligence adapter. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMonsterIntelligenceGameTests {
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
        helper.assertTrue(!reopened.state().reportPresenceKnowledge(home, lease.id(), witness, report, now)
                        && reopened.state().groupKnowledge(home, now).getFirst().exposures() == 1,
                "A repeated physical report after reload cannot teach the colony a second time");
        helper.assertTrue(reopened.state().summary().population() == state.summary().population(),
                "Knowledge persistence does not create another guard or alter the conserved population");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void monsterIntelligenceLearnsActualPaidBlasterCueOnceAndKeepsOcclusion(GameTestHelper helper) {
        var level = helper.getLevel();
        var caster = TestHunters.awakened(helper);
        cleanup(helper, () -> { PowerCombat.clear(caster.player); caster.close(); });
        caster.player.setNoGravity(true);
        caster.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 1))));
        caster.player.setYRot(0); caster.player.setYHeadRot(0); caster.player.setXRot(0);
        level.addNewPlayer(caster.player);
        PowerProfiles.assignForTest(caster.player, PowerFamily.SANS);
        caster.state().MP = HunterMana.maximum(caster.player);

        var visible = stationary(helper, EntityType.ZOMBIE, new BlockPos(2, 2, 6));
        var hidden = stationary(helper, EntityType.ZOMBIE, new BlockPos(6, 2, 6));
        visible.setYRot(180); visible.setYHeadRot(180);
        hidden.setYRot(180); hidden.setYHeadRot(180);
        // This fixture keeps both native brains active; actual terrain stabilizes
        // the hidden observer instead of asking a NoAI entity to run decisions.
        for (int x = 5; x <= 7; x++) for (int z = 5; z <= 7; z++) {
            for (int y = 2; y <= 6; y++) {
                if (x != 6 || z != 6 || y == 6) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
        visible.setNoAi(false); hidden.setNoAi(false);
        visible.setTarget(caster.player);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(visible, caster.player)
                        && !MonsterIntelligenceRuntime.canSee(hidden, caster.player),
                "Only the exposed observer can actually see the native caster");
        double manaBefore = caster.state().MP;
        HunterAbilityRegistry.cast(caster.player, PowerAbilities.byId("gaster_blaster").name());
        var constructs = level.getEntitiesOfClass(PowerConstructEntity.class,
                caster.player.getBoundingBox().inflate(8), entity -> entity.ownedBy(caster.player)
                        && entity.kind() == PowerConstructEntity.BLASTER);
        helper.assertTrue(constructs.size() == 1 && caster.state().MP < manaBefore,
                "The real learned native cast creates one blaster and spends native mana");

        helper.runAfterDelay(22, () -> {
            long now = level.getServer().overworld().getGameTime();
            var settings = MonsterIntelligenceRuntime.settings(level);
            var visibleMind = MonsterIntelligenceRuntime.mind(visible).orElseThrow();
            var knowledge = visibleMind.knowledge(caster.player.getUUID(), "gaster_blaster", now, settings);
            helper.assertTrue(knowledge.isPresent() && knowledge.orElseThrow().directExposures() == 1,
                    "Ordinary native ticks sense the committed charge once, not once per scanned frame");
            var hiddenMind = MonsterIntelligenceRuntime.mind(hidden).orElseThrow();
            helper.assertTrue(hiddenMind.knowledge(caster.player.getUUID(), "gaster_blaster", now, settings).isEmpty(),
                    "Opaque terrain prevents direct identification of the caster and hidden blaster");
            helper.succeed();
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
                    "Native projectile collision actually applies the attributed hit");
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

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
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
        PowerProfiles.assignForTest(controller.player, PowerFamily.fromId("telekinesis").orElseThrow());
        PowerProfiles.assignForTest(attacker.player, PowerFamily.SANS);
        controller.state().MP = HunterMana.maximum(controller.player);
        attacker.state().MP = HunterMana.maximum(attacker.player);

        var observer = stationary(helper, EntityType.ZOMBIE, new BlockPos(2, 2, 6));
        observer.setNoAi(false); observer.setYRot(180); observer.setYHeadRot(180);
        observer.setTarget(controller.player);
        double originalSpeed = observer.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double controlMana = controller.state().MP;
        HunterAbilityRegistry.cast(controller.player, PowerAbilities.byId("telekinesis_1").name());
        helper.assertTrue(PowerOperations.movementControlled(observer)
                        && controller.state().MP < controlMana
                        && AbilityCooldowns.isOnCooldown(controller.player, "huntersgates", "telekinesis_1"),
                "An actual learned paid control holds the native creature and owns its native cooldown");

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
            HunterAbilityRegistry.cast(controller.player, PowerAbilities.byId("telekinesis_1").name());
            helper.assertTrue(controller.state().MP == beforeRetry
                            && AbilityCooldowns.isOnCooldown(controller.player, "huntersgates", "telekinesis_1")
                            && observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == originalSpeed,
                    "Cognition preserves native cooldown rejection, paid resources and creature speed");
            helper.succeed();
        });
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
                .thenExecute(() -> startNavigationFixture(helper, center));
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
        PowerProfiles.assignForTest(caster.player, PowerFamily.SANS);
        caster.state().MP = HunterMana.maximum(caster.player);

        var observer = EntityType.CAVE_SPIDER.create(level);
        helper.assertTrue(observer != null, "The reviewed native insectoid is registered");
        observer.setPos(Vec3.atBottomCenterOf(center.offset(0, 0, 10)));
        observer.setYRot(180); observer.setYHeadRot(180);
        // A larger fixture health pool permits checking movement even if the real
        // attack still lands; the intelligence layer must preserve this baseline.
        observer.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        observer.setHealth(100);
        cleanup(helper, observer::discard);
        helper.assertTrue(level.addFreshEntity(observer), "The live movement observer joined the native level");
        observer.setTarget(caster.player);
        double nativeSpeed = observer.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double nativeDamage = observer.getAttributeValue(Attributes.ATTACK_DAMAGE);

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!observer.isNoAi() && observer.onGround(),
                    "The observation starts with ordinary AI and actual physical ground support");
            Vec3 aim = observer.getBoundingBox().getCenter().subtract(caster.player.getEyePosition()).normalize();
            caster.player.setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
            caster.player.setYHeadRot(caster.player.getYRot());
            caster.player.setXRot((float) -Math.toDegrees(Math.atan2(aim.y, Math.hypot(aim.x, aim.z))));
            helper.assertTrue(MonsterIntelligenceRuntime.canSee(observer, caster.player),
                    "The live observer has legitimate sight of the charging opponent");
            double manaBefore = caster.state().MP;
            HunterAbilityRegistry.cast(caster.player, PowerAbilities.byId("gaster_blaster").name());
            var beams = level.getEntitiesOfClass(PowerConstructEntity.class,
                    caster.player.getBoundingBox().inflate(8), beam -> beam.ownedBy(caster.player)
                            && beam.kind() == PowerConstructEntity.BLASTER);
            helper.assertTrue(beams.size() == 1 && caster.state().MP < manaBefore,
                    "The ordinary native paid cast is the only source of the live threat");
            var beam = beams.getFirst();
            Vec3 start = observer.position();
            Vec3 side = new Vec3(-beam.visualDirection().z, 0, beam.visualDirection().x).normalize();
            boolean[] reacted = {false}, pending = {false};
            double[] largestLateralMotion = {0};
            helper.onEachTick(() -> {
                var decision = MonsterIntelligenceRuntime.lastDecision(observer);
                if (decision.isPresent()) {
                    var chosen = decision.orElseThrow();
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
                        Math.abs(observer.position().subtract(start).dot(side)));
            });
            helper.runAfterDelay(45, () -> {
                helper.assertTrue(pending[0] && reacted[0],
                        "Normal native ticks must pass through noticed reaction delay and then an actual dodge intent; last="
                                + MonsterIntelligenceRuntime.lastDecision(observer));
                helper.assertTrue(largestLateralMotion[0] > .25,
                        "Native navigation physically moves across the observed beam lane; lateral="
                                + largestLateralMotion[0] + " start=" + start + " end=" + observer.position());
                helper.assertTrue(observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == nativeSpeed
                                && observer.getAttributeValue(Attributes.ATTACK_DAMAGE) == nativeDamage
                                && observer.getMaxHealth() == 100,
                        "The decision uses native locomotion without speed, damage or health promotion");
                helper.succeed();
            });
        });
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

    private static void lookForward(Mob mob) {
        mob.setYRot(0); mob.setYHeadRot(0); mob.setXRot(0);
    }

    private static void wall(GameTestHelper helper, boolean present) {
        for (int x = 0; x <= 7; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(x, y, 4),
                        (present ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
        }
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
