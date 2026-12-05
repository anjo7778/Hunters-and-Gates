package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyMovementChunkObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The scope begins only at the existing post-validation packet movement invocation. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class JourneyMovementPacketMixin {
    @WrapOperation(method="handleMovePlayer(Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
            require=1,allow=1)
    private void hg$observeOriginalMove(ServerPlayer player,MoverType type,Vec3 delta,Operation<Void> original){
        var scope=JourneyMovementChunkObservation.beginMove(player,type,delta);boolean returned=false;
        try{original.call(player,type,delta);returned=true;}
        finally{JourneyMovementChunkObservation.endMove(scope,returned);}
    }
}
