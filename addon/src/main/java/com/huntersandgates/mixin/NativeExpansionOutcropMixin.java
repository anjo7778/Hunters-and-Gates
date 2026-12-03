package com.huntersandgates.mixin;

import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.NativeExpansionOutcrops;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=DatapackDungeonGateHandler.class,remap=false)
public abstract class NativeExpansionOutcropMixin {
    // Read-only diagnostics, disabled in every ordinary launcher/server
    // session. They neither authorize entry nor change native queued work.
    @Inject(method="teleportEntrants(Lnet/solocraft/entity/DatapackGateEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Ljava/util/List;Ljava/util/Map;)V",
        at=@At("HEAD"),remap=false,require=1)
    private static void huntersgates$traceSchedule(DatapackGateEntity gate,ResourceLocation dungeon,
            ProceduralDungeonRank rank,List<ServerPlayer> entrants,Map<UUID,Long> tokens,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.clientSmoke")&&NativeExpansionDepositContext.pilot(dungeon).isPresent())
            LogUtils.getLogger().info("HG_PHASE6_UPPER_NATIVE_SCHEDULE dungeon={} gate={} carrier={} entrants={} tokens={}",
                dungeon,gate.getUUID(),rank,entrants.size(),tokens.size());
    }
    @Inject(method="lambda$teleportEntrants$3(Lnet/solocraft/entity/DatapackGateEntity;Ljava/util/List;Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
        at=@At("HEAD"),remap=false,require=1)
    private static void huntersgates$traceCallback(DatapackGateEntity gate,List<ServerPlayer> entrants,Map<UUID,Long> tokens,
            ResourceLocation dungeon,ProceduralDungeonRank rank,ServerLevel level,BlockPos origin,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.clientSmoke")&&NativeExpansionDepositContext.pilot(dungeon).isPresent()){
            LogUtils.getLogger().info("HG_PHASE6_UPPER_NATIVE_CALLBACK dungeon={} gate={} dimension={} origin={} removed={} generating={} entrants={} tokens={}",
                dungeon,gate.getUUID(),level.dimension().location(),origin,gate.isRemoved(),
                gate.getPersistentData().getBoolean("slr_datapack_gate_generating"),entrants.size(),tokens.size());
            for(var player:entrants)
                LogUtils.getLogger().info("HG_PHASE6_UPPER_NATIVE_ENTRANT alive={} removed={} sameSource={} distanceSquared={} tokenPresent={} nativeInstance={} activeRaid={}",
                    player.isAlive(),player.isRemoved(),player.level()==gate.level(),player.distanceToSqr(gate),
                    tokens.containsKey(player.getUUID()),player.getPersistentData().getString("slr_dungeon_instance"),
                    player.getPersistentData().hasUUID("hs_active_gate"));
        }
    }

    /** Trace the exact pinned native prepared-entrant predicate. Its return
     * remains entirely native: no entry-token, capability or gate mutation. */
    @Inject(method="lambda$currentPreparedEntrants$5(Ljava/util/Map;Ljava/lang/String;Lnet/minecraft/server/level/ServerPlayer;)Z",
        at=@At("RETURN"),remap=false,require=1)
    private static void huntersgates$tracePrepared(Map<UUID,Long> tokens,String gateKey,ServerPlayer player,
                                                   CallbackInfoReturnable<Boolean> callback){
        if(!Boolean.getBoolean("huntersgates.clientSmoke")||player.getServer()==null
                ||!"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName()))return;
        var variables=player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        var persistent=player.getPersistentData();
        LogUtils.getLogger().info("HG_PHASE6_NATIVE_PREPARED accepted={} tokenPresent={} nativeCapabilityPresent={} dungeoning={} tagMatches={} procedural={} instancePresent={} sourceTick={}",
            callback.getReturnValue(),tokens.containsKey(player.getUUID()),
            variables.isPresent(),variables.map(value->value.dungeoning).orElse(false),gateKey.equals(persistent.getString("dungeon_tag")),
            persistent.getBoolean("slr_procedural_dungeon"),!persistent.getString("slr_dungeon_instance").isBlank(),player.serverLevel().getGameTime());
    }
    @WrapOperation(method="lambda$currentPreparedEntrants$5(Ljava/util/Map;Ljava/lang/String;Lnet/minecraft/server/level/ServerPlayer;)Z",
        at=@At(value="INVOKE",target="Lnet/solocraft/util/PlayerEntryGenerationGuard;isCurrent(Lnet/minecraft/server/level/ServerPlayer;J)Z",remap=false),remap=false,require=1)
    private static boolean huntersgates$traceGenerationToken(ServerPlayer player,long token,Operation<Boolean> original){
        boolean current=original.call(player,token);
        if(Boolean.getBoolean("huntersgates.clientSmoke")&&player.getServer()!=null
                &&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName()))
            LogUtils.getLogger().info("HG_PHASE6_NATIVE_GENERATION_TOKEN current={}",current);
        return current;
    }
    @Inject(method="failEntrants(Ljava/util/List;Ljava/lang/String;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgates$traceFailure(List<ServerPlayer> entrants,String reason,CallbackInfo callback){
        if(Boolean.getBoolean("huntersgates.clientSmoke")&&entrants.stream().anyMatch(player->player.getServer()!=null
                &&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName())))
            LogUtils.getLogger().info("HG_PHASE6_NATIVE_ENTRY_FAILURE entrants={} reason={}",entrants.size(),reason);
    }

    @WrapOperation(method="lambda$teleportEntrants$3(Lnet/solocraft/entity/DatapackGateEntity;Ljava/util/List;Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
        at=@At(value="INVOKE",target="Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator;generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",remap=false),remap=false,require=1)
    private static DungeonRuntimeGenerator.GenerationResult huntersgates$upperOutcrops(ServerLevel level,ResourceLocation dungeon,
            BlockPos origin,long seed,Collection<ServerPlayer> entrants,Integer explicitLevel,
            Operation<DungeonRuntimeGenerator.GenerationResult> original,@Local(argsOnly=true) DatapackGateEntity gate){
        NativeExpansionDepositContext.Binding binding=null;
        try{binding=NativeExpansionDepositContext.resolve(gate).orElse(null);}
        catch(RuntimeException|LinkageError invalid){/* Optional ore eligibility must not interrupt native admission. */}
        boolean trace=Boolean.getBoolean("huntersgates.clientSmoke")&&NativeExpansionDepositContext.pilot(dungeon).isPresent();
        if(trace)LogUtils.getLogger().info("HG_PHASE6_UPPER_NATIVE_GENERATE dungeon={} gate={} eligible={} entrants={}",
            dungeon,gate.getUUID(),binding!=null,entrants.size());
        var result=original.call(level,dungeon,origin,seed,entrants,explicitLevel);
        if(trace)LogUtils.getLogger().info("HG_PHASE6_UPPER_NATIVE_RESULT dungeon={} success={} instance={} message={}",
            dungeon,result.success(),result.instanceId(),result.message());
        if(binding!=null)NativeExpansionOutcrops.generated(gate,binding,level,dungeon,entrants,result);
        return result;
    }
}
