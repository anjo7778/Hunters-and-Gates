package com.huntersandgates.society.mixin;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reuses the native reported incident decision; never applies a second native reputation penalty. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.reputation.HunterReputationManager", remap = false)
public abstract class CivicReportedIncidentMixin {
    @Inject(method = "recordReportedIncident(Ljava/util/UUID;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;IDZLcom/nexshey/huntersociety/data/HunterSocietySavedData;)I", at = @At("RETURN"))
    private static void huntersgates$reportedIncident(UUID player, SocietyHunterProfile victim, int hits, double damage,
                                                      boolean killed, HunterSocietySavedData data, CallbackInfoReturnable<Integer> callback) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || callback.getReturnValueI() <= 0 || victim == null || victim.hunterId == null) return;
        var countries = CountryServer.data(server); if (!countries.healthy()) return;
        var citizen = countries.state().citizen(victim.hunterId); if (citizen == null) return;
        var nativePlayer = data.getPlayerProfile(player); if (nativePlayer == null) return;
        long sequence = killed ? nativePlayer.hunterKills : nativePlayer.hunterAssaults;
        UUID event = CivicState.derived(player, (killed ? "reported_kill:" : "reported_assault:") + victim.hunterId, sequence);
        CivicService.observedOffense(server, event, player, victim.hunterId, citizen.residence(),
                killed ? CivicState.Offense.KILLING : CivicState.Offense.ASSAULT, CivicState.Source.VERIFIED);
    }
}
