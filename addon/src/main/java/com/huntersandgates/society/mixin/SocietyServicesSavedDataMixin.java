package com.huntersandgates.society.mixin;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wallets, native identities, escrow and service checkpoints save together. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class SocietyServicesSavedDataMixin implements SocietyServicesCarrier, SocietyGenerationCarrier {
    @Unique private SocietyServicesState huntersgates$services;
    @Unique private Tag huntersgates$quarantinedServices;
    @Unique private SocietyGenerationStorage.Snapshot huntersgates$generation;

    @Override public SocietyGenerationStorage.Snapshot hg$getGenerationSnapshot() {
        return huntersgates$generation == null ? SocietyGenerationStorage.Snapshot.absent() : huntersgates$generation;
    }

    @Override public void hg$setGenerationSnapshot(SocietyGenerationStorage.Snapshot snapshot) {
        huntersgates$generation = java.util.Objects.requireNonNull(snapshot);
    }

    public SocietyServicesState hg$getServices() { return huntersgates$services; }
    public void hg$setServices(SocietyServicesState state) { huntersgates$services = state; }
    public Tag hg$getQuarantinedServices() { return huntersgates$quarantinedServices; }
    public void hg$setQuarantinedServices(Tag original) { huntersgates$quarantinedServices = original; }

    @Inject(method = "save(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void huntersgates$saveServices(CompoundTag tag, HolderLookup.Provider registries,
            CallbackInfoReturnable<CompoundTag> callback) {
        if (callback.getReturnValue() != null) {
            SocietyServicesStorage.write(this, callback.getReturnValue());
            SocietyGenerationStorage.write(hg$getGenerationSnapshot(), callback.getReturnValue());
        }
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lcom/nexshey/huntersociety/data/HunterSocietySavedData;", at = @At("RETURN"))
    private static void huntersgates$loadServices(CompoundTag tag, HolderLookup.Provider registries,
            CallbackInfoReturnable<HunterSocietySavedData> callback) {
        if (callback.getReturnValue() != null) {
            Object loaded = callback.getReturnValue();
            SocietyServicesStorage.read((SocietyServicesCarrier) loaded, tag);
            ((SocietyGenerationCarrier) loaded).hg$setGenerationSnapshot(SocietyGenerationStorage.read(tag));
        }
    }
}
