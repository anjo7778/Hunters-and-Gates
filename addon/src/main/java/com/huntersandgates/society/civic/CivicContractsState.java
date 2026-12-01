package com.huntersandgates.society.civic;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Funded investigation escrow and actual corrupt payments; never a second personal balance. */
public final class CivicContractsState {
    public static final int MAX_BOUNTIES = 256, MAX_BRIBES = 128;
    public enum Status { OPEN, PAID, REFUNDABLE, REFUNDED }
    public record Bounty(UUID id, UUID sponsor, UUID caseId, long amount, long createdCycle,
                         Status status, UUID recipient, long settledCycle) {
        public Bounty {
            Objects.requireNonNull(id); Objects.requireNonNull(sponsor); Objects.requireNonNull(caseId); Objects.requireNonNull(status);
            if (amount < 1 || amount > 1_000_000 || createdCycle < 0 || settledCycle < -1
                    || status == Status.PAID && (recipient == null || settledCycle < createdCycle)
                    || status != Status.PAID && recipient != null || status == Status.OPEN && settledCycle != -1
                    || status != Status.OPEN && settledCycle < createdCycle)
                CivicState.invalid("Invalid investigation bounty");
        }
        Bounty settled(Status next, UUID hunter, long cycle) { return new Bounty(id,sponsor,caseId,amount,createdCycle,next,hunter,cycle); }
    }
    public record Bribe(UUID id, UUID payer, UUID official, UUID caseId, long amount, long cycle,
                        List<UUID> witnesses, boolean exposed) {
        public Bribe {
            Objects.requireNonNull(id); Objects.requireNonNull(payer); Objects.requireNonNull(official); Objects.requireNonNull(caseId);
            witnesses = List.copyOf(witnesses);
            if (payer.equals(official) || amount != 200 || cycle < 0 || witnesses.size() > 8
                    || new LinkedHashSet<>(witnesses).size() != witnesses.size()
                    || witnesses.contains(payer) || witnesses.contains(official)) CivicState.invalid("Invalid corrupt payment");
        }
        Bribe revealed() { return new Bribe(id,payer,official,caseId,amount,cycle,witnesses,true); }
    }
    record Saved(List<Bounty> bounties,List<Bribe> bribes,long bountyFloor,long bribeFloor) {}
    private final Map<UUID,Bounty> bounties = new LinkedHashMap<>();
    private final Map<UUID,Bribe> bribes = new LinkedHashMap<>();
    private long changes, bountyFloor = -1, bribeFloor = -1;
    public long changes() { return changes; }
    public List<Bounty> bounties() { return List.copyOf(bounties.values()); }
    public List<Bribe> bribes() { return List.copyOf(bribes.values()); }
    public Bounty bounty(UUID id) { return bounties.get(id); }
    public boolean canFund(UUID id,long cycle) { return !bounties.containsKey(id) && cycle > bountyFloor &&
            (bounties.size() < MAX_BOUNTIES || bounties.values().stream().anyMatch(b -> terminal(b) && b.createdCycle() < cycle)); }
    public void funded(Bounty bounty) {
        if (bounty.status() != Status.OPEN || !canFund(bounty.id(),bounty.createdCycle())) throw new IllegalStateException("Investigation bounty was not preflighted");
        if (bounties.size() >= MAX_BOUNTIES) {
            Bounty oldest = bounties.values().stream().filter(CivicContractsState::terminal)
                    .min(java.util.Comparator.comparingLong(Bounty::createdCycle)).orElseThrow();
            bountyFloor = Math.max(bountyFloor,oldest.createdCycle()); bounties.remove(oldest.id());
        }
        bounties.put(bounty.id(),bounty); changes++;
    }
    public void settled(UUID id,Status status,UUID recipient,long cycle) {
        Bounty current = bounties.get(id);
        if (current == null || terminal(current) || status == Status.OPEN) throw new IllegalStateException("Investigation bounty is no longer payable");
        Bounty next = current.settled(status,recipient,cycle);
        if (!current.equals(next)) { bounties.put(id,next); changes++; }
    }
    public boolean canBribe(UUID id,long cycle) { return !bribes.containsKey(id) && cycle > bribeFloor &&
            (bribes.size() < MAX_BRIBES || bribes.values().stream().anyMatch(b -> b.exposed() && b.cycle() < cycle)); }
    public void bribed(Bribe bribe) {
        if (!canBribe(bribe.id(),bribe.cycle())) throw new IllegalStateException("Corrupt payment was not preflighted");
        if (bribes.size() >= MAX_BRIBES) {
            Bribe oldest = bribes.values().stream().filter(Bribe::exposed).min(java.util.Comparator.comparingLong(Bribe::cycle)).orElseThrow();
            bribeFloor = Math.max(bribeFloor,oldest.cycle()); bribes.remove(oldest.id());
        }
        bribes.put(bribe.id(),bribe); changes++;
    }
    public void expose(UUID id) { Bribe current = bribes.get(id); if (current != null && !current.exposed()) { bribes.put(id,current.revealed()); changes++; } }
    Saved saved() { return new Saved(bounties(),bribes(),bountyFloor,bribeFloor); }
    static CivicContractsState restore(Saved saved,Set<UUID> people,Map<UUID,CivicState.Investigation> cases) {
        Objects.requireNonNull(saved);
        if (saved.bounties().size() > MAX_BOUNTIES || saved.bribes().size() > MAX_BRIBES || saved.bountyFloor() < -1 || saved.bribeFloor() < -1)
            CivicState.invalid("Invalid Association contract ledger");
        var result = new CivicContractsState(); result.bountyFloor = saved.bountyFloor(); result.bribeFloor = saved.bribeFloor();
        for (Bounty value : saved.bounties()) {
            if (value.recipient() != null && !people.contains(value.recipient())
                    || result.bounties.putIfAbsent(value.id(),value) != null) CivicState.invalid("Invalid bounty reference");
        }
        for (Bribe value : saved.bribes()) if (!people.contains(value.payer()) || !people.contains(value.official())
                || result.bribes.putIfAbsent(value.id(),value) != null) CivicState.invalid("Invalid corrupt payment reference");
        return result;
    }
    private static boolean terminal(Bounty bounty) { return bounty.status() == Status.PAID || bounty.status() == Status.REFUNDED; }
}
