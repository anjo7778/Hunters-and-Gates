package com.huntersandgates.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.solocraft.dungeon.ProceduralDungeonRank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resource installation alone never opts automatic seeding into the new rule. */
@Mixin(targets = "net.solocraft.util.GateSpawnerUtil", remap = false)
public abstract class SuppressionAutomaticGateMixin {
    @Inject(method = "eligibleDatapackDungeons(ZLnet/solocraft/dungeon/ProceduralDungeonRank;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true)
    private static void hg$excludeUnselectedAshglass(boolean red, ProceduralDungeonRank rank,
            CallbackInfoReturnable<List<ResourceLocation>> callback) {
        var original = callback.getReturnValue();
        if (original.stream().anyMatch(SuppressionGateRuntime::isAshglass))
            callback.setReturnValue(original.stream().filter(id -> !SuppressionGateRuntime.isAshglass(id)).toList());
    }
}
