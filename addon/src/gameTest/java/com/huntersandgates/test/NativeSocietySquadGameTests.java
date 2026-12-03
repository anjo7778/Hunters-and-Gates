package com.huntersandgates.test;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Uses the pinned native utility, team and movement decisions; no second squad controller. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietySquadGameTests {
    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void nativeHealerRepairsWeakestTeammateBeforeReadyCustomOffense(GameTestHelper helper) {
        try (var healer = fixture(helper, "Healer"); var ally = fixture(helper, "Fighter")) {
            team(healer, ally);
            ally.hunter().setPos(healer.hunter().position().add(2, 0, 2));
            ally.hunter().setHealth(ally.hunter().getMaxHealth() * .15f);
            float health = ally.hunter().getHealth();
            readyOnly(helper, healer, HunterSkillLibrary.Kind.HEAL);
            var before = NativePowerStorage.state(healer.hunter()).orElseThrow();

            HunterCombatAIManager.tickEntity(healer.hunter());

            helper.assertTrue(ally.hunter().getHealth() > health,
                    "The native healer selects and heals its weakest actual teammate");
            nativeActionOnly(helper, healer, before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void nativeTankTauntsThreatAwayFromBacklinerBeforeCustomOffense(GameTestHelper helper) {
        try (var tank = fixture(helper, "Tanker"); var healer = fixture(helper, "Healer")) {
            team(tank, healer);
            healer.hunter().setPos(tank.target().position().add(1, 0, 0));
            healer.hunter().setTarget(tank.target());
            tank.target().setTarget(healer.hunter());
            readyOnly(helper, tank, HunterSkillLibrary.Kind.TAUNT);
            var before = NativePowerStorage.state(tank.hunter()).orElseThrow();

            HunterCombatAIManager.tickEntity(tank.hunter());

            helper.assertTrue(tank.target().getTarget() == tank.hunter()
                            && tank.hunter().hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "Native taunt redirects the hostile mob and grants its native defense");
            nativeActionOnly(helper, tank, before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void nativeDefenseKeepsItsSelectedActionAndOwnResourcePayment(GameTestHelper helper) {
        try (var tank = fixture(helper, "Tanker")) {
            tank.hunter().setHealth(tank.hunter().getMaxHealth() * .15f);
            readyOnly(helper, tank, HunterSkillLibrary.Kind.DEFENSE);
            var before = NativePowerStorage.state(tank.hunter()).orElseThrow();

            HunterCombatAIManager.tickEntity(tank.hunter());

            helper.assertTrue(tank.hunter().hasEffect(MobEffects.DAMAGE_RESISTANCE)
                            && tank.hunter().hasEffect(MobEffects.ABSORPTION),
                    "The native selected defensive skill executes before a ready family attack");
            nativeActionOnly(helper, tank, before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void nativeEscapeKeepsRetreatImpulseAndMovementAftermath(GameTestHelper helper) {
        try (var ranger = fixture(helper, "Ranger")) {
            ranger.hunter().setHealth(ranger.hunter().getMaxHealth() * .15f);
            readyOnly(helper, ranger, HunterSkillLibrary.Kind.ESCAPE);
            var before = NativePowerStorage.state(ranger.hunter()).orElseThrow();
            Vec3 away = ranger.hunter().position().subtract(ranger.target().position()).normalize();

            HunterCombatAIManager.tickEntity(ranger.hunter());

            helper.assertTrue(ranger.hunter().getDeltaMovement().dot(away) > .8
                            && intent(ranger).equals(HunterCombatMovementManager.Intent.RETREAT.name()),
                    "The native escape impulse and post-skill retreat remain authoritative");
            nativeActionOnly(helper, ranger, before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void nativeTeamTargetAdoptionFeedsCustomOffense(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter"); var teammate = fixture(helper, "Fighter")) {
            team(hunter, teammate);
            teammate.hunter().setPos(hunter.hunter().position().add(2, 0, 0));
            teammate.hunter().setTarget(hunter.target());
            hunter.hunter().setTarget(null);
            readyOnly(helper, hunter, HunterSkillLibrary.Kind.STRIKE);

            HunterCombatAIManager.tickEntity(hunter.hunter());

            helper.assertTrue(hunter.hunter().getTarget() == hunter.target()
                            && NativeSocietyCombatGameTests.constructs(hunter.hunter()).size() == 3,
                    "Native team target adoption supplies the actual target for the custom barrage");
            helper.assertTrue(!NativeSocietyPowerBridge.validTarget(hunter.hunter(), teammate.hunter())
                            && teammate.profile().combatSkillsUsed == 0,
                    "The existing native team remains protected and is not given a second action loop");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void offensiveReplacementPaysOnceAndSharesNativeGlobalPacing(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter")) {
            var nativeSkill = readyOnly(helper, hunter, HunterSkillLibrary.Kind.STRIKE);
            HunterCombatAIManager.tickEntity(hunter.hunter());
            var state = NativePowerStorage.state(hunter.hunter()).orElseThrow();
            int fatigue = hunter.profile().combatFatigue;
            long now = helper.getLevel().getGameTime();

            helper.assertTrue(NativeSocietyCombatGameTests.constructs(hunter.hunter()).size() == 3
                            && hunter.profile().combatSkillsUsed == 1 && fatigue > 0
                            && hunter.hunter().getPersistentData().getLong(cooldownKey(nativeSkill)) == 0,
                    "A custom offensive replacement charges once and does not spend the unused native skill");
            helper.assertTrue(!state.ready("bone_barrage", now)
                            && hunter.hunter().getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > now,
                    "The custom deadline and native shared action deadline both advance");
            hunter.hunter().getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, now - 20);
            HunterCombatAIManager.tickEntity(hunter.hunter());
            helper.assertTrue(hunter.profile().combatSkillsUsed == 1 && hunter.profile().combatFatigue == fatigue
                            && state.equals(NativePowerStorage.state(hunter.hunter()).orElseThrow())
                            && NativeSocietyCombatGameTests.constructs(hunter.hunter()).size() == 3,
                    "Another decision request during the native global delay cannot launch or pay again");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void noReadyNativeDecisionStillOffersCustomFallback(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter")) {
            for (var skill : HunterSkillLibrary.skillsFor(hunter.profile())) {
                hunter.hunter().getPersistentData().putLong(cooldownKey(skill), Long.MAX_VALUE);
            }
            openDecision(hunter);

            HunterCombatAIManager.tickEntity(hunter.hunter());

            helper.assertTrue(NativeSocietyCombatGameTests.constructs(hunter.hunter()).size() == 3
                            && hunter.profile().combatSkillsUsed == 1,
                    "A native action window with every class skill cooling down can use its available family ability");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void emptyNativeLoadoutStillOffersCustomFallback(GameTestHelper helper) throws ReflectiveOperationException {
        try (var hunter = fixture(helper, "Fighter")) {
            // The pinned stock pools are nonempty. Scope this compatibility edge to a single
            // synchronous call, restoring the native table before another entity can tick.
            Field field = HunterSkillLibrary.class.getDeclaredField("CLASS_POOLS");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            var pools = (Map<String, List<HunterSkillLibrary.Skill>>) field.get(null);
            var original = pools.put("fighter", List.of());
            try {
                openDecision(hunter);
                HunterCombatAIManager.tickEntity(hunter.hunter());
                helper.assertTrue(hunter.profile().combatSkillLoadout.isEmpty()
                                && NativeSocietyCombatGameTests.constructs(hunter.hunter()).size() == 3
                                && hunter.profile().combatSkillsUsed == 1,
                        "An empty native skill list retains the guarded family fallback");
            } finally {
                pools.put("fighter", original);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void missingOrNeutralTargetCannotOpenTheFallbackWindow(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter")) {
            var sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "Passive target fixture exists");
            sheep.setPos(hunter.target().position());
            sheep.setNoAi(true);
            helper.getLevel().addFreshEntity(sheep);
            var before = NativePowerStorage.state(hunter.hunter()).orElseThrow();
            try {
                for (int pass = 0; pass < 2; pass++) {
                    hunter.hunter().setTarget(pass == 0 ? null : sheep);
                    openDecision(hunter);
                    HunterCombatAIManager.tickEntity(hunter.hunter());
                    helper.assertTrue(hunter.hunter().getTarget() == null && hunter.profile().combatSkillsUsed == 0
                                    && hunter.profile().combatFatigue == 0
                                    && before.equals(NativePowerStorage.state(hunter.hunter()).orElseThrow())
                                    && NativeSocietyCombatGameTests.constructs(hunter.hunter()).isEmpty(),
                            "No native valid target means no fallback effects, deadlines or resource payment");
                }
            } finally {
                sheep.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void retreatKeepsNativeCoverPositionWhileAllowingRangedPower(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter"); var cover = fixture(helper, "Tanker");
             var lane = longRangeLane(helper, hunter)) {
            team(hunter, cover);
            // Keep the cover inside the template's already tracked chunk footprint.
            // Loading the longer attack lane does not immediately expose a moved ally to the native team query.
            cover.hunter().setPos(hunter.hunter().position().add(0, 0, 4));
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(HunterEntity.class,
                            hunter.hunter().getBoundingBox().inflate(30), HunterPresenceManager::isSocietyCombatant)
                            .contains(cover.hunter()),
                    "The healthy frontline cover is present in the real native team query before the retreat decision");
            hunter.hunter().setHealth(hunter.hunter().getMaxHealth() * .2f);
            HunterCombatMovementManager.tick(hunter.hunter());
            Vec3 destination = destination(hunter);
            helper.assertTrue(intent(hunter).equals(HunterCombatMovementManager.Intent.RETREAT.name())
                            && destination.distanceTo(hunter.target().position())
                            > cover.hunter().distanceTo(hunter.target()),
                    "Native retreat chooses cover behind the healthy frontline teammate");
            assertShortcutRejected(helper, hunter, "An offensive blink cannot reverse native retreat");

            assertCastReady(helper, hunter, "bone_barrage");
            helper.assertTrue(PowerEngine.castNpc(hunter.hunter(), PowerCatalog.get().abilities().get("bone_barrage")),
                    "A ranged power can cast at the visible distant target while retreating");
            helper.assertTrue(intent(hunter).equals(HunterCombatMovementManager.Intent.RETREAT.name())
                            && destination(hunter).equals(destination),
                    "The ranged cast preserves the native cover destination and retreat intent");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void tankProtectionAndBacklineSpacingRejectOffensiveShortcut(GameTestHelper helper) {
        try (var tank = fixture(helper, "Tanker"); var healer = fixture(helper, "Healer")) {
            team(tank, healer);
            // Keep the actual team query inside the template's already tracked chunks.
            // This diagonal still exceeds Shortcut's six-block range plus its two-block margin.
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            Vec3 start = new Vec3(origin.getX() + 1.2, origin.getY() + 2, origin.getZ() + 1.2);
            tank.hunter().setPos(start);
            tank.target().setPos(start.add(6, 0, 6));
            healer.hunter().setPos(start.add(5, 0, 5));
            helper.assertTrue(tank.hunter().distanceTo(tank.target()) > 8
                            && healer.hunter().distanceTo(tank.target()) < 6,
                    "The protected backliner is genuinely threatened while the hostile remains beyond Shortcut's distance threshold");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(HunterEntity.class, tank.hunter().getBoundingBox().inflate(30))
                            .contains(healer.hunter()),
                    "The threatened healer is visible to the real native team query before its movement decision");
            HunterCombatMovementManager.tick(tank.hunter());
            helper.assertTrue(intent(tank).equals(HunterCombatMovementManager.Intent.PROTECT.name()),
                    "The native tank chooses to protect its threatened backliner");
            assertShortcutRejected(helper, tank, "Offensive teleport cannot abandon a native protection position");
        }
        for (String role : List.of("Mage", "Ranger", "Healer")) {
            try (var backliner = fixture(helper, role); var lane = longRangeLane(helper, backliner)) {
                HunterCombatMovementManager.tick(backliner.hunter());
                assertShortcutRejected(helper, backliner, "Native " + role + " spacing is not replaced by a forward blink");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_squad", timeoutTicks = 40)
    public static void freshNativeFrontlineApproachCanUseShortcut(GameTestHelper helper) {
        try (var hunter = fixture(helper, "Fighter"); var lane = longRangeLane(helper, hunter)) {
            HunterCombatMovementManager.tick(hunter.hunter());
            helper.assertTrue(intent(hunter).equals(HunterCombatMovementManager.Intent.CHASE.name()),
                    "The native frontline goal authorizes an approach to the distant target");
            var tag = hunter.hunter().getPersistentData();
            long until = tag.getLong(HunterCombatMovementManager.TAG_INTENT_UNTIL);
            tag.putLong(HunterCombatMovementManager.TAG_INTENT_UNTIL, helper.getLevel().getGameTime());
            assertShortcutRejected(helper, hunter, "Expired native approach cannot authorize a new blink");
            tag.putLong(HunterCombatMovementManager.TAG_INTENT_UNTIL, until);
            Vec3 before = hunter.hunter().position();

            assertCastReady(helper, hunter, "shortcut");
            helper.assertTrue(PowerEngine.castNpc(hunter.hunter(), PowerCatalog.get().abilities().get("shortcut")),
                    "Fresh target-matching native pursuit permits a supported, collision-checked Shortcut");
            helper.assertTrue(hunter.hunter().position().z > before.z + 4
                            && hunter.profile().combatSkillsUsed == 1,
                    "The permitted Shortcut advances toward the target and pays exactly one native action");
        }
        helper.succeed();
    }

    private static NativeSocietyCombatGameTests.Fixture fixture(GameTestHelper helper, String role) {
        var fixture = NativeSocietyCombatGameTests.fixture(helper, PowerFamily.SANS);
        fixture.profile().hunterClass = role;
        fixture.profile().level = 81;
        fixture.profile().combatPersonality = "AGGRESSIVE";
        fixture.profile().combatStrategy = role.equals("Healer") ? "TRIAGE" : "PRESSURE";
        HunterSkillLibrary.ensureCombatProfile(fixture.profile());
        HunterPresenceManager.syncIdentity(fixture.profile(), fixture.hunter(), helper.getLevel().getGameTime());
        NativeSocietyPowerBridge.observeMastery(fixture.profile());
        fixture.hunter().setHealth(fixture.hunter().getMaxHealth());
        fixture.target().getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        fixture.target().setHealth(1000);
        openDecision(fixture);
        return fixture;
    }

    /** The stock empty template is only eight blocks long; isolate a real sixteen-block lane above it. */
    private static TestLane longRangeLane(GameTestHelper helper, NativeSocietyCombatGameTests.Fixture fixture) {
        var level = helper.getLevel();
        var original = new LinkedHashMap<BlockPos, BlockState>();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int x = 1; x <= 4; x++) for (int z = 0; z <= 20; z++) for (int y = 13; y <= 18; y++) {
            BlockPos position = origin.offset(x, y, z);
            level.getChunkAt(position); // Test setup loads its complete lane; production casts never do this.
            original.put(position, level.getBlockState(position));
            level.setBlock(position, (y == 13 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }
        fixture.hunter().setPos(origin.getX() + 2.5, origin.getY() + 14, origin.getZ() + 1.5);
        fixture.target().setPos(fixture.hunter().position().add(0, 0, 16));
        return new TestLane(level, original);
    }

    private record TestLane(ServerLevel level, Map<BlockPos, BlockState> original) implements AutoCloseable {
        @Override public void close() {
            original.forEach((position, block) -> level.setBlock(position, block, 3));
        }
    }

    private static void team(NativeSocietyCombatGameTests.Fixture first, NativeSocietyCombatGameTests.Fixture second) {
        UUID group = UUID.randomUUID();
        first.profile().presenceGroupId = group;
        second.profile().presenceGroupId = group;
        for (var fixture : List.of(first, second)) {
            HunterPresenceManager.syncIdentity(fixture.profile(), fixture.hunter(), fixture.hunter().level().getGameTime());
        }
        second.target().discard();
        second.hunter().setTarget(first.target());
    }

    private static HunterSkillLibrary.Skill readyOnly(GameTestHelper helper,
            NativeSocietyCombatGameTests.Fixture fixture, HunterSkillLibrary.Kind kind) {
        var skills = HunterSkillLibrary.skillsFor(fixture.profile());
        var chosen = skills.stream().filter(skill -> skill.kind() == kind && !skill.major()).findFirst();
        helper.assertTrue(chosen.isPresent(), "The pinned native class loadout contains a non-major " + kind);
        for (var skill : skills) {
            fixture.hunter().getPersistentData().putLong(cooldownKey(skill), skill == chosen.orElseThrow() ? 0 : Long.MAX_VALUE);
        }
        openDecision(fixture);
        return chosen.orElseThrow();
    }

    private static void openDecision(NativeSocietyCombatGameTests.Fixture fixture) {
        var tag = fixture.hunter().getPersistentData();
        long now = fixture.hunter().level().getGameTime();
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        tag.putLong(HunterCombatAIManager.TAG_LAST_DECISION, now - 20);
    }

    private static void nativeActionOnly(GameTestHelper helper, NativeSocietyCombatGameTests.Fixture fixture,
            NativePowerState before) {
        helper.assertTrue(fixture.profile().combatSkillsUsed == 1 && fixture.profile().combatFatigue > 0
                        && !fixture.hunter().getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL)
                        .startsWith("huntersgates:")
                        && before.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                        && NativeSocietyCombatGameTests.constructs(fixture.hunter()).isEmpty(),
                "Only the selected native support action pays fatigue and advances its own counters");
    }

    private static void assertShortcutRejected(GameTestHelper helper,
            NativeSocietyCombatGameTests.Fixture fixture, String message) {
        var before = NativePowerStorage.state(fixture.hunter()).orElseThrow();
        Vec3 position = fixture.hunter().position(), destination = destination(fixture);
        String intent = intent(fixture);
        int fatigue = fixture.profile().combatFatigue;
        assertCastReady(helper, fixture, "shortcut");
        helper.assertTrue(fixture.hunter().distanceTo(fixture.hunter().getTarget()) > 8,
                "The rejected Shortcut has a live target beyond melee range");
        helper.assertTrue(!PowerEngine.castNpc(fixture.hunter(), PowerCatalog.get().abilities().get("shortcut"))
                        && before.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                        && fixture.profile().combatFatigue == fatigue && fixture.hunter().position().equals(position)
                        && intent(fixture).equals(intent) && destination(fixture).equals(destination), message);
    }

    private static void assertCastReady(GameTestHelper helper,
            NativeSocietyCombatGameTests.Fixture fixture, String abilityId) {
        var hunter = fixture.hunter();
        var state = NativePowerStorage.state(hunter).orElseThrow();
        long now = helper.getLevel().getGameTime();
        helper.assertTrue(NativeSocietyPowerBridge.canUseAbility(hunter, PowerCatalog.get().abilities().get(abilityId))
                        && NativeSocietyPowerBridge.validTarget(hunter, hunter.getTarget()),
                abilityId + " has permitted mastery and a valid hostile target");
        helper.assertTrue(PowerCombat.hasLoadedLineOfSight(hunter, hunter.getTarget()),
                abilityId + " has unobstructed loaded line of sight through the test lane");
        helper.assertTrue(state.ready(abilityId, helper.getLevel().getServer().overworld().getGameTime())
                        && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) <= now
                        && hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE) < 50,
                abilityId + " has ready custom and native deadlines and sufficient native fatigue capacity");
    }

    private static String intent(NativeSocietyCombatGameTests.Fixture fixture) {
        return fixture.hunter().getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT);
    }

    private static Vec3 destination(NativeSocietyCombatGameTests.Fixture fixture) {
        var tag = fixture.hunter().getPersistentData();
        return new Vec3(tag.getDouble(HunterCombatMovementManager.TAG_DEST_X),
                tag.getDouble(HunterCombatMovementManager.TAG_DEST_Y), tag.getDouble(HunterCombatMovementManager.TAG_DEST_Z));
    }

    private static String cooldownKey(HunterSkillLibrary.Skill skill) {
        return "hs_ai_cd_" + skill.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }
}
