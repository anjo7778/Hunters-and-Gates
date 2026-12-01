package com.huntersandgates.families.illusions.gametest;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real paid hostile image contact in the existing isolated opposing-player owner. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IllusionFarmReceiptGameTests {
    @GameTest(template="formation_arena",batch=PvpBatchFixture.ENABLED_BATCH,setupTicks=4,timeoutTicks=150)
    public static void soulLaneNativeImageVictimCannotEarnFamilyProgress(GameTestHelper helper) { new Encounter(helper).start(); }
    private static final class Encounter {
        final GameTestHelper helper;FamilyTestFixture attacker,owner;PvpBatchFixture.Registration registration;boolean closed;
        Encounter(GameTestHelper helper){this.helper=helper;}
        void start(){
            registration=PvpBatchFixture.observe(helper,true,this::close);
            try {
                attacker=FamilyTestFixture.opposing(helper);owner=FamilyTestFixture.opposing(helper);
                attacker.observeNativePresences();owner.observeNativePresences();
                PowerProfiles.assignForTest(attacker.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
                PowerProfiles.assignForTest(owner.player,PowerFamily.fromId("illusions").orElseThrow());
                var at=helper.absolutePos(new BlockPos(8,2,8));attacker.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                owner.player.setPos(attacker.player.position().add(0,0,8));
                attacker.player.setNoGravity(true);owner.player.setNoGravity(true);
                helper.runAfterDelay(65,this::cast);
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void cast(){
            if(closed)return;
            try {
                helper.assertTrue(helper.getLevel().getServer().isPvpAllowed()&&!attacker.player.isCreative()&&!owner.player.isCreative()
                                &&NativeHunterAccess.isAwakened(attacker.player)&&NativeHunterAccess.isAwakened(owner.player),
                        "The shared isolated batch admits two real awakened Survival opponents after native login grace");
                // Independent initial reserves, after native startup settles. No
                // refill or readiness edit occurs between either real cast.
                attacker.state().Intelligence=100;attacker.state().MP=HunterMana.maximum(attacker.player);
                owner.state().MP=HunterMana.maximum(owner.player);double ownerMana=HunterMana.current(owner.player);
                HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId("illusions_1").name());
                helper.assertTrue(HunterMana.current(owner.player)==ownerMana-HunterMana.cost(owner.player,PowerAbilities.byId("illusions_1").cost())
                                &&AbilityCooldowns.isOnCooldown(owner.player,"huntersgates","illusions_1"),
                        "The separate native owner pays once and commits its actual image cooldown");
                var images=helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,owner.player.getBoundingBox().inflate(8),
                        image->image.ownerId().equals(owner.player.getUUID()));
                helper.assertTrue(images.size()==3,"Native image owner admits the original three attackable bodies");
                var image=images.getFirst();image.teleportTo(attacker.player.getX(),attacker.player.getY(),attacker.player.getZ()+2.5);
                for(int i=1;i<images.size();i++)images.get(i).teleportTo(attacker.player.getX()+(i==1?-3:3),attacker.player.getY(),attacker.player.getZ()+5);
                var aim=image.getEyePosition().subtract(attacker.player.getEyePosition());
                attacker.player.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
                attacker.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z))));
                helper.assertTrue(NativeHunterAccess.isValidTarget(attacker.player,image)&&PowerTargets.aimed(attacker.player,16)==image,
                        "Native targeting selects the actual hostile image under the genuine PvP policy");
                double mana=HunterMana.current(attacker.player);
                HunterAbilityRegistry.cast(attacker.player,PowerAbilities.byId("soul_manipulation_1").name());
                helper.assertTrue(HunterMana.current(attacker.player)==mana-HunterMana.cost(attacker.player,PowerAbilities.byId("soul_manipulation_1").cost())
                                &&AbilityCooldowns.isOnCooldown(attacker.player,"huntersgates","soul_manipulation_1"),
                        "Actual Soul Tether pays once and commits its native cooldown");
                helper.assertTrue(!image.isAlive(),"A paid original Soul Tether actually damages the native one-health image");
                var progress=PowerProgression.get(attacker.player).orElseThrow().families().get("soul_manipulation");
                helper.assertTrue(progress.earned()==PowerMastery.BEGINNER&&progress.evidence().isEmpty(),
                        "An actual image hit/kill must not be a useful mastery victim: "+progress);
            }finally{close();}
            helper.succeed();
        }
        void close(){
            if(closed)return;closed=true;
            try{if(attacker!=null)try{PowerCombat.clear(attacker.player);}finally{attacker.close();}}
            finally{
                try{if(owner!=null)try{PowerCombat.clear(owner.player);}finally{owner.close();}}
                finally{if(registration!=null)registration.close();}
            }
        }
    }
}
