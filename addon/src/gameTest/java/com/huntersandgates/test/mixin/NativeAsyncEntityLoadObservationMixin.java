package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes the original LOADED assignment, without querying or driving ingestion. */
@Mixin(PersistentEntitySectionManager.class)
public abstract class NativeAsyncEntityLoadObservationMixin {
    @WrapOperation(method="processPendingLoads()V",
            at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;put(JLjava/lang/Object;)Ljava/lang/Object;",remap=false),require=1,allow=1)
    private Object huntersgates$loaded(Long2ObjectMap<?> states,long chunk,Object value,Operation<Object> original){
        boolean returned=false;
        try{Object previous=original.call(states,chunk,value);returned=true;return previous;}
        finally{NativeAsyncReadinessObservation.entityStatus(this,chunk,value,returned);}
    }
}
