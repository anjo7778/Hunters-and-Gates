package com.huntersandgates.test;

import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.raid.GateRaidRoster;
import com.huntersandgates.society.raid.NativeRaidRecruitment;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Diagnostic only. Never substitute an alternative for the native selection. */
final class NativeSocietyPartyChecks {
    private NativeSocietyPartyChecks() {}

    enum Result {
        NO_CANDIDATES, INVALID_SELECTION, UNAVAILABLE, INCOMPATIBLE, TACTICAL_VETO, UNDERPOWERED,
        EMPTY_WITH_ALTERNATIVE, SHORT_WITH_ALTERNATIVE, NATIVE_ONLY, ROSTER_SHORT, READY, UNSUPPORTED_CAPACITY
    }

    record Evidence(int candidates, long offeredPower, long legalPower, long currentPower, long compatiblePower,
                    long approvedPower, int selected, long selectedPower, long required, long completionPower,
                    int missingHunters, int missingRank, int rosterIssues, Result result) {}

    static Evidence inspect(List<SocietyHunterProfile> candidates, Set<UUID> previouslyAssigned,
                            int rank, List<SocietyHunterProfile> selected) {
        if (candidates.size() > (rank == 1 ? 4 : 50) || selected.size() > 50)
            throw new IllegalArgumentException("Outside bounded party diagnostic");
        long required = HunterProgressionRules.gateTeamPower(rank);
        var ids = new HashSet<UUID>();
        for (var p : candidates) {
            if (!ids.add(p.hunterId)) throw new IllegalArgumentException("Duplicate candidate in fixture");
        }
        boolean valid = selected.isEmpty() || rank != 1 || NativeTacticalReadiness.fitsRankOneParty(selected);
        for (var p : selected) {
            if (candidates.stream().noneMatch(candidate -> candidate == p) || !ids.remove(p.hunterId)) valid = false;
        }
        // Larger parties are observed exactly as supplied. Never enumerate a 15-member power set.
        int slots = NativeRaidRecruitment.independentSlots(GateRaidRoster.Gate.assessed(rank), candidates.size());
        boolean overCapacity = selected.size() > slots;
        var roster = NativeRaidRecruitment.inspectIndependent(rank, selected, previouslyAssigned);
        long legal = 0, current = 0, compatible = 0, approved = 0, complete = 0;
        var groups = new ArrayList<List<SocietyHunterProfile>>();
        if (rank == 1) {
            for (int mask = 1; mask < (1 << candidates.size()); mask++) {
                var group = new ArrayList<SocietyHunterProfile>();
                for (int i = 0; i < candidates.size(); i++)
                    if ((mask & (1 << i)) != 0) group.add(candidates.get(i));
                if (NativeTacticalReadiness.fitsRankOneParty(group)) groups.add(group);
            }
        } else if (valid && !overCapacity && !selected.isEmpty()) groups.add(selected);
        for (var group : groups) {
            long strength = power(group);
            legal = Math.max(legal, strength);
            if (!NativeTacticalReadiness.currentIndependentParty(group, previouslyAssigned)) continue;
            current = Math.max(current, strength);
            if (!LifeService.partyCompatible(group)) continue;
            compatible = Math.max(compatible, strength);
            if (!NativeTacticalReadiness.approveIndependent(group, rank)) continue;
            approved = Math.max(approved, strength);
            if (NativeRaidRecruitment.inspectIndependent(rank, group, previouslyAssigned).rosterMet())
                complete = Math.max(complete, strength);
        }
        long offered = power(candidates), chosen = power(selected);
        Result result;
        if (!valid) result = Result.INVALID_SELECTION;
        else if (candidates.isEmpty()) result = Result.NO_CANDIDATES;
        else if (overCapacity) result = Result.UNSUPPORTED_CAPACITY;
        else if (!selected.isEmpty() && !NativeTacticalReadiness.currentIndependentParty(selected, previouslyAssigned))
            result = Result.UNAVAILABLE;
        else if (!selected.isEmpty() && !LifeService.partyCompatible(selected)) result = Result.INCOMPATIBLE;
        else if (!selected.isEmpty() && !NativeTacticalReadiness.approveIndependent(selected, rank))
            result = Result.TACTICAL_VETO;
        else if (!selected.isEmpty() && chosen >= required)
            result = roster.rosterMet() ? Result.READY : Result.ROSTER_SHORT;
        else if (rank != 1) result = Result.NATIVE_ONLY;
        else if (legal < required) result = Result.UNDERPOWERED;
        else if (current < required) result = Result.UNAVAILABLE;
        else if (compatible < required) result = Result.INCOMPATIBLE;
        else if (approved < required) result = Result.TACTICAL_VETO;
        else if (complete < required) result = Result.ROSTER_SHORT;
        else result = selected.isEmpty() ? Result.EMPTY_WITH_ALTERNATIVE : Result.SHORT_WITH_ALTERNATIVE;
        // A different feasible subset does not prove that this exact pair can be completed.
        // Report only a preview, without changing the actual selected power or READY result.
        long completionPower = 0;
        if (result == Result.SHORT_WITH_ALTERNATIVE || result == Result.ROSTER_SHORT) {
            for (var next : candidates) {
                if (NativeTacticalReadiness.canCompleteIndependentPair(selected, next, previouslyAssigned, rank)) {
                    completionPower = chosen + next.power;
                    break;
                }
            }
        }
        return new Evidence(candidates.size(), offered, legal, current, compatible, approved,
                selected.size(), chosen, required, completionPower,
                roster.missingHunters(), roster.missingRank(), roster.issues().size(), result);
    }

    private static long power(List<SocietyHunterProfile> members) {
        return members.stream().mapToLong(p -> p.power).sum();
    }
}
