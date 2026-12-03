package com.huntersandgates.society.mixin;

import com.huntersandgates.society.raid.NativeAbstractIndependentRaid;
import com.huntersandgates.society.raid.NativeForecastSettlement;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned independent-world runtime symbols from audit 46946445578. Native execution still needs acceptance. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime",remap=false)
public abstract class AbstractIndependentRaidPressureMixin {
    @Shadow private static boolean hasActiveObservers(Entity gate){throw new AssertionError();}

    @WrapMethod(method="advanceGroups(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerLevel;"
            +"Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Random;)Z",
            remap=false,require=1)
    private static boolean hg$captureNewNativeOccupation(MinecraftServer server,ServerLevel level,GuildSavedData guilds,
            HunterSocietySavedData data,long now,Random random,Operation<Boolean> original){
        if(!NativeAbstractIndependentRaid.begin(level,data))return original.call(server,level,guilds,data,now,random);
        try{
            boolean changed=original.call(server,level,guilds,data,now,random);
            if(changed)for(var gate:NativeAbstractIndependentRaid.candidates())
                NativeAbstractIndependentRaid.started(level,gate,data,hasActiveObservers(gate));
            return changed;
        }finally{NativeAbstractIndependentRaid.end();}
    }

    @WrapOperation(method="advanceGroups(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerLevel;"
            +"Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Random;)Z",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/hunter/IndependentHunterWorldRuntime;canClaimForIndependentRaid("
                    +"Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z"),require=1)
    private static boolean hg$rememberActualEligibleGate(Entity gate,GuildSavedData guilds,Operation<Boolean> original){
        boolean eligible=original.call(gate,guilds);
        if(eligible)NativeAbstractIndependentRaid.eligible(gate,hasActiveObservers(gate));
        return eligible;
    }

    @Inject(method="setObservedByPlayer(Lnet/minecraft/world/entity/Entity;Ljava/util/UUID;Z)V",at=@At("HEAD"))
    private static void hg$physicalAuthority(Entity gate,UUID player,boolean observed,CallbackInfo callback){
        NativeAbstractIndependentRaid.observed(gate,observed);
    }

    @Inject(method="clearGateRuntime(Lnet/minecraft/world/entity/Entity;)V",at=@At("TAIL"))
    private static void hg$clearOccupation(Entity gate,CallbackInfo callback){
        NativeAbstractIndependentRaid.clear(gate);
    }

    // The pinned resolveLiveRaids method obtains this actual native gate list.
    @Inject(method="loadedGates(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;",at=@At("RETURN"),require=1)
    private static void hg$advanceForecasts(ServerLevel level,CallbackInfoReturnable<List<Entity>> callback){
        if(!level.getServer().isSameThread())return;
        int budget=5;
        for(var gate:callback.getReturnValue()){
            if(!NativeAbstractIndependentRaid.tracksForecast(gate))continue;
            if(budget--<=0)break;
            NativeAbstractIndependentRaid.observeForecast(level,gate,HunterSocietySavedData.get(level.getServer().overworld()),
                    level.getGameTime(),hasActiveObservers(gate));
        }
    }

    // Only the unobserved native resolver's finishRaid call, not completeObservedRaid.
    @WrapOperation(method="resolveLiveRaids(Lnet/minecraft/server/level/ServerLevel;"
            +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Random;)Z",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/hunter/IndependentHunterWorldRuntime;finishRaid("
                    +"Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Ljava/util/UUID;ILjava/util/List;"
                    +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;ZLjava/util/Random;)V"),require=1)
    private static void hg$compareIndependentSettlement(ServerLevel level,Entity gate,UUID group,int rank,List<UUID> participants,
            HunterSocietySavedData data,boolean success,Random random,Operation<Void> original,@Local(argsOnly=true) long now){
        var state=NativeAbstractIndependentRaid.settlementForecast(level,gate,data,group,rank,now,hasActiveObservers(gate));
        var before=NativeForecastSettlement.begin(data,state,participants,rank);
        original.call(level,gate,group,rank,participants,data,success,random);
        NativeForecastSettlement.committed(data,before,success);
    }

    @WrapOperation(method="resolveLiveRaids(Lnet/minecraft/server/level/ServerLevel;"
            +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Random;)Z",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/hunter/HunterProgressionRules;gateTeamPower(I)J"),require=1)
    private static long hg$contextualIndependentRequirement(int rank,Operation<Long> original,
            @Local(argsOnly=true) ServerLevel level,@Local(argsOnly=true) HunterSocietySavedData data,
            @Local(argsOnly=true) long now,@Local Entity gate){
        return NativeAbstractIndependentRaid.requiredPower(level,gate,data,rank,now,original.call(rank),hasActiveObservers(gate));
    }
}
