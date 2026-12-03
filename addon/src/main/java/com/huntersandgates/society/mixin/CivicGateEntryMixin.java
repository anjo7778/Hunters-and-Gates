package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.raid.NativeRaidRecon;
import com.huntersandgates.society.raid.NativeRaidAssault;
import com.huntersandgates.society.raid.NativeRaidHelperHandoff;
import com.huntersandgates.society.raid.NativeRaidRescue;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Deny new entry before native permit payment/party allocation. Exit and already committed raid paths stay native. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class CivicGateEntryMixin {
    @WrapMethod(method="confirmActiveEntry(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;J)V",remap=false,require=1)
    private static void hg$openReconnaissance(ServerPlayer player,Entity gate,GuildSavedData guilds,long now,Operation<Void> original){
        boolean pending=player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&!player.getPersistentData().getBoolean("hs_active_gate_entered");
        original.call(player,gate,guilds,now);
        if(pending){
            NativeRaidHelperHandoff.fresh(player,gate,now);
            NativeRaidRecon.confirmed(player,gate,now);
        }
    }

    // Exact native cleanup invocation: observe physical resources before native discard,
    // then retain living health only for a successfully removed transition body.
    @WrapOperation(method="updateTransitionTracking(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/nbt/CompoundTag;J)Z",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/gate/GateEntryManager;cleanupRaidHelpers(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/nbt/CompoundTag;)V"),require=1)
    private static void hg$handoffTransition(MinecraftServer server,CompoundTag tags,Operation<Void> original,
            @Local(argsOnly=true) ServerPlayer player){
        var capture=NativeRaidHelperHandoff.prepare(player,server,tags,true);
        original.call(server,tags);
        NativeRaidHelperHandoff.committed(player,capture);
    }

    @WrapOperation(method={"finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            "abandonInterruptedSession(Lnet/minecraft/server/level/ServerPlayer;)V"},
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/gate/GateEntryManager;cleanupRaidHelpers(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/nbt/CompoundTag;)V"),require=2)
    private static void hg$saveFinalHelperResources(MinecraftServer server,CompoundTag tags,Operation<Void> original,
            @Local(argsOnly=true) ServerPlayer player){
        NativeRaidHelperHandoff.prepare(player,server,tags,false);
        original.call(server,tags);
    }

    @WrapOperation(method="resetTransientState(Lnet/minecraft/server/MinecraftServer;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/gate/GateEntryManager;cleanupRaidHelpers(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/nbt/CompoundTag;)V"),require=1)
    private static void hg$saveResetHelperResources(MinecraftServer server,CompoundTag tags,Operation<Void> original,
            @Local ServerPlayer player){
        NativeRaidHelperHandoff.prepare(player,server,tags,false);
        original.call(server,tags);
    }

    @Inject(method="spawnRaidHelpers(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",at=@At("RETURN"),require=1)
    private static void hg$restoreTransitionHealth(ServerPlayer player,GuildSavedData guilds,CallbackInfo callback){
        NativeRaidHelperHandoff.restored(player);
    }

    @Inject(method={"abandonInterruptedSession(Lnet/minecraft/server/level/ServerPlayer;)V",
            "onPlayerLoggedIn(Lnet/minecraft/server/level/ServerPlayer;)V",
            "onPlayerLoggedOut(Lnet/minecraft/server/level/ServerPlayer;)V"},at=@At("RETURN"),require=3)
    private static void hg$clearInterruptedExtensions(ServerPlayer player,CallbackInfo callback){
        if(player!=null)NativeRaidRecon.finished(player);
    }

    @Inject(method="resetTransientState(Lnet/minecraft/server/MinecraftServer;)V",at=@At("RETURN"),require=1)
    private static void hg$clearResetExtensions(MinecraftServer server,CallbackInfo callback){
        if(server!=null&&server.isSameThread())
            for(var player:server.getPlayerList().getPlayers())NativeRaidRecon.finished(player);
    }

    // Pinned SLHS findRaidTarget already queries only its native raid-hostile list.
    // Keep the 15-block bodyguard query and all movement/attack execution native.
    @WrapOperation(method="findRaidTarget(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;D)Lnet/minecraft/world/entity/LivingEntity;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> hg$prioritizeVisibleAssaultTarget(ServerLevel level,Class<LivingEntity> type,
            AABB box,Predicate<LivingEntity> predicate,Operation<List<LivingEntity>> original,
            @Local(argsOnly=true) ServerPlayer viewer,@Local(argsOnly=true) double radius){
        var nativeCandidates=original.call(level,type,box,predicate);
        NativeRaidRescue.observed(viewer,radius,nativeCandidates);
        return NativeRaidAssault.prefer(level,viewer,radius,nativeCandidates);
    }

    @WrapMethod(method="tickRaidSquad(Lnet/minecraft/server/level/ServerPlayer;J)V",remap=false,require=1)
    private static void hg$observeRaidAndCarryLivingCasualties(ServerPlayer player,long now,Operation<Void> original){
        var scope=NativeRaidRescue.begin(player,now);boolean returned=false;
        try{
            original.call(player,now);returned=true;
        }finally{NativeRaidRescue.finish(scope,returned);}
        NativeRaidRecon.observeSquad(player,now);
        com.huntersandgates.society.raid.NativeRaidTraversal.observe(player,now);
    }

    @Inject(method="finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",at=@At("RETURN"),require=1)
    private static void hg$closeReconnaissance(ServerPlayer player,GuildSavedData guilds,CallbackInfo callback){
        NativeRaidRecon.finished(player);
    }

    @Inject(method = "beforeGateEntry(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Ljava/lang/Boolean;", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$civicGateEntry(LevelAccessor level, Entity gate, Entity actor, CallbackInfoReturnable<Boolean> callback) {
        if (level == null || level.isClientSide() || !(actor instanceof ServerPlayer player)
                || gate == null || !GuildGateHelper.isDeployableGate(gate)) return;
        var permit = GateAccessService.authorize(player, gate, null);
        if (!permit.allowed()) {
            player.displayClientMessage(Component.literal(permit.reason()), true);
            // Native Boolean.TRUE means this interaction was handled/blocked, FALSE allows its bypass.
            callback.setReturnValue(Boolean.TRUE);
        }
    }
    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$civicGateAction(ServerPlayer player, String gateId, String action, CallbackInfo callback) {
        if (player == null || action == null || gateId == null) return;
        String choice = action.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("solo", "solo_permit", "guild_help", "public_team", "confirm_public_team", "start_player_party",
                "join_occupied", "create_player_party", "join_player_party").contains(choice)) return;
        Entity gate;
        try { gate = GuildGateHelper.findGate(player.serverLevel(), UUID.fromString(gateId)); }
        catch (IllegalArgumentException malformed) { return; }
        if (gate == null || gate.isRemoved()) return;
        var permit = choice.equals("start_player_party") ? GateAccessService.authorizeParty(player, gate)
                : GateAccessService.authorize(player, gate, choice.equals("solo") || choice.equals("solo_permit") ? Mode.SOLO : Mode.PARTY);
        if (!permit.allowed()) { player.displayClientMessage(Component.literal(permit.reason()), true); callback.cancel(); }
    }

    /** Entry permission does not change release, mining, collection or truthful native ownership projections. */
    @Redirect(method = "beforeGateEntry(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Ljava/lang/Boolean;",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/gate/GateOperationsManager;isOwnedBy(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildData;)Z"), require = 1)
    private static boolean huntersgates$entryGrant(Entity checkedGate, GuildData guild,
                                                  LevelAccessor level, Entity gate, Entity actor) {
        return GateOperationsManager.isOwnedBy(checkedGate, guild)
                || actor instanceof ServerPlayer player && checkedGate == gate && GateAccessService.hasEntryGrant(player, gate);
    }

    @Inject(method = "beginRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildData;Ljava/util/List;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;J)V",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeNativeRaid(ServerPlayer player, Entity gate, GuildData guild,
            List<GuildHunter> helpers, String partyType, GuildSavedData guilds, long permitCost, CallbackInfo callback) {
        var permission = "PLAYER_PARTY".equals(partyType) ? GateAccessService.authorizeParty(player, gate, helpers != null && !helpers.isEmpty())
                : GateAccessService.authorize(player, gate, "SOLO".equals(partyType) ? Mode.SOLO : Mode.PARTY);
        if (!permission.allowed()) {
            player.displayClientMessage(Component.literal(permission.reason()), true);
            callback.cancel();
        }
    }

    @Inject(method = "beginIndependentRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Ljava/util/List;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeIndependentRaid(ServerPlayer player, Entity gate,
            List<SocietyHunterProfile> helpers, GuildSavedData guilds, CallbackInfo callback) {
        var permission = GateAccessService.authorize(player, gate, Mode.PARTY);
        if (!permission.allowed()) {
            player.displayClientMessage(Component.literal(permission.reason()), true);
            callback.cancel();
        }
    }

    @Inject(method = "beginJoinOccupiedRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeJoinRaid(ServerPlayer player, Entity gate, GuildSavedData guilds, CallbackInfo callback) {
        var permission = GateAccessService.authorize(player, gate, Mode.PARTY);
        if (!permission.allowed()) {
            player.displayClientMessage(Component.literal(permission.reason()), true);
            callback.cancel();
        }
    }

    @Inject(method = "startRemoteMatchmaking(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeRemoteMatchmaking(ServerPlayer player, String gateId, CallbackInfoReturnable<String> callback) {
        if (player == null || player.getServer() == null || gateId == null) return;
        Entity gate;
        try { gate = GuildGateHelper.findGate(player.getServer().overworld(), UUID.fromString(gateId)); }
        catch (IllegalArgumentException malformed) { return; }
        if (gate == null || gate.isRemoved()) return;
        var permission = GateAccessService.authorize(player, gate, Mode.PARTY);
        if (!permission.allowed()) callback.setReturnValue(permission.reason());
    }
}
