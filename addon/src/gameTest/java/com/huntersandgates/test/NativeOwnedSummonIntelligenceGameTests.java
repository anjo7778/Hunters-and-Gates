package com.huntersandgates.test;

import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.OwnedSummonIntelligence;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Paid temporary creatures use bounded ephemeral cognition under their existing lease owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeOwnedSummonIntelligenceGameTests {
    private static final String BATCH = "monster_intelligence_native";
    private static final String ABILITY = "beast_summoning_1";

    private NativeOwnedSummonIntelligenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void scriptedSummonGroundSupportRefusesAirCeilingsWallsAndLedges(GameTestHelper helper) {
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        var pet = EntityType.SKELETON.create(helper.getLevel());
        helper.assertTrue(pet != null, "The original summon body type exists");
        pet.setPos(Vec3.atBottomCenterOf(helper.absolutePos(floor.above())).add(.1, 0, 0));
        pet.setNoAi(true);
        cleanup(helper, pet::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(pet), "The ordinary NoAI body joins its actual floor");
        Vec3 position = pet.position(), velocity = pet.getDeltaMovement(), step = new Vec3(.18, 0, 0);
        helper.assertTrue(!pet.onGround() && !pet.isNoGravity() && OwnedSummonIntelligence.safeStep(pet, step),
                "Immediate real foot contact admits a supported scripted step without requiring a fabricated ground flag");

        helper.setBlock(floor, Blocks.AIR);
        helper.setBlock(floor.below(), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 4, 3), Blocks.STONE);
        helper.assertTrue(!PowerCombat.hasLoadedBlockSupport(helper.getLevel(), pet)
                        && !OwnedSummonIntelligence.safeStep(pet, step),
                "Side walls, a ceiling and ground a full block below cannot stand in for contact at the feet");
        helper.setBlock(floor, Blocks.STONE);
        helper.assertTrue(PowerCombat.hasLoadedBlockSupport(helper.getLevel(), pet)
                        && !OwnedSummonIntelligence.safeStep(pet, step),
                "Restoring real support does not permit a step into the adjacent wall");
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.AIR);
        helper.setBlock(floor.above(), Blocks.WATER);
        helper.assertTrue(!OwnedSummonIntelligence.safeStep(pet, step), "A liquid destination remains forbidden");
        helper.setBlock(floor.above(), Blocks.AIR);
        helper.assertTrue(OwnedSummonIntelligence.safeStep(pet, step) && pet.position().equals(position)
                        && pet.getDeltaMovement().equals(velocity) && pet.isNoAi() && !pet.isNoGravity() && !pet.onGround(),
                "Support queries never move the body or change its native AI, gravity, velocity or ground flag");

        BlockPos overlapFloor = new BlockPos(3, 1, 6);
        helper.setBlock(overlapFloor, Blocks.STONE);
        helper.setBlock(overlapFloor.east().above(), Blocks.STONE);
        var hovering = EntityType.SKELETON.create(helper.getLevel());
        helper.assertTrue(hovering != null, "The wall-overlap control uses the original summon body type");
        hovering.setPos(Vec3.atBottomCenterOf(helper.absolutePos(overlapFloor.above())).add(.25, .05, 0));
        hovering.setNoAi(true);
        cleanup(helper, hovering::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(hovering), "The separate wall-overlap body joins normally");
        Vec3 away = new Vec3(-.18, 0, 0), hoverPosition = hovering.position(), hoverVelocity = hovering.getDeltaMovement();
        helper.assertTrue(!hovering.onGround() && !hovering.isNoGravity()
                        && !PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), hovering, hovering.getBoundingBox())
                        && PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), hovering, hovering.getBoundingBox().move(away)),
                "A side wall overlaps the current body by .05 while its destination clears that wall above a real floor");
        helper.assertTrue(!PowerCombat.hasLoadedBlockSupport(helper.getLevel(), hovering)
                        && !OwnedSummonIntelligence.safeStep(hovering, away)
                        && hovering.position().equals(hoverPosition) && hovering.getDeltaMovement().equals(hoverVelocity)
                        && hovering.isNoAi() && !hovering.isNoGravity() && !hovering.onGround(),
                "A side-wall collision at foot height cannot ground a body hovering .05 above the floor or mutate its native state");
        hovering.setPos(Vec3.atBottomCenterOf(helper.absolutePos(overlapFloor.above())).add(.07, 0, 0));
        Vec3 floorPosition = hovering.position();
        helper.assertTrue(PowerCombat.hasLoadedBlockSupport(helper.getLevel(), hovering)
                        && OwnedSummonIntelligence.safeStep(hovering, away)
                        && hovering.position().equals(floorPosition) && hovering.getDeltaMovement().equals(hoverVelocity)
                        && hovering.isNoAi() && !hovering.isNoGravity() && !hovering.onGround(),
                "The same native body on the actual floor can take the same clear step without synthesizing a ground flag");

        BlockPos ledge = new BlockPos(5, 1, 3);
        helper.setBlock(ledge, Blocks.STONE);
        helper.setBlock(ledge.east(), Blocks.AIR);
        var edge = EntityType.SKELETON.create(helper.getLevel());
        helper.assertTrue(edge != null, "A second original body can stand at the real ledge");
        edge.setPos(Vec3.atBottomCenterOf(helper.absolutePos(ledge.above())).add(.4, 0, 0));
        edge.setNoAi(true);
        cleanup(helper, edge::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(edge), "The ledge body joins the level normally");
        helper.assertTrue(PowerCombat.hasLoadedBlockSupport(helper.getLevel(), edge)
                        && !OwnedSummonIntelligence.safeStep(edge, step),
                "Existing foot support cannot authorize the next step beyond a ledge");
        helper.setBlock(ledge.east(), Blocks.STONE);
        helper.assertTrue(OwnedSummonIntelligence.safeStep(edge, step),
                "A real adjoining floor supplies the missing destination support");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 270, batch = BATCH+"_earned_evolution_pack_cognition")
    public static void ownedSummonIntelligenceDiesWithPaidLeaseAndNeverClonesLearning(GameTestHelper helper) {
        var fixture = summoner(helper);
        List<Mob> original = castPack(helper, fixture);
        Set<UUID> oldIdentities = original.stream().map(Mob::getUUID).collect(Collectors.toSet());
        var injured = original.getFirst();
        helper.assertTrue(injured.hurt(injured.damageSources().generic(), 1),
                "A real accepted impact is the only source of the temporary creature's experience");
        helper.runAfterDelay(20, () -> {
            var learned = PowerRuntime.summonIntelligence(fixture.player, injured.getUUID()).orElseThrow();
            helper.assertTrue(learned.learnedExposures() > 0 && learned.opponentCount() == 0,
                    "A summon can remember its felt impact without learning an unidentified attacker's UUID");
            PowerRuntime.clear(fixture.player);
            helper.assertTrue(original.stream().allMatch(LivingEntity::isRemoved)
                            && oldIdentities.stream().allMatch(id -> PowerRuntime.summonIntelligence(fixture.player, id).isEmpty()),
                    "The existing dismissal path discards both the physical summons and their cognition immediately");
            helper.assertTrue(oldIdentities.stream().allMatch(id -> MonsterIntelligenceRuntime.data(helper.getLevel()).find(id).isEmpty()),
                    "A temporary summon never becomes a saved monster identity or population");

            // Test setup advances native eligibility only; the second registry cast must pay again.
            AbilityCooldowns.clear(fixture.player, "huntersgates", ABILITY);
            fixture.state().MP = HunterMana.maximum(fixture.player);
            List<Mob> replacement = castPack(helper, fixture);
            helper.assertTrue(replacement.stream().noneMatch(pet -> oldIdentities.contains(pet.getUUID()))
                            && replacement.stream().allMatch(pet -> PowerRuntime.summonIntelligence(fixture.player,
                                    pet.getUUID()).orElseThrow().learnedExposures() == 0),
                    "A new paid cast creates new minds rather than cloning the dismissed creature's learning");
            helper.runAfterDelay(205, () -> {
                helper.assertTrue(replacement.stream().allMatch(LivingEntity::isRemoved)
                                && PowerRuntime.activeCount(fixture.player) == 0
                                && replacement.stream().allMatch(pet -> PowerRuntime.summonIntelligence(fixture.player,
                                        pet.getUUID()).isEmpty()),
                        "The ordinary 200-tick summon lease expires through native ticks with no cognition extension");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 90, batch = BATCH+"_earned_evolution_pack_custody")
    public static void ownedSummonIntelligenceLearnsOnlyActualVisibleCommittedAttacks(GameTestHelper helper) {
        var fixture = summoner(helper);
        List<Mob> pack = castPack(helper, fixture);
        var shooter = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 7));
        shooter.setNoGravity(true);
        cleanup(helper, shooter::discard);
        wall(helper, true);
        arrow(helper, shooter, new BlockPos(3, 2, 6));
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(pack.stream().allMatch(pet -> PowerRuntime.summonIntelligence(fixture.player,
                            pet.getUUID()).orElseThrow().learnedExposures() == 0),
                    "An actual committed projectile behind opaque cover does not teach a summon its hidden attack");
            wall(helper, false);
            for (var pet : pack) { pet.setYRot(0); pet.setYHeadRot(0); pet.setXRot(0); }
            var visible = arrow(helper, shooter, new BlockPos(3, 2, 6));
            helper.assertTrue(visible.isAlive(), "The second cue belongs to a real currently loaded projectile");
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(pack.stream().anyMatch(pet -> PowerRuntime.summonIntelligence(fixture.player,
                                pet.getUUID()).orElseThrow().learnedExposures() > 0),
                        "The paid pack's actual runtime learns after seeing a genuinely launched native arrow");
                helper.assertTrue(pack.stream().allMatch(pet -> pet.isNoAi()
                                && MonsterIntelligenceRuntime.mind(pet).isEmpty()
                                && MonsterIntelligenceRuntime.data(helper.getLevel()).find(pet.getUUID()).isEmpty()),
                        "The scripted paid owner remains authoritative; no generic goal or persistent brain takes over");
                helper.succeed();
            });
        });
    }

    private static TestHunters summoner(GameTestHelper helper) {
        var fixture = TestHunters.awakened(helper);
        cleanup(helper, () -> { PowerCombat.clear(fixture.player); fixture.close(); });
        fixture.player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 1))));
        fixture.player.setYRot(0); fixture.player.setYHeadRot(0); fixture.player.setXRot(0);
        fixture.player.setNoGravity(true);
        helper.getLevel().addNewPlayer(fixture.player);
        // Independent rare-job owners run in separate batches: the actual native
        // unique claim remains mandatory, with the original combat clocks intact.
        fixture.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.EVOLUTION_MANIFESTATION);
        PowerProfiles.ensureAwakening(fixture.player);
        helper.assertTrue(!fixture.player.hasData(PowerProfiles.FAMILY)
                        &&com.huntersandgates.classes.HunterAdvancements.definition(fixture.player).filter(job->job.id().equals("evolution")).isPresent(),
                "Paid summon fixture owns the earned native advancement and actual claim");
        fixture.state().MP = HunterMana.maximum(fixture.player);
        return fixture;
    }

    private static List<Mob> castPack(GameTestHelper helper, TestHunters fixture) {
        double mana = fixture.state().MP;
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(ABILITY).name());
        var pets = helper.getLevel().getEntitiesOfClass(Mob.class, fixture.player.getBoundingBox().inflate(10),
                mob -> mob.getPersistentData().getBoolean("huntersgates_temporary_summon")
                        && mob.getPersistentData().getString("huntersgates_summoner").equals(fixture.player.getUUID().toString()));
        helper.assertTrue(pets.size() == 3 && fixture.state().MP < mana
                        && AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", ABILITY),
                "A real learned native cast pays mana and cooldown for exactly the existing three summons");
        helper.assertTrue(pets.stream().allMatch(pet -> PowerRuntime.summonIntelligence(fixture.player,
                        pet.getUUID()).orElseThrow().identity().equals(pet.getUUID())),
                "Every temporary mind is attached to the actual paid body UUID");
        return pets;
    }

    private static Arrow arrow(GameTestHelper helper, LivingEntity shooter, BlockPos position) {
        Arrow arrow = EntityType.ARROW.create(helper.getLevel());
        helper.assertTrue(arrow != null, "The native arrow type is available");
        arrow.setOwner(shooter);
        arrow.setPos(Vec3.atBottomCenterOf(helper.absolutePos(position)).add(0, .5, 0));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, -.12);
        cleanup(helper, arrow::discard);
        helper.assertTrue(helper.getLevel().addFreshEntity(arrow), "A genuinely launched native projectile creates the observation");
        return arrow;
    }
    private static void wall(GameTestHelper helper, boolean present) {
        for (int x = 0; x <= 7; x++) for (int y = 2; y <= 5; y++)
            helper.setBlock(new BlockPos(x, y, 5), (present ? Blocks.STONE : Blocks.AIR).defaultBlockState());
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
