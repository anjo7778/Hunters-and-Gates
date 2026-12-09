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
        Runnable close=()->{PowerCombat.clear(f.player);target.discard();viewer.close();f.close();terrain.forEach((pos,state)->h.getLevel().setBlock(pos,state,2));terrain.clear();for(long key:forced)h.getLevel().setChunkForced(net.minecraft.world.level.ChunkPos.getX(key),net.minecraft.world.level.ChunkPos.getZ(key),false);};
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
            // Observe the authentic paid ray at the original 110-block distance.
            // Personal placement and target-directed aim can offset the muzzle or
            // angle from world +Z; being in the audience is not a beam intersection.
            var observationPoint=source.muzzlePosition().add(source.visualDirection().scale(110));
            viewer.player.setPos(observationPoint.subtract(0,viewer.player.getBbHeight()/2.0,0));
            h.assertTrue(!SansRemoteCues.ordinaryDistanceVisible(source,viewer.player.getEyePosition()),
                    "The original listener is outside the ordinary native renderer before the paid warning");
            h.assertTrue(HunterMana.current(f.player)<before&&source.renderAdmitted(),"The exact source is actually paid before any cue is emitted");
            h.runAfterDelay(2,()->{try{
                var packets=receive(h,viewer,source.getUUID());
                h.assertTrue(!packets.isEmpty(),"A remote native listener receives real server-authored warning packets; source="+source.renderAdmitted()+"/"+source.visualAge()
                        +", nativeAudience="+h.getLevel().players().contains(viewer.player)+", clippedPreview="+SansRemoteCues.blaster(source,source.muzzlePosition(),source.visualDirection(),0,256,source.visualAge(),source.chargeTicks(),2,1.5).previewLength());
                var frame=packets.getLast();var node=frame.nodes().getFirst();
                h.assertTrue(frame.world().equals(h.getLevel().dimension().location())&&frame.owner().equals(f.player.getUUID())
                        &&node.origin().distanceToSqr(source.muzzlePosition())<.0001&&node.length()==0&&node.previewLength()>110
                        &&node.profile()==SansBlasterProfiles.Profile.TITAN.ordinal(),"Registered codec preserves actual source/world/owner, paid profile and clipped charging geometry");
                h.assertTrue(viewer.player.getBoundingBox().clip(node.origin(),node.previewEnd()).isPresent(),
                        "The actual first registered warning crosses the original remote listener's native body: ray="+node.origin()+" -> "+node.previewEnd()+", body="+viewer.player.getBoundingBox());
                h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"A newly arriving remote warning cannot authorize an immediate unseen hit");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(7,()->{try{
                var refreshes=receive(h,viewer,source.getUUID());
                h.assertTrue(SansRemoteCues.canAffect(source,viewer.player,0),"The still-live native paid source has a fresh warning older than four ticks: age="+source.visualAge()+", removed="+source.isRemoved()+", direction="+source.visualDirection()+", body="+viewer.player.getBoundingBox()+", receivedRefreshes="+refreshes.stream().map(frame->frame.tick()+":"+frame.nodes()).toList());
                viewer.player.setPos(f.player.position().add(0,0,-240));receive(h,viewer,source.getUUID());
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(18,()->{try{
                h.assertTrue(receive(h,viewer,source.getUUID()).isEmpty(),"A distant viewer outside the actual clipped ray receives no fresh snapshots");
                h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"Remote eligibility expires after eight ticks without an actual audience refresh");
                PowerCombat.clear(f.player);h.assertTrue(source.isRemoved()&&!SansRemoteCues.canAffect(source,viewer.player,0),"Native cleanup retires the source and all future cue eligibility");
                close.run();h.succeed();
            }catch(RuntimeException|Error error){close.run();throw error;}});
        }catch(RuntimeException|Error error){close.run();throw error;}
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
