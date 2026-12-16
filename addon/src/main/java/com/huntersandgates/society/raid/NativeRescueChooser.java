package com.huntersandgates.society.raid;

import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.mixin.EmergencyIncidentAccessor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.*;

/** Short-lived view of one resolveOne call. Native code owns eligibility, scoring and settlement. */
public final class NativeRescueChooser {
    public interface Proposal {
        GuildData hg$rescueGuild();
        GuildTeam hg$rescueTeam();
        List<GuildHunter> hg$rescueMembers();
    }
    private final MinecraftServer server;
    private final GuildSavedData guilds;
    private final HunterSocietySavedData data;
    private final int threat;
    private Proposal winner;
    private List<UUID> selected;
    private boolean answered;

    NativeRescueChooser(MinecraftServer server, GuildSavedData guilds, HunterSocietySavedData data, int threat) {
        this.server=server;
        this.guilds=guilds;
        this.data=data;
        this.threat=threat;
    }

    private RescueClaims claims() {
        if (!server.isSameThread() || server.overworld()==null || guilds!=GuildSavedData.get(server.overworld())
                || data!=HunterSocietySavedData.get(server.overworld()) || !data.isWorldAgeInitialized()) return null;
        var carrier=(SocietyServicesCarrier)(Object)data;
        if (carrier.hg$getQuarantinedServices()!=null || carrier.hg$getServices()==null) return null;
        var result=new RescueClaims();
        var all=guilds.allGuilds();
        if (all==null) return null;
        for (var g:all) {
            if (g==null || g.deployments==null || g.teams==null) return null;
            if (g.deployments.isEmpty()) continue;
            for (var team:g.teams) {
                if (team==null) return null;
                result.team(team.id,team.memberIds);
            }
            for (var job:g.deployments) {
                if (job==null) return null;
                result.job(job.id,job.teamId);
            }
            result.finishGuild();
        }
        result.live(EmergencyIncidentAccessor.hg$rescueIncidents());
        if (!MonsterSocietyServer.visitRescueHistory(server,
                i -> result.previous(i.id(), i.nativeResolved(), i.responders()))) return null;
        return result.complete() ? result : null;
    }

    static List<UUID> snapshot(Proposal candidate) {
        var guild=candidate.hg$rescueGuild();
        var team=candidate.hg$rescueTeam();
        var rows=candidate.hg$rescueMembers();
        if (guild==null || guild.id==null) return List.of();
        if (team==null || team.memberIds==null) return List.of();
        return RescueClaims.snapshot(guild.teams,guild.hunters,team,rows,t->t.id,h->h.id);
    }

    private boolean allowed(Proposal proposal, List<UUID> ids, RescueClaims claims) {
        return !ids.isEmpty() && NativeEmergencyTactics.currentSquad(data,proposal.hg$rescueGuild(),
                proposal.hg$rescueTeam().memberIds,ids,claims);
    }

    Optional<?> select(Stream<?> stream, Comparator<?> comparator, Operation<Optional<?>> original) {
        var claims=claims();
        if (claims==null) return Optional.empty();
        var proposals=new ArrayList<Proposal>();
        var snapshots=new IdentityHashMap<Proposal,List<UUID>>();
        var teams=new LinkedHashMap<GuildData,Set<GuildTeam>>();
        boolean uncertain=false;
        var iterator=stream.iterator();
        while (iterator.hasNext()) {
            if (!(iterator.next() instanceof Proposal p)) return Optional.empty();
            var ids=snapshot(p);
            if (!allowed(p,ids,claims)) {
                if (ids.stream().anyMatch(id -> claims.apply(id)==EmergencyResponderPolicy.Reservation.UNKNOWN))
                    uncertain=true;
                continue;
            }
            proposals.add(p);
            snapshots.put(p,ids);
            teams.computeIfAbsent(p.hg$rescueGuild(),g -> Collections.newSetFromMap(new IdentityHashMap<>()))
                    .add(p.hg$rescueTeam());
        }
        var ready=new ArrayList<EmergencyResponderPolicy.Candidate>();
        if (teams.size()>EmergencyResponderPolicy.MAX_CANDIDATES) return Optional.empty();
        for (var e:teams.entrySet())
            ready.add(new EmergencyResponderPolicy.Candidate(e.getKey().id,
                    NativeTacticalReadiness.exactEmergency(e.getKey(),data,threat,e.getValue())));
        var lawful=new HashSet<>(EmergencyResponderPolicy.prefer(ready));
        var best=original.call(proposals.stream().filter(p -> lawful.contains(p.hg$rescueGuild().id)),comparator);
        if (best.isPresent()) {
            if (!(best.get() instanceof Proposal p) || !snapshots.containsKey(p)) return Optional.empty();
            winner=p;
            selected=snapshots.get(p);
        }
        answered=winner!=null || !uncertain;
        return best;
    }

    // Called after the winning record is assigned but before the first outcome, payment or notification.
    boolean proceed() {
        if (!answered) return false;
        if (winner==null) return true;
        var now=claims();
        return now!=null && selected.equals(snapshot(winner)) && allowed(winner,selected,now);
    }
}
