package com.huntersandgates.society.raid;

import com.huntersandgates.monster.NativeMonsterIncident;
import java.util.*;
import java.util.function.Function;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Reservation;

/** One read of the native owners. Never retained across selection or used to book a Hunter. */
final class RescueClaims implements Function<UUID,Reservation> {
    private final Set<UUID> deployed = new HashSet<>();
    private final Set<UUID> current = new HashSet<>();
    private final Set<UUID> uncertain = new HashSet<>();
    private final Set<UUID> liveIncidents = new HashSet<>();
    private final Set<UUID> deploymentIds = new HashSet<>();
    private boolean complete = true;

    boolean complete() { return complete; }
    boolean uncertain() { return !complete || !uncertain.isEmpty(); }

    @Override public Reservation apply(UUID member) {
        if (!valid(member)) return Reservation.UNKNOWN;
        if (deployed.contains(member) || current.contains(member)) return Reservation.HELD;
        return !complete || uncertain.contains(member) ? Reservation.UNKNOWN : Reservation.FREE;
    }

    private static boolean valid(UUID id) {
        return id != null && (id.getLeastSignificantBits() != 0 || id.getMostSignificantBits() != 0);
    }

    void deployment(UUID id, Collection<UUID> members) {
        if (!valid(id) || !deploymentIds.add(id) || members == null || members.isEmpty()
                || members.size() > 50 || new HashSet<>(members).size() != members.size()
                || !members.stream().allMatch(RescueClaims::valid)) {
            complete = false;
            return;
        }
        deployed.addAll(members);
    }

    static <T,H> List<UUID> snapshot(List<T> teams, List<H> hunters, T team, List<H> rows,
                                     Function<T,UUID> teamId, Function<H,UUID> hunterId) {
        if (teams==null || hunters==null || team==null || !valid(teamId.apply(team))
                || rows==null || rows.size()<3 || rows.size()>50 || teams.size()>50 || hunters.size()>50
                || teams.stream().anyMatch(Objects::isNull) || hunters.stream().anyMatch(Objects::isNull)
                || teams.stream().noneMatch(t->t==team)
                || teams.stream().filter(t->teamId.apply(team).equals(teamId.apply(t))).count()!=1) return List.of();
        var ids=new ArrayList<UUID>();
        for (var row:rows) {
            if (row==null || !valid(hunterId.apply(row)) || hunters.stream().noneMatch(h->h==row)) return List.of();
            ids.add(hunterId.apply(row));
        }
        return List.copyOf(ids);
    }

    // Index one guild only. A passed deadline does not prove the deployment was settled.
    private final Map<UUID,List<UUID>> teams = new HashMap<>();
    void team(UUID id, List<UUID> roster) {
        if (!valid(id) || roster == null || teams.putIfAbsent(id,roster)!=null) complete=false;
    }
    void job(UUID id, UUID team) {
        deployment(id,teams.get(team));
    }
    void finishGuild() { teams.clear(); }

    void live(Map<UUID,?> incidents) {
        if (incidents == null) { complete = false; return; }
        for (var entry : incidents.entrySet()) {
            var id = entry.getKey();
            if (!valid(id) || !(entry.getValue() instanceof NativeMonsterIncident incident)
                    || !id.equals(incident.hg$monsterId()) || !liveIncidents.add(id)) {
                complete = false;
                return;
            }
            if (incident.hg$monsterResolved()) continue;
            var roster = incident.hg$monsterResponders();
            if (roster == null || !roster.stream().allMatch(RescueClaims::valid)) {
                complete = false;
                return;
            }
            current.addAll(roster);
        }
    }

    // On reload historical participation cannot prove a current booking or release.
    void previous(UUID incident, boolean resolved, Collection<UUID> history) {
        if (!valid(incident)) { complete = false; return; }
        if (resolved || liveIncidents.contains(incident)) return;
        if (history == null || !history.stream().allMatch(RescueClaims::valid)) complete = false;
        else uncertain.addAll(history);
    }
}
