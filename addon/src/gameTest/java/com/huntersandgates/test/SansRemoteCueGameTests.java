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
            long castTick=h.getLevel().getGameTime();
            var firstReceived=new SansRemoteCues.Snapshot[1];
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get("gaster_blaster").name());
            var source=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(8),e->e.ownedBy(f.player)&&e.kind()==PowerConstructEntity.BLASTER).getFirst();
            viewer.player.setPos(source.muzzlePosition().add(0,-1,110));
            h.assertTrue(HunterMana.current(f.player)<before&&source.renderAdmitted(),"The exact source is actually paid before any cue is emitted");
            h.runAfterDelay(2,()->{try{
                var packets=receive(h,viewer,source.getUUID());
                h.assertTrue(!packets.isEmpty(),"A remote native listener receives real server-authored warning packets; source="+source.renderAdmitted()+"/"+source.visualAge()
                        +", nativeAudience="+h.getLevel().players().contains(viewer.player)+", clippedPreview="+SansRemoteCues.blaster(source,source.muzzlePosition(),source.visualDirection(),0,256,source.visualAge(),source.chargeTicks(),2,1.5).previewLength());
                var frame=packets.getLast();var node=frame.nodes().getFirst();firstReceived[0]=frame;
                h.assertTrue(frame.world().equals(h.getLevel().dimension().location())&&frame.owner().equals(f.player.getUUID())
                        &&node.origin().distanceToSqr(source.muzzlePosition())<.0001&&node.length()==0&&node.previewLength()>110
                        &&node.profile()==SansBlasterProfiles.Profile.TITAN.ordinal(),"Registered codec preserves actual source/world/owner, paid profile and clipped charging geometry");
                h.assertTrue(!SansRemoteCues.canAffect(source,viewer.player,0),"A newly arriving remote warning cannot authorize an immediate unseen hit");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(7,()->{try{
                boolean admitted=SansRemoteCues.canAffect(source,viewer.player,0);
                String observation=admitted?"":remoteCueFailure(source,viewer.player,castTick,firstReceived[0]);
                h.assertTrue(admitted,"The still-live native paid source has a fresh warning older than four ticks"+observation);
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
    /** Reuses PR218's bounded, read-only ledger observer. The failed original
     * assertion carries its receipt even when hosted console logs are absent. */
    private static String remoteCueFailure(PowerConstructEntity source,net.minecraft.server.level.ServerPlayer viewer,
                                          long castTick,SansRemoteCues.Snapshot firstReceived){
        var lines=new ArrayList<String>();
        new NativeFailureObservation("sans_remote_cue",lines::add).capture(()->{
            var facts=new LinkedHashMap<String,Object>(NativeRemoteCueObservation.facts(source,viewer,castTick,firstReceived,
                    source.renderAdmitted(),source.visualAge(),source.chargeTicks(),source.muzzlePosition(),source.visualDirection()));
            var level=(net.minecraft.server.level.ServerLevel)source.level();
            facts.put("native_tick_readiness",Map.of(
                    "server_tick",level.getServer().getTickCount(),"source_native_tick_count",source.tickCount,
                    "source_chunk_loaded",level.hasChunkAt(source.blockPosition()),
                    "source_entity_ticking",level.isPositionEntityTicking(source.blockPosition()),
                    "viewer_native_tick_count",viewer.tickCount,"viewer_chunk_loaded",viewer.serverLevel().hasChunkAt(viewer.blockPosition()),
                    "viewer_entity_ticking",viewer.serverLevel().isPositionEntityTicking(viewer.blockPosition())));
            // Never silently lose a later field if the upstream observation
            // grows. Existing bounded history fits with this one extra row.
            if(facts.size()>NativeFailureObservation.MAX_FIELDS){
                var names=List.copyOf(facts.keySet());
                var omitted=names.subList(NativeFailureObservation.MAX_FIELDS-1,names.size());
                omitted.forEach(facts::remove);facts.put("observation_omitted_fields",omitted);
            }
            return facts;
        });
        try{org.slf4j.LoggerFactory.getLogger(SansRemoteCueGameTests.class).info(
                "HG_SANS_REMOTE_CUE_ASSERTION_FAILURE source={} receiptRows={} receiptLocation=original_failure_xml observationOnly=true",
                source.getStringUUID(),lines.size());}catch(RuntimeException ignored){/* Logging cannot replace the original failure. */}
        return "\n"+String.join("\n",lines);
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
