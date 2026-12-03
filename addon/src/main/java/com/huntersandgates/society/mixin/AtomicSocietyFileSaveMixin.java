package com.huntersandgates.society.mixin;

import com.huntersandgates.society.AtomicSocietySave;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.mojang.logging.LogUtils;
import java.io.File;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.saveddata.SavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the transformed native Society carrier uses atomic file replacement.
 * Its existing virtual save(CompoundTag,Provider) and all owner mixins still
 * serialize the complete native state and addon domains. */
@Mixin(SavedData.class)
public abstract class AtomicSocietyFileSaveMixin {
    @Inject(method="save(Ljava/io/File;Lnet/minecraft/core/HolderLookup$Provider;)V",at=@At("HEAD"),cancellable=true)
    private void huntersgates$atomicSocietyFile(File file,HolderLookup.Provider registries,CallbackInfo ci){
        if(!((Object)this instanceof SocietyServicesCarrier))return;
        var data=(SavedData)(Object)this;
        ci.cancel();
        if(!data.isDirty())return;
        try{
            var root=new CompoundTag();
            root.put("data",data.save(new CompoundTag(),registries));
            NbtUtils.addCurrentDataVersion(root);
            AtomicSocietySave.write(file.toPath(),root);
            data.setDirty(false);
        }catch(Exception failure){
            data.setDirty();
            LogUtils.getLogger().error("Native Society save failed; previous complete checkpoint retained where supported",failure);
        }
    }
}
