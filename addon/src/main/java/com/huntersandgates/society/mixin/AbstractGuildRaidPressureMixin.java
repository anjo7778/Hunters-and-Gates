package com.huntersandgates.society.mixin;

import com.huntersandgates.society.raid.NativeAbstractGuildRaid;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned native abstract guild resolver, inventory 46946445578. Native settlement and physical clear paths stay intact. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateWorldRuntime",remap=false)
public abstract class AbstractGuildRaidPressureMixin {
    @Shadow private static boolean hasActiveObservers(Entity gate){throw new AssertionError();}

    @WrapMethod(method="tryStartNpcRaid(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;"
            +"Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Random;)Z",
            remap=false,require=1)
    private static boolean huntersgates$ownNewAbstractOccupation(ServerLevel level,Entity gate,GuildSavedData guilds,
            HunterSocietySavedData data,long now,Random random,Operation<Boolean> original){
        if(!NativeAbstractGuildRaid.begin(level,gate,data,gate==null||hasActiveObservers(gate)))
            return original.call(level,gate,guilds,data,now,random);
        try{
            boolean started=original.call(level,gate,guilds,data,now,random);
            if(started)NativeAbstractGuildRaid.started(level,gate,guilds,data,hasActiveObservers(gate));
            return started;
        }finally{NativeAbstractGuildRaid.end();}
    }

    @Inject(method="setObservedByPlayer(Lnet/minecraft/world/entity/Entity;Ljava/util/UUID;Z)V",at=@At("HEAD"))
    private static void huntersgates$physicalAuthority(Entity gate,UUID player,boolean observed,CallbackInfo callback){
        NativeAbstractGuildRaid.observed(gate,observed);
    }

    @Inject(method="clearGateRuntime(Lnet/minecraft/world/entity/Entity;)V",at=@At("TAIL"))
    private static void huntersgates$releaseOccupation(Entity gate,CallbackInfo callback){
        NativeAbstractGuildRaid.clear(gate);
    }

    // Observe only gates the pinned native runtime already enumerates. No chunk scan.
    @Inject(method="loadedGates(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;",at=@At("RETURN"),require=1)
    private static void hg$advanceForecasts(ServerLevel level,CallbackInfoReturnable<List<Entity>> callback){
        if(!level.getServer().isSameThread())return;
        int budget=3;
        for(var gate:callback.getReturnValue()){
            if(!NativeAbstractGuildRaid.tracksForecast(gate))continue;
            if(budget--<=0)break;
            NativeAbstractGuildRaid.observeForecast(level,gate,GuildSavedData.get(level.getServer().overworld()),
                    HunterSocietySavedData.get(level.getServer().overworld()),level.getGameTime(),hasActiveObservers(gate));
        }
    }

    @WrapOperation(method="resolveNpcRaid(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;"
            +"Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;J)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/hunter/HunterProgressionRules;gateTeamPower(I)J"),require=1)
    private static long huntersgates$contextualNativeRequirement(int rank,Operation<Long> original,
            @Local(argsOnly=true) ServerLevel level,@Local(argsOnly=true) Entity gate,
            @Local(argsOnly=true) GuildSavedData guilds,@Local(argsOnly=true) HunterSocietySavedData data,
            @Local(argsOnly=true) long now){
        return NativeAbstractGuildRaid.requiredPower(level,gate,guilds,data,rank,now,original.call(rank),hasActiveObservers(gate));
    }
}
