package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only actual original CityWorld clipboard placements establish the exact-template call scope. */
@Mixin(value=Clipboard.class,remap=false)
public abstract class NativeClipboardAdmissionMixin {
    @WrapOperation(method={
            "paste(Lnet/minecraft/world/level/ServerLevelAccessor;IIILnet/minecraft/world/level/block/Rotation;Lnet/minecraft/world/level/block/Mirror;Lnet/minecraft/util/RandomSource;)V",
            "pasteChunk(Lnet/minecraft/world/level/ServerLevelAccessor;IIIIILnet/minecraft/world/level/block/Rotation;Lnet/minecraft/world/level/block/Mirror;Lnet/minecraft/util/RandomSource;)V"},
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z",remap=true),require=1)
    private boolean hg$completeBuilding(StructureTemplate template,ServerLevelAccessor level,BlockPos origin,BlockPos pivot,StructurePlaceSettings settings,RandomSource random,int flags,Operation<Boolean> original){
        return NativeClipboardAdmission.place(template,level,origin,settings,()->original.call(template,level,origin,pivot,settings,random,flags));
    }
}
