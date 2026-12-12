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
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("fire").orElseThrow())) {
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
                for (String id : List.of("fire_1", "ice_1", "wind_1")) {
                    var ability = PowerCatalog.get().abilities().get(id);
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
                helper.assertTrue(!PowerRuntime.chain(fixture.hunter, original),
                        "A retained retired Lightning definition cannot authorize a chain for the actual native Mage");
            } finally { NeoForge.EVENT_BUS.unregister(observe); }
            helper.assertTrue(hits.isEmpty()&&target.getHealth()==targetHealth&&closer.getHealth()==closerHealth
                            &&neutral.getHealth()==neutralHealth&&fixture.hunter.getTarget()==target
                            &&fixture.profile.combatFatigue==0&&fixture.profile.combatSkillsUsed==0,
                    "Denied retired chains preserve the real native target, every hostile/bystander and actual resources");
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
        try (Fixture fixture = fixture(helper, PowerFamily.fromId("super_speed").orElseThrow())) {
            var movement = fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED);
            double originalMovement = movement.getValue();
            var afterimage=PowerCatalog.get().abilities().get("super_speed_2").steps().getFirst();
            helper.assertTrue(afterimage.type()==PowerCatalog.Operator.DECOY
                            &&!PowerRuntime.buff(fixture.hunter,"super_speed_2",afterimage)
                            &&PowerRuntime.activeCount(fixture.hunter)==0&&movement.getValue()==originalMovement,
                    "Afterimage Rush's actual decoy step cannot be relabeled as an attribute buff");
            var velocity=PowerCatalog.get().abilities().get("super_speed_1");
            var buff=velocity.steps().stream().filter(step->step.type()==PowerCatalog.Operator.BUFF).findFirst().orElseThrow();
            helper.assertTrue(PowerRuntime.buff(fixture.hunter, velocity.id(), buff)
                            && movement.getValue() > originalMovement,
                    "Managed hunter receives the temporary native attribute modifier");
            setFixtureClass(fixture,"Fighter");
            PowerRuntime.tick(new ServerTickEvent.Post(() -> true, helper.getLevel().getServer()));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter) == 0
                            && Math.abs(movement.getValue() - originalMovement) < .000001,
                    "Changing the actual native class clears its now-invalid timed effects and restores attributes");

            LivingEntity target = fixture.track(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 2)));
            fixture.hunter.setTarget(target);
            helper.assertTrue(!PowerRuntime.buff(fixture.hunter, velocity.id(), buff), "An off-class Assassin buff cannot bypass the current native Fighter");
            setFixtureClass(fixture,"Assassin");
            helper.assertTrue(PowerRuntime.buff(fixture.hunter, velocity.id(), buff), "Second permitted fixture effect begins");
            UUID buffSession = PowerCombat.castSession(fixture.hunter);
            fixture.profile.status = HunterLifeStatus.RETIRED;
            PowerCombat.npcTick(new EntityTickEvent.Post(fixture.hunter));
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter)==0
                            && !PowerCombat.isCurrentSession(fixture.hunter,buffSession)
                            && Math.abs(movement.getValue()-originalMovement)<.000001,
                    "Retirement removes its own timed modifiers and invalidates the session");
            fixture.profile.status = HunterLifeStatus.ACTIVE;
            setFixtureClass(fixture,"Mage");
            helper.assertTrue(PowerEngine.execute(fixture.hunter, PowerCatalog.get().abilities().get("fire_1")),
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

    private static Fixture fixture(GameTestHelper helper,PowerFamily family){
        var original=NativeSocietyCombatGameTests.fixture(helper,family);
        var fixture=new Fixture(original.data(),original.profile(),original.hunter(),new ArrayList<>(),original);
        try{
            var role=java.util.Arrays.stream(com.huntersandgates.classes.HunterRole.values())
                    .filter(r->r.skills().stream().map(id->PowerCatalog.get().abilities().get(id)).anyMatch(a->a.family().equals(family.id())))
                    .findFirst().orElse(com.huntersandgates.classes.HunterRole.MAGE);
            setFixtureClass(fixture,role==com.huntersandgates.classes.HunterRole.TANKER?"Tanker":role.displayName());
            fixture.profile.level=41;
            if(family==PowerFamily.SPIRIT_ARSENAL||family==PowerFamily.SANS){
                fixture.profile.level=100;
                NativeSocietyMonarchFixtures.qualifyWithExplicitNpcOptIn(helper,fixture.hunter,family==PowerFamily.SANS?"judgment":"creation");
            }
            com.huntersandgates.society.NativeSocietyPowerBridge.observeMastery(fixture.profile);
            fixture.hunter.getPersistentData().putDouble("int",100);
            fixture.hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY,Long.MAX_VALUE);
            fixture.hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION,Long.MAX_VALUE);
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.eligible(fixture.hunter)
                            &&com.huntersandgates.classes.HunterClassAccess.role(fixture.hunter).isPresent(),
                    "Fixture is an actual native managed class with canonical identity and resources");
            return fixture;
        }catch(RuntimeException|Error failure){fixture.close();throw failure;}
    }
    private static void setFixtureClass(Fixture fixture,String role){
        fixture.profile.hunterClass=role;fixture.hunter.getEntityData().set(HunterEntity.DATA_HunterClass,role);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile,
                           HunterEntity hunter, List<LivingEntity> others,NativeSocietyCombatGameTests.Fixture nativeFixture) implements AutoCloseable {
        <T extends LivingEntity> T track(T entity) {
            entity.setNoGravity(true);
            others.add(entity);
            return entity;
        }
        @Override public void close() {
            try{others.forEach(Entity::discard);}finally{nativeFixture.close();}
        }
    }
}
