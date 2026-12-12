package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.client.MonarchInputClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.Input;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Physical native client input sampling for an announced original paid
 * source only. Server independently owns every entitlement/debit/force. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class RangedFlightInputClient {
    private static RangedFlightInputPacket.State state;
    private static ClientPacketListener connection;private static ClientLevel world;private static LocalPlayer body;
    private static long sequence;private static int remaining;
    private static Input ascentInput;private static int ascentTick=-1;private static boolean ascentJump;
    private static RangedNeutralSupport.Window support=new RangedNeutralSupport.Window();
    private RangedFlightInputClient(){}
    private static void clear(){state=null;connection=null;world=null;body=null;sequence=0;remaining=0;clearAscent();support=new RangedNeutralSupport.Window();}
    private static void clearAscent(){ascentInput=null;ascentTick=-1;ascentJump=false;}
    /** The real source announcement owns only the shared jump/ascent input.
     * This is not permission to move: the server still checks every native
     * action/physics lock, current source, upkeep and bounded input packet. */
    public static boolean ownsJumpInput(){
        var mc=Minecraft.getInstance();return state!=null&&remaining>0&&sequence<Long.MAX_VALUE
                &&mc.getConnection()==connection&&mc.player==body&&mc.level==world&&body!=null&&world!=null
                &&body.isAlive()&&!body.isSpectator()&&!body.isPassenger()&&!body.getAbilities().flying&&!body.getAbilities().mayfly
                &&!body.noPhysics&&!body.isNoGravity()&&!mc.isPaused()&&mc.screen==null&&mc.getOverlay()==null&&mc.isWindowActive()
                &&world.dimension().location().equals(state.world())&&MonarchInputClient.motionSession(state.session(),state.owner())
                &&connection.hasChannel(RangedFlightInputPacket.Input.TYPE.id());
    }
    public static void captureNativeAscent(LocalPlayer player){
        clearAscent();
        if(!ownsJumpInput()||player!=body){support.expire();return;}
        // Capture the genuine rebound native input before consuming the shared
        // jump. No key mapping, action, animation or physical state is changed.
        ascentInput=body.input;ascentTick=body.tickCount;ascentJump=ascentInput.jumping;
        ascentInput.jumping=false;
        boolean neutral=!ascentJump&&!ascentInput.shiftKeyDown&&ascentInput.forwardImpulse==0&&ascentInput.leftImpulse==0;
        boolean ordinary=neutral&&!body.onGround()&&body.hurtTime<=0&&!body.isInFluidType()&&!body.onClimbable()&&!body.isFallFlying()&&!body.shouldDiscardFriction()
                &&!body.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)&&!body.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)&&NativeActions.clear(body);
        if(support.permit(body.tickCount,body.getGravity(),body.getDeltaMovement(),ordinary,neutral))body.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }
    public static void receiveSupport(RangedFlightInputPacket.Support packet){
        if(!ownsJumpInput()||!state.session().equals(packet.session())||!state.source().equals(packet.source())||!state.owner().equals(packet.owner())||!state.world().equals(packet.world()))return;
        support.accept(packet.nativeTick(),body.tickCount,packet.paidTicks(),packet.gravity(),packet.wireRise());
    }
    public static RangedNeutralSupport.Snapshot neutralSupportObservation(){return support.snapshot();}
    private static final class NativeActions {
        static boolean clear(LocalPlayer player){
            if(net.neoforged.fml.ModList.get().isLoaded("parcool")){
                var ability=com.alrex.parcool.common.attachment.common.Parkourability.get(player);if(ability==null)return false;int count=0;
                for(var action:ability.getList())if(++count>64||action.isDoing()&&com.huntersandgates.integration.TraversalCastPolicy.ownsFullBody(action.getClass().getSimpleName()))return false;
            }
            if(net.neoforged.fml.ModList.get().isLoaded("epicfight")){
                var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(player,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
                if(patch==null)return false;
                if(!patch.isVanillaMode()){var nativeState=patch.getEntityState();
                    if(patch.isStunned()||patch.isHoldingAny()||nativeState.attacking()||nativeState.inaction()||nativeState.hurt()||nativeState.knockDown()||!nativeState.canUseSkill())return false;
                }
            }
            return true;
        }
    }
    public static void receive(RangedFlightInputPacket.State packet){
        var mc=Minecraft.getInstance();
        if(!packet.active()){
            if(state!=null&&state.session().equals(packet.session())&&state.source().equals(packet.source())&&state.owner().equals(packet.owner()))clear();
            return;
        }
        if(mc.player==null||mc.level==null||mc.getConnection()==null||!mc.player.getUUID().equals(packet.owner())
                ||!mc.level.dimension().location().equals(packet.world())||!MonarchInputClient.motionSession(packet.session(),packet.owner()))return;
        boolean replaced=state==null||connection!=mc.getConnection()||body!=mc.player||world!=mc.level
                ||!state.session().equals(packet.session())||!state.source().equals(packet.source());
        if(replaced){sequence=0;clearAscent();support=new RangedNeutralSupport.Window();}
        state=packet;connection=mc.getConnection();body=mc.player;world=mc.level;remaining=60;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(state==null)return;var mc=Minecraft.getInstance();
        if(mc.getConnection()!=connection||mc.player!=body||mc.level!=world||!body.isAlive()
                ||!world.dimension().location().equals(state.world())||!MonarchInputClient.motionEpoch(state.session(),state.owner())
                ||!connection.hasChannel(RangedFlightInputPacket.Input.TYPE.id())||sequence==Long.MAX_VALUE){clear();return;}
        // Keep this source epoch's sequence while a container/UI pauses
        // readiness or heartbeat. A renewal must not replay sequence one.
        if(mc.isPaused()){support.expire();return;}
        if(remaining>0)remaining--;
        if(remaining<=0||!MonarchInputClient.motionSession(state.session(),state.owner())){support.expire();return;}
        boolean live=mc.screen==null&&mc.isWindowActive();var nativeInput=body.input;
        float strafe=live?nativeInput.leftImpulse:0,forward=live?nativeInput.forwardImpulse:0;
        boolean jumping=live&&ownsJumpInput()&&ascentInput==nativeInput&&ascentTick==body.tickCount&&ascentJump;
        boolean descending=live&&nativeInput.shiftKeyDown;
        // Native settings/input owns these axes, including rebinds and GUI
        // suppression. No GLFW synthesis or server-side body input mutation.
        if(!Float.isFinite(strafe)||!Float.isFinite(forward)||Math.abs(strafe)>1||Math.abs(forward)>1){strafe=0;forward=0;jumping=false;descending=false;}
        PacketDistributor.sendToServer(new RangedFlightInputPacket.Input(new RangedFlightInput.Command(state.session(),state.source(),++sequence,strafe,forward,jumping,descending)));
    }
}
