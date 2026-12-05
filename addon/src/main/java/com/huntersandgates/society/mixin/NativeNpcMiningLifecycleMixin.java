package com.huntersandgates.society.mixin;

import com.huntersandgates.immersion.NativeNpcMiningAdmission;
import com.huntersandgates.immersion.NativeNpcMiningCarrier;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Validate before original restoration, and narrow only explicit invalidation's current-owner lookups. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateOperationsManager",remap=false)
public abstract class NativeNpcMiningLifecycleMixin {
    @WrapMethod(method="advanceMiningOperation(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;J)V")
    private static void huntersgates$admittedAdvance(MinecraftServer server,GateMiningOperation op,long now,Operation<Void> original) {
        var scope=NativeNpcMiningAdmission.enter(server,op);
        if (scope!=null && !scope.permitted()) return;
        try { original.call(server,op,now); }
        finally { NativeNpcMiningAdmission.exit(scope); }
    }
    @WrapOperation(method="restorePersistentMiningAssignments(Lnet/minecraft/server/MinecraftServer;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/data/HunterSocietySavedData;allGateMiningOperations()Ljava/util/Collection;"))
    private static Collection<GateMiningOperation> huntersgates$beforeNativeRestore(HunterSocietySavedData data,
            Operation<Collection<GateMiningOperation>> original,MinecraftServer server) {
        return NativeNpcMiningAdmission.forRestore(server,original.call(data));
    }
    @WrapMethod(method="transferRights(Lnet/minecraft/server/MinecraftServer;Ljava/util/UUID;Lnet/solocraft/guild/GuildData;Lnet/solocraft/guild/GuildData;)Ljava/lang/String;")
    private static String huntersgates$transferred(MinecraftServer server,UUID gate,GuildData seller,GuildData buyer,Operation<String> original) {
        var data=server==null || server.overworld()==null?null:HunterSocietySavedData.get(server.overworld());
        var before=data==null || gate==null?null:data.getGateMiningOperation(gate);
        var read=before==null?null:((NativeNpcMiningCarrier)(Object)before).hg$getNpcMining();
        boolean owned=before!=null && seller!=null && buyer!=null && !seller.id.equals(buyer.id)
                && seller.id.equals(before.guildId) && read!=null && read.session()!=null;
        String result=original.call(server,gate,seller,buyer);
        if (owned && data.getGateMiningOperation(gate)==before && buyer.id.equals(before.guildId)) NativeNpcMiningAdmission.transferred(server,gate);
        return result;
    }
    @WrapOperation(method={"finishMiningSession(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Ljava/lang/String;)V",
            "releaseMiningCrew(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Z)V"},
            at=@At(value="INVOKE",target="Lnet/solocraft/guild/GuildSavedData;getGuild(Ljava/util/UUID;)Lnet/solocraft/guild/GuildData;"),require=2)
    private static GuildData huntersgates$currentCleanupGuild(GuildSavedData owner,UUID id,Operation<GuildData> original) {
        return NativeNpcMiningAdmission.cleanupGuild(owner,id,original.call(owner,id));
    }
    @WrapOperation(method="finishMiningSession(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Ljava/lang/String;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/data/HunterSocietySavedData;getProfile(Ljava/util/UUID;)Lcom/nexshey/huntersociety/data/SocietyGuildProfile;"))
    private static SocietyGuildProfile huntersgates$currentCleanupGuildProfile(HunterSocietySavedData owner,UUID id,Operation<SocietyGuildProfile> original) {
        return NativeNpcMiningAdmission.cleanupGuildProfile(owner,id,original.call(owner,id));
    }
    @WrapOperation(method={"finishMiningSession(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Ljava/lang/String;)V",
            "releaseMiningCrew(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Z)V"},
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/data/HunterSocietySavedData;getHunterProfile(Ljava/util/UUID;)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"),require=2)
    private static SocietyHunterProfile huntersgates$currentCleanupProfile(HunterSocietySavedData owner,UUID id,Operation<SocietyHunterProfile> original) {
        return NativeNpcMiningAdmission.cleanupProfile(owner,id,original.call(owner,id));
    }
    @WrapOperation(method="releaseMiningCrew(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/GateMiningOperation;Z)V",
            at=@At(value="INVOKE",target="Lnet/solocraft/guild/GuildData;getHunter(Ljava/util/UUID;)Lnet/solocraft/guild/GuildHunter;"))
    private static GuildHunter huntersgates$currentCleanupEntry(GuildData owner,UUID id,Operation<GuildHunter> original) {
        return NativeNpcMiningAdmission.cleanupEntry(owner,id,original.call(owner,id));
    }
}
