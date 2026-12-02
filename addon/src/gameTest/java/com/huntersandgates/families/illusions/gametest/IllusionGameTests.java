package com.huntersandgates.families.illusions.gametest;
import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.families.illusions.MirrorArrangement;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IllusionGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("illusions").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("illusions");
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),portfolio.progress("illusions",
                old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Explicit independent family fixture stage");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static void cast(FamilyTestFixture fixture,String id) { HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name()); }
    private static MirrorArrangement arrangement(GameTestHelper helper,FamilyTestFixture fixture) {
        var fields=helper.getLevel().getEntitiesOfClass(MirrorArrangement.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"One paid arrangement exists");return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void anotherNativeBindingPreventsAnImageFromBeingRearranged(GameTestHelper helper) {
        var fixture=prepare(helper);var binder=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        binder.player.teleportTo(fixture.player.getX()+4,fixture.player.getY(),fixture.player.getZ());
        PowerProfiles.assignForTest(binder.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
        var enemy=FamilyTestFixture.enemy(helper);fixture.player.setShiftKeyDown(true);
        cast(fixture,"illusions_manifested_illusion");var field=arrangement(helper,fixture);
        var image=(PowerDecoyEntity)field.image(0);var initial=image.position();
        helper.assertTrue(!com.huntersandgates.platform.PowerOperations.externalMotionBlocked(image),"A native image's natural NoAI flag alone grants no motion immunity");
        // Independent controlled scenario, through the existing native control
        // owner. No field/control receipt, attribute or outcome is fabricated.
        com.huntersandgates.platform.PowerOperations.applyControl(binder.player,image,"root",60);
        helper.assertTrue(com.huntersandgates.platform.PowerOperations.controlled(image,"root"),"The independent native binding is actually admitted");
        helper.runAfterDelay(5,()->{
            try {
                helper.assertTrue(field.shifts()==1&&image.isAlive()&&image.position().distanceToSqr(initial)<.001
                                &&com.huntersandgates.platform.PowerOperations.controlled(image,"root"),
                        "An attempted paid arrangement preserves the real external binding and spends its finite shift without moving the bound body");
            } finally { enemy.discard();fixture.close();binder.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void nativeProjectileContactRevealsAndConsumesFragileCover(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        cast(fixture,"illusions_false_cover");var field=arrangement(helper,fixture);float health=fixture.player.getHealth();
        helper.runAfterDelay(3,()->{
            var image=(PowerDecoyEntity)field.image(0);var arrow=new Arrow(EntityType.ARROW,helper.getLevel());
            arrow.setOwner(enemy);arrow.setNoGravity(true);arrow.setBaseDamage(3);
            arrow.setPos(image.position().add(0,1.3,3.5));arrow.setDeltaMovement(0,0,-1);helper.getLevel().addFreshEntity(arrow);
            helper.runAfterDelay(10,()->{
                helper.assertTrue(!image.isAlive()&&fixture.player.getHealth()==health,"A genuine native projectile strikes the one-health image before the caster");
                helper.runAfterDelay(20,()->{
                    try {
                        helper.assertTrue(field.isRemoved()&&helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,
                                fixture.player.getBoundingBox().inflate(16),copy->copy.ownerId().equals(fixture.player.getUUID())).isEmpty(),
                                "Contact consumes this finite allocation; no replacement, reflection chain or duplicate is generated");
                    } finally { enemy.discard();fixture.close(); }
                    helper.succeed();
                });
            });
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void aDestroyedManifestationCannotRegenerateAnImage(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        cast(fixture,"illusions_manifested_illusion");var field=arrangement(helper,fixture);
        helper.runAfterDelay(3,()->{
            for(int i=0;i<3;i++)if(field.image(i)instanceof PowerDecoyEntity image) {
                helper.assertTrue(((net.minecraft.world.entity.Mob)enemy).doHurtTarget(image),"A real native melee contact reveals this image");
            }
            helper.runAfterDelay(45,()->{
                try {
                    helper.assertTrue(field.isRemoved()&&field.shifts()<=4&&helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,
                            fixture.player.getBoundingBox().inflate(16),copy->copy.ownerId().equals(fixture.player.getUUID())).isEmpty(),
                            "Destroyed authored manifestations never respawn or become another identity/resource owner");
                } finally { enemy.discard();fixture.close(); }
                helper.succeed();
            });
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void retiringAReadingDoesNotDeleteItsSeparatelyPaidMarker(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        cast(fixture,"illusions_illusory_marker");
        helper.runAfterDelay(8,()->{
            try {
                cast(fixture,"illusions_perception_reading");var field=arrangement(helper,fixture);var marker=field.image(0);
                field.discard();
                helper.assertTrue(marker instanceof PowerDecoyEntity&&marker.isAlive()&&!marker.isRemoved(),
                        "An observer cannot retire another canonical source's paid image");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }
}
