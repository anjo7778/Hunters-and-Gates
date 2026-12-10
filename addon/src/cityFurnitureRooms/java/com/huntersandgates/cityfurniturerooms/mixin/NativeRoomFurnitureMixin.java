package com.huntersandgates.cityfurniturerooms.mixin;

import com.huntersandgates.cityfurniturerooms.NativeRoomRoles;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Changes only a native role's pool; placement and animation/interaction remain original. */
@Mixin(targets="me.daddychurchill.CityWorld.Support.Furniture",remap=false)
public abstract class NativeRoomFurnitureMixin {
    private static final String PICK="Lme/daddychurchill/CityWorld/Support/FurnitureTags;pick(Lnet/minecraft/tags/TagKey;Lme/daddychurchill/CityWorld/Support/Odds;)Lme/daddychurchill/CityWorld/compat/Material;";
    @Shadow private static boolean clearFloor(RealBlocks chunk,int x,int y,int z){throw new AssertionError("Native shadow");}
    // Keep the lamp/end table beside the couch/coffee row. Both candidates stay
    // inside the original room. Native clearFloor and tableLamp still own all
    // support/doorway/occupancy checks and the single actual placement attempt.
    @WrapOperation(method="living",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Support/Furniture;tableLamp(Lme/daddychurchill/CityWorld/Support/RealBlocks;Lme/daddychurchill/CityWorld/Support/Odds;IIILme/daddychurchill/CityWorld/compat/Material;)Z",remap=false),require=1,allow=1,remap=false)
    private static boolean nativeLivingSideTable(RealBlocks chunk,Odds odds,int x,int y,int z,Material lamp,Operation<Boolean> original,@Local(argsOnly=true,ordinal=3) int roomZ1){
        int beside=Math.min(z,roomZ1+3);
        return original.call(chunk,odds,x,y,clearFloor(chunk,x,y,beside)?beside:z,lamp);
    }
    @WrapOperation(method="living",at=@At(value="INVOKE",target=PICK,remap=false),require=5,allow=5,remap=false)
    private static Material nativeLivingTable(TagKey<Block> role,Odds odds,Operation<Material> original){
        return NativeRoomRoles.pick(role,odds,true,original);
    }
    @WrapOperation(method={"tableLamp","surfacePiece"},at=@At(value="INVOKE",target=PICK,remap=false),require=4,allow=4,remap=false)
    private static Material nativeAccentTable(TagKey<Block> role,Odds odds,Operation<Material> original){
        return NativeRoomRoles.pick(role,odds,false,original);
    }
}
