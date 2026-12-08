package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.test.client.RenderedClientSmoke;
import java.util.List;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-test-only passive observations of native metadata packing and application. */
@Mixin(SynchedEntityData.class)
public abstract class FormationMetadataObservationMixin {
    @Shadow @Final private SyncedDataHolder entity;

    @Inject(method="packDirty",at=@At("RETURN"))
    private void huntersgates$packed(CallbackInfoReturnable<List<SynchedEntityData.DataValue<?>>> cir){
        if(entity instanceof PowerFormationEntity formation&&!formation.level().isClientSide)
            RenderedClientSmoke.observeBarrageMetadata("server_pack_dirty",formation,cir.getReturnValue());
    }

    @Inject(method="assignValues",at=@At("RETURN"))
    private void huntersgates$assigned(List<SynchedEntityData.DataValue<?>> values,CallbackInfo ci){
        if(entity instanceof PowerFormationEntity formation&&formation.level().isClientSide)
            RenderedClientSmoke.observeBarrageMetadata("client_assign_values",formation,values);
    }
}
