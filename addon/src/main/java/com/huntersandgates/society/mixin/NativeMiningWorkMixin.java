package com.huntersandgates.society.mixin;

import com.huntersandgates.immersion.NativeMiningWork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Exact pinned SLHS methods, verified by the native dependency trial. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateOperationsManager",remap=false)
public abstract class NativeMiningWorkMixin {
    @WrapMethod(method="claimForNpc(Lnet/minecraft/server/MinecraftServer;Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/SocietyGuildProfile;Lnet/minecraft/world/entity/Entity;)Z")
    private static boolean huntersgates$nativeMiningClaim(MinecraftServer server,GuildData guild,SocietyGuildProfile profile,
                                                         Entity gate,Operation<Boolean> original){
        var previous=NativeMiningWork.enter(server,guild);
        try{
            var admission=com.huntersandgates.immersion.NativeNpcMiningAdmission.beforeClaim(server,guild,profile,gate);
            boolean claimed=original.call(server,guild,profile,gate);
            if(claimed)com.huntersandgates.immersion.NativeNpcMiningAdmission.claimed(admission);
            return claimed;
        }
        finally{NativeMiningWork.exit(previous);}
    }
    @WrapMethod(method="toggleMining(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildData;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")
    private static String huntersgates$nativeMiningSelection(ServerPlayer player,GuildData guild,String gate,String team,
                                                              Operation<String> original){
        var previous=NativeMiningWork.enter(player==null?null:player.getServer(),guild);
        try{return original.call(player,guild,gate,team);}
        finally{NativeMiningWork.exit(previous);}
    }
    @WrapMethod(method="tickPersistentMining(Lnet/minecraft/server/MinecraftServer;)V")
    private static void huntersgates$observeNativeExtraction(MinecraftServer server,Operation<Void> original){
        var snapshots=NativeMiningWork.before(server);
        original.call(server);
        NativeMiningWork.after(server,snapshots);
    }
}
