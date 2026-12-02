package com.huntersandgates.phone;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.gate.GateAssessmentService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.gate.GateEntryManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Optional native Society link; called only after the mod is loaded. */
public final class DeviceSociety {
    private DeviceSociety(){}
    /**
     * Read the same public assessment used by the native gate-entry screen.
     * The detector may cause an ordinary provisional assessment only at the
     * native 16-block interaction distance. It never reads the true rank.
     */
    public static String publicGateEstimate(ServerPlayer viewer,Entity gate){
        if(viewer==null||gate==null||viewer.getServer()==null||!viewer.getServer().isSameThread()
                ||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||gate.isRemoved()||gate.level()!=viewer.level()||!viewer.level().dimension().equals(Level.OVERWORLD)
                ||!viewer.serverLevel().hasChunkAt(gate.blockPosition())||gate.isInvisibleTo(viewer)
                ||viewer.distanceToSqr(gate)>DeviceReadings.GATE_RANGE*DeviceReadings.GATE_RANGE
                ||!viewer.hasLineOfSight(gate)||!GuildGateHelper.isDeployableGate(gate))
            return "rank unmeasured";
        var assessment=GateAssessmentService.read(gate);
        if(assessment==null&&!gate.getPersistentData().contains(GateAssessmentService.KEY)
                &&viewer.distanceToSqr(gate)<=16*16){
            // Existing native snapshot/mixin owns whether an assessment can
            // legitimately be generated; discard everything except its public record.
            GateEntryManager.buildSnapshot(viewer,gate,"");
            assessment=GateAssessmentService.read(gate);
        }
        if(assessment==null)return "rank unmeasured";
        int reported=assessment.getInt("reported");
        String rank=PhoneInbox.clean(DungeonExpansionCompatibility.rankLabel(reported),16);
        return rank.isBlank()?"rank unmeasured":(assessment.getBoolean("verified")?"Field-verified ":"Provisional ")+rank+"-rank";
    }
    static String scan(ServerPlayer viewer,LivingEntity target){
        var services=SocietyServices.state(viewer.server);
        if(services==null)return "Hunter scanner · Registration service unavailable.";
        UUID id;
        if(target instanceof ServerPlayer player)id=player.getUUID();
        else if(target instanceof HunterEntity hunter&&HunterPresenceManager.isSocietyCombatant(hunter)){
            var profile=HunterPresenceManager.profileFor(SocietyServices.nativeData(viewer.server),hunter);
            if(profile==null)return "Hunter scanner · No readable public registration.";
            id=profile.hunterId;
        }else return "Hunter scanner · No readable public registration.";
        var r=services.civic().registration(id);
        if(r==null)return "Hunter scanner · No readable public registration.";
        return DeviceReadings.disclosedRegistration(r.name(),r.rank(),r.status().name(),r.concealed())
                .map(record->"Hunter scanner · "+PhoneInbox.clean(record.name(),64)+" · Registered "+record.rank()
                        +" ("+record.status()+") · actual strength unmeasured")
                .orElse("Hunter scanner · No readable public registration.");
    }
}
