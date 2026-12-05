package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialCarrier;
import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.huntersandgates.monster.trial.AdaptiveTrialSlot;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact SLR 1.3.3 native Instance ownership; ordinary instances keep their native bytes. */
@Mixin(value = DungeonInstanceSavedData.Instance.class, remap = false)
public abstract class AdaptiveTrialInstanceMixin implements AdaptiveTrialCarrier {
    @Shadow @Final private Runnable dirty;
    @Unique private AdaptiveTrialSlot hg$adaptiveTrial = AdaptiveTrialSlot.absent();

    @Override public AdaptiveTrialSlot hg$adaptiveTrial() { return hg$adaptiveTrial; }
    @Override @Invoker("save") public abstract CompoundTag hg$encodeOriginalInstance();

    @Override public void hg$freezeAdaptiveTrial(AdaptiveTrialRuntime.CreationPermit permit) {
        if (hg$adaptiveTrial.present()) throw new IllegalStateException("An original native trial receipt cannot be replaced");
        hg$adaptiveTrial = permit.claim((DungeonInstanceSavedData.Instance) (Object) this);
        dirty.run();
    }

    @Inject(method = "save()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"), cancellable = true, remap = false)
    private void hg$saveOptionalTrial(CallbackInfoReturnable<CompoundTag> callback) {
        callback.setReturnValue(hg$adaptiveTrial.save(callback.getReturnValue()));
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;Ljava/lang/Runnable;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$LoadBudget;)Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;",
            at = @At("RETURN"), remap = false)
    private static void hg$loadOptionalTrial(CompoundTag original, Runnable dirty, @Coerce Object budget,
                                            CallbackInfoReturnable<DungeonInstanceSavedData.Instance> callback) {
        var instance = callback.getReturnValue();
        if (instance == null) return; // Retain the native owner's refusal of an unparseable original instance.
        var carrier = (AdaptiveTrialInstanceMixin) (Object) instance;
        var identity = new AdaptiveTrialSlot.NativeIdentity(instance.id(), instance.dungeonId().toString(),
                instance.dimension().location().toString(), instance.seed(), instance.createdGameTime(),
                instance.effectiveLevel(), instance.participants());
        carrier.hg$adaptiveTrial = AdaptiveTrialSlot.loaded(identity, original, carrier.hg$encodeOriginalInstance());
    }

    @Inject(method = "addParticipant(Ljava/util/UUID;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void hg$keepFrozenRoster(UUID participant, CallbackInfoReturnable<Boolean> callback) {
        var instance = (DungeonInstanceSavedData.Instance) (Object) this;
        if (!AdaptiveTrialRuntime.isTrial(instance)) return;
        var admission = hg$adaptiveTrial.admission();
        if (admission == null || !admission.admits(participant)) callback.setReturnValue(false);
    }
}
