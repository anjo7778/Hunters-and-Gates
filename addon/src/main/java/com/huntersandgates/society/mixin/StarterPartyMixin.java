package com.huntersandgates.society.mixin;

import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.gate.StarterParty;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class StarterPartyMixin {
    @Shadow(remap=false) private static double playerTeamPowerRatio(int rank) { throw new AssertionError(); }

    // SLHS 1.0.11. At the last return, local 7 contains only the unpicked
    // candidates after native eligibility filtering. Local 12 is the real
    // team target. Never rewrite snapshots, admission checks or saved teams.
    @Inject(method="selectIndependentHelpers(Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IJIJ)Ljava/util/List;",
            at=@At("TAIL"), cancellable=true, require=1, allow=1, remap=false)
    private static void hg$starterRole(HunterSocietySavedData data, int rank, long player, int seats, long now,
            CallbackInfoReturnable<List<SocietyHunterProfile>> cir,
            @Local(index=7) List<SocietyHunterProfile> remaining, @Local(index=12) long target) {
        if (rank != 1 || !Boolean.getBoolean("huntersgates.alpha21.starterParty")
                || !Alpha1Profile.monarchsDevelopment()) return;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()
                || !com.huntersandgates.monarch.MonarchWorldSettings.active(server)
                || com.huntersandgates.policy.PowerPolicyServer.sharedProgressionVersion(server) != 1
                || data != HunterSocietySavedData.get(server.overworld())) return;
        var selected = cir.getReturnValue();
        long required = Math.round(target * playerTeamPowerRatio(rank));
        if (selected.size() != 4 || remaining.isEmpty() || player <= 0 || player >= required) return;
        var party = new ArrayList<StarterParty.Member>(4);
        long total = player;
        for (var h : selected) {
            if (h.power <= 0 || h.power >= required - total || !h.isAvailableForPublicContract(now)) return;
            total += h.power;
            party.add(hg$member(h));
        }
        var options = new ArrayList<StarterParty.Member>();
        for (var h : remaining) options.add(hg$member(h));
        var decision = StarterParty.propose(rank, seats, player, required, party, options);
        if (decision.isEmpty()) return;
        var swap = decision.get();
        var candidate = remaining.get(swap.candidate());
        if (!candidate.isAvailableForPublicContract(now) || !candidate.isIndependent()) return;
        var improved = new ArrayList<>(selected);
        improved.set(swap.seat(),candidate);
        cir.setReturnValue(improved);
    }

    @Unique private static StarterParty.Member hg$member(SocietyHunterProfile h) {
        return new StarterParty.Member(h.hunterId, h.hunterClass, h.rank, h.power);
    }
}
