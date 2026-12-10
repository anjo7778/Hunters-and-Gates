package com.huntersandgates.test;

import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.NativeDungeonIntelligence;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Native instance creation, native spawn/track admission, and real body/animation/save boundaries. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeDungeonIntelligenceGameTests {
    private static final String BATCH = "monster_intelligence_native";
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:grey_fang_cave");
    private static final ResourceLocation POOL = ResourceLocation.parse("slrdungeons:grey_fang_cave_normal");
    private record Fixture(DungeonInstanceSavedData owner, DungeonInstanceSavedData.Instance instance,
            DungeonInstanceSavedData.EncounterState encounter) {}
    private NativeDungeonIntelligenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeDungeonIntelligenceRequiresActualEncounterPopulation(GameTestHelper helper) {
        Fixture first = instance(helper), other = instance(helper);
        var a = spawn(helper, first, first.encounter(), "grey_fang", new BlockPos(1, 2, 1), true);
        var b = spawn(helper, first, first.encounter(), "cave_gnawer", new BlockPos(3, 2, 1), true);
        var secondEncounter = first.instance().createEncounter("second", POOL, false, 1, 1).value();
        helper.assertTrue(secondEncounter != null && secondEncounter.activate(), "The native owner creates a separate active encounter");
        var c = spawn(helper, first, secondEncounter, "stone_rat", new BlockPos(5, 2, 1), true);
        var d = spawn(helper, other, other.encounter(), "grey_fang", new BlockPos(1, 2, 4), true);
        var pending = spawn(helper, first, first.encounter(), "grey_fang", new BlockPos(3, 2, 4), false);
        helper.assertTrue(a.getPersistentData().contains(DungeonMobLevelAdapter.ENCOUNTER_TAG, Tag.TAG_STRING),
                "The actual native spawn adapter writes an encounter string, not a guessed UUID tag");
        helper.assertTrue(NativeDungeonIntelligence.allied(a, b),
                "Different reviewed cave species in the same real active population may communicate");
        helper.assertTrue(!NativeDungeonIntelligence.allied(a, c) && !NativeDungeonIntelligence.allied(a, d),
                "A different encounter or instance never becomes allied through species, proximity or names");
        helper.assertTrue(!NativeDungeonIntelligence.allied(a, pending),
                "Native spawn markers before authoritative population tracking are insufficient proof");
        first.encounter().untrackMob(b.getUUID());
        helper.assertTrue(!NativeDungeonIntelligence.allied(a, b),
                "Removing actual native population membership immediately revokes cooperation");
        first.encounter().trackMob(b.getUUID());
        // This is a membership boundary check, not a pathfinding command. The
        // template wall can stop Mob.move before it leaves the occupied volume.
        b.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(12, 2, 1))));
        helper.assertTrue(first.instance().occupiedVolumes().stream()
                        .noneMatch(volume -> volume.contains(b.blockPosition())),
                "The boundary fixture is physically outside its actual native occupied volume");
        helper.assertTrue(!NativeDungeonIntelligence.allied(a, b),
                "A tracked identity physically outside its occupied native instance is not a local defender");
        first.encounter().markCompleted();
        helper.assertTrue(NativeDungeonIntelligence.observeAndPlan(a, null).isEmpty(),
                "A completed native encounter cannot keep issuing preparation plans");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = BATCH)
    public static void nativeDungeonIntelligenceRemembersOnlyVisitedSpaceAcrossBodyReload(GameTestHelper helper) {
        Fixture fixture = instance(helper);
        var defender = spawn(helper, fixture, fixture.encounter(), "grey_fang", new BlockPos(3, 2, 2), true);
        var enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 4));
        enemy.setNoGravity(true);
        cleanup(helper, enemy::discard);
        defender.move(MoverType.SELF, new Vec3(0, -.1, 0));
        var initial = NativeDungeonIntelligence.observeAndPlan(defender, null).orElseThrow();
        helper.assertTrue(initial.visitedPositions() == 1 && !initial.threatened() && initial.fallback().isEmpty(),
                "A new defender knows only its actual standing place, not its native room map or unseen enemy");
        Vec3 knownOrigin = initial.objective();
        defender.move(MoverType.SELF, new Vec3(0, -.1, 2));
        defender.setYRot(-135); defender.setYHeadRot(-135); defender.setXRot(0);
        helper.assertTrue(MonsterIntelligenceRuntime.canSee(defender, enemy),
                "The test's nearby threat is genuinely in the defender's current view");
        var observed = NativeDungeonIntelligence.observeAndPlan(defender, enemy).orElseThrow();
        helper.assertTrue(observed.visitedPositions() == 2 && observed.objective().equals(knownOrigin)
                        && observed.threatened() && observed.fallback().orElseThrow().equals(knownOrigin),
                "The fallback is a previously occupied, currently visible safe tile farther from the observed threat");

        UUID identity = defender.getUUID();
        var encoded = defender.saveWithoutId(new CompoundTag());
        defender.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        // The real entity manager retires its UUID at the next native tick.
        // Loading a second body in this same callback would test duplicate-UUID
        // rejection rather than persistence of an unloaded surviving defender.
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(fixture.encounter().trackedMobs().contains(identity),
                    "Unloading a living defender preserves authoritative native encounter membership");
            var restored = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("slrdungeons:grey_fang"))
                    .create(helper.getLevel());
            helper.assertTrue(restored != null, "The pinned native defender can be restored");
            restored.load(encoded); restored.setNoAi(true);
            cleanup(helper, restored::discard);
            helper.assertTrue(helper.getLevel().addFreshEntity(restored),
                    "The native encounter owner accepts its same tracked body UUID after actual entity NBT reload");
            restored.move(MoverType.SELF, new Vec3(0, -.1, 0));
            var reopened = NativeDungeonIntelligence.observeAndPlan(restored, enemy).orElseThrow();
            helper.assertTrue(restored.getUUID().equals(identity) && reopened.visitedPositions() == 2
                            && reopened.objective().equals(knownOrigin),
                    "Entity persistence keeps preparation with the surviving native identity without creating a new population");
            for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(3, y, 3), Blocks.STONE);
            helper.assertTrue(NativeDungeonIntelligence.observeAndPlan(restored, enemy).orElseThrow().fallback().isEmpty(),
                    "A newly obstructed remembered position is not treated as usable cover or a wall-crossing retreat");
            for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(3, y, 3), Blocks.AIR);

            var untouched = restored.getPersistentData().getCompound(NativeDungeonIntelligence.MEMORY_KEY).copy();
            restored.getPersistentData().getCompound(NativeDungeonIntelligence.MEMORY_KEY).putInt("schema", 99);
            helper.assertTrue(NativeDungeonIntelligence.observeAndPlan(restored, enemy).isEmpty()
                            && restored.getPersistentData().getCompound(NativeDungeonIntelligence.MEMORY_KEY).getInt("schema") == 99,
                    "Unknown preparation schemas remain untouched and cannot grant tactical knowledge");
            restored.getPersistentData().put(NativeDungeonIntelligence.MEMORY_KEY, untouched);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void nativeDungeonIntelligenceReadsOnlyCommittedNativeMeleeWindup(GameTestHelper helper) {
        Fixture fixture = instance(helper);
        var attacker = spawn(helper, fixture, fixture.encounter(), "grey_fang", new BlockPos(3, 2, 3), true);
        var victim = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 5));
        victim.setNoGravity(true);
        cleanup(helper, victim::discard);
        double health = attacker.getMaxHealth(), damage = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
        attacker.setNoAi(false);
        helper.assertTrue(NativeDungeonIntelligence.currentAttack(attacker).isEmpty(),
                "Idle creatures expose no predicted future native attack");
        helper.assertTrue(attacker.doHurtTarget(victim), "The creature's real native method commits its delayed melee strike");
        var cue = NativeDungeonIntelligence.currentAttack(attacker).orElseThrow();
        helper.assertTrue(cue.remainingWindup() >= 0 && cue.remainingWindup() <= 100 && cue.sequence() > 0
                        && cue.threatenedArea().contains(attacker.getBoundingBox().getCenter()),
                "Only an existing native swing exposes its bounded real timing and nearby body footprint");
        var same = NativeDungeonIntelligence.currentAttack(attacker).orElseThrow();
        helper.assertTrue(cue.sequence() == same.sequence() && cue.cue().equals(same.cue())
                        && attacker.getMaxHealth() == health && attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage,
                "Reading the same commitment cannot create a new attack, replay sequence or stat boost");
        attacker.setNoAi(true);
        helper.assertTrue(NativeDungeonIntelligence.currentAttack(attacker).isEmpty(),
                "A disabled native attacker cannot keep advertising a strike its native impact owner will cancel");
        helper.succeed();
    }

    private static Fixture instance(GameTestHelper helper) {
        var owner = DungeonInstanceSavedData.get(helper.getLevel().getServer());
        var result = owner.create(DUNGEON, helper.getLevel().dimension(), helper.getLevel().getSeed(),
                1, helper.getLevel().getGameTime());
        helper.assertTrue(result.success() && result.value() != null, "The real native instance owner admits the disposable fixture");
        var instance = result.value();
        cleanup(helper, () -> owner.remove(instance.id()));
        var bounds = new DungeonInstanceSavedData.Bounds(helper.absolutePos(new BlockPos(0, 1, 0)),
                helper.absolutePos(new BlockPos(7, 7, 7)));
        helper.assertTrue(instance.addOccupiedVolume(bounds), "The actual occupied native volume is recorded by its owner");
        var encounter = instance.createEncounter("intelligence_fixture", POOL, false, 1, 1).value();
        helper.assertTrue(encounter != null && encounter.activate(), "The native encounter owner activates the fixture population");
        return new Fixture(owner, instance, encounter);
    }
    private static Mob spawn(GameTestHelper helper, Fixture fixture, DungeonInstanceSavedData.EncounterState encounter,
            String type, BlockPos position, boolean track) {
        var specification = new DungeonMobLevelAdapter.SpawnSpec(fixture.instance().id().toString(),
                encounter.key(), "fixture_" + UUID.randomUUID(), DungeonMobLevelAdapter.MobRole.NORMAL, 1);
        var result = DungeonMobLevelAdapter.spawnExact(helper.getLevel(), ResourceLocation.parse("slrdungeons:" + type),
                helper.absolutePos(position), 0, specification);
        helper.assertTrue(result.succeeded() && result.mob() != null,
                "The pinned native spawn owner creates and admits the exact creature: " + result.message());
        Mob mob = result.mob();
        cleanup(helper, mob::discard);
        mob.setNoAi(true);
        if (track) {
            helper.assertTrue(encounter.trackMob(mob.getUUID()), "The native encounter owner records the actual spawned UUID");
            // Exactly the native DungeonEncounterRuntime spawn/track completion handshake.
            mob.getPersistentData().remove(DungeonMobLevelAdapter.PENDING_TRACK_TAG);
        }
        return mob;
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
