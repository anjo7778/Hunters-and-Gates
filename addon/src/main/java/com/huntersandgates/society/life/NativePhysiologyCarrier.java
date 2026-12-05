package com.huntersandgates.society.life;

/** Transient native-profile binding; the original LifeState.Person is the only persisted record. */
public interface NativePhysiologyCarrier {
    NativePhysiologyBridge.Binding hg$getPhysiologyBinding();
    void hg$setPhysiologyBinding(NativePhysiologyBridge.Binding value);
}
