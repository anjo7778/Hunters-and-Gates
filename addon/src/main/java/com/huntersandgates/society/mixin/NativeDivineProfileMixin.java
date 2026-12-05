package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineEvolutionCarrier;
import com.huntersandgates.society.NativeDivineEvolutionCodec;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Separate original-profile slot: absent NPCs acquire no data merely by being loaded or saved. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.SocietyHunterProfile", remap = false)
public abstract class NativeDivineProfileMixin implements NativeDivineEvolutionCarrier {
    @Unique private NativeDivineEvolutionCodec.Slot huntersgates$divineEvolution;
    @Override public NativeDivineEvolutionCodec.Slot hg$getDivineEvolution() { return huntersgates$divineEvolution; }
    @Override public void hg$setDivineEvolution(NativeDivineEvolutionCodec.Slot slot) { huntersgates$divineEvolution = slot; }

    @Inject(method = "save()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void huntersgates$saveDivine(CallbackInfoReturnable<CompoundTag> callback) {
        if (callback.getReturnValue() != null)
            NativeDivineEvolutionStorage.writeProfile((SocietyHunterProfile) (Object) this, callback.getReturnValue());
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;", at = @At("RETURN"))
    private static void huntersgates$loadDivine(CompoundTag saved, CallbackInfoReturnable<SocietyHunterProfile> callback) {
        if (saved != null && callback.getReturnValue() != null)
            NativeDivineEvolutionStorage.readProfile(callback.getReturnValue(), saved);
    }
}
