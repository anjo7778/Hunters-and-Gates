package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.NativePhysiologyBridge;
import com.huntersandgates.society.life.NativePhysiologyCarrier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** A reference to the exact existing Life owner; never serialized on a second profile field. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.SocietyHunterProfile", remap = false)
public abstract class HunterPhysiologyProfileMixin implements NativePhysiologyCarrier {
    @Unique private NativePhysiologyBridge.Binding huntersgates$physiologyBinding;
    @Override public NativePhysiologyBridge.Binding hg$getPhysiologyBinding() { return huntersgates$physiologyBinding; }
    @Override public void hg$setPhysiologyBinding(NativePhysiologyBridge.Binding value) { huntersgates$physiologyBinding = value; }
}
