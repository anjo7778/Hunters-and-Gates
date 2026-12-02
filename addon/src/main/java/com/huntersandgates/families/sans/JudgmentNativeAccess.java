package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import java.util.Optional;

/** Reads real native identity and quest state. Does not register, assign, finish or bypass a native job. */
public final class JudgmentNativeAccess {
    public static final ResourceLocation SOUL_WARDEN=ResourceLocation.fromNamespaceAndPath("huntersgates","soul_warden");
    private JudgmentNativeAccess(){}
    public record View(boolean ownsSans,boolean system,boolean vacant,boolean selectionPending,boolean nativePointsMet,
                       boolean nativeFinished,boolean soulWarden,int level,int jobLevel){}
    public static Vessel definition(){
        // SLR 1.3.3 exposes only RULER/MONARCH kinds. Presentation choice is
        // provisional and must pass native behavior review before registration.
        return Vessel.of(SOUL_WARDEN,Vessel.Kind.MONARCH,"Soul Warden","Soul Warden","Keeper of the Trial of Judgment.");
    }
    public static Optional<View> view(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()||!player.isAlive()||player.isRemoved()||player.isSpectator())return Optional.empty();
        var vars=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(vars==null||vars.isEmpty())return Optional.empty();
        var value=vars.get();var vessel=VesselRegistry.of(player);
        boolean vacant=Double.isFinite(value.JOB)&&value.JOB==0&&value.vesselIdentity!=null&&value.vesselIdentity.isBlank()&&vessel.isEmpty();
        boolean nativeWarden=vessel.map(v->v.id().equals(SOUL_WARDEN)).orElse(false);
        return Optional.of(new View(PowerCombat.eligible(player,PowerFamily.SANS),NativeHunterAccess.isSystemPlayer(player),vacant,
                JobChangeQuestManager.isSelectionPending(player),JobChangeQuestManager.advancementPoints(player)>=JobChangeQuestManager.requiredPoints(player),
                JobChangeQuestManager.isFinished(player),nativeWarden,NativeHunterAccess.level(player),
                player.serverLevel().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL)));
    }
}
