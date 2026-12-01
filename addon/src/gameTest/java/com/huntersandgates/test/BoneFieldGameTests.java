package com.huntersandgates.test;

import com.huntersandgates.appearance.*;
import com.huntersandgates.entity.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class BoneFieldGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void blueBonesDistinguishRealMovementFromStandingStill(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);var saved=AppearanceProfiles.snapshotForCast(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_bones").name());var controller=FormationGameTests.only(h,actor);
            for(int i=0;i<controller.chargeTicks()+6;i++)controller.tick();
            h.assertTrue(controller.visualKind()==PowerConstructEntity.BONE&&controller.nodeCount()==8,"Eight licensed bones share one field controller");
            h.assertTrue(target.getHealth()==target.getMaxHealth(),"Stationary targets avoid movement-sensitive blue damage");
            target.move(MoverType.SELF,new Vec3(.65,0,0));controller.tick();controller.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth(),"A server-observed movement through the blue field causes real native damage");
            h.assertTrue(controller.appearance().rgb(SansAppearance.Channel.BONE_GLOW)==SansAppearance.SEMANTIC_BLUE
                    &&AppearanceProfiles.snapshotForCast(actor).equals(saved),"Semantic blue warning preserves the owner's saved palette");
            PowerCombat.clear(actor);h.assertTrue(controller.isRemoved(),"The movement hazard ends with its canonical owner lease");target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void prisonBindsAnEligibleOccupantAndRestoresItsNativeMovement(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);double speed=target.getAttributeValue(Attributes.MOVEMENT_SPEED);boolean noAi=((net.minecraft.world.entity.Mob)target).isNoAi();
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_bone_prison").name());var controller=FormationGameTests.only(h,actor);
            for(int i=0;i<controller.chargeTicks()+2;i++)controller.tick();
            h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)<.001,"The finite bone prison applies an actual server-owned binding");
            controller.discard();
            h.assertTrue(Math.abs(target.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed)<.0001
                    &&((net.minecraft.world.entity.Mob)target).isNoAi()==noAi,"Prison cleanup restores movement and preserves native AI state");PowerCombat.clear(actor);target.discard();
        }
        h.succeed();
    }
}
