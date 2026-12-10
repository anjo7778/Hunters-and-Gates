package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

/** Actual outsiders and copied tags cannot help the original candidate or certify a solo award. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchSoloSafetyGameTests {
    @GameTest(template="empty",batch="monarch_solo_safe_return",timeoutTicks=100)
    public static void anUnsafeOriginalReturnPointUsesSupportedWorldSpawnWithoutGrantingPower(GameTestHelper helper){
        try(var scene=new MonarchAuthorityAdmissionGameTests.Scene(helper)){
            scene.transcendent();var actor=scene.fixture.player;var entry=helper.absolutePos(new BlockPos(2,3,2));
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),Blocks.STONE.defaultBlockState(),3);
                for(int dy=0;dy<3;dy++)helper.getLevel().setBlock(entry.offset(dx,dy,dz),Blocks.AIR.defaultBlockState(),3);
            }
            actor.connection.teleport(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            AuthorityFragmentFixture.issue(helper,actor,"evolution");MonarchAuthorityTrials.attune(actor);
            var home=actor.position();String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
            helper.assertTrue(MonarchSoloTrials.active(actor),"The actual candidate enters before its old floor is lost: "+message);
            var saved=MonarchSoloTrialSavedData.get(actor.server);var visit=saved.state().active(scene.holder()).orElseThrow();
            for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),Blocks.AIR.defaultBlockState(),3);
            MonarchAuthorityTrials.abandon(actor);
            helper.assertTrue(actor.level()==helper.getLevel()&&actor.position().distanceToSqr(home)>.01
                    &&actor.level().getBlockState(actor.blockPosition().below()).isFaceSturdy(actor.level(),actor.blockPosition().below(),net.minecraft.core.Direction.UP)
                    &&actor.level().noCollision(actor,actor.getBoundingBox()),"The same original player returns to actual supported clear Overworld ground");
            helper.assertTrue(saved.state().visits().get(visit.instance()).status()==MonarchSoloTrialState.Status.CLOSED
                    &&!saved.state().visits().get(visit.instance()).victory()&&!MonarchAuthorityTrials.partialQualified(actor),
                    "Rescue closes only the failed return reservation and never supplies an Authority award");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="monarch_solo_journal_codec",timeoutTicks=40)
    public static void actualPersonalJournalRoundTripsAndPreservesMalformedOriginals(GameTestHelper helper){
        var registry=helper.getLevel().registryAccess();var server=helper.getLevel().getServer();
        var original=MonarchSoloTrialSavedData.get(server);var encoded=original.save(new net.minecraft.nbt.CompoundTag(),registry);
        var restored=MonarchSoloTrialSavedData.load(encoded.copy(),registry);
        helper.assertTrue(restored.healthy()&&restored.state().equals(original.state()),"The actual native journal round-trips every original holder and return point");
        for(String key:java.util.List.of("schema","revision","visits","unknown")){
            var malformed=encoded.copy();malformed.putString(key,"invalid");
            var rejected=MonarchSoloTrialSavedData.load(malformed,registry);
            helper.assertTrue(!rejected.healthy()&&rejected.save(new net.minecraft.nbt.CompoundTag(),registry).equals(malformed),
                    "Malformed original "+key+" is preserved without opening an empty replacement journal");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="monarch_solo_foreign_presence",timeoutTicks=80)
    public static void copiedSummonerTagsCannotBringACompanionIntoAPersonalTrial(GameTestHelper helper){
        probe(helper,false);
    }
    @GameTest(template="empty",batch="monarch_solo_foreign_damage",timeoutTicks=80)
    public static void foreignAttackCannotDamageAnOriginalTrialGuardOrGrantAuthority(GameTestHelper helper){
        probe(helper,true);
    }
    private static void probe(GameTestHelper helper,boolean attack){
        var scene=new MonarchAuthorityAdmissionGameTests.Scene(helper);
        LivingEntity[] foreign={null};boolean[] finished={false};
        var ownedChunks=new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        boolean[] verified={false};
        var observedFailure=new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var observer=new java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post>>();
        Runnable cleanup=()->{
            if(finished[0])return;finished[0]=true;
            PvpBatchFixture.cleanupAll(()->{if(observer.get()!=null)net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(observer.get());},
                    ()->{if(foreign[0]!=null)foreign[0].discard();},
                    ()->{var realm=scene.fixture.player.server.getLevel(MonarchSoloTrials.DIMENSION);
                        if(realm!=null)for(var chunk:ownedChunks)realm.setChunkForced(chunk.x,chunk.z,false);},
                    ()->MonarchAuthorityTrials.abandon(scene.fixture.player),scene::close);
        };
        PvpBatchFixture.observe(helper,false,cleanup);
        try{
            scene.transcendent();var actor=scene.fixture.player;
            var entry=helper.absolutePos(new BlockPos(2,3,2));
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),Blocks.STONE.defaultBlockState(),3);
                for(int dy=0;dy<3;dy++)helper.getLevel().setBlock(entry.offset(dx,dy,dz),Blocks.AIR.defaultBlockState(),3);
            }
            actor.connection.teleport(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            AuthorityFragmentFixture.issue(helper,actor,"evolution");MonarchAuthorityTrials.attune(actor);
            String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
            helper.assertTrue(MonarchSoloTrials.active(actor),"Original survival player enters its actual private trial: "+message);
            var realm=actor.serverLevel();var saved=MonarchSoloTrialSavedData.get(actor.server);
            // Retain our injected entity until its exact cleanup runs. The
            // production room releases its own tickets before this observer
            // completes, which can otherwise save an unloaded outsider that
            // later poisons a reused room in the full native suite.
            var chunk=new net.minecraft.world.level.ChunkPos(actor.blockPosition());
            if(!realm.getForcedChunks().contains(chunk.toLong())){
                realm.setChunkForced(chunk.x,chunk.z,true);ownedChunks.add(chunk);
            }
            var visit=saved.state().active(scene.holder()).orElseThrow();
            var instance=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(realm).getInstance(visit.instance()).orElseThrow();
            var originals=java.util.Set.copyOf(instance.encounter("vanguard").orElseThrow().trackedMobs());
            helper.assertTrue(originals.size()==4,"The actual native encounter owns four original guards");
            long[] verifyAt={Long.MAX_VALUE};
            // Observe actual server post ticks, after the room owner, rather
            // than losing a later helper callback during a dimension transfer.
            java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post> tick=event->{
                if(finished[0]||verified[0]||observedFailure.get()!=null||event.getServer()!=actor.server)return;
                try{
                    if(foreign[0]==null){
                        var guard=originals.stream().map(realm::getEntity).filter(e->e instanceof LivingEntity&&e.isAlive())
                                .map(e->(LivingEntity)e).findFirst().orElse(null);
                        if(guard==null)return;
                        helper.assertTrue(guard.isAlive(),"The original spawned guard is alive before the foreign attack");
                        var outsider=EntityType.HUSK.create(realm);
                        helper.assertTrue(outsider!=null,"Actual outsider exists");
                        foreign[0]=outsider;
                        outsider.setPos(actor.position().add(1,0,0));outsider.setNoAi(true);
                        outsider.getPersistentData().putString("huntersgates_summoner",actor.getUUID().toString());
                        // A copied ownership tag is insufficient without a genuine runtime lease.
                        helper.assertTrue(realm.addFreshEntity(outsider),"The actual outsider reaches the chamber for rejection");
                        if(attack){
                            float before=guard.getHealth();
                            guard.hurt(outsider.damageSources().mobAttack(outsider),20);
                            helper.assertTrue(guard.getHealth()==before,"The foreign attack is rejected before it can reduce original guard health");
                        }
                        verifyAt[0]=realm.getGameTime()+3;
                        return;
                    }
                    if(realm.getGameTime()<verifyAt[0])return;
                    helper.assertTrue(!MonarchAuthorityTrials.observing(actor)&&actor.level()==helper.getLevel()
                            &&saved.state().visits().get(visit.instance()).status()==MonarchSoloTrialState.Status.CLOSED
                            &&!saved.state().visits().get(visit.instance()).victory(),"The original candidate returns and the failed solo reservation closes");
                    var progress=PowerPolicyServer.authorityLedger(actor.server).progress(scene.holder(),"evolution").orElseThrow();
                    helper.assertTrue(progress.stage()==AuthorityLedger.Stage.ATTUNED&&!MonarchAuthorityTrials.partialQualified(actor)
                            &&!MonarchAuthorityTrials.completeQualified(actor),"Foreign help neither refunds the original fragment nor grants Authority");
                    verified[0]=true;
                }catch(Throwable failure){
                    observedFailure.set(failure);
                }
            };
            observer.set(tick);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,
                    net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,tick);
            // Vanilla notifies batch listeners from GameTestInfo.tick after a
            // test finishes there. Completing directly in server post skips
            // that owner and leaves the next batch pending indefinitely.
            helper.onEachTick(()->{
                if(finished[0])return;
                var failure=observedFailure.get();
                if(failure!=null){cleanup.run();throw new IllegalStateException("Native foreign-boundary observation failed",failure);}
                if(verified[0]){cleanup.run();helper.succeed();}
            });
        }catch(Throwable failure){cleanup.run();throw failure;}
    }
}
