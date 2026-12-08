package com.huntersandgates.test;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.util.MageCombatHelper;

/** Shared world operations exercised with actual managed native NPCs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPowerRuntimeGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void rejectedConstructSpawnsDoNotSpendNativeResources(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS)) {
            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            fixture.hunter.setTarget(target);
            fixture.hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
            List<PowerConstructEntity> rejected = new ArrayList<>();
            Consumer<EntityJoinLevelEvent> reject = event -> {
                if (event.getEntity() instanceof PowerConstructEntity construct && construct.ownedBy(fixture.hunter)) {
                    rejected.add(construct);
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, reject);
            try {
                for (String id : List.of("bone_barrage", "gaster_blaster", "spirit_arsenal")) {
                    var ability = PowerCatalog.get().abilities().get(id);
                    setFixtureFamily(fixture, ability.family());
                    var before = NativePowerStorage.state(fixture.hunter).orElseThrow();
                    int attempted = rejected.size();
                    helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability),
                            "A canceled world spawn does not count as a performed " + id);
                    helper.assertTrue(rejected.size() > attempted && rejected.stream().allMatch(Entity::isRemoved)
                                    && PowerCombat.activeConstructs(fixture.hunter) == 0,
                            "The operator reached native spawning and discarded its rejected constructs");
                    helper.assertTrue(NativePowerStorage.state(fixture.hunter).orElseThrow().equals(before)
                                    && fixture.profile.combatFatigue == 0 && fixture.profile.combatSkillsUsed == 0
                                    && fixture.hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) == 0,
                            "Canceled allocation leaves fatigue, cooldown and skill-use counters unchanged");
                }
            } finally {
                NeoForge.EVENT_BUS.unregister(reject);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chainStartsAtNativeTargetAndLeavesNeutralBystandersAlone(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.LIGHTNING)) {
            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            LivingEntity closer = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 2)));
            LivingEntity neutral = fixture.track(helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 3)));
            fixture.hunter.setTarget(target);
            helper.assertTrue(fixture.hunter.getTarget() == target && NativeHunterAccess.isValidTarget(fixture.hunter, target)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, target),
                    "Primary target is native-valid and visible inside the test structure");
            float targetHealth = target.getHealth(), closerHealth = closer.getHealth(), neutralHealth = neutral.getHealth();
            var original = PowerCatalog.get().abilities().get("arc_lightning").steps().getFirst();
            var parameters = new LinkedHashMap<>(original.parameters());
            parameters.put("jumps", new JsonPrimitive(1));
            var single = new PowerCatalog.Step(original.type(), Map.copyOf(parameters));

            helper.assertTrue(!PowerRuntime.chain(fixture.hunter, single), "Unregistered NPC helper specifications cannot bypass ability admission");
            var hits = new ArrayList<LivingEntity>();
            Consumer<LivingIncomingDamageEvent> observe = event -> {
                if(event.getSource().getEntity()==fixture.hunter)hits.add(event.getEntity());
            };
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, observe);
            try {
                helper.assertTrue(PowerRuntime.chain(fixture.hunter, original), "Managed chain executes against its native target");
            } finally { NeoForge.EVENT_BUS.unregister(observe); }
            helper.assertTrue(!hits.isEmpty() && hits.getFirst()==target && target.getHealth()<targetHealth,
                    "The primary target stays the native selected enemy, not the nearest enemy");
            helper.assertTrue(neutral.getHealth() == neutralHealth,
                    "A nearby neutral civilian/animal is not selected as an incidental power target");
        }
        helper.succeed();
    }

    /** Native query regression only: the additional predicate cannot replace native hostility or visibility. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void eligibleHostileSelectionSurvivesCrowdedNearestLimit(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.LIGHTNING)) {
            var crowd = new ArrayList<LivingEntity>();
            for (int x = 3; x <= 5; x++) for (int z = 1; z <= 3; z++) {
                crowd.add(fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 2, z))));
            }
            LivingEntity first = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            LivingEntity second = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 3)));
            LivingEntity neutral = fixture.track(helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4)));
            fixture.hunter.setTarget(crowd.getFirst());
            helper.assertTrue(crowd.stream().allMatch(enemy -> NativeHunterAccess.isValidTarget(fixture.hunter, enemy)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, enemy)
                            && fixture.hunter.distanceToSqr(enemy) < fixture.hunter.distanceToSqr(first)),
                    "Nine closer genuine native hostiles satisfy the unfiltered search");
            helper.assertTrue(NativeHunterAccess.isValidTarget(fixture.hunter, first)
                            && NativeHunterAccess.isValidTarget(fixture.hunter, second)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, first)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, second)
                            && fixture.hunter.distanceToSqr(first) < fixture.hunter.distanceToSqr(second)
                            && fixture.hunter.distanceToSqr(second) <= 16 * 16,
                    "Both farther candidates are ordered, loaded and natively eligible");
            var ordinary = PowerTargets.hostiles(fixture.hunter, 16, 8);
            helper.assertTrue(ordinary.size() == 8 && !ordinary.contains(first) && !ordinary.contains(second),
                    "The existing nearest-eight limit excludes the farther eligible pair");
            helper.assertTrue(ordinary.equals(PowerTargets.hostiles(fixture.hunter, 16, 8, enemy -> true)),
                    "An accept-all additional predicate preserves the ordinary native query");
            java.util.function.Predicate<LivingEntity> relation = enemy -> enemy == first || enemy == second;
            var before = NativePowerStorage.state(fixture.hunter).orElseThrow();
            var position = fixture.hunter.position();
            var originalTarget = fixture.hunter.getTarget();
            int fatigue = fixture.profile.combatFatigue;
            helper.assertTrue(PowerTargets.hostiles(fixture.hunter, 16, 8, relation).equals(List.of(first, second))
                            && PowerTargets.hostiles(fixture.hunter, 16, 1, relation).equals(List.of(first))
                            && PowerTargets.hostiles(fixture.hunter, 16, 0, relation).isEmpty()
                            && PowerTargets.hostiles(fixture.hunter, 16, 8, enemy -> false).isEmpty(),
                    "Additional eligibility precedes nearest-target truncation, preserving ordering and limits");
            helper.assertTrue(!NativeHunterAccess.isValidTarget(fixture.hunter, neutral)
                            && PowerTargets.hostiles(fixture.hunter, 16, 8, enemy -> enemy == neutral).isEmpty(),
                    "A caller predicate cannot make a native-invalid neutral entity hostile");
            helper.assertTrue(fixture.hunter.getTarget() == originalTarget
                            && fixture.hunter.position().equals(position)
                            && NativePowerStorage.state(fixture.hunter).orElseThrow().equals(before)
                            && fixture.profile.combatFatigue == fatigue,
                    "The read-only target query does not switch targets, move or spend native resources");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void formationReleasesTowardValidatedTargetInsteadOfBodyGaze(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SPIRIT_ARSENAL)) {
            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            LivingEntity nearerEnemy = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 2)));
            fixture.hunter.setTarget(target);
            fixture.hunter.setYRot(0);
            fixture.hunter.setXRot(0);
            helper.assertTrue(NativeHunterAccess.isValidTarget(fixture.hunter, nearerEnemy)
                            && fixture.hunter.distanceToSqr(nearerEnemy) < fixture.hunter.distanceToSqr(target)
                            && PowerTargets.aimed(fixture.hunter, 32) == target,
                    "The native selected target stays authoritative despite a nearer hostile on the same bearing");
            helper.assertTrue(PowerEngine.execute(fixture.hunter, PowerCatalog.get().abilities().get("spirit_arsenal")),
                    "Managed formation allocates its bounded native-target constructs");
            var blades = constructs(helper, fixture.hunter);
            helper.assertTrue(blades.size() == 3, "Three formation blades exist");
            // Advance only these constructs so unrelated native AI cannot rotate the fixture's body.
            for (int tick = 0; tick < 16; tick++) blades.forEach(PowerConstructEntity::tick);
            var first = blades.stream().filter(PowerConstructEntity::flying).findFirst().orElseThrow();
            var expectedDirection = target.getEyePosition().subtract(first.position()).normalize();
            var releasedDirection = first.getDeltaMovement().normalize();
            helper.assertTrue(releasedDirection.dot(expectedDirection) > .999999
                            && releasedDirection.dot(fixture.hunter.getLookAngle()) < .5,
                    "The first blade converges from its actual orbit position on the native target while the hunter looks south");
            fixture.hunter.setTarget(null);
            for (int tick = 0; tick < 15; tick++) {
                blades.stream().filter(blade -> !blade.flying() && !blade.isRemoved()).forEach(PowerConstructEntity::tick);
            }
            helper.assertTrue(blades.stream().filter(blade -> blade != first).allMatch(Entity::isRemoved),
                    "Unreleased blades are discarded if the native target disappears");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void ownedHuntersUseTheirOwnIntelligence(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.SANS); TestHunters owner = TestHunters.awakened(helper)) {
            helper.getLevel().addNewPlayer(owner.player);
            owner.state().Intelligence = 1_000_000;
            fixture.hunter.getPersistentData().putDouble("int", 100);
            float independent = PowerEngine.damage(fixture.hunter, 3);
            fixture.hunter.setOwnerUUID(owner.player.getUUID());
            helper.assertTrue(fixture.hunter.getOwner() == owner.player && MageCombatHelper.intelligence(fixture.hunter) > 100,
                    "Fixture reproduces native owner-based intelligence resolution");
            helper.assertTrue(Math.abs(independent - 9.5f) < .001f
                            && PowerEngine.damage(fixture.hunter, 3) == independent,
                    "A managed hunter's power damage remains based on its own intelligence");
            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            fixture.hunter.setTarget(target);
            helper.assertTrue(NativeHunterAccess.hurt(fixture.hunter, target, 2)
                            && target.getLastHurtByMob() == fixture.hunter,
                    "Managed magic retains the hunter as its attacker instead of crediting the player owner");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void familyChangesAndInactiveCharactersInvalidateTemporaryCombat(GameTestHelper helper) {
        try (Fixture fixture = fixture(helper, PowerFamily.LIGHTNING)) {
            var movement = fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED);
            double originalMovement = movement.getValue();
            var buff = PowerCatalog.get().abilities().get("lightning_mantle").steps().getFirst();
            helper.assertTrue(PowerRuntime.buff(fixture.hunter, "lightning_mantle", buff)
                            && movement.getValue() > originalMovement,
                    "Managed hunter receives the temporary native attribute modifier");
            setFixtureFamily(fixture, PowerFamily.SANS.id());
            PowerRuntime.tick(new ServerTickEvent.Post(() -> true, helper.getLevel().getServer()));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 0
                            && Math.abs(movement.getValue() - originalMovement) < .000001,
                    "Changing the authoritative family clears previous timed effects and restores attributes");

            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            fixture.hunter.setTarget(target);
            helper.assertTrue(!PowerRuntime.buff(fixture.hunter, "lightning_mantle", buff), "Another family's buff cannot bypass its assigned family");
            setFixtureFamily(fixture, PowerFamily.LIGHTNING.id());
            helper.assertTrue(PowerRuntime.buff(fixture.hunter, "lightning_mantle", buff), "Second permitted fixture effect begins");
            UUID buffSession = PowerCombat.castSession(fixture.hunter);
            fixture.profile.status = HunterLifeStatus.RETIRED;
            PowerCombat.npcTick(new EntityTickEvent.Post(fixture.hunter));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter)==0
                            && !PowerCombat.isCurrentSession(fixture.hunter,buffSession)
                            && Math.abs(movement.getValue()-originalMovement)<.000001,
                    "Retirement removes its own timed modifiers and invalidates the session");
            fixture.profile.status = HunterLifeStatus.ACTIVE;
            setFixtureFamily(fixture, PowerFamily.SANS.id());
            helper.assertTrue(PowerEngine.execute(fixture.hunter, PowerCatalog.get().abilities().get("bone_barrage")),
                    "Constructs begin while the native character is active");
            UUID session = PowerCombat.castSession(fixture.hunter);
            var constructs = constructs(helper, fixture.hunter);
            fixture.profile.status = HunterLifeStatus.RETIRED;
            PowerCombat.npcTick(new EntityTickEvent.Post(fixture.hunter));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 0 && constructs.stream().allMatch(Entity::isRemoved)
                            && !PowerCombat.isCurrentSession(fixture.hunter, session)
                            && Math.abs(movement.getValue() - originalMovement) < .000001,
                    "Retirement invalidates timed effects, outstanding constructs and the cast session");
        }
        helper.succeed();
    }

    private static List<PowerConstructEntity> constructs(GameTestHelper helper, HunterEntity hunter) {
        return helper.getLevel().getEntitiesOfClass(PowerConstructEntity.class,
                hunter.getBoundingBox().inflate(32), construct -> construct.ownedBy(hunter));
    }

    private static Fixture fixture(GameTestHelper helper, PowerFamily family) {
        var data = HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG disposable runtime hunter", "E", "Mage");
        profile.status = HunterLifeStatus.ACTIVE;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        profile.power = 100;
        profile.potential = 50;
        profile.level = 41;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                100, 200, 50, 0, 0, 0, 0));
        carrier.hg$setPowers(new NativePowerState(profile.hunterId, family.id(), 0, Map.of()).observeMastery(profile.level));
        data.putHunterProfile(profile);
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        if (hunter == null) throw new AssertionError("Missing native hunter entity type");
        var position = helper.absolutePos(new BlockPos(2, 2, 2));
        hunter.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
        hunter.setNoGravity(true);
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
        hunter.getPersistentData().putDouble("int", 100);
        // Initialize the actual native resource fields before holding fixture decisions.
        HunterCombatAIManager.applyProfile(hunter, profile);
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
        hunter.getEntityData().set(HunterEntity.DATA_Rank, "E");
        hunter.getEntityData().set(HunterEntity.DATA_HunterClass, "Mage");
        profile.presenceEntityId = hunter.getUUID();
        helper.getLevel().addFreshEntity(hunter);
        helper.assertTrue(PowerCombat.eligible(hunter, family), "Fixture is an eligible native managed hunter");
        return new Fixture(data, profile, hunter, new ArrayList<>());
    }

    /** Deliberate fixture fabrication; production mutation cannot replace an assigned family. */
    private static void setFixtureFamily(Fixture fixture,String family) {
        var carrier = (NativeGrowthCarrier) (Object) fixture.profile;
        carrier.hg$setPowers(new NativePowerState(fixture.profile.hunterId,family,0,Map.of())
                .observeMastery(fixture.profile.level));
        com.huntersandgates.society.SocietyPowerAccess.portfolio(fixture.hunter);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile,
                           HunterEntity hunter, List<LivingEntity> others) implements AutoCloseable {
        <T extends LivingEntity> T track(T entity) {
            entity.setNoGravity(true);
            others.add(entity);
            return entity;
        }
        @Override public void close() {
            PowerCombat.clear(hunter);
            hunter.discard();
            others.forEach(Entity::discard);
            SocietyHunterProfile current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
