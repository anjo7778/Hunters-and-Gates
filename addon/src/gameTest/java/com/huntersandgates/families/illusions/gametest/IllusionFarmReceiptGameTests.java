package com.huntersandgates.families.illusions.gametest;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Candidate regression for lead-owned SC-008, using real separately paid actors. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IllusionFarmReceiptGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void soulLaneNativeImageVictimCannotEarnFamilyProgress(GameTestHelper helper) {
        try(var attacker=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
                var owner=FamilyTestFixture.awakened(helper)) {
            PowerProfiles.assignForTest(attacker.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
            owner.player.setPos(attacker.player.position().add(0,0,8));owner.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(owner.player);for(int i=0;i<61;i++)owner.player.tick();
            PowerProfiles.assignForTest(owner.player,PowerFamily.fromId("illusions").orElseThrow());
            owner.state().MP=HunterMana.maximum(owner.player);double mana=HunterMana.current(owner.player);
            HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(owner.player)<mana,"The separate actual owner pays for its native images");
            var images=helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,owner.player.getBoundingBox().inflate(8),
                    image->image.ownerId().equals(owner.player.getUUID()));
            helper.assertTrue(images.size()==3,"Native image owner admits the original three attackable bodies");
            var image=images.getFirst();var aim=image.getEyePosition().subtract(attacker.player.getEyePosition());
            attacker.player.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
            attacker.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z))));
            helper.assertTrue(NativeHunterAccess.isValidTarget(attacker.player,image),"The native hostile-image interaction is actually admitted");
            HunterAbilityRegistry.cast(attacker.player,PowerAbilities.byId("soul_manipulation_1").name());
            helper.assertTrue(!image.isAlive(),"A paid original Soul Tether actually damages the native one-health image");
            var progress=PowerProgression.get(attacker.player).orElseThrow().families().get("soul_manipulation");
            helper.assertTrue(progress.earned()==PowerMastery.BEGINNER&&progress.evidence().isEmpty(),
                    "An actual image hit/kill must not be a useful mastery victim: "+progress);
        }
        helper.succeed();
    }
}
