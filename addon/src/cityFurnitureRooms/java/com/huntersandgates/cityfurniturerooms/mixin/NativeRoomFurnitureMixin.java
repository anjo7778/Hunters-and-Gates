package com.huntersandgates.cityfurniturerooms.mixin;

import com.huntersandgates.cityfurniturerooms.NativeRoomRoles;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Changes only a native role's pool; placement and animation/interaction remain original. */
@Mixin(targets="me.daddychurchill.CityWorld.Support.Furniture",remap=false)
public abstract class NativeRoomFurnitureMixin {
    private static final String PICK="Lme/daddychurchill/CityWorld/Support/FurnitureTags;pick(Lnet/minecraft/tags/TagKey;Lme/daddychurchill/CityWorld/Support/Odds;)Lme/daddychurchill/CityWorld/compat/Material;";
    @WrapOperation(method="living",at=@At(value="INVOKE",target=PICK,remap=false),require=5,allow=5,remap=false)
    private static Material nativeLivingTable(TagKey<Block> role,Odds odds,Operation<Material> original){
        return NativeRoomRoles.pick(role,odds,true,original);
    }
    @WrapOperation(method={"tableLamp","surfacePiece"},at=@At(value="INVOKE",target=PICK,remap=false),require=4,allow=4,remap=false)
    private static Material nativeAccentTable(TagKey<Block> role,Odds odds,Operation<Material> original){
        return NativeRoomRoles.pick(role,odds,false,original);
    }
}
