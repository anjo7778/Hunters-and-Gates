package com.huntersandgates.policy;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;

/** World-wide ownership index. All callers mutate on the owning server thread. */
public final class PowerOwnership {
    public static final int MAX_HOLDERS = 100_000;
    public static final int MAX_FAMILIES_PER_HOLDER = 256;
    // Keep the original maximum world-wide claim count while allowing a multi-power archive.
    public static final int MAX_CLAIMS=MAX_HOLDERS*16;
    private final int capacity;
    private final Map<PowerHolder, Set<String>> holdings = new HashMap<>();
    private final Map<String, Set<PowerHolder>> owners = new HashMap<>();
    private int claimCount;

    public PowerOwnership() { this(MAX_HOLDERS); }
    public PowerOwnership(int capacity) {
        if (capacity < 1 || capacity > MAX_HOLDERS) throw new IllegalArgumentException("Invalid ownership capacity");
        this.capacity = capacity;
    }

    /** Importing a legacy conflict preserves every holder instead of choosing a winner. */
    public boolean observe(PowerHolder holder, String family) {
        Objects.requireNonNull(holder, "holder");
        PowerPolicy.requireId(family);
        var existing = holdings.get(holder);
        if (existing != null && existing.contains(family)) return false;
        if ((existing == null && holdings.size() >= capacity)
                || (existing != null && existing.size() >= MAX_FAMILIES_PER_HOLDER)||claimCount>=MAX_CLAIMS) {
            throw new IllegalStateException("Power ownership capacity reached");
        }
        holdings.computeIfAbsent(holder, ignored -> new HashSet<>()).add(family);
        owners.computeIfAbsent(family, ignored -> new HashSet<>()).add(holder);
        claimCount++;
        return true;
    }

    public boolean hasHolder(PowerHolder holder) { return holdings.containsKey(holder); }
    public Set<String> families(PowerHolder holder) { return Set.copyOf(holdings.getOrDefault(holder, Set.of())); }
    public Optional<String> soleFamily(PowerHolder holder) {
        var values = holdings.get(holder);
        return values == null || values.size() != 1 ? Optional.empty() : Optional.of(values.iterator().next());
    }
    public int holderCount(String family) { return owners.getOrDefault(family, Set.of()).size(); }
    public boolean uniqueAvailable(PowerHolder holder, String family) {
        var values = owners.getOrDefault(family, Set.of());
        return values.isEmpty() || (values.size() == 1 && values.contains(holder));
    }

    /** Explicit, already-authorized reassignment is the only normal path that releases old ownership. */
    public boolean replace(PowerHolder holder, String family) {
        Objects.requireNonNull(holder, "holder");
        PowerPolicy.requireId(family);
        if (soleFamily(holder).filter(family::equals).isPresent()) return false;
        if (!holdings.containsKey(holder) && holdings.size() >= capacity) throw new IllegalStateException("Power ownership capacity reached");
        remove(holder);
        observe(holder, family);
        return true;
    }

    /** A proven presence-to-character transition changes identity, not the number of real holders. */
    public boolean transfer(PowerHolder entity, PowerHolder nativeHunter, String family) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(nativeHunter, "nativeHunter");
        if (entity.kind() != PowerHolder.Kind.ENTITY_HUNTER || nativeHunter.kind() != PowerHolder.Kind.NATIVE_HUNTER) {
            throw new IllegalArgumentException("Invalid native ownership transfer");
        }
        var source = holdings.get(entity);
        if (source == null || !source.contains(family)) return false;
        var merged = new HashSet<>(source);
        merged.addAll(holdings.getOrDefault(nativeHunter, Set.of()));
        if (merged.size() > MAX_FAMILIES_PER_HOLDER) throw new IllegalStateException("Power ownership conflict capacity reached");
        remove(entity);
        for (String value : merged) observe(nativeHunter, value);
        return true;
    }

    public Map<PowerHolder, Set<String>> snapshot() {
        var result = new LinkedHashMap<PowerHolder, Set<String>>();
        holdings.entrySet().stream().sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(PowerHolder::key)))
                .forEach(entry -> result.put(entry.getKey(), Set.copyOf(entry.getValue())));
        return Map.copyOf(result);
    }

    private void remove(PowerHolder holder) {
        var old = holdings.remove(holder);
        if (old == null) return;
        claimCount-=old.size();
        for (String family : old) {
            var values = owners.get(family);
            values.remove(holder);
            if (values.isEmpty()) owners.remove(family);
        }
    }
}
