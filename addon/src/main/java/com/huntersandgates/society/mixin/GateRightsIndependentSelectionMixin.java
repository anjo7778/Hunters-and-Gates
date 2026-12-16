package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.gate.IndependentGateClearance;
import com.huntersandgates.society.gate.NativeGateClearance;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.*;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", remap = false)
public abstract class GateRightsIndependentSelectionMixin {
    @org.spongepowered.asm.mixin.Shadow(remap=false)
    private static int maximumTeamSize(int rank){throw new AssertionError();}
    @org.spongepowered.asm.mixin.Shadow(remap=false)
    private static boolean rankAppropriate(int candidate,int rank){throw new AssertionError();}

    @ModifyExpressionValue(method="matchSeekersToGates",at=@At(value="INVOKE",
            target="Lcom/nexshey/huntersociety/hunter/IndependentHunterWorldRuntime;selectTeam(Ljava/util/List;Ljava/util/Set;ILjava/util/Random;)Ljava/util/List;"),
            require=1,allow=1,remap=false)
    private static List<SocietyHunterProfile> hg$select(List<SocietyHunterProfile> selected,
            @Local(index=9) List<SocietyHunterProfile> pool,@Local(index=11) Set<UUID> assigned,
            @Local(index=14) Entity gate,@Local(index=15) int rank) {
        if(!NativeGateClearance.enabled() || selected.isEmpty())return selected;
        List<SocietyHunterProfile> eligible=List.of();
        if(rank==1 && selected.size()==2) {
            var candidates=new ArrayList<SocietyHunterProfile>();
            for(var p:pool)if(p!=null && p.rank!=null && !assigned.contains(p.hunterId)
                    && rankAppropriate(HunterProgressionRules.rankScore(p.rank),rank))candidates.add(p);
            eligible=candidates;
        }
        return IndependentGateClearance.select(gate,rank,maximumTeamSize(rank),selected,eligible,assigned);
    }
    @ModifyExpressionValue(method="matchSeekersToGates",at=@At(value="INVOKE",target="Ljava/util/UUID;randomUUID()Ljava/util/UUID;"),
            require=1,allow=1,remap=false)
    private static UUID hg$depart(UUID group,@Local(index=14) Entity gate,@Local(index=15) int rank,
            @Local(index=16) List<SocietyHunterProfile> selected) {
        if(NativeGateClearance.enabled())IndependentGateClearance.departing(gate,selected,maximumTeamSize(rank),group);
        return group;
    }
    // False follows the native abortGroup branch before navigation, occupancy, or simulation.
    @ModifyExpressionValue(method="advanceGroups",at=@At(value="INVOKE",
            target="Lcom/nexshey/huntersociety/hunter/IndependentHunterWorldRuntime;canClaimForIndependentRaid(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z"),
            require=1,allow=1,remap=false)
    private static boolean hg$arrive(boolean allowed,@Local(index=11) List<SocietyHunterProfile> members,
            @Local(index=14) Entity gate) {
        if(!allowed || !NativeGateClearance.enabled())return allowed;
        int rank=DungeonExpansionCompatibility.gateRank(gate);
        for(var p:members) if(p==null || p.rank==null || !rankAppropriate(HunterProgressionRules.rankScore(p.rank),rank))return false;
        return IndependentGateClearance.arrive(gate,members,maximumTeamSize(rank));
    }

    // Native abort clears each profile's trip fields. Read the exact owner first, without loading chunks.
    @Inject(method="abortGroup",at=@At("HEAD"),require=1,allow=1,remap=false)
    private static void hg$abort(net.minecraft.server.MinecraftServer server,List<SocietyHunterProfile> members,
            String reason,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if(!NativeGateClearance.enabled() || members.isEmpty())return;
        var first=members.getFirst();
        if(first!=null && first.independentActivityGateId!=null)
            IndependentGateClearance.release(server.overworld().getEntity(first.independentActivityGateId),members);
    }

    @Inject(method="advanceGroups",at=@At(value="INVOKE",shift=At.Shift.AFTER,
            target="Lcom/nexshey/huntersociety/gate/GateEntryManager;occupyForIndependentRaid(Lnet/minecraft/world/entity/Entity;Ljava/util/List;J)V"),
            require=1,allow=1,remap=false)
    private static void hg$occupied(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci,
            @Local(index=11) List<SocietyHunterProfile> members,@Local(index=14) Entity gate) {
        if(NativeGateClearance.enabled())IndependentGateClearance.release(gate,members);
    }

    @Inject(method = "canClaimForIndependentRaid(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z",
            at = @At("RETURN"), cancellable = true)
    private static void huntersgates$restrictedSite(Entity gate, GuildSavedData guilds, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !GateAccessService.autonomousAccess(gate.getServer(), gate)) callback.setReturnValue(false);
    }
}
