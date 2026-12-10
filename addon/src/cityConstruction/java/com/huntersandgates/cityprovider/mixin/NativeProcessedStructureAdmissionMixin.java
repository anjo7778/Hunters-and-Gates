package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** All other templates and worlds follow the unchanged original native result. */
@Mixin(StructureTemplate.class)
public abstract class NativeProcessedStructureAdmissionMixin {
    @WrapOperation(method="placeInWorld",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;",remap=false),require=1)
    private List<StructureTemplate.StructureBlockInfo> hg$completeProcessedBuilding(ServerLevelAccessor world,BlockPos origin,BlockPos pivot,StructurePlaceSettings settings,List<StructureTemplate.StructureBlockInfo> raw,StructureTemplate template,Operation<List<StructureTemplate.StructureBlockInfo>> original){
        return NativeClipboardAdmission.processed(template,settings,original.call(world,origin,pivot,settings,raw,template));
    }
}
