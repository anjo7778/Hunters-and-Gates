package com.huntersandgates.immersion;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** Actual existing public role and guild, only while the managed original body is idle. */
public final class NativeWardrobeProjection {
    private NativeWardrobeProjection() {}
    public static WardrobeLook look(HunterEntity hunter) {
        if(!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!hunter.isAlive()||hunter.isRemoved()||hunter.getTarget()!=null
                ||hunter.getPersistentData().getBoolean("hs_gate_staging_helper")
                ||hunter.getPersistentData().getBoolean("hs_gate_break_responder")
                ||!HunterPresenceManager.isSocietyCombatant(hunter)
                ||TournamentService.protectedEntity(hunter))return WardrobeLook.NONE;
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        var p=HunterPresenceManager.profileFor(data,hunter);
        if(p==null||!hunter.getUUID().equals(p.presenceEntityId)||p.canonical
                ||p.status!=HunterLifeStatus.ACTIVE||p.retirementRequested||p.injuryDaysRemaining>0
                ||!p.isOperationallyIdle()||p.hasIndependentWorldActivity()
                ||p.hasActivePublicContractReservation(level.getServer().overworld().getGameTime()))
            return WardrobeLook.NONE;
        var services=ProfessionDutyService.existingServices(data);
        if(services==null)return WardrobeLook.NONE;
        var registration=services.civic().registration(p.hunterId);
        var life=services.life().person(p.hunterId);
        if(registration==null||registration.player()||registration.concealed()
                ||registration.status()!=CivicState.LicenseStatus.ACTIVE
                ||life==null||!life.active()||life.dead())return WardrobeLook.NONE;
        var dept=services.civic().publicStaffDepartment(p.hunterId);
        var role=WardrobeLook.profession(life.career(),dept!=null,dept==CivicState.Department.MEDICAL);
        var mark=GuildBrandingService.publicMemberMark(level.getServer(),p);
        DutyKit kit=WardrobeLook.defaultKit(role);
        if(role==WardrobeLook.Role.ASSOCIATION){
            kit=switch(ProfessionDutyService.publicDuty(services,p.hunterId)){
                case GATE_INSPECTION -> DutyKit.GATE_SCANNER;
                case RANK_REVIEW -> DutyKit.EVALUATION_TABLET;
                case SECURITY_ADVISORY -> DutyKit.RADIO;
                default -> kit;
            };
        }
        return WardrobeLook.of(role,mark==null?-1:mark.color(),kit);
    }
}
