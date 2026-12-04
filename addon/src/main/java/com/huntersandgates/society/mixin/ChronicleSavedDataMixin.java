package com.huntersandgates.society.mixin;

import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Deliberately separate from the Phase 3.16 founding and existing services mixin. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class ChronicleSavedDataMixin implements ChronicleCarrier {
    @Unique private ChronicleStorage.Snapshot huntersgates$chronicleSnapshot;

    @Override public ChronicleStorage.Snapshot hg$getChronicleSnapshot() {
        return huntersgates$chronicleSnapshot == null ?
                ChronicleStorage.Snapshot.absent() : huntersgates$chronicleSnapshot;
    }

    @Override public void hg$setChronicleSnapshot(ChronicleStorage.Snapshot snapshot) {
        huntersgates$chronicleSnapshot = java.util.Objects.requireNonNull(snapshot);
    }

    @Inject(method = "save(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void huntersgates$saveChronicle(CompoundTag tag, HolderLookup.Provider registries,
                                            CallbackInfoReturnable<CompoundTag> callback) {
        if (callback.getReturnValue() != null)
            ChronicleStorage.write(hg$getChronicleSnapshot(), callback.getReturnValue());
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lcom/nexshey/huntersociety/data/HunterSocietySavedData;", at = @At("RETURN"))
    private static void huntersgates$loadChronicle(CompoundTag tag, HolderLookup.Provider registries,
            CallbackInfoReturnable<HunterSocietySavedData> callback) {
        if (callback.getReturnValue() != null)
            ((ChronicleCarrier) (Object) callback.getReturnValue()).hg$setChronicleSnapshot(ChronicleStorage.read(tag));
    }
}
