package com.huntersandgates.test;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;


import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.*;
/** Legacy registered packet codecs remain decodable, but actual main-thread handlers cannot reopen retired functionality. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusMenuPacketGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredMenuPacketsCannotChangeEitherOwnersSavedSettingsOrSelection(GameTestHelper h){
        try(var owner=new SansSummonRetirementFixture(h,3);var other=new SansSummonRetirementFixture(h,2)){
            String first=owner.f.player.getData(ColossusRecoveryStore.STATE),second=other.f.player.getData(ColossusRecoveryStore.STATE);
            owner.f.drainOutboundPackets();other.f.drainOutboundPackets();UUID token=UUID.randomUUID();
            for(String action:List.of("SAVE","SELECT_1","SELECT_2","SELECT_3","REFRESH")){
                send(h,owner,new ColossusMenuNetwork.Request(token,1,action,ColossusRenewal.Settings.DEFAULT.encode(),"1:0:0:30:HIGH:MANUAL",-1,null));
                send(h,other,new ColossusMenuNetwork.Request(token,2,action,"","",-1,null));
            }
            h.assertTrue(first.equals(owner.f.player.getData(ColossusRecoveryStore.STATE))&&second.equals(other.f.player.getData(ColossusRecoveryStore.STATE)),"Foreign/replayed old menu requests preserve both saved rosters exactly");
            owner.assertInert();other.assertInert();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredOrdersCannotTargetOldOrReplacementSourceIdentities(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,3)){
            t.f.drainOutboundPackets();t.rejectBody();UUID old=UUID.randomUUID(),replacement=UUID.randomUUID();int sequence=1;
            for(String action:List.of("FOLLOW","GUARD","ATTACK","HOLD","RIDE","LAND","DISMISS","CLAW","BITE","TAIL_SWEEP","GROUND_SLAM","GASTER_BEAM")){
                send(h,t,new ColossusMenuNetwork.Request(UUID.randomUUID(),sequence++,action,"","",0,old));
                send(h,t,new ColossusMenuNetwork.Request(UUID.randomUUID(),sequence++,action,"","",2,replacement));
            }
            t.assertInert();
        }h.succeed();
    }
    private static void send(GameTestHelper h,SansSummonRetirementFixture t,ColossusMenuNetwork.Request request){
        h.assertTrue(t.f.player.connection.hasChannel(ColossusMenuNetwork.Request.TYPE.id()),"Original compatibility channel is actually negotiated");
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
        try{
            ServerboundCustomPayloadPacket.STREAM_CODEC.encode(buffer,new ServerboundCustomPayloadPacket(request));
            var decoded=ServerboundCustomPayloadPacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(!buffer.isReadable()&&decoded.payload().equals(request),"Actual registered Minecraft/NeoForge codec preserves the complete bounded legacy request");
            decoded.handle(t.f.player.connection);
        }finally{buffer.release();}
        h.assertTrue(t.f.drainOutboundPackets().stream().noneMatch(p->p instanceof ClientboundCustomPayloadPacket packet&&packet.payload() instanceof ColossusMenuNetwork.State),"Actual main-thread dispatch never sends a retired screen, source roster or acknowledgement that could authorize management");
    }
}
