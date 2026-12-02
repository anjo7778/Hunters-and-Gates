package com.huntersandgates.families.mind_manipulation.gametest;

import com.huntersandgates.families.mind_manipulation.CognitionLinks;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CognitionGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("mind_manipulation").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();
        var old=portfolio.families().get("mind_manipulation");
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                portfolio.progress("mind_manipulation",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Explicit native fixture stage seed");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP=HunterMana.maximum(fixture.player);
        return fixture;
    }
    private static CognitionLinks cast(GameTestHelper helper,FamilyTestFixture fixture) {
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("mind_manipulation_bounded_cognition").name());
        var fields=helper.getLevel().getEntitiesOfClass(CognitionLinks.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"Native cast admits one attention controller");
        fields.getFirst().tick(); return fields.getFirst();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void releasingControlRestoresOnlyItsOwnNativeMobIntent(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var enemy=(Mob)FamilyTestFixture.enemy(helper); enemy.setNoAi(false); enemy.setTarget(fixture.player);
            var field=cast(helper,fixture);
            helper.assertTrue(enemy.isNoAi()&&enemy.getTarget()==null&&field.confirmedControls()==1,"A real hostile mob intent is briefly interrupted");
            field.discard();
            helper.assertTrue(!enemy.isNoAi()&&enemy.getTarget()==fixture.player,"Source cleanup returns prior valid native AI intent");
            helper.assertTrue(PowerCombat.activeConstructs(fixture.player)==0,"No attention entity or allocation survives cleanup");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void oneActivationCannotKeepRecapturingTheSameMind(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var enemy=(Mob)FamilyTestFixture.enemy(helper); enemy.setNoAi(false); enemy.setTarget(fixture.player);
            var field=cast(helper,fixture);
            for(int i=0;i<80;i++) field.tick();
            helper.assertTrue(!enemy.isNoAi()&&enemy.getTarget()==fixture.player&&field.confirmedControls()==1&&field.remainingAttention()==5,
                    "Expired attention cannot be recycled into permanent repeated control of the same target");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void cleanupCannotClearAnotherSourcesLaterControl(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var enemy=(Mob)FamilyTestFixture.enemy(helper); enemy.setNoAi(false); enemy.setTarget(fixture.player);
            var field=cast(helper,fixture);
            helper.assertTrue(PowerEngine.execute(fixture.player,PowerCatalog.get().abilities().get("mind_manipulation_1")),
                    "The preserved canonical legacy technique admits a distinct native source lease");
            field.discard();
            helper.assertTrue(enemy.isNoAi()&&PowerOperations.controlled(enemy,"confuse"),
                    "Retiring attention preserves a later control owned by another canonical source");
            PowerOperations.clear(fixture.player);
            helper.assertTrue(!enemy.isNoAi(),"The remaining native owner restores its own AI state on cleanup");
            enemy.discard();
        }
        helper.succeed();
    }
}
