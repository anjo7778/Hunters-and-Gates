package com.huntersandgates.society.mixin;

import com.huntersandgates.immersion.NativeNpcMiningCarrier;
import com.huntersandgates.immersion.NativeNpcMiningStorage;
import com.nexshey.huntersociety.data.GateMiningOperation;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The optional bounded permission is persisted inside the exact original operation. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.data.GateMiningOperation",remap=false)
public abstract class NativeNpcMiningOperationMixin implements NativeNpcMiningCarrier {
    @Unique private NativeNpcMiningStorage.Read huntersgates$npcMining=NativeNpcMiningStorage.absent();
    @Override public NativeNpcMiningStorage.Read hg$getNpcMining() { return huntersgates$npcMining; }
    @Override public void hg$setNpcMining(NativeNpcMiningStorage.Read state) { huntersgates$npcMining=java.util.Objects.requireNonNull(state); }
    @Inject(method="save()Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"))
    private void huntersgates$saveNpcMining(CallbackInfoReturnable<CompoundTag> callback) {
        NativeNpcMiningStorage.write(this,callback.getReturnValue());
    }
    @Inject(method="load(Lnet/minecraft/nbt/CompoundTag;)Lcom/nexshey/huntersociety/data/GateMiningOperation;",at=@At("RETURN"))
    private static void huntersgates$loadNpcMining(CompoundTag original,CallbackInfoReturnable<GateMiningOperation> callback) {
        var op=callback.getReturnValue();
        if (op!=null) ((NativeNpcMiningCarrier)(Object)op).hg$setNpcMining(NativeNpcMiningStorage.read(original.get(NativeNpcMiningStorage.KEY)));
    }
}
