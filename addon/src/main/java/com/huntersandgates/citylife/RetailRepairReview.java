package com.huntersandgates.citylife;

import com.huntersandgates.destruction.DestructionLedger.Entry;
import com.huntersandgates.destruction.DestructionLedger.Key;
import com.huntersandgates.destruction.DestructionLedger.Status;
import java.util.*;
import java.util.function.BiPredicate;

/** Extra veto only. A shared approach needs the agreement of every affected premises. */
final class RetailRepairReview {
    private final Map<Key,List<String>> sites;

    RetailRepairReview(Map<String,Set<Key>> footprints) {
        var index = new HashMap<Key,List<String>>();
        footprints.forEach((id, cells) -> {
            if (id.isBlank() || cells.isEmpty()) throw new IllegalArgumentException("Incomplete retail review");
            for (var cell : cells) index.computeIfAbsent(cell,k -> new ArrayList<>()).add(id);
        });
        index.replaceAll((k,v) -> List.copyOf(v));
        sites = Map.copyOf(index);
    }

    boolean allows(Entry entry, BiPredicate<String,Entry> approval) {
        var matches = sites.get(entry.key());
        if (matches == null) return true;
        if (entry.status() != Status.DAMAGED || approval == null) return false;
        for (String id : matches) if (!approval.test(id,entry)) return false;
        return true;
    }
}
