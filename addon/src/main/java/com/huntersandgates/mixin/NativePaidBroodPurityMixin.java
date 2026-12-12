package com.huntersandgates.mixin;

import com.huntersandgates.platform.PowerRuntime;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve the donor's original purity predicate except for an exact live paid Brood source. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.dungeon.DungeonPurityHandler",remap=false)
public abstract class NativePaidBroodPurityMixin {
    @ModifyReturnValue(method="trespasser(Lnet/minecraft/world/entity/monster/Monster;)Z",
            at=@At("RETURN"),remap=false,require=1,expect=1,allow=1)
    private static boolean huntersgates$retainOriginalPaidBrood(boolean original,Monster body){
        return original&&!PowerRuntime.ownsPaidBroodBody(body);
    }
}
