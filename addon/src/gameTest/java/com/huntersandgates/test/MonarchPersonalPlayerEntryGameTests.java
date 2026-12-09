package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Real player admission and return, with earlier learning explicitly supplied and no later Authority facts. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchPersonalPlayerEntryGameTests {
    @GameTest(template="empty",batch="monarch_seven_personal_players",timeoutTicks=200)
    public static void allSevenGenericPlayerTrialsAdmitOnlyTheirOriginalPlayerAndPreserveResources(GameTestHelper helper){
        try(var companion=TestHunters.opposing(helper)){
            companion.observeNativePresences();companion.state().party="HG ordinary party";
            var entry=helper.absolutePos(new BlockPos(2,3,2));
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),Blocks.STONE.defaultBlockState(),3);
                for(int dy=0;dy<3;dy++)helper.getLevel().setBlock(entry.offset(dx,dy,dz),Blocks.AIR.defaultBlockState(),3);
            }
            for(String identity:List.of("destruction","frost","evolution","plague","iron_body","creation","void")){
                try(var scene=new MonarchAuthorityAdmissionGameTests.Scene(helper,identity)){
                    scene.transcendent();var actor=scene.fixture.player;scene.fixture.state().party=companion.state().party;
                    var portfolio=PowerProgression.get(actor).orElseThrow();var progress=portfolio.families().get(scene.primaryFamily);
                    var completed=new HashSet<>(progress.completed());
                    MonarchLineages.certificates().stream().filter(c->c.monarch().equals(identity)).forEach(c->completed.add(c.challenge().id()));
                    if(identity.equals("frost"))MonarchFrostDevelopment.challenges().forEach(c->completed.add(c.id()));
                    if(identity.equals("iron_body"))MonarchIronDevelopment.challenges().forEach(c->completed.add(c.id()));
                    if(!completed.equals(progress.completed()))helper.assertTrue(PowerProgression.updatePlayer(actor,portfolio.revision(),
                            portfolio.progress(scene.primaryFamily,new FamilyProgress(progress.earned(),completed,progress.evidence(),progress.legacyAbilities(),progress.lastOutcomeTick()))),
                            "Earlier technique learning is a disclosed prerequisite: "+identity);
                    actor.connection.teleport(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
                    AuthorityFragmentFixture.issue(helper,actor,identity);MonarchAuthorityTrials.attune(actor);
                    double mana=scene.fixture.state().MP;float health=actor.getHealth();var home=actor.position();
                    String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                    helper.assertTrue(MonarchSoloTrials.active(actor),identity+" opens its own actual native room: "+message);
                    var visit=MonarchSoloTrialSavedData.get(actor.server).state().active(scene.holder()).orElseThrow();
                    var instance=DungeonInstanceSavedData.get((net.minecraft.server.level.ServerLevel)actor.level()).getInstance(visit.instance()).orElseThrow();
                    helper.assertTrue(instance.participants().equals(Set.of(actor.getUUID()))&&companion.player.level()==helper.getLevel(),
                            identity+" has one original player participant; its real party companion remains outside");
                    helper.assertTrue(!MonarchDisclosure.displayed(actor.server,scene.holder(),identity),"Trial admission does not disclose the native Monarch identity");
                    MonarchAuthorityTrials.abandon(actor);
                    helper.assertTrue(actor.level()==helper.getLevel()&&actor.position().distanceToSqr(home)<.01
                            &&scene.fixture.state().MP==mana&&actor.getHealth()==health&&!MonarchAuthorityTrials.partialQualified(actor),
                            identity+" actually returns without changing original resources or granting an award");
                    MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.COMPLETE);
                    helper.assertTrue(!MonarchSoloTrials.active(actor),"Complete cannot bypass the genuine preceding personal victory: "+identity);
                }
            }
        }
        helper.succeed();
    }
}
