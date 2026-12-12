package com.huntersandgates.families.sans.clienttest.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Isolated client test JAR only. Native arguments/results are observed as-is.
 * Never save/load another time, cancel, redirect, mutate or replace a tag. */
@Mixin(Entity.class)
public abstract class NativeSansPlayerSaveLoadObservationMixin {
    @Inject(method="saveWithoutId(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"),require=1)
    private void huntersgatesTest$saved(CompoundTag input,CallbackInfoReturnable<CompoundTag> callback){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&(Object)this instanceof ServerPlayer p)
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalSaveLoad(p,callback.getReturnValue(),"save_return");
    }
    @Inject(method="load(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("HEAD"),require=1)
    private void huntersgatesTest$loading(CompoundTag input,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&(Object)this instanceof ServerPlayer p)
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalSaveLoad(p,input,"load_head");
    }
    @Inject(method="load(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("RETURN"),require=1)
    private void huntersgatesTest$loaded(CompoundTag input,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&(Object)this instanceof ServerPlayer p)
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalSaveLoad(p,input,"load_return");
    }
}
