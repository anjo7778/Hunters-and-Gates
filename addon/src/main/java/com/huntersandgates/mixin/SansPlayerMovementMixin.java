package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.SansBoneMotionRules;
import java.util.Set;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only post-validation movement evidence; client packets do not grant casts, damage or resources. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SansPlayerMovementMixin {
    @Shadow public ServerPlayer player;
    @Unique private Vec3 huntersgates$beforeMove;
    @Inject(method="handleMovePlayer",at=@At("HEAD"))
    private void huntersgates$begin(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        if(player.server.isSameThread())huntersgates$beforeMove=player.position();
    }
    @Inject(method="handleMovePlayer",at=@At("RETURN"))
    private void huntersgates$accepted(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        if(player.server.isSameThread()){
            SansBoneMotionRules.acceptedPlayerMove(player,huntersgates$beforeMove,player.position());huntersgates$beforeMove=null;
        }
    }
    @Inject(method="teleport(DDDFFLjava/util/Set;)V",at=@At("HEAD"))
    private void huntersgates$teleport(double x,double y,double z,float yaw,float pitch,Set<RelativeMovement> relative,CallbackInfo ci){
        SansBoneMotionRules.forced(player,4);
    }
}
