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
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class BoneFieldGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_bonefieldgametests_3dae3a9f4f79")
    public static void blueBonesDistinguishRealMovementFromStandingStill(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);var saved=AppearanceProfiles.snapshotForCast(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_bones").name());var controller=FormationGameTests.only(h,actor);
            for(int i=0;i<controller.chargeTicks()+6;i++)controller.tick();
            h.assertTrue(controller.visualKind()==PowerConstructEntity.BONE&&controller.nodeCount()==8,"Eight licensed bones share one field controller");
            h.assertTrue(target.getHealth()==target.getMaxHealth(),"Stationary targets avoid movement-sensitive blue damage");
            ((net.minecraft.world.entity.Mob)target).getMoveControl().setWantedPosition(target.getX()+.65,target.getY(),target.getZ(),1);
            target.move(MoverType.SELF,new Vec3(.65,0,0));controller.tick();controller.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth(),"A server-observed movement through the blue field causes real native damage");
            h.assertTrue(controller.appearance().rgb(SansAppearance.Channel.BONE_GLOW)==SansAppearance.SEMANTIC_BLUE
                    &&AppearanceProfiles.snapshotForCast(actor).equals(saved),"Semantic blue warning preserves the owner's saved palette");
            PowerCombat.clear(actor);h.assertTrue(controller.isRemoved(),"The movement hazard ends with its canonical owner lease");target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_bonefieldgametests_b513586c0984")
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

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=140,batch="class_job_bonefieldgametests_8d968d873973")
    public static void cataclysmMarksThreeFixedWavesAndDamagesOnlyActiveCells(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);
            try{
                String id="sans_skeletal_cataclysm";
                var center=h.absolutePos(new net.minecraft.core.BlockPos(8,2,11));
                target.setPos(center.getX()+.5,center.getY(),center.getZ()+.5);
                fixture.state().Level=87;fixture.state().prevLevel=87;PowerProfiles.ensureAwakening(actor);
                fixture.state().MP=HunterMana.maximum(actor);
                double before=HunterMana.current(actor);
                int price=HunterMana.cost(actor,PowerAbilities.byId(id).cost());
                HunterAbilityRegistry.cast(actor,PowerAbilities.byId(id).name());
                var formation=FormationGameTests.only(h,actor);
                h.assertTrue(price>0&&HunterMana.current(actor)==before-price
                        &&AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),"One native paid Cataclysm");
                h.assertTrue(formation.nodeCount()==24&&PowerCombat.activeConstructs(actor)==1,
                        "Twenty-four marked cells share one bounded controller");
                var first=formation.visualNodes().subList(0,8).stream().filter(n->n.enabled()).findFirst().orElseThrow();
                h.assertTrue(first.length()==0,"First cell is marked, not damaging");
                target.setPos(first.position().x,first.position().y,first.position().z);
                target.setDeltaMovement(Vec3.ZERO);
                for(int i=0;i<19;i++)formation.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth(),"Precharge cannot damage an occupant");
                formation.tick();
                h.assertTrue(target.getHealth()<target.getMaxHealth()&&activeCells(formation)>0,
                        "Real contact with the first eruption damages the native hostile");
                for(int i=20;i<28;i++)formation.tick();
                h.assertTrue(activeCells(formation)==0&&formation.visualNodes().subList(0,8).stream().noneMatch(n->n.enabled()),
                        "First wave disappears before the next wave");
                for(int i=28;i<36;i++)formation.tick();
                h.assertTrue(activeCells(formation)>0&&activeCells(formation)<=8
                        &&formation.visualNodes().subList(0,8).stream().noneMatch(n->n.enabled()),"Only second ring is active");
                for(int i=36;i<52;i++)formation.tick();
                h.assertTrue(activeCells(formation)>0&&activeCells(formation)<=8
                        &&formation.visualNodes().subList(0,16).stream().noneMatch(n->n.enabled()),"Only third ring is active");
                PowerCombat.clear(actor);h.assertTrue(formation.isRemoved(),"Revoking owner lease retires every cell");
            }finally{target.discard();PowerCombat.clear(actor);}
        }
        h.succeed();
    }
    private static long activeCells(PowerFormationEntity formation){
        return formation.visualNodes().stream().filter(n->n.enabled()&&n.length()>0).count();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=140,batch="class_job_bonefieldgametests_c4cc9a02b7b5")
    public static void cataclysmLeavesCentreSafeAndDoesNotReenableObstructedMarkers(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);
            net.minecraft.core.BlockPos obstruction=null;
            net.minecraft.world.level.block.state.BlockState original=null;
            try{
                var center=h.absolutePos(new net.minecraft.core.BlockPos(8,2,11));
                target.setPos(center.getX()+.5,center.getY(),center.getZ()+.5);
                target.setDeltaMovement(Vec3.ZERO);
                fixture.state().Level=87;fixture.state().prevLevel=87;PowerProfiles.ensureAwakening(actor);
                fixture.state().MP=HunterMana.maximum(actor);
                HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_skeletal_cataclysm").name());
                var formation=FormationGameTests.only(h,actor);
                int index=-1;
                for(int i=8;i<16;i++)if(formation.visualNodes().get(i).enabled()){index=i;break;}
                h.assertTrue(index>=8,"Second wave has a real marked cell");
                obstruction=net.minecraft.core.BlockPos.containing(formation.visualNodes().get(index).position());
                original=h.getLevel().getBlockState(obstruction);
                h.getLevel().setBlockAndUpdate(obstruction,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                formation.tick();formation.tick();
                h.assertTrue(!formation.visualNodes().get(index).enabled(),"New cover permanently cancels that marked cell");
                h.getLevel().setBlockAndUpdate(obstruction,original);
                for(int i=2;i<36;i++)formation.tick();
                h.assertTrue(!formation.visualNodes().get(index).enabled(),"Removing cover cannot reactivate an unmarked cell");
                for(int i=36;i<60;i++)formation.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth(),"Standing in the centre gap avoids all three actual eruption rings");
            }finally{
                if(obstruction!=null&&original!=null)h.getLevel().setBlockAndUpdate(obstruction,original);
                target.discard();PowerCombat.clear(actor);
            }
        }
        h.succeed();
    }
}
