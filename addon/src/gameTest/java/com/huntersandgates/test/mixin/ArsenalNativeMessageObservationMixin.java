package com.huntersandgates.test.mixin;

import com.huntersandgates.test.ArsenalCastObservation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ServerPlayer.class,remap=false)
abstract class ArsenalNativeMessageObservationMixin {
    @Inject(method="displayClientMessage",at=@At("HEAD"),require=1,allow=1)
    private void hg$message(Component message,boolean overlay,CallbackInfo callback){
        var player=(ServerPlayer)(Object)this;
        if(ArsenalCastObservation.active(player))ArsenalCastObservation.message(player,message,overlay);
    }
}
