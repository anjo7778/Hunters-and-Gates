package com.huntersandgates.test;

import com.huntersandgates.monarch.input.*;
import com.huntersandgates.families.sans.SansCastGesture;
import com.huntersandgates.families.sans.SansCastNetwork;
import com.huntersandgates.families.sans.ranged.RangedPreferences;
import com.huntersandgates.families.sans.ranged.RangedHudPacket;
import com.huntersandgates.families.sans.ranged.RangedHudSnapshot;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Pinned native wire buffers; session data is not a cast or readiness grant. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedControlWireGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_nativecontrolwirepreservesexactnoncesequencegestureandmanualrevision")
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
            var hud=new RangedHudSnapshot(owner,nonce,"minecraft:overworld",100,true,3,72,8,64,1,
                    "AUTO","AUTO","AUTO","ADAPTIVE","WELL","BALANCED","WING","VOLLEY","STANDARD",4,
                    false,0,false,0,0,"READY",0,true,false,0,"IDLE",null,"LOCKED","LOCKED","LOCKED",null,1430.0000000000002);
            for(var sample:java.util.List.of(hud,hud.unavailable(101,"minecraft:overworld"))){
                buffer.clear();
                RangedHudPacket.CODEC.encode(buffer,new RangedHudPacket(sample));
                h.assertTrue(RangedHudPacket.CODEC.decode(buffer).snapshot().equals(sample)&&!buffer.isReadable(),
                        "Full HUD preserves maximum mana, original identity and withdrawal without discarded bytes");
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
            buffer.clear();buffer.writeUUID(nonce);buffer.writeVarLong(43);buffer.writeByte(0);buffer.writeByte(0);buffer.writeVarLong(21);
            boolean refused=false;try{MonarchControlPacket.Input.CODEC.decode(buffer);}catch(IllegalArgumentException invalid){refused=true;}
            h.assertTrue(refused,"Native wire position0 cannot alias a valid Monarch action");
        }finally{raw.release();}
        h.succeed();
    }
}
