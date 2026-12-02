package com.huntersandgates.mixin;

import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.NativeExpansionOutcrops;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DatapackDungeonGateHandler.class,remap=false)
public abstract class NativeExpansionOutcropMixin {
    @WrapOperation(method="lambda$teleportEntrants$3(Lnet/solocraft/entity/DatapackGateEntity;Ljava/util/List;Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
        at=@At(value="INVOKE",target="Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator;generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",remap=false),remap=false,require=1)
    private static DungeonRuntimeGenerator.GenerationResult huntersgates$upperOutcrops(ServerLevel level,ResourceLocation dungeon,
            BlockPos origin,long seed,Collection<ServerPlayer> entrants,Integer explicitLevel,
            Operation<DungeonRuntimeGenerator.GenerationResult> original,@Local(argsOnly=true) DatapackGateEntity gate){
        NativeExpansionDepositContext.Binding binding=null;
        try{binding=NativeExpansionDepositContext.resolve(gate).orElse(null);}
        catch(RuntimeException|LinkageError invalid){/* Optional ore eligibility must not interrupt native admission. */}
        var result=original.call(level,dungeon,origin,seed,entrants,explicitLevel);
        if(binding!=null)NativeExpansionOutcrops.generated(gate,binding,level,dungeon,entrants,result);
        return result;
    }
}
