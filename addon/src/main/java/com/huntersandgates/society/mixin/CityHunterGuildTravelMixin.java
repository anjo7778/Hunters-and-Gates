package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.HunterCityTravel;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.Random;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateWorldRuntime",remap=false)
public abstract class CityHunterGuildTravelMixin {
    @Inject(method="tryStartNpcRaid",at=@At("RETURN"))
    private static void hg$committedNativeAssignment(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data,long now,Random random,CallbackInfoReturnable<Boolean> callback){
        if(callback.getReturnValueZ())HunterCityTravel.guildRaidStarted(level,gate,data);
    }
    @Inject(method="resolveNpcRaid",at=@At("HEAD"),cancellable=true)
    private static void hg$combatBeginsAtArrival(ServerLevel level,Entity gate,GuildSavedData guilds,HunterSocietySavedData data,long now,CallbackInfo callback){
        if(HunterCityTravel.deferGuildRaid(level,gate,data,now))callback.cancel();
    }
}
