package com.huntersandgates.society.civic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Private operational receipts, not a wallet, public rumor feed, or independent NPC population. */
public final class CivicCrimeState {
    public static final int MAX_CELLS = 64, MAX_TRANSFERS = 1024, MAX_DOSSIERS = 512;
    public enum Purpose { ROGUE, BLACK_MARKET, SECRET_RESEARCH }
    public enum Trade { THEFT, PRIVATE_ITEM, RESEARCH }
    public record Cell(UUID id, int country, int city, Purpose purpose, List<UUID> members,
                       long formedCycle, long lastAttemptCycle, long thefts, long trades, long studies) {
        public Cell {
            Objects.requireNonNull(id); CivicState.validCountry(country); Objects.requireNonNull(purpose);
            members = List.copyOf(members);
            if (city < 0 || members.size() < 2 || members.size() > 4 || new LinkedHashSet<>(members).size() != members.size()
                    || formedCycle < 0 || lastAttemptCycle < -1 || thefts < 0 || trades < 0 || studies < 0)
                CivicState.invalid("Invalid private group");
        }
        Cell attempted(long cycle) { return new Cell(id,country,city,purpose,members,formedCycle,cycle,thefts,trades,studies); }
        Cell completed(Trade kind) { return new Cell(id,country,city,purpose,members,formedCycle,lastAttemptCycle,
                kind == Trade.THEFT ? Math.addExact(thefts,1) : thefts,
                kind == Trade.PRIVATE_ITEM ? Math.addExact(trades,1) : trades,
                kind == Trade.RESEARCH ? Math.addExact(studies,1) : studies); }
    }
    /** Exact gold moved in the owning native save; victim/seller, buyer and any actual encounter witness are private. */
    public record Transfer(UUID id, UUID cell, Trade kind, UUID from, UUID to, UUID item, UUID witness, long amount, long cycle) {
        public Transfer {
            Objects.requireNonNull(id); Objects.requireNonNull(cell); Objects.requireNonNull(kind);
            Objects.requireNonNull(from); Objects.requireNonNull(to);
            if (from.equals(to) || amount <= 0 || amount > 1_000_000_000_000L || cycle < 0
                    || kind == Trade.PRIVATE_ITEM && item == null || kind != Trade.PRIVATE_ITEM && item != null
                    || witness != null && (witness.equals(from) || witness.equals(to))) CivicState.invalid("Invalid private transfer");
        }
    }
    /** A purchased summary of already disclosed facts. No hidden knowledge is unlocked by payment. */
    public record Dossier(UUID id, UUID customer, UUID broker, UUID subject, long cycle, long fee, String text) {
        public Dossier {
            Objects.requireNonNull(id); Objects.requireNonNull(customer); Objects.requireNonNull(broker); Objects.requireNonNull(subject);
            text = CivicState.text(text,160);
            if (cycle < 0 || fee < 1 || fee > 1000 || customer.equals(broker)) CivicState.invalid("Invalid information contract");
        }
    }
    record Saved(List<Cell> cells, List<Transfer> transfers, List<Dossier> dossiers, long transferFloor, long dossierFloor) {}
    private final Map<UUID,Cell> cells = new LinkedHashMap<>();
    private final Map<UUID,Transfer> transfers = new LinkedHashMap<>();
    private final Map<UUID,Dossier> dossiers = new LinkedHashMap<>();
    private long changes, transferFloor = -1, dossierFloor = -1;
    public long changes() { return changes; }
    public List<Cell> cells() { return List.copyOf(cells.values()); }
    public List<Transfer> transfers() { return List.copyOf(transfers.values()); }
    public Cell cell(UUID id) { return cells.get(id); }
    public Dossier dossier(UUID id) { return dossiers.get(id); }
    public boolean member(UUID id) { return cells.values().stream().anyMatch(c -> c.members().contains(id)); }
    public boolean form(UUID id, int country, int city, Purpose purpose, List<UUID> members, long cycle) {
        Cell value = new Cell(id,country,city,purpose,members,cycle,-1,0,0,0);
        if (cells.size() >= MAX_CELLS || cells.containsKey(id) || members.stream().anyMatch(this::member)) return false;
        cells.put(id,value); changes++; return true;
    }
    public boolean attempt(UUID id, long cycle) {
        Cell value = cells.get(id); if (value == null || cycle < value.formedCycle() || cycle <= value.lastAttemptCycle()) return false;
        cells.put(id,value.attempted(cycle)); changes++; return true;
    }
    public boolean canTransfer(UUID id, UUID cell, Trade kind, long cycle) {
        Cell value = cells.get(cell);
        if (value == null || transfers.containsKey(id) || cycle <= transferFloor || cycle != value.lastAttemptCycle()) return false;
        if (transfers.size() >= MAX_TRANSFERS && transfers.values().stream().noneMatch(t -> t.cycle() < cycle)) return false;
        return switch (kind) { case THEFT -> value.thefts() < Long.MAX_VALUE; case PRIVATE_ITEM -> value.trades() < Long.MAX_VALUE; case RESEARCH -> value.studies() < Long.MAX_VALUE; };
    }
    /** Call only after preflight, in the same server-thread transaction as native money/item movement. */
    public void transferred(Transfer value) {
        if (!canTransfer(value.id(),value.cell(),value.kind(),value.cycle())) throw new IllegalStateException("Private transfer was not preflighted");
        if (transfers.size() >= MAX_TRANSFERS) {
            long oldest = transfers.values().stream().mapToLong(Transfer::cycle).min().orElseThrow();
            transferFloor = Math.max(transferFloor,oldest); transfers.values().removeIf(t -> t.cycle() <= transferFloor);
        }
        transfers.put(value.id(),value); cells.put(value.cell(),cells.get(value.cell()).completed(value.kind())); changes++;
    }
    public boolean canDossier(UUID id, long cycle) {
        return cycle > dossierFloor && !dossiers.containsKey(id)
                && (dossiers.size() < MAX_DOSSIERS || dossiers.values().stream().anyMatch(d -> d.cycle() < cycle));
    }
    public void commissioned(Dossier value) {
        if (!canDossier(value.id(),value.cycle())) throw new IllegalStateException("Information contract was not preflighted");
        if (dossiers.size() >= MAX_DOSSIERS) {
            long oldest = dossiers.values().stream().mapToLong(Dossier::cycle).min().orElseThrow();
            dossierFloor = Math.max(dossierFloor,oldest); dossiers.values().removeIf(d -> d.cycle() <= dossierFloor);
        }
        dossiers.put(value.id(),value); changes++;
    }
    Saved saved() { return new Saved(cells(),transfers(),List.copyOf(dossiers.values()),transferFloor,dossierFloor); }
    static CivicCrimeState restore(Saved saved, Set<UUID> knownPeople) {
        Objects.requireNonNull(saved);
        if (saved.cells().size() > MAX_CELLS || saved.transfers().size() > MAX_TRANSFERS || saved.dossiers().size() > MAX_DOSSIERS
                || saved.transferFloor() < -1 || saved.dossierFloor() < -1) CivicState.invalid("Invalid private ledger");
        var result = new CivicCrimeState(); result.transferFloor = saved.transferFloor(); result.dossierFloor = saved.dossierFloor();
        Set<UUID> members = new LinkedHashSet<>();
        for (Cell cell : saved.cells()) {
            for (UUID id : cell.members()) if (!knownPeople.contains(id) || !members.add(id)) CivicState.invalid("Unknown or duplicate group member");
            if (result.cells.putIfAbsent(cell.id(),cell) != null) CivicState.invalid("Duplicate private group");
        }
        for (Transfer transfer : saved.transfers()) {
            if (!result.cells.containsKey(transfer.cell()) || !knownPeople.contains(transfer.from()) || !knownPeople.contains(transfer.to())
                    || transfer.witness() != null && !knownPeople.contains(transfer.witness()) || transfer.cycle() <= result.transferFloor
                    || result.transfers.putIfAbsent(transfer.id(),transfer) != null) CivicState.invalid("Unknown or duplicate private transfer");
        }
        for (Dossier dossier : saved.dossiers()) if (!knownPeople.contains(dossier.broker()) || !knownPeople.contains(dossier.subject())
                || dossier.cycle() <= result.dossierFloor || result.dossiers.putIfAbsent(dossier.id(),dossier) != null) CivicState.invalid("Unknown or duplicate information contract");
        return result;
    }
}
