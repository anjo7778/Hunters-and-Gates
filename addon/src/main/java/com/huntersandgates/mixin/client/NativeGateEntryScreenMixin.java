package com.huntersandgates.mixin.client;

import com.huntersandgates.appearance.GateInspection;
import com.huntersandgates.client.appearance.NativeGateScreenBridge;
import com.huntersandgates.client.appearance.NativeGateScreenSnapshot;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capture only the already-disclosed rank from the existing native constructor. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.client.GateEntryScreen",remap=false)
public abstract class NativeGateEntryScreenMixin implements NativeGateScreenSnapshot {
    @Unique private Optional<GateInspection> huntersgates$gateSnapshot=Optional.empty();

    @Inject(method="<init>(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("RETURN"),remap=false,require=0)
    private void huntersgates$captureRank(CompoundTag nativePayload,CallbackInfo callback){
        huntersgates$gateSnapshot=NativeGateScreenBridge.read(nativePayload);
    }

    @Override public Optional<GateInspection> huntersgates$disclosedGate(){
        return huntersgates$gateSnapshot==null?Optional.empty():huntersgates$gateSnapshot;
    }
}
