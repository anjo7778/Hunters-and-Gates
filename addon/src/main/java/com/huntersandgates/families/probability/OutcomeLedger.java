package com.huntersandgates.families.probability;

import java.util.*;
import java.util.function.DoubleSupplier;

/** One temporary declared window. These are simulation slots, never character currency. */
public final class OutcomeLedger {
    public record Resolution(UUID target,boolean success,int attempt) {}
    private final Set<UUID> declared;
    private final Set<UUID> spent=new HashSet<>();
    private final List<Resolution> resolutions=new ArrayList<>(3);
    private final double chance;
    private boolean settled;
    public OutcomeLedger(Collection<UUID> candidates,double chance) {
        if(candidates==null || candidates.isEmpty() || candidates.size()>3 || candidates.stream().anyMatch(Objects::isNull)
                || new HashSet<>(candidates).size()!=candidates.size() || !Double.isFinite(chance) || chance<.05 || chance>.6)
            throw new IllegalArgumentException("Unsafe declared outcome window");
        declared=Collections.unmodifiableSet(new LinkedHashSet<>(candidates)); this.chance=chance;
    }
    public boolean pending(UUID target) { return !settled && declared.contains(target) && !spent.contains(target); }
    public Set<UUID> pending() {
        if(settled) return Set.of(); var result=new LinkedHashSet<>(declared); result.removeAll(spent); return Set.copyOf(result);
    }
    /** Caller must first revalidate the canonical source and actual eligible interaction.
     * Every accepted interaction rolls once, including failure. Success forfeits every
     * other alternative; neither success nor failure can be replayed on the same target. */
    public Optional<Resolution> resolve(UUID target,DoubleSupplier nativeRandom) {
        Objects.requireNonNull(nativeRandom);
        if(!pending(target)) return Optional.empty();
        double roll=nativeRandom.getAsDouble();
        if(!Double.isFinite(roll) || roll<0 || roll>=1) throw new IllegalArgumentException("Invalid native probability sample");
        spent.add(target);
        var resolution=new Resolution(target,roll<chance,resolutions.size()+1); resolutions.add(resolution);
        settled=resolution.success() || spent.size()==declared.size();
        return Optional.of(resolution);
    }
    public int attempts() { return resolutions.size(); }
    public boolean settled() { return settled; }
    public List<Resolution> resolutions() { return List.copyOf(resolutions); }
}
