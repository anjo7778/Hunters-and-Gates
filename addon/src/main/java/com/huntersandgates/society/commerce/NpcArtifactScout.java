package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.gate.GateAccessService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildGateHelper;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Paid scouting intelligence only; the existing native owner still selects and authorizes raids. */
public final class NpcArtifactScout {
    private static final long FRESH_TICKS=2400;
    static boolean canScout(HunterEntity actor,SocietyHunterProfile profile){
        return profile!=null&&NpcArtifactUse.eligible(actor)&&!actor.isNoAi()
            &&actor.level() instanceof ServerLevel level&&level.getServer().isSameThread()
            &&level.dimension().equals(Level.OVERWORLD)&&actor.getTarget()==null
            &&profile.status==HunterLifeStatus.ACTIVE&&!profile.retirementRequested&&profile.injuryDaysRemaining<=0
            &&profile.isOperationallyIdle()&&actor.getUUID().equals(profile.presenceEntityId)
            &&HunterPresenceManager.profileFor(HunterSocietySavedData.get(level.getServer().overworld()),actor)==profile;
    }
    private static boolean fresh(ScoutReport report,long now){
        return report!=null&&now>=report.observedAt()&&now-report.observedAt()<FRESH_TICKS;
    }
    private static boolean due(CommerceState state,UUID hunter,long now){
        var previous=state.scoutReports.get(hunter);
        if(now<0||previous!=null&&(now<previous.observedAt()||fresh(previous,now)))return false;
        return previous!=null||state.scoutReports.size()<MAX_SCOUT_REPORTS
            ||state.scoutReports.values().stream().anyMatch(r->now>=r.observedAt()&&!fresh(r,now));
    }
    private static boolean publicGate(MinecraftServer server,DatapackGateEntity gate){
        return gate!=null&&!gate.isRemoved()&&gate.level().dimension().equals(Level.OVERWORLD)
            &&GuildGateHelper.isDeployableGate(gate)&&!GateOperationsManager.isOwnedGate(gate)
            &&!GateEntryManager.isOccupied(gate)&&!gate.getPersistentData().getBoolean("hs_gate_entry_pending")
            &&GateAccessService.autonomousAccess(server,gate)
            &&DatapackDungeonGateHandler.rank(gate).isPresent()
            &&DatapackDungeonGateHandler.binding(gate).filter(id->DungeonDataManager.snapshot().dungeon(id).isPresent()).isPresent();
    }
    private static ScoutReport observation(DatapackGateEntity gate,long now){
        var pos=gate.blockPosition();
        var rank=NativeExpansionDepositContext.identify(gate).map(x->x.pilot().rank())
            .orElseGet(()->"native carrier "+DatapackDungeonGateHandler.rank(gate).orElseThrow().name());
        return new ScoutReport(gate.getUUID(),gate.level().dimension().location().toString(),
            DatapackDungeonGateHandler.binding(gate).orElseThrow().toString(),rank,pos.getX(),pos.getY(),pos.getZ(),now);
    }
    static Optional<ScoutReport> prepare(HunterEntity actor,SocietyHunterProfile profile,CommerceState state,double range,long now){
        if(!canScout(actor,profile)||!due(state,profile.hunterId,now)||actor.tickCount%100!=0
                ||!Double.isFinite(range)||range<1||range>128)return Optional.empty();
        var level=(ServerLevel)actor.level();
        return level.getEntitiesOfClass(DatapackGateEntity.class,actor.getBoundingBox().inflate(range),
                gate->gate.distanceToSqr(actor)<=range*range&&publicGate(level.getServer(),gate))
            .stream().min(Comparator.comparingDouble((DatapackGateEntity gate)->gate.distanceToSqr(actor))
                .thenComparing(DatapackGateEntity::getUUID)).map(gate->observation(gate,now));
    }
    static boolean valid(HunterEntity actor,SocietyHunterProfile profile,CommerceState state,ScoutReport report,double range,long now){
        if(report==null||report.observedAt()!=now||!canScout(actor,profile)||!due(state,profile.hunterId,now)
                ||!Double.isFinite(range)||range<1||range>128)return false;
        var level=(ServerLevel)actor.level();
        var entity=level.getEntity(report.gate());
        return entity instanceof DatapackGateEntity gate&&gate.distanceToSqr(actor)<=range*range
            &&publicGate(level.getServer(),gate)&&report.equals(observation(gate,now));
    }
    static boolean commit(HunterEntity actor,SocietyHunterProfile profile,CommerceState state,ScoutReport report,double range,long now){
        if(!valid(actor,profile,state,report,range,now))return false;
        if(!state.scoutReports.containsKey(profile.hunterId)&&state.scoutReports.size()>=MAX_SCOUT_REPORTS)
            state.scoutReports.entrySet().removeIf(e->now>=e.getValue().observedAt()&&!fresh(e.getValue(),now));
        if(!state.scoutReports.containsKey(profile.hunterId)&&state.scoutReports.size()>=MAX_SCOUT_REPORTS)return false;
        state.scoutReports.put(profile.hunterId,report);state.changed();
        var server=((ServerLevel)actor.level()).getServer();
        HunterSocietySavedData.get(server.overworld()).setDirty();
        profile.addCareerEvent("Scouted public Gate "+report.rank()+" at "+report.x()+", "+report.y()+", "+report.z()+".");
        return true;
    }
    /** Revalidates the loaded observed gate; consumers must still use the normal native raid checks. */
    public static Optional<ScoutReport> currentReport(MinecraftServer server,UUID hunter){
        if(server==null||hunter==null||!server.isSameThread())return Optional.empty();
        var services=SocietyServices.state(server);if(services==null)return Optional.empty();
        var report=services.commerce().scoutReports.get(hunter);
        long now=server.overworld().getGameTime();
        if(!fresh(report,now))return Optional.empty();
        var entity=server.overworld().getEntity(report.gate());
        return entity instanceof DatapackGateEntity gate&&publicGate(server,gate)
            &&report.equals(observation(gate,report.observedAt()))?Optional.of(report):Optional.empty();
    }
    /** Latest currently public paid observations, not a gate discovery scan.
     * No reporter identity, chunk loading, grant, claim or mutation. */
    public static java.util.List<ScoutReport> publicReports(MinecraftServer server){
        if(server==null||!server.isSameThread())return java.util.List.of();
        var services=SocietyServices.state(server);if(services==null)return java.util.List.of();
        long now=server.overworld().getGameTime();
        var candidates=services.commerce().scoutReports.values().stream()
            .filter(report->fresh(report,now))
            .sorted(Comparator.comparingLong(ScoutReport::observedAt).reversed().thenComparing(ScoutReport::gate)
                .thenComparing(ScoutReport::dungeon).thenComparingInt(ScoutReport::x)
                .thenComparingInt(ScoutReport::y).thenComparingInt(ScoutReport::z))
            .limit(128).toList();
        var result=new java.util.ArrayList<ScoutReport>(12);
        var seen=new java.util.HashSet<UUID>();
        for(var report:candidates){
            if(seen.contains(report.gate()))continue;
            var entity=server.overworld().getEntity(report.gate());
            if(!(entity instanceof DatapackGateEntity gate)||!publicGate(server,gate)
                    ||!report.equals(observation(gate,report.observedAt())))continue;
            seen.add(report.gate());result.add(report);
            if(result.size()>=12)break;
        }
        return java.util.List.copyOf(result);
    }
    private NpcArtifactScout(){}
}
