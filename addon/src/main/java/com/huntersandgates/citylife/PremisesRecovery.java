package com.huntersandgates.citylife;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionLedger.Entry;
import com.huntersandgates.destruction.DestructionLedger.Key;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** One reviewed approach, plus the private volume where applicable. The live
 * journal and independent physical checks remain authoritative on every visit. */
record PremisesRecovery(Set<Key> cells, Predicate<Key> room) {
    PremisesRecovery(Set<Key> cells) {
        this(cells,null);
    }

    PremisesRecovery {
        cells = Set.copyOf(cells);
        if (cells.isEmpty()) throw new IllegalArgumentException("Missing premises footprint");
    }

    static boolean includes(ImportedRoom room, int x, int y, int z) {
        return x >= room.min().x()-1 && x <= room.max().x()+1
                && y >= room.min().y()-1 && y <= room.max().y()+1
                && z >= room.min().z()-1 && z <= room.max().z()+1;
    }

    private boolean covers(Key cell) {
        return cells.contains(cell) || room != null && room.test(cell);
    }

    /** Additional veto for the repair owner. Never replace a newer damage
     * entry, an unapproved pre-damage state or a later player edit. */
    boolean repairable(DestructionLedger ledger, long id, Predicate<Entry> approved, Predicate<Entry> damaged) {
        if (ledger == null || approved == null || damaged == null) return false;
        var entry = ledger.entry(id).orElse(null);
        return entry != null && entry.status() == DestructionLedger.Status.DAMAGED
                && covers(entry.key()) && ledger.entry(entry.key()).filter(entry::equals).isPresent()
                && approved.test(entry) && damaged.test(entry);
    }

    boolean cleared(DestructionLedger ledger, Predicate<UUID> incidentClear) {
        return room == null && cleared(ledger,incidentClear,entry -> true);
    }

    boolean cleared(DestructionLedger ledger, Predicate<UUID> incidentClear, Predicate<Entry> restored) {
        if (ledger == null || incidentClear == null || restored == null) return false;
        if (ledger.lastEntryId() == 0) return true;
        var checked = new HashSet<UUID>();
        if (room != null) {
            // Walk the bounded journal, not a permanent index of every block of
            // every apartment. A terminal conflict is still a closure.
            for (var entry : ledger.entries()) {
                if (covers(entry.key()) && ledger.entry(entry.key()).filter(entry::equals).isPresent()
                        && !settled(ledger,entry,checked,incidentClear,restored)) return false;
            }
        } else {
            for (var cell : cells) {
                var entry = ledger.entry(cell).orElse(null);
                if (entry != null && !settled(ledger,entry,checked,incidentClear,restored)) return false;
            }
        }
        return true;
    }

    private static boolean settled(DestructionLedger ledger, Entry entry, Set<UUID> checked,
                                   Predicate<UUID> incidentClear, Predicate<Entry> restored) {
        return ledger.paidRestoration(entry.id()).isPresent()
                && (!checked.add(entry.incident()) || incidentClear.test(entry.incident()))
                && restored.test(entry);
    }
}
