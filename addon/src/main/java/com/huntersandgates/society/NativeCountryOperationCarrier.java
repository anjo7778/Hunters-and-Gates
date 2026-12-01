package com.huntersandgates.society;

/** Country attribution travels inside the native operation record, so replay never invents another reward. */
public interface NativeCountryOperationCarrier {
    int hg$originCountry();
    int hg$responderCountry();
    void hg$setCountries(int origin, int responder);
    void hg$preserveCountryMetadata(net.minecraft.nbt.CompoundTag raw);
}
