package com.huntersandgates.families.soul_manipulation.gametest;

import com.huntersandgates.families.soul_manipulation.SoulLinks;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SoulGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("soul_manipulation");
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                portfolio.progress("soul_manipulation",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Explicit independent stage fixture");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static SoulLinks cast(GameTestHelper helper,FamilyTestFixture fixture) {
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("soul_manipulation_soul_pin").name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"Actual native paid cast owns one soul link");return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void escapingPreparationConsumesTheAttemptAndPreservesIdentity(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var identity=enemy.getUUID();
        double mana=HunterMana.current(fixture.player);var links=cast(helper,fixture);
        enemy.teleportTo(enemy.getX()+4,enemy.getY(),enemy.getZ());
        helper.runAfterDelay(14,()->{
            try {
                helper.assertTrue(links.isRemoved()&&links.confirmedPins()==0&&!PowerOperations.controlled(enemy,"soul_lock")
                        &&enemy.getUUID().equals(identity)&&HunterMana.current(fixture.player)<mana,
                        "A real escape breaks preparation, returns no native payment and creates no identity copy");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void onePinExpiresWithoutRecaptureOrPermanentMovementLoss(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var links=cast(helper,fixture);
        helper.runAfterDelay(14,()->helper.assertTrue(PowerOperations.controlled(enemy,"soul_lock"),"Real prepared pin restricts native movement briefly"));
        helper.runAfterDelay(60,()->{
            try {
                helper.assertTrue(links.isRemoved()&&links.confirmedPins()==1&&!PowerOperations.controlled(enemy,"soul_lock")
                        &&enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue()>0,
                        "Source-owned expiry restores movement once and cannot recapture the same identity");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void retiringSoulLinkPreservesALaterAdmittedControl(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var links=cast(helper,fixture);
        helper.runAfterDelay(14,()->{
            try {
                PowerOperations.applyControl(fixture.player,enemy,"root",60);
                helper.assertTrue(PowerOperations.controlled(enemy,"root"),"A separate native source was actually admitted");
                links.discard();
                helper.assertTrue(PowerOperations.controlled(enemy,"root"),"Retiring the exact soul lease preserves another control");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void occlusionEndsAnActualTraceWithoutRevealingAHiddenPosition(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var identity=enemy.getUUID();
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("soul_manipulation_echo_trace").name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"Paid Echo Trace admits exactly one finite observed identity");
        var links=fields.getFirst();
        helper.runAfterDelay(12,()->{
            var observed=links.point(0,1);
            for(int y=2;y<=5;y++)helper.setBlock(new net.minecraft.core.BlockPos(8,y,11),net.minecraft.world.level.block.Blocks.STONE);
            helper.runAfterDelay(4,()->{
                try {
                    helper.assertTrue(links.isRemoved()&&links.confirmedPins()==0&&links.point(0,1).distanceToSqr(observed)<.01
                                    &&enemy.isAlive()&&enemy.getUUID().equals(identity),
                            "Real occlusion retires the observation without remote updates, control, identity edits or fabricated mastery");
                } finally { enemy.discard();fixture.close(); }
                helper.succeed();
            });
        });
    }
}
