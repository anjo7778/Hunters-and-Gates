package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeVehicleClockSample;
import org.mtr.core.data.Data;
import org.mtr.core.data.NameColorDataBase;
import org.mtr.core.data.TransportMode;
import org.mtr.core.generated.data.VehicleSchema;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.core.serializer.WriterBase;
import org.mtr.core.simulation.Simulator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve the completed native time through VehicleUpdate's existing serialize/read/copy path. */
@Mixin(value=VehicleSchema.class,remap=false)
public abstract class MtrVehicleSnapshotClockMixin extends NameColorDataBase implements NativeVehicleClockSample {
    @Unique private boolean huntersgates$hasNativeClock;
    @Unique private long huntersgates$nativeClock;
    protected MtrVehicleSnapshotClockMixin(TransportMode mode,Data data){super(mode,data);}
    @Inject(method="updateData(Lorg/mtr/core/serializer/ReaderBase;)V",at=@At("RETURN"))
    private void huntersgates$readClock(ReaderBase reader,CallbackInfo callback){
        long stamp=reader.getLong("huntersGatesNativeMillis",-1);
        if(stamp>=0){huntersgates$hasNativeClock=true;huntersgates$nativeClock=stamp;}
    }
    @Inject(method="serializeData(Lorg/mtr/core/serializer/WriterBase;)V",at=@At("RETURN"))
    private void huntersgates$writeClock(WriterBase writer,CallbackInfo callback){
        long stamp=huntersgates$nativeSnapshotMillis();
        if(stamp>=0)writer.writeLong("huntersGatesNativeMillis",stamp);
    }
    public long huntersgates$nativeSnapshotMillis(){
        return data instanceof Simulator?data.getCurrentMillis():huntersgates$hasNativeClock?huntersgates$nativeClock:-1;
    }
}
