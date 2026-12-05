package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real paid source and native registered packet transport. Rendered remote
 * observation is separately required by SansRemoteCueClientProbe. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansRemoteCueGameTests {
    @GameTest(template="formation_arena",batch="sans_remote_cue",setupTicks=4,timeoutTicks=90)
    public static void remoteCuesCarryActualPaidGeometryToNativeAudienceAndExpire(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);var viewer=TestHunters.opposing(h);var target=FormationGameTests.enemy(h);
        var forced=new HashSet<Long>();
        var terrain=new HashMap<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var observed=new ArrayList<SansRemoteCues.Snapshot>();
        boolean[] closed={false};
        Runnable close=()->{if(closed[0])return;closed[0]=true;PowerCombat.clear(f.player);target.discard();viewer.close();f.close();terrain.forEach((pos,state)->h.getLevel().setBlock(pos,state,2));terrain.clear();for(long key:forced)h.getLevel().setChunkForced(net.minecraft.world.level.ChunkPos.getX(key),net.minecraft.world.level.ChunkPos.getZ(key),false);};
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        try {
            f.state().Level=81;f.state().prevLevel=81;PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            var base=f.player.blockPosition();
            for(int x=(base.getX()>>4)-1;x<=(base.getX()>>4)+1;x++)for(int z=(base.getZ()>>4)-1;z<=((base.getZ()+270)>>4)+1;z++){
                long key=net.minecraft.world.level.ChunkPos.asLong(x,z);if(!h.getLevel().getForcedChunks().contains(key)){h.getLevel().setChunkForced(x,z,true);forced.add(key);}h.getLevel().getChunk(x,z);
            }
            // formation_arena carves its air into the native flat terrain;
            // extend only this finite five-block-wide observation lane.
            for(int x=-2;x<=2;x++)for(int y=0;y<=6;y++)for(int z=0;z<=270;z++){
                var pos=base.offset(x,y,z);var old=h.getLevel().getBlockState(pos);if(!old.isAir()){terrain.put(pos,old);h.getLevel().setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);}
            }
            h.getLevel().addNewPlayer(viewer.player);viewer.player.setNoGravity(true);viewer.player.setPos(f.player.position().add(0,0,110));
            target.discard(); // Keep this transport fixture's authentic cast ray approximately horizontal.
            viewer.drainOutboundPackets();
            h.assertTrue(viewer.player.connection.hasChannel(SansRemoteCues.Snapshot.TYPE.id()),"Actual native mock transport negotiated the registered optional cue payload");
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.TITAN)&&SansBlasterProfiles.extended(f.player,true),"Earned native Titan extended profile is available");
            double before=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get("gaster_blaster").name());
            var source=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(8),e->e.ownedBy(f.player)&&e.kind()==PowerConstructEntity.BLASTER).getFirst();
            viewer.player.setPos(source.muzzlePosition().add(0,-1,110));
            h.assertTrue(HunterMana.current(f.player)<before&&source.renderAdmitted(),"The exact source is actually paid before any cue is emitted");
            long castTick=h.getTick();
            long[] warningTick={-1},departedTick={-1};
            Vec3[] warnedPosition={null};
            h.onEachTick(()->{if(closed[0])return;try{
                var packets=receive(h,viewer,source.getUUID());
                observed.addAll(packets);
                long now=h.getLevel().getGameTime();
                h.assertTrue(source.renderAdmitted(),"The original paid source remains live throughout warning, admission and expiry; "+cueObservation(h,viewer,source,observed));
                if(warningTick[0]<0){
                    if(packets.isEmpty()){
                        h.assertTrue(h.getTick()-castTick<2,"A remote native listener receives its first real warning within the original two-tick bound; "
                                +cueObservation(h,viewer,source,observed));
                        return;
                    }
                    var frame=packets.getFirst();var node=frame.nodes().getFirst();
                    h.assertTrue(frame.world().equals(h.getLevel().dimension().location())&&frame.owner().equals(f.player.getUUID())
                            &&node.origin().distanceToSqr(source.muzzlePosition())<.0001&&node.length()==0&&node.previewLength()>110
                            &&node.profile()==SansBlasterProfiles.Profile.TITAN.ordinal(),"Registered codec preserves actual source/world/owner, paid profile and clipped charging geometry");
                    // The native profile can turn while charging. Arrange this observer
                    // inside the actual delivered ray, rather than assuming a +Z ray.
                    warnedPosition[0]=node.origin().add(node.direction().scale(110)).add(0,-1,0);
                    viewer.player.setPos(warnedPosition[0]);
                    h.assertTrue(PowerCombat.isLoadedAndUnobstructed(h.getLevel(),viewer.player,viewer.player.getBoundingBox())
                                    &&viewer.player.getBoundingBox().inflate(.7*node.width()).clip(node.origin(),node.previewEnd()).isPresent()
                                    &&!SansRemoteCues.ordinaryDistanceVisible(source,viewer.player.getEyePosition()),
                            "The real remote observer stands in the delivered warning volume beyond ordinary rendering, in loaded clear space");
                    warningTick[0]=frame.tick();
                    h.assertTrue(now>=warningTick[0]&&now-warningTick[0]<SansRemoteCues.REFRESH,
                            "The first received warning is genuinely newer than the four-tick admission threshold");
                    h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"A newly arriving remote warning cannot authorize an immediate unseen hit even inside its actual ray");
                }else if(departedTick[0]<0){
                    h.assertTrue(viewer.player.position().distanceToSqr(warnedPosition[0])<.0001,"The observer remains in the original delivered warning volume");
                    // Observe the original packet's authoritative world clock. Never
                    // wait for canAffect itself or manufacture a warning/refresh.
                    if(now-warningTick[0]<SansRemoteCues.REFRESH){
                        h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"Every actual pre-threshold tick remains protected");
                        return;
                    }
                    h.assertTrue(now-warningTick[0]==SansRemoteCues.REFRESH,"Eligibility is checked at the original four-world-tick threshold, without extending its grace period");
                    h.assertTrue(SansRemoteCues.canAffect(source,viewer.player,0),"The still-live native paid source admits the actually warned volume after four real ticks; "
                            +cueObservation(h,viewer,source,observed));
                    var first=observed.getFirst().nodes().getFirst();
                    viewer.player.setPos(first.origin().subtract(first.direction().scale(240)));
                    h.assertTrue(!SansRemoteCues.near(viewer.player.getEyePosition(),observed.getLast().nodes()),"The observer really leaves the current finite cue audience");
                    departedTick[0]=now;
                }else{
                    h.assertTrue(packets.isEmpty(),"A distant viewer outside the actual clipped ray receives no fresh snapshots");
                    if(now-departedTick[0]<=SansRemoteCues.EXPIRES)return;
                    h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"Remote eligibility expires after eight ticks without an actual audience refresh");
                    PowerCombat.clear(f.player);h.assertTrue(source.isRemoved()&&!SansRemoteCues.canAffect(source,viewer.player,0),"Native cleanup retires the source and all future cue eligibility");
                    close.run();h.succeed();
                }
            }catch(RuntimeException|Error error){close.run();throw error;}});
        }catch(RuntimeException|Error error){close.run();throw error;}
    }
    private static String cueObservation(GameTestHelper h,TestHunters viewer,PowerConstructEntity source,List<SansRemoteCues.Snapshot> observed){
        var frames=observed.stream().map(frame->"tick="+frame.tick()+", nodes="+frame.nodes().stream().map(node->{
            var volume=viewer.player.getBoundingBox().inflate(.7*node.width());
            return "age="+node.age()+", epoch="+(frame.tick()-node.age())+", origin="+node.origin()+", direction="+node.direction()
                    +", preview="+node.previewLength()+", warned="+(volume.contains(node.origin())||volume.clip(node.origin(),node.previewEnd()).isPresent());
        }).toList()).toList();
        return "now="+h.getLevel().getGameTime()+", sourceAge="+source.visualAge()+", admitted="+source.renderAdmitted()
                +", viewer="+viewer.player.position()+", bounds="+viewer.player.getBoundingBox()+", actualFrames="+frames;
    }
    @GameTest(template="formation_arena",batch="sans_remote_cue",setupTicks=4,timeoutTicks=60)
    public static void remoteCuesRespectActualGasterNinetySixBlockRendererBoundary(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get("sans_gaster_constellation").name());
            var source=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(8),e->e.ownedBy(f.player)).getFirst();source.tick();
            h.assertTrue(source.renderAdmitted()&&SansRemoteCues.ordinaryDistanceVisible(source,source.position().add(95.9,0,0)),"Actual paid Gaster can draw inside its native 96-block boundary");
            h.assertTrue(!SansRemoteCues.ordinaryDistanceVisible(source,source.position().add(96,0,0))
                    &&!SansRemoteCues.ordinaryDistanceVisible(source,source.position().add(110,0,0)),"A natively tracked source between 96 and128 cannot suppress the remote renderer");
            var node=new SansRemoteCues.Node(0,source.position(),new Vec3(0,0,1),0,256,0,30,0,1,PowerConstructEntity.BLASTER);
            h.assertTrue(SansRemoteCues.near(source.position().add(0,0,200),List.of(node))&&!SansRemoteCues.near(source.position().add(65,0,200),List.of(node)),
                    "Audience follows finite ray geometry instead of the owner's controller position");
            boolean rejected=false;try{new SansRemoteCues.Snapshot(source.getId(),source.getUUID(),f.player.getUUID(),h.getLevel().dimension().location(),0,"gaster_blaster","",Collections.nCopies(65,node));}catch(IllegalArgumentException expected){rejected=true;}
            h.assertTrue(rejected,"A source cannot send more than64 logical nodes");
            PowerCombat.clear(f.player);
        }
        h.succeed();
    }
    private static List<SansRemoteCues.Snapshot> receive(GameTestHelper h,TestHunters viewer,UUID source){
        var result=new ArrayList<SansRemoteCues.Snapshot>();
        for(var packet:viewer.drainOutboundPackets())if(packet instanceof ClientboundCustomPayloadPacket payload&&payload.payload() instanceof SansRemoteCues.Snapshot frame&&frame.source().equals(source)){
            var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
            try{
                ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(buffer,payload);
                var decoded=ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(buffer);
                h.assertTrue(!buffer.isReadable()&&decoded.payload().equals(frame),"Original registered native clientbound codec round-trips the bounded emitted snapshot");
                result.add((SansRemoteCues.Snapshot)decoded.payload());
            }finally{buffer.release();}
        }
        return result;
    }
}
