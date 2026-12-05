package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.thread.ProcessorMailbox;
import org.spongepowered.asm.mixin.Mixin;

/** No queue polling, scheduling or task replacement; only the original run lifecycle. */
@Mixin(ProcessorMailbox.class)
public abstract class NativeAsyncMailboxObservationMixin {
    @WrapMethod(method="run()V",require=1)
    private void huntersgates$run(Operation<Void> original){
        var call=NativeAsyncReadinessObservation.beginRun(this);boolean returned=false;
        try{original.call();returned=true;}
        finally{NativeAsyncReadinessObservation.endRun(call,returned);}
    }
}
