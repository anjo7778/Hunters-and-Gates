package com.huntersandgates.mixin;

import com.huntersandgates.equipment.NativeOreTrial;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.layout.DungeonLayoutTopology;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe native generation, do not cancel or replace it. SLR 1.3.3 pinned API. */
@Mixin(value=DungeonRuntimeGenerator.class,remap=false)
public abstract class NativeOreTrialGenerationMixin {
    @Inject(method="generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;Lnet/solocraft/dungeon/runtime/layout/DungeonLayoutTopology;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",
        at=@At("RETURN"),remap=false)
    private static void huntersgates$allocateAuthoredOre(ServerLevel level,ResourceLocation dungeon,
            BlockPos origin,long seed,Collection<ServerPlayer> participants,Integer explicitLevel,
            DungeonLayoutTopology topology,CallbackInfoReturnable<DungeonRuntimeGenerator.GenerationResult> callback){
        NativeOreTrial.generated(level,dungeon,callback.getReturnValue());
    }
}
