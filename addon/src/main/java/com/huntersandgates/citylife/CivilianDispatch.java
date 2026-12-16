package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportState;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.UUID;
import java.util.function.Predicate;

/** Rebuild availability from the existing incident and travel owners. No separate assignment ledger. */
final class CivilianDispatch {
    private CivilianDispatch() {}

    private static final Comparator<Civilian> BASIC = Comparator
            .comparingInt((Civilian c) -> CivilianDuty.settledAtPost(c) ? 1 : 0)
            .thenComparing(Civilian::id);
    private static final Comparator<Civilian> PRIORITY = Comparator
            .comparingInt((Civilian c) -> CivilianDuty.atPost(c) ? 1 : 0)
            .thenComparingInt(c -> c.fatigue == null ? 0 : c.fatigue.tenths())
            .thenComparing(Civilian::id);

    /** One responder per required specialty. Leave other qualified staff available for coverage or another call. */
    private static Job specialty(Incident incident, Job job) {
        return switch (job) {
            case DOCTOR, NURSE -> Job.DOCTOR;
            case POLICE -> incident.kind == IncidentKind.FIRE ? null : job;
            case FIREFIGHTER -> incident.kind == IncidentKind.ROAD_ACCIDENT ? null : job;
            case SOLDIER -> incident.kind == IncidentKind.GATE_BREAK || incident.kind == IncidentKind.ESCAPED_MONSTER ? job : null;
            default -> null;
        };
    }

    private static boolean unfit(Civilian c, CivilianShifts clock) {
        return c.health < 16 || c.recoveryUntil >= 0 || clock.resting(c);
    }

    /** Retry missing specialties at the existing routine poll, never for every skipped tick. */
    static void review(CityLifeState state, Incident incident, long cycle, long slot, CivilianShifts clock,
                       TransportState transport, Predicate<Civilian> reserved) {
        boolean opening = incident.status == IncidentStatus.REPORTED;
        if (state.incident(incident.id) != incident || incident.status == IncidentStatus.CLOSED
                || incident.status == IncidentStatus.RECOVERY || !opening && incident.nativeResolved
                || !opening && incident.lastDispatchSlot != null && incident.lastDispatchSlot >= slot) return;
        incident.lastDispatchSlot = slot;

        var occupied = new HashSet<UUID>();
        for (var other : state.incidents.values()) {
            if (other.status == IncidentStatus.CLOSED) continue;
            occupied.addAll(other.workers);
            occupied.addAll(other.affected);
        }
        if (transport != null) for (var trip : transport.trips()) {
            if (trip.terminal()) continue;
            if (trip.actor().kind() == TransportState.ActorKind.CIVILIAN) occupied.add(trip.actor().id());
            if (trip.clinician() != null) occupied.add(trip.clinician());
        }

        var staffed = EnumSet.noneOf(Job.class);
        var roster = incident.workers.iterator();
        while (roster.hasNext()) {
            var worker = state.civilian(roster.next());
            if (worker == null) continue;
            if (worker.trip == null && unfit(worker, clock)) {
                roster.remove();
                release(state, incident, worker.id);
                continue;
            }
            Job role = specialty(incident, worker.job);
            if (role != null) staffed.add(role);
        }

        var candidates = new EnumMap<Job, Civilian>(Job.class);
        for (var c : state.civilians.values()) {
            if (c.country != incident.country || c.city != incident.city || c.health <= 0
                    || occupied.contains(c.id) || c.trip != null || c.routine == Routine.RESPONDING
                    || c.routine == Routine.EVACUATING || c.routine == Routine.SHELTERED) continue;
            Job role = specialty(incident, c.job);
            var employer = state.business(c.workplace);
            boolean employed = employer != null && employer.job == c.job && employer.employees.contains(c.id);
            // A healthy emergency specialist outside this call's scope stays at their ordinary post.
            if (employed && c.health >= 16 && c.recoveryUntil < 0 && role == null
                    && (c.job == Job.POLICE || c.job == Job.FIREFIGHTER || c.job == Job.SOLDIER)) continue;
            boolean qualified = role != null && employed;
            if (qualified && staffed.contains(role) && c.health >= 16) continue;
            if (role == Job.DOCTOR && reserved.test(c)) continue;
            if (qualified && c.health >= 16 && c.recoveryUntil < 0) {
                if (!incident.nativeResolved && !unfit(c, clock) && c.destination.isEmpty())
                    candidates.merge(role, c, java.util.function.BinaryOperator.minBy(clock.detailed() ? PRIORITY : BASIC));
            } else if (opening && incident.affected.size() < 64) {
                // Only eight departures are processed at once. Reserve the others now so the
                // regular scheduler cannot start a second job or retry a stale shopping trip.
                incident.affected.add(c.id);
                c.destination = "";
                c.routine = Routine.EVACUATING;
            }
        }
        for (var c : candidates.values()) {
            if (incident.workers.size() >= 8) break;
            incident.workers.add(c.id);
            c.routine = Routine.RESPONDING;
        }
        if (opening) {
            incident.status = IncidentStatus.EVACUATING;
            incident.changedCycle = cycle;
        }
        state.changed();
    }

    static void close(CityLifeState state, Incident incident, long cycle) {
        if (state.incident(incident.id) != incident || incident.status != IncidentStatus.RECOVERY
                || cycle <= incident.changedCycle) return;
        for (UUID id : incident.affected) release(state, incident, id);
        for (UUID id : incident.workers) release(state, incident, id);
        incident.status = IncidentStatus.CLOSED;
        incident.changedCycle = cycle;
        state.changed();
    }

    private static void release(CityLifeState state, Incident incident, UUID id) {
        Civilian c = state.civilian(id);
        if (c == null || c.health <= 0) return;
        for (var other : state.incidents.values())
            if (other != incident && other.status != IncidentStatus.CLOSED
                    && (other.affected.contains(id) || other.workers.contains(id))) return;
        c.routine = c.recoveryUntil >= 0 ? Routine.RECOVERING : Routine.HOME;
        c.lastRoutineSlot = -1;
    }
}
