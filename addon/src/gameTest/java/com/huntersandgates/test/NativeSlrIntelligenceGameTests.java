package com.huntersandgates.test;

import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.NativeMonsterProfiles;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.DemonEntity;
import net.solocraft.entity.DemonKnightEntity;
import net.solocraft.entity.OrcEntity;

/** Real pinned creatures and their own attack/phase APIs, in both full runtime profiles. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSlrIntelligenceGameTests {
    private static final String BATCH = "monster_intelligence_native";
    private static final String DUNGEON_MOB = "fr.saruki.slrdungeons.entity.mob.DungeonMobEntity";
    private static final String DUNGEON_BOSS = "fr.saruki.slrdungeons.entity.boss.DungeonBossEntity";
    private static final Map<String, String> SLR_ROSTER = Map.of(
            "orc", "OrcEntity", "green_orc", "GreenOrcEntity", "high_orc", "HighOrcEntity",
            "demon", "DemonEntity", "demon_knight", "DemonKnightEntity",
            "steel_fang_wolf", "SteelFangWolfEntity", "steel_fanged_lycan", "SteelFangedLycanEntity",
            "stone_golem", "StoneGolemEntity", "mini_gem_golem", "MiniGemGolemEntity",
            "skeleton_warrior", "SkeletonWarriorEntity");

    private NativeSlrIntelligenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeSlrIntelligenceAdmitsReviewedCreaturesWithoutStatChanges(GameTestHelper helper) {
        for (var row : SLR_ROSTER.entrySet()) {
            var mob = nativeMob(helper, "sololeveling:" + row.getKey(), new BlockPos(3, 2, 3));
            helper.assertTrue(mob.getClass().getName().equals("net.solocraft.entity." + row.getValue()),
                    "Each admitted registry type has its reviewed concrete native implementation: " + row.getKey());
            var before = attributes(mob);
            helper.assertTrue(NativeMonsterProfiles.profile(mob).isPresent()
                            && MonsterIntelligenceRuntime.supported(mob)
                            && MonsterIntelligenceRuntime.mind(mob).isPresent(),
                    "The actual SLR creature joins persistent cognition: " + row.getKey());
            helper.assertTrue(attributes(mob).equals(before) && !NativeMonsterProfiles.actionLocked(mob)
                            && NativeMonsterProfiles.movementPriority(mob) == 0,
                    "An idle creature gains no health, damage or speed and keeps its native attack boundary");
            mob.discard();
        }
        // Sillad's encounter owner also controls world admission; querying an unsupported
        // implementation must not require bypassing that native spawn restriction.
        var sovereign = (Mob) BuiltInRegistries.ENTITY_TYPE
                .get(ResourceLocation.parse("sololeveling:sillad_boss")).create(helper.getLevel());
        helper.assertTrue(sovereign != null, "The real Sillad implementation is registered");
        cleanup(helper, sovereign::discard);
        helper.assertTrue(NativeMonsterProfiles.profile(sovereign).isEmpty()
                        && !MonsterIntelligenceRuntime.supported(sovereign),
                "Sillad's complete native combat/navigation manager is not replaced by a generic movement goal");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeSlrIntelligenceYieldsToNativeAttackAnimations(GameTestHelper helper) {
        var orc = (OrcEntity) nativeMob(helper, "sololeveling:orc", new BlockPos(2, 2, 2));
        var demon = (DemonEntity) nativeMob(helper, "sololeveling:demon", new BlockPos(4, 2, 2));
        var knight = (DemonKnightEntity) nativeMob(helper, "sololeveling:demon_knight", new BlockPos(6, 2, 2));
        var baseline = attributes(orc);
        helper.assertTrue(!NativeMonsterProfiles.actionLocked(orc)
                        && !NativeMonsterProfiles.actionLocked(demon)
                        && !NativeMonsterProfiles.actionLocked(knight),
                "The pinned constructors' real idle sentinels permit a tactical movement window");

        orc.animationprocedure = "attack";
        demon.getEntityData().set(DemonEntity.SHOOT, true);
        knight.animationprocedure = "attack";
        helper.assertTrue(NativeMonsterProfiles.actionLocked(orc)
                        && NativeMonsterProfiles.actionLocked(demon)
                        && NativeMonsterProfiles.actionLocked(knight),
                "A native procedure, shooting commitment and the knight's animation each retain ownership");
        helper.assertTrue(orc.animationprocedure.equals("attack")
                        && demon.getEntityData().get(DemonEntity.SHOOT)
                        && knight.animationprocedure.equals("attack"),
                "Reading attack locks does not cancel or rewrite native actions");

        orc.animationprocedure = "empty";
        orc.setAnimation("attack");
        helper.assertTrue(NativeMonsterProfiles.actionLocked(orc)
                        && orc.getSyncedAnimation().equals("attack"),
                "A synchronized attack still owns movement after the separate procedure becomes idle");
        orc.setAnimation("undefined");
        demon.getEntityData().set(DemonEntity.SHOOT, false);
        knight.animationprocedure = "empty";
        helper.assertTrue(!NativeMonsterProfiles.actionLocked(orc)
                        && !NativeMonsterProfiles.actionLocked(demon)
                        && !NativeMonsterProfiles.actionLocked(knight)
                        && attributes(orc).equals(baseline),
                "Only the native action completion reopens movement, without changing the creature's stats");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeDungeonIntelligenceHonorsEveryNativeState(GameTestHelper helper) {
        for (String id : List.of("grey_fang", "cave_gnawer", "stone_rat", "alpha_grey_fang")) {
            var mob = nativeMob(helper, "slrdungeons:" + id, new BlockPos(3, 2, 3));
            boolean boss = id.equals("alpha_grey_fang");
            helper.assertTrue(mob.getClass().getName().equals(boss ? DUNGEON_BOSS : DUNGEON_MOB),
                    "The real dungeon registry uses the reviewed class for " + id);
            var baseline = attributes(mob);
            helper.assertTrue(MonsterIntelligenceRuntime.supported(mob)
                            && MonsterIntelligenceRuntime.mind(mob).isPresent()
                            && NativeMonsterProfiles.profile(mob).orElseThrow().exceptional() == boss
                            && NativeMonsterProfiles.movementPriority(mob) == 1,
                    "Dungeon cognition retains the native Float/StateAwareMelee priority boundary");
            setState(mob, "CHASE");
            helper.assertTrue(!NativeMonsterProfiles.actionLocked(mob),
                    "An actual native chase window permits navigation tactics");
            for (String state : List.of("BASIC_ATTACK", "SPECIAL_ATTACK", "RECOVERY", "STUNNED",
                    "PHASE_TRANSITION", "DEAD")) {
                setState(mob, state);
                helper.assertTrue(NativeMonsterProfiles.actionLocked(mob)
                                && ((Enum<?>) call(mob, "state")).name().equals(state),
                        "The intelligence reader preserves native state ownership during " + state);
            }
            setState(mob, "IDLE");
            mob.getPersistentData().putLong("slrdungeons_cinematic_hold", helper.getLevel().getGameTime() + 40);
            helper.assertTrue(NativeMonsterProfiles.actionLocked(mob),
                    "A native boss arrival hold cannot be interrupted by a movement order");
            mob.getPersistentData().remove("slrdungeons_cinematic_hold");
            helper.assertTrue(!NativeMonsterProfiles.actionLocked(mob) && attributes(mob).equals(baseline),
                    "Native completion releases the tactical window without a rank or stat adjustment");
            mob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeDungeonIntelligencePreservesExistingAbilityController(GameTestHelper helper) {
        var wolf = nativeMob(helper, "slrdungeons:grey_fang", new BlockPos(3, 2, 2));
        var target = nativeMob(helper, "minecraft:zombie", new BlockPos(3, 2, 6));
        var before = attributes(wolf);
        Object controller = call(wolf, "abilityController");
        var abilities = List.copyOf((List<?>) call(controller, "abilities"));
        helper.assertTrue(abilities.size() == 2 && !(Boolean) call(controller, "isBusy"),
                "The pinned cave wolf starts with its two actual native abilities");
        Method force = method(controller.getClass(), "forceStart", wolf.getClass(), String.class, LivingEntity.class);
        helper.assertTrue((Boolean) invoke(force, controller, wolf, "fang_rush", target),
                "The wolf's own controller starts its existing fang rush");
        Object active = call(controller, "active");
        helper.assertTrue(active != null && (Boolean) call(controller, "isBusy")
                        && NativeMonsterProfiles.actionLocked(wolf),
                "A genuine active native ability retains movement ownership");
        MonsterIntelligenceRuntime.mind(wolf).orElseThrow();
        helper.assertTrue(call(controller, "active") == active
                        && List.copyOf((List<?>) call(controller, "abilities")).equals(abilities)
                        && attributes(wolf).equals(before),
                "Admitting intelligence neither interrupts the cast nor adds abilities, damage, speed or health");
        invoke(method(controller.getClass(), "interrupt", wolf.getClass()), controller, wolf);
        setState(wolf, "IDLE");
        helper.assertTrue(!(Boolean) call(controller, "isBusy") && !NativeMonsterProfiles.actionLocked(wolf),
                "Movement is available after the native controller itself releases the ability");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 130, batch = BATCH)
    public static void nativeDungeonIntelligenceYieldsDuringRealBossPhaseChange(GameTestHelper helper) {
        var boss = nativeMob(helper, "slrdungeons:alpha_grey_fang", new BlockPos(3, 2, 3));
        helper.assertTrue((Integer) call(boss, "phase") == 1,
                "The real Alpha Grey Fang begins in its native first phase");
        double maxHealth = boss.getMaxHealth();
        double attackDamage = boss.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double nativeSpeed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var attacker = nativeMob(helper, "minecraft:husk", new BlockPos(3, 2, 7));
        // Pinned dungeon creatures intentionally ignore source-less environmental damage.
        // A real entity-sourced hit uses their normal damage contract and records the wound.
        helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(attacker), 1),
                "A native accepted wound starts the boss's own health/phase progression");
        boss.setHealth(boss.getMaxHealth() * .3f);
        // No native phase field, ability state or phase trigger is written here.
        // Ordinary entity ticks must perform the actual 40% phase transition.
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                        (Integer) call(boss, "phase") == 2
                                && ((Enum<?>) call(boss, "state")).name().equals("PHASE_TRANSITION"),
                        "The native boss itself enters its health-triggered phase transition"))
                .thenExecute(() -> {
                    helper.assertTrue(NativeMonsterProfiles.actionLocked(boss) && boss.isInvulnerable(),
                            "The intelligence adapter yields throughout the native protected transition");
                    MonsterIntelligenceRuntime.mind(boss).orElseThrow();
                    helper.assertTrue(boss.getMaxHealth() == maxHealth
                                    && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == attackDamage
                                    && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == nativeSpeed,
                            "Cognition does not install a phase stat bonus");
                }).thenWaitUntil(() -> helper.assertTrue(
                        ((Enum<?>) call(boss, "state")).name().equals("IDLE") && !boss.isInvulnerable(),
                        "The native phase timer, not intelligence, completes the transition"))
                .thenExecute(() -> helper.assertTrue((Integer) call(boss, "phase") == 2
                                && !NativeMonsterProfiles.actionLocked(boss)
                                && boss.getMaxHealth() == maxHealth,
                        "A later tactical window resumes while the existing boss phase is preserved"))
                .thenSucceed();
    }

    private static Mob nativeMob(GameTestHelper helper, String id, BlockPos point) {
        var key = ResourceLocation.parse(id);
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(key), "Required pinned native type is registered: " + id);
        var entity = BuiltInRegistries.ENTITY_TYPE.get(key).create(helper.getLevel());
        helper.assertTrue(entity instanceof Mob, "The registered native creature can be created: " + id);
        var mob = (Mob) entity;
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(point)));
        cleanup(helper, mob::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "The real native creature joins the fixture: " + id);
        return mob;
    }

    private static List<Double> attributes(Mob mob) {
        return List.of((double) mob.getHealth(), (double) mob.getMaxHealth(),
                mob.getAttributeValue(Attributes.ATTACK_DAMAGE), mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
    }

    private static void setState(Mob mob, String state) {
        var stateType = method(mob.getClass(), "state").getReturnType();
        Object value = null;
        for (Object candidate : stateType.getEnumConstants())
            if (((Enum<?>) candidate).name().equals(state)) value = candidate;
        if (value == null) throw new IllegalStateException("Pinned native state is missing: " + state);
        invoke(method(mob.getClass(), "setState", stateType), mob, value);
    }
    private static Object call(Object owner, String name) { return invoke(method(owner.getClass(), name), owner); }
    private static Method method(Class<?> owner, String name, Class<?>... parameters) {
        try { return owner.getMethod(name, parameters); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Pinned native API changed: " + name, failure); }
    }
    private static Object invoke(Method method, Object owner, Object... arguments) {
        try { return method.invoke(owner, arguments); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Pinned native API failed: " + method.getName(), failure); }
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
