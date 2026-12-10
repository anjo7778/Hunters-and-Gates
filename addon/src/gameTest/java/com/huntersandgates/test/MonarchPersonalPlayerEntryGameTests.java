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
    @GameTest(template="empty",batch="monarch_personal_player_idle",timeoutTicks=2700)
    public static void originalPersonalPlayerExpiresThroughOrdinaryNativeTicksWithoutAward(GameTestHelper helper){
        var scene=new MonarchAuthorityAdmissionGameTests.Scene(helper,"evolution");
        var actor=scene.fixture.player;boolean[] closed={false};
        var connection=actor.connection.getConnection();
        Runnable cleanup=()->{if(closed[0])return;closed[0]=true;
            PvpBatchFixture.cleanupAll(()->actor.server.getConnection().getConnections().remove(connection),
                    ()->MonarchAuthorityTrials.abandon(actor),scene::close);};
        PvpBatchFixture.observe(helper,false,cleanup);
        try{
            // The real PlayerList login already installed its game protocol;
            // register that exact connection without configuring it twice.
            helper.assertTrue(connection.isConnected()&&connection.getPacketListener()==actor.connection,
                    "The original native game-protocol connection owns ordinary player ticks");
            actor.server.getConnection().getConnections().add(connection);
            scene.transcendent();
            var entry=helper.absolutePos(new BlockPos(2,3,2));
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),Blocks.STONE.defaultBlockState(),3);
                for(int dy=0;dy<3;dy++)helper.getLevel().setBlock(entry.offset(dx,dy,dz),Blocks.AIR.defaultBlockState(),3);
            }
            actor.connection.teleport(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            var home=actor.position();
            AuthorityFragmentFixture.issue(helper,actor,"evolution");MonarchAuthorityTrials.attune(actor);
            String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
            helper.assertTrue(MonarchSoloTrials.active(actor),"The original survival player enters a real personal trial: "+message);
            var visits=MonarchSoloTrialSavedData.get(actor.server);
            var visit=visits.state().active(scene.holder()).orElseThrow();
            var realm=actor.serverLevel();
            var instance=DungeonInstanceSavedData.get(realm).getInstance(visit.instance()).orElseThrow();
            var originals=Set.copyOf(instance.encounter("vanguard").orElseThrow().trackedMobs());
            helper.assertTrue(originals.size()==4&&instance.participants().equals(Set.of(actor.getUUID())),
                    "The idle control retains all four original melee opponents and its one original participant");
            // Explicit negative lifecycle fixture: real supported footing above
            // melee reach, within the room. No invulnerability, AI changes,
            // resource refills, helpers, clock jumps or supplied combat facts.
            var perch=new BlockPos(actor.getBlockX(),87,actor.getBlockZ());
            realm.setBlock(perch,Blocks.BEDROCK.defaultBlockState(),3);
            actor.connection.teleport(perch.getX()+.5,88,perch.getZ()+.5,0,0);
            scene.fixture.acknowledgeNativeTeleports();
            var attempt=PowerPolicyServer.authorityLedger(actor.server).attempts().values().stream()
                    .filter(a->a.holder().equals(scene.holder())&&a.status()==AuthorityLedger.AttemptStatus.ACTIVE).findFirst().orElseThrow();
            var facts=Map.copyOf(attempt.facts());
            long started=actor.server.overworld().getGameTime(),deadline=attempt.startedAt()+MonarchAuthorityProof.MAX_IDLE_TICKS;
            int ticks=actor.tickCount;
            helper.onEachTick(()->{
                if(closed[0])return;
                try{
                    scene.fixture.acknowledgeNativeKeepAlives();scene.fixture.acknowledgeNativeTeleports();
                    actor.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                            actor.getX(),actor.getY(),actor.getZ(),actor.getYRot(),actor.getXRot(),actor.onGround()));
                    long now=actor.server.overworld().getGameTime();
                    var current=PowerPolicyServer.authorityLedger(actor.server).attempts().get(attempt.id());
                    helper.assertTrue(current.facts().equals(facts)&&!MonarchAuthorityTrials.partialQualified(actor)
                            &&!MonarchAuthorityTrials.completeQualified(actor),"Ordinary idle ticks cannot add a fact or Authority award");
                    if(now<=deadline){
                        helper.assertTrue(current.status()==AuthorityLedger.AttemptStatus.ACTIVE&&MonarchAuthorityTrials.observing(actor),
                                "The same original trial remains live until its unchanged idle deadline");return;
                    }
                    if(current.status()==AuthorityLedger.AttemptStatus.ACTIVE){
                        helper.assertTrue(now<=deadline+20,"Ordinary native maintenance must expire the attempt within its existing cadence");return;
                    }
                    var returned=visits.state().visits().get(visit.instance());
                    // Player maintenance retires the journal during the entity
                    // tick; the private room owner returns it at server post.
                    // Observe both real callbacks without triggering cleanup.
                    if(returned.status()!=MonarchSoloTrialState.Status.CLOSED){
                        helper.assertTrue(now<=deadline+21,"Automatic room closure follows the native player expiry tick");return;
                    }
                    helper.assertTrue(current.status()==AuthorityLedger.AttemptStatus.ABANDONED&&current.endedAt()>deadline
                            &&current.endedAt()<=deadline+20&&!MonarchAuthorityTrials.observing(actor)
                            &&returned.status()==MonarchSoloTrialState.Status.CLOSED&&!returned.victory()
                            &&actor.serverLevel()==helper.getLevel()&&actor.position().distanceToSqr(home)<.01
                            &&PowerPolicyServer.authorityLedger(actor.server).progress(scene.holder(),"evolution").orElseThrow().stage()==AuthorityLedger.Stage.ATTUNED
                            &&now-started>=MonarchAuthorityProof.MAX_IDLE_TICKS&&actor.tickCount-ticks>=MonarchAuthorityProof.MAX_IDLE_TICKS,
                            "Actual native player ticks automatically abandon and return the original body, retaining attunement without victory");
                    helper.assertTrue(originals.stream().map(realm::getEntity).allMatch(e->e==null||!e.isAlive()),
                            "Automatic closure retires the original encounter entities");
                    com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAYER_IDLE_EXPIRED instance={} elapsed_world_ticks={} actual_player_ticks={} facts={} victory=false",
                            visit.instance(),now-started,actor.tickCount-ticks,facts.size());
                    cleanup.run();helper.succeed();
                }catch(Throwable failure){cleanup.run();throw failure;}
            });
        }catch(Throwable failure){cleanup.run();throw failure;}
    }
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
