package com.huntersandgates.test;

import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.util.JobChangeQuestManager;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchNativeJobTrialGameTests {
    @GameTest(template="empty",batch="monarch_native_personal_job",timeoutTicks=100)
    public static void nativeJobTrialRejectsPartyDamageAndForgedAttemptOwnership(GameTestHelper helper){
        try(var owner=TestHunters.opposing(helper);var companion=TestHunters.opposing(helper)){
            owner.observeNativePresences();companion.observeNativePresences();
            owner.state().party="personal_trial_test";companion.state().party=owner.state().party;
            helper.assertTrue(JobChangeQuestManager.startDungeonRun(owner.player),"Original native job-change run starts");
            var attempt=JobChangeQuestManager.activeAttemptId(owner.player);
            var mob=helper.spawn(EntityType.HUSK,2,2,2);mob.setNoAi(true);
            try{
                JobChangeQuestManager.tagAttemptEntity(mob,attempt,owner.player.getUUID());
                helper.assertTrue(JobChangeQuestManager.matchesActiveAttempt(owner.player,mob)
                        &&!JobChangeQuestManager.matchesActiveAttempt(companion.player,mob),"The actual native attempt belongs to one candidate");
                mob.setTarget(companion.player);
                helper.assertTrue(mob.getTarget()==owner.player,"A companion cannot tank the original candidate's native trial enemy");
                float health=mob.getHealth();
                mob.hurt(companion.player.damageSources().playerAttack(companion.player),2);
                helper.assertTrue(mob.getHealth()==health,"An actual same-party attack cannot help damage the original job-change enemy");
                mob.hurt(owner.player.damageSources().playerAttack(owner.player),2);
                helper.assertTrue(mob.getHealth()<health,"The original candidate's actual attack still works");
                JobChangeQuestManager.tagAttemptEntity(mob,attempt,companion.player.getUUID());
                helper.assertTrue(!JobChangeQuestManager.matchesActiveAttempt(owner.player,mob),"Copying an active attempt ID does not transfer its owner");
                mob.invulnerableTime=0;health=mob.getHealth();mob.hurt(owner.player.damageSources().playerAttack(owner.player),2);
                helper.assertTrue(mob.getHealth()==health,"A mismatched native owner cannot be used to earn another player's progression");
            }finally{mob.discard();JobChangeQuestManager.failActiveAttempt(owner.player);}
        }
        helper.succeed();
    }
}
