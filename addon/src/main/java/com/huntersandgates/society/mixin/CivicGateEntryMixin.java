package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.gate.NativeGateClearance;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
    @org.spongepowered.asm.mixin.Shadow(remap=false)
    private static int helperSearchLimit(int rank) {throw new AssertionError();}

    @Inject(method="markPendingEntry(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/server/level/ServerPlayer;J)V",
            at=@At("HEAD"),require=1)
    private static void huntersgates$tagIntent(Entity gate,ServerPlayer player,long now,CallbackInfo ci) {
        NativeGateClearance.pending(player,gate);
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
            method="finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/gate/GateEntryManager;reputationForGateClear(II)I"),require=1)
    private static int huntersgates$officialStanding(int original,ServerPlayer p,GuildSavedData guilds) {
        return NativeGateClearance.unapproved(p) ? 0 : original;
    }

    // Preserve the direct finishRaid -> recordGateClear caller for NativeGateCredit.returning.
    @com.llamalad7.mixinextras.injector.v2.WrapWithCondition(
            method="finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/ranker/RankerCareerManager;recordGateClear(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;IZZ)V"),require=1)
    private static boolean huntersgates$officialCredit(ServerPlayer player,UUID guild,int rank,boolean external,boolean solo) {
        return !NativeGateClearance.unapproved(player);
    }

    @Inject(method="storePendingPublicParty(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Ljava/util/List;Z)V",
            at=@At("RETURN"),require=1)
    private static void huntersgates$rememberReservation(ServerPlayer player, Entity gate,
            List<SocietyHunterProfile> helpers, boolean remote, CallbackInfo callback) {
        if (NativeGateClearance.enabled())
            NativeGateClearance.remember(player,gate,helpers,
                    1+helperSearchLimit(DungeonExpansionCompatibility.gateRank(gate)));
    }
    @Inject(method="clearPendingPublicParty(Lnet/minecraft/server/level/ServerPlayer;)V",at=@At("HEAD"),require=1)
    private static void huntersgates$discardReservation(ServerPlayer player,CallbackInfo callback) {
        NativeGateClearance.forget(player);
    }
    @Inject(method="commitFreshRaidEntry(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;J)V",
            at=@At("RETURN"),require=1)
    private static void huntersgates$observeEntrants(ServerPlayer p,Entity gate,GuildSavedData guilds,long now,CallbackInfo ci) {
        NativeGateClearance.entered(p,gate);
    }
    @Inject(method="clearActiveSessionData(Lnet/minecraft/nbt/CompoundTag;)V",at=@At("HEAD"),require=1)
    private static void huntersgates$forgetEntrants(net.minecraft.nbt.CompoundTag tag,CallbackInfo ci) {
        NativeGateClearance.forgetSession(tag);
    }
    @Inject(method="finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at=@At("RETURN"),require=1)
    private static void huntersgates$settled(ServerPlayer p,GuildSavedData guilds,CallbackInfo ci) {
        if(p!=null && !p.getPersistentData().hasUUID("hs_active_gate"))
            NativeGateClearance.forgetSession(p.getPersistentData());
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
        if(permission.allowed() && NativeGateClearance.enabled())
            permission=NativeGateClearance.start(player,gate,guild,helpers,partyType,
                    1+helperSearchLimit(DungeonExpansionCompatibility.gateRank(gate)));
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
        if(permission.allowed() && NativeGateClearance.enabled())
            permission=NativeGateClearance.independentStart(player,gate,helpers,
                    1+helperSearchLimit(DungeonExpansionCompatibility.gateRank(gate)));
        if (!permission.allowed()) {
            player.displayClientMessage(Component.literal(permission.reason()), true);
            callback.cancel();
        }
    }

    @Inject(method = "beginJoinOccupiedRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeJoinRaid(ServerPlayer player, Entity gate, GuildSavedData guilds, CallbackInfo callback) {
        var permission = GateAccessService.authorize(player, gate, Mode.PARTY);
        if(permission.allowed() && NativeGateClearance.enabled())
            permission=NativeGateClearance.join(player,gate);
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
