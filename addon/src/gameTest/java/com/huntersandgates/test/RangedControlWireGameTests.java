package com.huntersandgates.test;

import com.huntersandgates.monarch.input.*;
import com.huntersandgates.families.sans.SansCastGesture;
import com.huntersandgates.families.sans.SansCastNetwork;
import com.huntersandgates.families.sans.ranged.RangedPreferences;
import com.huntersandgates.families.sans.ranged.RangedFlightInputPacket.Support;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Pinned native wire buffers; session data is not a cast or readiness grant. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedControlWireGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void nativeControlWirePreservesExactNonceSequenceGestureAndManualRevision(GameTestHelper h){
        var raw=Unpooled.buffer();var buffer=new RegistryFriendlyByteBuf(raw,h.getLevel().registryAccess());
        try{
            var nonce=UUID.randomUUID();var owner=UUID.randomUUID();
            var input=new MonarchControlPacket.Input(nonce,41,1,MonarchInputArbiter.Kind.HOLD_BEGIN.ordinal(),19);
            MonarchControlPacket.Input.CODEC.encode(buffer,input);h.assertTrue(MonarchControlPacket.Input.CODEC.decode(buffer).equals(input),"Exact native input wire round trip");
            buffer.clear();var choice=new MonarchControlPacket.Choice(nonce,42,2,20,17,0,7);
            MonarchControlPacket.Choice.CODEC.encode(buffer,choice);h.assertTrue(MonarchControlPacket.Choice.CODEC.decode(buffer).equals(choice),"Exact native wheel CAS revision round trip");
            buffer.clear();var state=new MonarchControlStatePacket.State(nonce,owner,"sans",MonarchControlStatePacket.Status.READY,3,RangedPreferences.DEFAULT.encode().toString(),"");
            MonarchControlStatePacket.State.CODEC.encode(buffer,state);h.assertTrue(MonarchControlStatePacket.State.CODEC.decode(buffer).equals(state),"Owner-only native state wire round trip");
            buffer.clear();var settings=new MonarchSettingsOpenPacket(nonce);MonarchSettingsOpenPacket.CODEC.encode(buffer,settings);
            h.assertTrue(MonarchSettingsOpenPacket.CODEC.decode(buffer).equals(settings),"Settings screen is bound only to the original nonce");
            for(int rise:new int[]{0,24,26,320}){
                buffer.clear();
                var service=new Support(nonce,owner,UUID.randomUUID(),h.getLevel().dimension().location(),201,2,.08,rise);
                Support.CODEC.encode(buffer,service);
                h.assertTrue(Support.CODEC.decode(buffer).equals(service)&&!buffer.isReadable(),"Exactly preserve native Sans neutral support with no unread correction bytes");
            }
            for(boolean paidEye:new boolean[]{false,true}){
                buffer.clear();var hud=new com.huntersandgates.families.sans.ranged.RangedHudSnapshot(17,0,4,0,32,0,"READY","AUTO","AUTO","AUTO","BARRAGE",paidEye,false,0,false,0,false,0,paidEye);
                var packet=new RangedHudPacket(nonce,owner,hud,1650.0000000000002);RangedHudPacket.CODEC.encode(buffer,packet);
                h.assertTrue(RangedHudPacket.CODEC.decode(buffer).equals(packet)&&!buffer.isReadable(),"Native owner HUD wire preserves exact paid/passive Eye observation with no unread tail");
            }
            for(int tier=0;tier<=3;tier++){
                buffer.clear();
                var clocks=new com.huntersandgates.families.sans.ranged.RangedHudSnapshot(22,72,72,2,32,0,"READY","AUTO","AUTO","AUTO","BARRAGE",true,false,0,false,0,false,0,false,tier,tier>0,61,tier==3?0:-1);
                var packet=new RangedHudPacket(nonce,owner,clocks,1500);RangedHudPacket.CODEC.encode(buffer,packet);
                h.assertTrue(RangedHudPacket.CODEC.decode(buffer).equals(packet)&&!buffer.isReadable(),"Hall, Gate and Verdict clocks round trip without a tail");
            }
            for(var gesture:SansCastGesture.values()){
                var hint=new SansCastNetwork.Hint(7,owner,gesture.ordinal(),13,"bone_barrage");
                buffer.clear();
                if(gesture.ranged()||gesture==SansCastGesture.NONE){
                    var pose=new SansCastNetwork.RangedHint(hint);
                    SansCastNetwork.RangedHint.CODEC.encode(buffer,pose);
                    h.assertTrue(SansCastNetwork.RangedHint.CODEC.decode(buffer).equals(pose)&&!buffer.isReadable(),
                            "Ranged pose and stop retain actor and generation");
                }
                buffer.clear();
                if(gesture.ranged()){
                    boolean refused=false;
                    try{SansCastNetwork.Hint.CODEC.encode(buffer,hint);}catch(IllegalArgumentException expected){refused=true;}
                    h.assertTrue(refused&&!buffer.isReadable(),"No ranged enum value may enter the original channel");
                }else{
                    SansCastNetwork.Hint.CODEC.encode(buffer,hint);
                    h.assertTrue(SansCastNetwork.Hint.CODEC.decode(buffer).equals(hint)&&!buffer.isReadable(),"Original pose IDs still round trip");
                }
            }
            var lifecycle=UUID.randomUUID();
            for(int tier:new int[]{1,2,3,0}){
                buffer.clear();
                var packet=new ManifestScenePacket(nonce,owner,h.getLevel().dimension().location(),lifecycle,42,tier);
                ManifestScenePacket.CODEC.encode(buffer,packet);
                h.assertTrue(ManifestScenePacket.CODEC.decode(buffer).equals(packet)&&!buffer.isReadable(),"Exact owner, session, world and paid form lifecycle only");
            }
            for(int invalid:new int[]{4,255}){
                buffer.clear();buffer.writeUUID(nonce);buffer.writeUUID(owner);buffer.writeResourceLocation(h.getLevel().dimension().location());
                buffer.writeUUID(lifecycle);buffer.writeVarInt(42);buffer.writeByte(invalid);
                boolean rejected=false;
                try{ManifestScenePacket.CODEC.decode(buffer);}catch(IllegalArgumentException expected){rejected=true;}
                h.assertTrue(rejected,"Invalid Manifestation intensity cannot alias a paid scene");
            }
            buffer.clear();buffer.writeUUID(nonce);buffer.writeVarLong(43);buffer.writeByte(0);buffer.writeByte(0);buffer.writeVarLong(21);
            boolean refused=false;try{MonarchControlPacket.Input.CODEC.decode(buffer);}catch(IllegalArgumentException invalid){refused=true;}
            h.assertTrue(refused,"Native wire position0 cannot alias a valid Monarch action");
        }finally{raw.release();}
        h.succeed();
    }
}
