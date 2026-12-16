package com.huntersandgates.society.raid;

import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.huntersandgates.monster.NativeWithdrawalService;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.*;
import java.util.function.Function;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/** Invocation-local rescue selection. Native resolver remains the only incident, result and reward owner. */
public final class NativeEmergencyTactics {
    private record Context(MinecraftServer server,HunterSocietySavedData data,UUID origin,int threat,NativeRescueChooser chooser) {}
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();
    private NativeEmergencyTactics() {}

    /** Scope the actual native chooser to the incident it is already resolving. */
    public static void resolve(MinecraftServer server,GuildSavedData guilds,HunterSocietySavedData data,
                               GuildOperationRecord incident,long cycle,boolean notifyPlayers,Operation<Void> original) {
        var previous = CURRENT.get();
        try {
            if(server != null && server.isSameThread() && server.overworld() != null && data != null
                    && data == HunterSocietySavedData.get(server.overworld()) && incident!=null && incident.guildId!=null
                    &&"EMERGENCY_OPEN".equals(incident.note)&&incident.gateRank>=1&&incident.gateRank<=9)
                CURRENT.set(new Context(server,data,incident.guildId,incident.gateRank,
                        com.huntersandgates.society.gate.NativeGateClearance.enabled()
                                ? new NativeRescueChooser(server,guilds,data,incident.gateRank) : null));
            else {
                CURRENT.remove();
                if (com.huntersandgates.society.gate.NativeGateClearance.enabled()) return;
            }
            original.call(server,guilds,data,incident,cycle,notifyPlayers);
        } finally {
            if(previous==null)CURRENT.remove();else CURRENT.set(previous);
        }
    }

    public static Optional<?> rank(java.util.stream.Stream<?> proposals, Comparator<?> comparator,
                                     Operation<Optional<?>> original) {
        var context=CURRENT.get();
        return context==null || context.chooser()==null ? original.call(proposals,comparator)
                : context.chooser().select(proposals,comparator,original);
    }

    public static boolean maySettle() {
        var context=CURRENT.get();
        return context==null || context.chooser()==null || context.chooser().proceed();
    }

    /** Snapshot nonterminal transport once per chooser call, never once per candidate. */
    static Set<UUID> travelling(HunterSocietySavedData data) {
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getServices();
        if (services == null || carrier.hg$getQuarantinedServices() != null) return Set.of();
        return EmergencyResponderPolicy.travelling(services.transport());
    }

    private record Roster(Set<UUID> ids, Set<UUID> responding) {}

    private static Roster roster(MinecraftServer server, HunterSocietySavedData data, GuildData guild) {
        var roster = new HashSet<UUID>();
        // A teammate's presence may be the only remaining link to an active incident.
        // Read each linked roster once. Expired and resolved views expose no responders.
        var incidents = new HashSet<UUID>();
        var responding = new HashSet<UUID>();
        for (var row : guild.hunters) {
            if (row == null || row.id == null) continue;
            roster.add(row.id);
            var profile = data.getHunterProfile(row.id);
            if (profile != null && guild.id.equals(profile.slrGuildId) && profile.presenceGroupId != null
                    && incidents.add(profile.presenceGroupId))
                responding.addAll(NativeMonsterGateBridge.responseView(server, profile.presenceGroupId).roster());
        }
        return new Roster(roster, responding);
    }

    private static boolean available(SocietyHunterProfile p) {
        return p.status == HunterLifeStatus.ACTIVE && !p.retirementRequested && p.injuryDaysRemaining <= 0
                && p.isAvailable();
    }

    private static boolean held(HunterSocietySavedData data, SocietyServicesState services, Roster roster,
                                Set<UUID> travelling, SocietyHunterProfile p, long now) {
        var id = p.hunterId;
        if (HunterMortality.recorded(data, id) || travelling.contains(id) || roster.responding().contains(id)
                || NativeWithdrawalService.held(p) || p.hasActivePublicContractReservation(now)
                || p.independentActivityGroupId != null || p.hasIndependentWorldActivity()
                || p.operationalState != null && p.operationalState != HunterOperationalState.IDLE
                    && p.operationalState != HunterOperationalState.SEEKING_CONTRACT) return true;
        if (services != null) {
            var journey = services.cityLife().hunterJourney(id);
            if (journey != null && !journey.terminal()) return true;
            var license = services.civic().registration(id);
            if (license != null && switch (license.status()) {
                case DECEASED, RETIRED, SUSPENDED -> true;
                default -> false;
            }) return true;
        }
        return false;
    }

    /**
     * Capacity veto for a native NPC guild proposal, immediately before booking on the server thread.
     * Pass the actual saved team's memberIds and a separate copy of the proposed Hunter IDs taken
     * at selection. The read-only lookup must cover deployments and active incidents even when no
     * presence links remain. Never cache a positive result or use it to authorize entry or settlement.
     */
    public static boolean currentSquad(HunterSocietySavedData data, GuildData guild, Collection<UUID> teamMembers,
                                       List<UUID> proposed, Function<UUID, EmergencyResponderPolicy.Reservation> reservations) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null
                || data == null || data != HunterSocietySavedData.get(server.overworld()) || !data.isWorldAgeInitialized()
                || guild == null || guild.id == null || GuildSavedData.get(server.overworld()).getGuild(guild.id) != guild
                || guild.teams == null || guild.hunters == null || guild.deployments == null
                || guild.teams.size() > 50 || guild.hunters.size() > 50) return false;
        var organization = data.getProfile(guild.id);
        if (organization == null || organization.recoveryDaysRemaining > 0) return false;
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getServices();
        if (services == null || carrier.hg$getQuarantinedServices() != null) return false;
        // Bind to the live team object through its own member list, never a detached or reconstructed team.
        if (guild.teams.stream().filter(team -> team != null && team.memberIds == teamMembers).count() != 1
                || !EmergencyResponderPolicy.exactRoster(teamMembers, proposed, reservations)) return false;

        var roster = roster(server, data, guild);
        if (roster.ids().size() != guild.hunters.size() || !roster.ids().containsAll(proposed)) return false;
        for (var row : guild.hunters)
            if (proposed.contains(row.id) && !"idle".equalsIgnoreCase(row.status)) return false;
        var travelling = travelling(data);
        long now = server.overworld().getGameTime();
        var party = new ArrayList<SocietyHunterProfile>();
        for (var id : proposed) {
            var profile = data.getHunterProfile(id);
            if (profile == null || !id.equals(profile.hunterId) || !guild.id.equals(profile.slrGuildId)
                    || profile.operationalState == null || !available(profile)
                    || held(data, services, roster, travelling, profile, now)) return false;
            var person = services.life().person(id);
            var license = services.civic().registration(id);
            if (person == null || !person.active() || license == null || license.player()
                    || license.status() != CivicState.LicenseStatus.ACTIVE) return false;
            party.add(profile);
        }
        return LifeService.partyCompatible(party);
    }

    /** The chooser exposes guilds, not a writable team list. Never strip a member to
     * manufacture a weaker team or lend a responder held by another operation. */
    static boolean blocked(MinecraftServer server, HunterSocietySavedData data, GuildData guild, Set<UUID> travelling) {
        if (guild.teams.isEmpty() || guild.teams.size() > 50 || guild.hunters.size() > 50) return false;
        var carrier = (SocietyServicesCarrier)(Object)data;
        var services = carrier.hg$getQuarantinedServices() == null ? carrier.hg$getServices() : null;
        var roster = roster(server, data, guild);
        long now = server.overworld().getGameTime();
        int squads = 0;
        boolean available = false;
        for (var team : guild.teams) {
            if (team == null || team.memberIds == null || team.memberIds.isEmpty() || team.memberIds.size() > 50) continue;
            squads++;
            var members = new HashSet<UUID>();
            boolean complete = true;
            for (var id : team.memberIds) {
                if (id == null || !members.add(id) || !roster.ids().contains(id)) return true;
                var p = data.getHunterProfile(id);
                if (p == null || !id.equals(p.hunterId) || !guild.id.equals(p.slrGuildId)) return true;
                // Known native absence removes this squad. A disjoint available squad can still respond.
                if (!available(p)) {
                    complete = false;
                    continue;
                }
                // These holds can be invisible to native availability. At the guild-only seam
                // even a different healthy squad cannot guarantee which team native will pick.
                if (held(data, services, roster, travelling, p, now)) return true;
            }
            available |= complete;
        }
        return squads > 0 && (!available || squads == 1 && !guild.deployments.isEmpty());
    }

    /** Called only at the previously verified native lawful-candidate collection seam. */
    public static Collection<GuildData> prefer(Collection<GuildData> lawful,UUID excludedGuild) {
        var context=CURRENT.get();
        if(context==null||!Objects.equals(context.origin(),excludedGuild)
                ||lawful==null||lawful.size()>EmergencyResponderPolicy.MAX_CANDIDATES) return lawful;
        if (context.data() != HunterSocietySavedData.get(context.server().overworld())) return List.of();
        // With exact selection, assess only surviving complete teams after native eligibility.
        if (context.chooser()!=null) return lawful;
        var occupied = travelling(context.data());
        var candidates=new ArrayList<EmergencyResponderPolicy.Candidate>();
        var ids=new HashSet<UUID>();
        for(var guild:lawful) {
            if(guild==null||guild.id==null||!ids.add(guild.id))return lawful;
            // The native chooser excludes the incident's own guild. Never let
            // that guild's readiness trigger filtering of possible responders.
            var readiness=guild.id.equals(excludedGuild)?EmergencyResponderPolicy.Readiness.UNKNOWN:
                    NativeTacticalReadiness.emergencyReadiness(guild,context.data(),context.threat(),occupied);
            candidates.add(new EmergencyResponderPolicy.Candidate(guild.id,readiness));
        }
        var preferred=new HashSet<>(EmergencyResponderPolicy.prefer(candidates));
        if(preferred.size()==ids.size())return lawful;
        return lawful.stream().filter(guild->preferred.contains(guild.id)).toList();
    }
}
