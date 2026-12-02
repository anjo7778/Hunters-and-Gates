package com.huntersandgates.families.shrine.gametest;

import com.huntersandgates.families.shrine.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ShrineGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper, PowerMastery mastery) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("shrine").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow();
        var progress = portfolio.families().get("shrine");
        var seeded = portfolio.progress("shrine", progress.preserveLegacy(mastery, progress.legacyAbilities()));
        if (!seeded.equals(portfolio)) helper.assertTrue(PowerProgression.updatePlayer(fixture.player, portfolio.revision(), seeded), "Fixture seeds only the requested family stage");
        PowerProfiles.ensureAwakening(fixture.player);
        fixture.state().MP = HunterMana.maximum(fixture.player);
        return fixture;
    }

    private static ShrineCuts cast(GameTestHelper helper, FamilyTestFixture fixture, String id) {
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
        var fields = helper.getLevel().getEntitiesOfClass(ShrineCuts.class, fixture.player.getBoundingBox().inflate(32),
                field -> field.ownedBy(fixture.player) && field.sourceAbility().equals(id));
        helper.assertTrue(fields.size() == 1, "Native cast must admit one canonical Shrine controller: "+id);
        return fields.getFirst();
    }

    private static void ticks(ShrineCuts field, int count) { for (int i=0; i<count && !field.isRemoved(); i++) field.tick(); }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void nativePaymentAndCooldownCannotRepeatOneCut(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.TRANSCENDENT)) {
            var enemy = FamilyTestFixture.enemy(helper);
            double mana = HunterMana.current(fixture.player);
            var field = cast(helper, fixture, "shrine_world_cutting_line");
            double paid = HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("shrine_world_cutting_line").name());
            helper.assertTrue(paid < mana && HunterMana.current(fixture.player) == paid, "One native skill pays once; cooldown prevents a duplicate charge or controller");
            float before = enemy.getHealth();
            ticks(field, 8);
            helper.assertTrue(enemy.getHealth() < before && field.confirmedHits() == 1, "A finite exposed line causes one real attributed hit");
            ticks(field, 30);
            helper.assertTrue(field.confirmedHits() == 1, "The visual afterimage cannot repeatedly deal damage");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void sidesteppingThePlaneSpendsTheMissWithoutGeneratingDamage(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.TRANSCENDENT)) {
            var enemy = FamilyTestFixture.enemy(helper);
            var field = cast(helper, fixture, "shrine_world_cutting_line");
            float before = enemy.getHealth();
            enemy.setPos(enemy.position().add(3,0,0));
            ticks(field, 8);
            helper.assertTrue(enemy.getHealth() == before && field.confirmedHits() == 0 && field.remainingCuts() == 23,
                    "A visible narrow cut has real positional counterplay; missing consumes its finite allocation");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void aRealWallClosesTheExposedSurfaceAndTerrainSurvives(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.TRANSCENDENT)) {
            var enemy = FamilyTestFixture.enemy(helper);
            var field = cast(helper, fixture, "shrine_world_cutting_line");
            var wall = BlockPos.containing(fixture.player.position().add(0,0,2));
            for (int x=-2; x<=2; x++) for (int y=0; y<4; y++) helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0), Blocks.STONE.defaultBlockState());
            float before = enemy.getHealth();
            ticks(field, 8);
            helper.assertTrue(enemy.getHealth() == before && field.worldCuts().getFirst().to().z() < wall.getZ(),
                    "Server obstruction clips both hit admission and the synchronized visual endpoint before the wall");
            helper.assertTrue(helper.getLevel().getBlockState(wall).is(Blocks.STONE), "World-Cutting Line never edits terrain");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void transcendenceReallocatesGeometryWithoutRefundingCuts(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.TRANSCENDENT)) {
            var enemy = FamilyTestFixture.enemy(helper);
            var field = cast(helper, fixture, "shrine_surgical_shrine");
            var anchor = field.position();
            fixture.player.setShiftKeyDown(true);
            ticks(field, 8);
            helper.assertTrue(field.pattern() == CutLattice.Pattern.LINE && field.remainingCuts() == 23, "Focusing sacrifices area coverage and spends one allocation");
            fixture.player.setShiftKeyDown(false);
            ticks(field, 20);
            helper.assertTrue(field.pattern() == CutLattice.Pattern.SPLIT && field.worldCuts().size() == 5
                    && field.remainingCuts() == 18 && field.position().equals(anchor), "Returning to the anchored lattice spends five cuts and cannot reset the shared budget");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void unearnedTechniquesAndCanceledAllocationsSpendNothing(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.BEGINNER)) {
            var enemy = FamilyTestFixture.enemy(helper);
            double mana = HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("shrine_surgical_shrine").name());
            helper.assertTrue(HunterMana.current(fixture.player) == mana && PowerCombat.activeConstructs(fixture.player) == 0,
                    "Catalogue registration does not grant Transcendent mastery");
            var portfolio = PowerProgression.get(fixture.player).orElseThrow();
            var old = portfolio.families().get("shrine");
            helper.assertTrue(PowerProgression.updatePlayer(fixture.player, portfolio.revision(),
                    portfolio.progress("shrine", old.preserveLegacy(PowerMastery.TRANSCENDENT, old.legacyAbilities()))), "Explicit fixture seed");
            PowerProfiles.ensureAwakening(fixture.player);
            Consumer<EntityJoinLevelEvent> reject = event -> { if (event.getEntity() instanceof ShrineCuts) event.setCanceled(true); };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, reject);
            try { HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("shrine_surgical_shrine").name()); }
            finally { NeoForge.EVENT_BUS.unregister(reject); }
            helper.assertTrue(HunterMana.current(fixture.player) == mana && PowerCombat.activeConstructs(fixture.player) == 0,
                    "Rejected world admission leaks no allocation and costs no native resources");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void revokingTheOwnerSessionReleasesEverySurface(GameTestHelper helper) {
        try (var fixture = prepare(helper, PowerMastery.TRANSCENDENT)) {
            LivingEntity enemy = FamilyTestFixture.enemy(helper);
            var field = cast(helper, fixture, "shrine_crosscut_lanes");
            PowerCombat.clear(fixture.player);
            field.tick();
            helper.assertTrue(field.isRemoved() && PowerCombat.activeConstructs(fixture.player) == 0,
                    "Canonical session revocation clears every logical cut without a second lifecycle owner");
            enemy.discard();
        }
        helper.succeed();
    }
}
