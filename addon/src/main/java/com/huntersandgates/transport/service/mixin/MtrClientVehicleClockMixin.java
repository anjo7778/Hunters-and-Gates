package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeTransportClientClock;
import com.huntersandgates.transport.service.NativeTransportClock;
import com.huntersandgates.transport.service.NativeVehicleClockSample;
import org.mtr.core.data.Data;
import org.mtr.core.operation.VehicleUpdate;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native replacement snapshots already include elapsed server time; never simulate that interval twice. */
@Mixin(value=VehicleExtension.class,remap=false)
public abstract class MtrClientVehicleClockMixin {
    @Unique private NativeTransportClock.VehicleCursor huntersgates$cursor;
    @Inject(method="<init>",at=@At("RETURN"))
    private void huntersgates$received(VehicleUpdate update,Data data,CallbackInfo callback){huntersgates$rebase();}
    @Inject(method="updateData(Lorg/mtr/libraries/com/google/gson/JsonObject;)V",at=@At("RETURN"))
    private void huntersgates$updated(JsonObject data,CallbackInfo callback){if(data!=null)huntersgates$rebase();}
    @Unique private void huntersgates$rebase(){
        huntersgates$cursor=new NativeTransportClock.VehicleCursor(((NativeVehicleClockSample)(Object)this).huntersgates$nativeSnapshotMillis());
    }
    @ModifyVariable(method="simulate(J)V",at=@At("HEAD"),argsOnly=true)
    private long huntersgates$elapsed(long upstream){
        var frame=NativeTransportClientClock.snapshot();
        return huntersgates$cursor==null?upstream:huntersgates$cursor.elapsed(frame.session()==null?-1:frame.renderedMillis(),upstream);
    }
}
