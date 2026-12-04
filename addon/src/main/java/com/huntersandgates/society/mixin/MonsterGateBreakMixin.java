package com.huntersandgates.society.mixin;

import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.HunterRescueRequests;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.huntersandgates.monster.NativeMonsterIncident;
import com.huntersandgates.monster.NativeWithdrawalService;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import java.util.Map;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe actual native provenance; extend its roster while retaining its combat and result authority. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateBreakResponseManager", remap = false)
public abstract class MonsterGateBreakMixin {
    @Shadow @Final private static Map<UUID,?> INCIDENTS;
    @Inject(method="tick",at=@At("RETURN"))
    private static void hg$reconcileWithdrawals(MinecraftServer server,CallbackInfo callback){
        NativeWithdrawalService.reconcileResolved(server,INCIDENTS.keySet());
    }
    @Inject(method = "tagEscapedMob", at = @At("RETURN"))
    private static void hg$recordActualEscape(Mob mob, UUID incident, int rank, String name, BlockPos origin, CallbackInfo ci) {
        NativeMonsterGateBridge.observed(mob, incident, rank, name, origin);
    }
    @Inject(method = "isEscapedTagged", at = @At("HEAD"), cancellable = true)
    private static void hg$excludePortalProvenance(Mob mob, CallbackInfoReturnable<Boolean> ci) {
        // Saved portal tags are not monster provenance. Leave the native data
        // intact while excluding portal bodies from rediscovery and targeting.
        if (mob != null && mob.getType().is(GuildGateHelper.PORTAL_TAG)) ci.setReturnValue(false);
    }
    @Inject(method = "escapedMobsNear", at = @At("RETURN"), cancellable = true)
    private static void hg$includeActualMonsterThreats(ServerLevel level, BlockPos origin, double radius, UUID incident,
                                                      CallbackInfoReturnable<List<Mob>> ci) {
        List<Mob> threats = incident == null ? ci.getReturnValue()
                : NativeMonsterGateBridge.loadedThreats(level,incident,ci.getReturnValue());
        // Native portals are Mob entities too. The native portal tag includes
        // entrances and return portals; deployability deliberately excludes exits.
        if (threats.stream().anyMatch(mob -> mob.getType().is(GuildGateHelper.PORTAL_TAG)))
            threats = threats.stream().filter(mob -> !mob.getType().is(GuildGateHelper.PORTAL_TAG)).toList();
        if (threats != ci.getReturnValue()) ci.setReturnValue(threats);
    }
    @WrapMethod(method = "ensureResponse")
    private static void hg$poolLawfulAid(MinecraftServer server, HunterSocietySavedData data,
                                        @Coerce Object incident, long tick, Operation<Void> original) {
        var view = (NativeMonsterIncident) incident;
        if (NativeMonsterGateBridge.restoreRecordedResolution(server,view,tick)) return;
        NativeMonsterGateBridge.beginResponse(server,view);
        try {
            original.call(server,data,incident,tick);
            NativeMonsterGateBridge.reinforce(server, data, view);
            NativeMonsterGateBridge.responseObserved(server, view, false);
        } finally { NativeMonsterGateBridge.endResponse(); }
    }
    @WrapMethod(method = "maybeAddRareCanonResponder")
    private static void hg$rareResponseRecorded(MinecraftServer server, HunterSocietySavedData data,
                                                @Coerce Object incident, long tick, Operation<Void> original) {
        var view = (NativeMonsterIncident) incident;
        if (NativeMonsterGateBridge.restoreRecordedResolution(server,view,tick)) return;
        NativeMonsterGateBridge.beginResponse(server,view);
        try {
            original.call(server,data,incident,tick);
            NativeMonsterGateBridge.responseObserved(server,view,false);
        }
        finally { NativeMonsterGateBridge.endResponse(); }
    }
    @WrapMethod(method = "driveCombat")
    private static void hg$combatContext(MinecraftServer server, ServerLevel level, HunterSocietySavedData data,
                                         @Coerce Object incident, List<Mob> threats, Operation<Void> original) {
        var view = (NativeMonsterIncident) incident;
        if (NativeMonsterGateBridge.restoreRecordedResolution(server,view,level.getGameTime())) return;
        NativeMonsterGateBridge.beginResponse(server,view);
        try {
            NativeMonsterGateBridge.reinforce(server,data,view);
            original.call(server,level,data,incident,HunterRescueRequests.prioritizeCombat(level,view.hg$monsterId(),threats));
            NativeMonsterGateBridge.observeDispatch(server,view);
        } finally { NativeMonsterGateBridge.endResponse(); }
    }
    @Inject(method = "ensureOperationRecord", at = @At("HEAD"), cancellable = true)
    private static void hg$keepCompletedNativeHistory(HunterSocietySavedData data, @Coerce Object incident, CallbackInfo ci) {
        if (((NativeMonsterIncident)incident).hg$monsterResolved()) ci.cancel();
    }
    @WrapOperation(method = "selectResponseTeam", at = @At(value = "INVOKE",
            target = "Lnet/solocraft/guild/GuildSavedData;allGuilds()Ljava/util/Collection;"))
    private static Collection<GuildData> hg$lawfulGuilds(GuildSavedData data, Operation<Collection<GuildData>> original) {
        return NativeMonsterGateBridge.lawfulCandidates(original.call(data));
    }
    @WrapOperation(method = {"ensureResponse", "maybeAddRareCanonResponder", "driveCombat"},
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;anchorProfileAt(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lnet/minecraft/core/BlockPos;Ljava/util/UUID;)Z"))
    private static boolean hg$authorizeActualTravel(MinecraftServer server, SocietyHunterProfile profile,
            BlockPos target, UUID incident, Operation<Boolean> original) {
        return NativeMonsterGateBridge.mayAnchor(server, profile, target, incident)
                && original.call(server, profile, target, incident);
    }
    @Inject(method = "responseAnchor", at = @At("HEAD"), cancellable = true)
    private static void hg$loadedAnchor(ServerLevel level, BlockPos origin, int index, int total,
                                        CallbackInfoReturnable<BlockPos> ci) {
        ci.setReturnValue(NativeMonsterGateBridge.responseAnchor(level, origin, index));
    }
    @WrapMethod(method="resolveIncident")
    private static void hg$requireActualClearance(MinecraftServer server,HunterSocietySavedData data,
                                                   @Coerce Object incident,long tick,Operation<Void> original){
        var view=(NativeMonsterIncident)incident;
        if(NativeMonsterGateBridge.restoreRecordedResolution(server,view,tick)
                ||!MonsterSocietyServer.canResolveIncident(server,view.hg$monsterId()))return;
        NativeWithdrawalService.restoreHistory(server,data,view);
        NativeWithdrawalService.beginSettlement(view.hg$monsterId());
        try {
            original.call(server,data,incident,tick);
            NativeMonsterGateBridge.responseObserved(server,view,true);
        } finally {NativeWithdrawalService.endSettlement();}
    }
    @Inject(method="responderHealthRatio",at=@At("HEAD"),cancellable=true)
    private static void hg$withdrawalHealth(ServerLevel level,SocietyHunterProfile profile,CallbackInfoReturnable<Double> callback){
        Double health=NativeWithdrawalService.settlementHealth(profile);
        if(health!=null)callback.setReturnValue(health);
    }
    @Inject(method="releaseResponders",at=@At("RETURN"))
    private static void hg$releaseWithdrawals(MinecraftServer server,HunterSocietySavedData data,
                                               @Coerce Object incident,CallbackInfo callback){
        NativeWithdrawalService.afterNativeRelease(server,data,(NativeMonsterIncident)incident);
    }
}
